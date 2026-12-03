package fr.capitaine_max.baritoneweb;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Point d'entrée du mod (côté client uniquement) :
 * démarre le serveur web, met à jour l'état du joueur à chaque tick
 * et affiche le lien de la page dans le chat en entrant dans un monde.
 */
public class BaritoneWebMod implements ClientModInitializer {
	public static final String MOD_ID = "baritoneweb";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Code d'accès de la page web : nouveau à chaque lancement du jeu. */
	private static final AccessToken TOKEN = new AccessToken();
	private static WebServer webServer;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(StatusReader::update);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopWebServer());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> showLinkInChat(client));
		startWebServer();
	}

	/** Adresse de la page sur ce PC, avec le code d'accès. */
	public static String localUrl() {
		return "http://127.0.0.1:" + WebServer.DEFAULT_PORT + "/?t=" + TOKEN.value();
	}

	/** Crée un nouveau code d'accès : les pages déjà ouvertes devront utiliser le nouveau lien. */
	public static void regenerateToken() {
		TOKEN.regenerate();
		LOGGER.info("Baritone Web : nouveau code d'accès créé.");
	}

	/** Affiche dans le chat le lien cliquable vers la page de contrôle. */
	public static void showLinkInChat(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null) {
			return;
		}
		if (webServer == null) {
			player.sendSystemMessage(Component.literal("[Baritone Web] Serveur web indisponible (port "
					+ WebServer.DEFAULT_PORT + " déjà utilisé ?)").withStyle(ChatFormatting.RED));
			return;
		}
		String url = localUrl();
		Component link = Component.literal(url).withStyle(style -> style
				.withColor(ChatFormatting.AQUA)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Ouvrir la page de contrôle de Baritone"))));
		player.sendSystemMessage(Component.literal("[Baritone Web] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal("Page de contrôle (clique) : ").withStyle(ChatFormatting.WHITE))
				.append(link));
	}

	private static void startWebServer() {
		webServer = new WebServer("127.0.0.1", WebServer.DEFAULT_PORT, new WebServer.Backend() {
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
		}, TOKEN);
		try {
			webServer.start();
			// Le code d'accès n'est pas écrit dans le journal (fichier latest.log partagé facilement).
			LOGGER.info("Baritone Web : serveur démarré sur http://127.0.0.1:{}/", webServer.getPort());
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
