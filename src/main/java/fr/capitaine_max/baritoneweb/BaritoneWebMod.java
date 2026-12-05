package fr.capitaine_max.baritoneweb;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Point d'entrée du mod (côté client uniquement) :
 * démarre le serveur web, met à jour l'état du joueur à chaque tick,
 * affiche le lien de la page dans le chat en entrant dans un monde
 * et ouvre le menu en jeu avec la touche B.
 */
public class BaritoneWebMod implements ClientModInitializer {
	public static final String MOD_ID = "baritoneweb";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/**
	 * Code d'accès de la page web : nouveau à chaque lancement du jeu, sauf si « Garder le même code »
	 * est activé (il est alors relu dans config/baritoneweb.json).
	 */
	private static AccessToken TOKEN = new AccessToken();
	private static ModConfig config;
	private static WebServer webServer;
	private static KeyMapping openMenuKey;
	/** Option « Accès téléphone » : désactivée à chaque lancement (le serveur n'écoute que ce PC). */
	private static boolean phoneAccess = false;

	@Override
	public void onInitializeClient() {
		config = new ModConfig(FabricLoader.getInstance().getConfigDir().resolve("baritoneweb.json")).load();
		TOKEN = AccessToken.fromSaved(config.token());
		if (config.keepToken()) {
			LOGGER.info("Baritone Web : « Garder le même code » activé (code relu dans la config).");
		}

		// Touche B (modifiable dans Options > Commandes, catégorie « Baritone Web »)
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.baritoneweb.open", InputConstants.KEY_B, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// Langue des textes du mod = langue du jeu (français, sinon anglais)
			Texts.setGameLanguage(client.getLanguageManager().getSelected());
			SurvivalHelper.tick(client);
			StatusReader.update(client);
			while (openMenuKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					client.gui.setScreen(new ControlScreen());
				}
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopWebServer());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			SurvivalHelper.onJoin(client);
			showLinkInChat(client);
		});
		startWebServer();
	}

	/** Adresse de la page sur ce PC, avec le code d'accès. */
	public static String localUrl() {
		return "http://127.0.0.1:" + WebServer.DEFAULT_PORT + "/?t=" + TOKEN.value();
	}

	/** Code d'accès actuel (QR code de l'accès téléphone). */
	public static String token() {
		return TOKEN.value();
	}

	/** Crée un nouveau code d'accès : les pages déjà ouvertes devront utiliser le nouveau lien. */
	public static void regenerateToken() {
		TOKEN.regenerate();
		LOGGER.info("Baritone Web : nouveau code d'accès créé.");
		try {
			config.tokenChanged(TOKEN.value());
		} catch (IOException e) {
			LOGGER.error("Baritone Web : impossible d'enregistrer le nouveau code", e);
		}
		showLinkInChat(Minecraft.getInstance()); // nouveau lien pour le PC
	}

	/** « Garder le même code » : le code reste valable d'un lancement à l'autre (icône sur l'écran d'accueil). */
	public static boolean isKeepToken() {
		return config != null && config.keepToken();
	}

	public static void setKeepToken(boolean keep) {
		try {
			config.setKeepToken(keep, TOKEN.value());
		} catch (IOException e) {
			LOGGER.error("Baritone Web : impossible d'enregistrer « Garder le même code »", e);
		}
	}

	public static boolean isPhoneAccess() {
		return phoneAccess;
	}

	public static boolean isWebServerRunning() {
		return webServer != null;
	}

	/**
	 * Active ou coupe l'accès téléphone : redémarre le serveur sur 0.0.0.0 (tout le réseau)
	 * ou sur 127.0.0.1 (ce PC seulement).
	 */
	public static void setPhoneAccess(boolean enabled) {
		phoneAccess = enabled;
		stopWebServer();
		startWebServer();
	}

	/** Affiche dans le chat le lien cliquable vers la page de contrôle. */
	public static void showLinkInChat(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null) {
			return;
		}
		if (webServer == null) {
			player.sendSystemMessage(Component.literal(Texts.tr("[Baritone Web] Serveur web indisponible (port ", "[Baritone Web] Web server unavailable (port ")
					+ WebServer.DEFAULT_PORT + Texts.tr(" déjà utilisé ?)", " already in use?)")).withStyle(ChatFormatting.RED));
			return;
		}
		String url = localUrl();
		// Minecraft recopie le texte du chat dans latest.log : le code d'accès ne doit donc
		// figurer que dans l'action du clic (jamais dans le texte visible), sinon il fuirait
		// dans les journaux qu'on partage pour signaler un bug.
		Component open = Component.literal(Texts.tr("[Ouvrir la page]", "[Open the page]")).withStyle(style -> style
				.withColor(ChatFormatting.AQUA)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(Texts.tr("Ouvre la page de contrôle dans le navigateur", "Opens the control page in the browser")))));
		Component copy = Component.literal(Texts.tr("[Copier le lien]", "[Copy the link]")).withStyle(style -> style
				.withColor(ChatFormatting.GRAY)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.CopyToClipboard(url))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(Texts.tr("Copie le lien (avec le code d'accès) dans le presse-papiers", "Copies the link (with the access code) to the clipboard")))));
		player.sendSystemMessage(Component.literal("[Baritone Web] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(Texts.tr("Page de contrôle : ", "Control page: ")).withStyle(ChatFormatting.WHITE))
				.append(open)
				.append(Component.literal(" "))
				.append(copy));
	}

	private static void startWebServer() {
		String host = phoneAccess ? "0.0.0.0" : "127.0.0.1";
		webServer = new WebServer(host, WebServer.DEFAULT_PORT, new WebServer.Backend() {
			@Override
			public String statusJson() {
				return StatusReader.json();
			}

			@Override
			public CompletableFuture<ActionResult> command(String command) {
				return BaritoneBridge.executeCommand(command);
			}

			@Override
			public CompletableFuture<ActionResult> stop() {
				return BaritoneBridge.stop();
			}

			@Override
			public CompletableFuture<Map<String, Boolean>> settings() {
				return BaritoneBridge.readSettings();
			}

			@Override
			public CompletableFuture<ActionResult> updateSettings(Map<String, Boolean> changes) {
				return BaritoneBridge.updateSettings(changes);
			}

			@Override
			public CompletableFuture<String> waypoints() {
				return BaritoneBridge.waypointsJson();
			}

			@Override
			public CompletableFuture<ActionResult> waypointAction(Waypoints.Request request) {
				return BaritoneBridge.waypointAction(request);
			}
		}, TOKEN);
		try {
			webServer.start();
			// Le code d'accès n'est pas écrit dans le journal (fichier latest.log partagé facilement).
			LOGGER.info("Baritone Web : serveur démarré sur {}:{} ({})", host, webServer.getPort(),
					phoneAccess ? "accès téléphone activé" : "ce PC seulement");
		} catch (IOException e) {
			// Port déjà pris, etc. : le jeu continue, seul le serveur web est indisponible.
			LOGGER.error("Baritone Web : impossible de démarrer le serveur web sur le port {}", WebServer.DEFAULT_PORT, e);
			webServer = null;
		}
	}

	private static void stopWebServer() {
		if (webServer != null) {
			webServer.stop();
			webServer = null;
		}
	}
}
