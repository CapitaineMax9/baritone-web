package fr.capitaine_max.baritoneweb;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Point d'entrée du mod (côté client uniquement) :
 * démarre le serveur web et met à jour l'état du joueur à chaque tick.
 */
public class BaritoneWebMod implements ClientModInitializer {
	public static final String MOD_ID = "baritoneweb";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static WebServer webServer;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(StatusReader::update);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopWebServer());
		startWebServer();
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
		});
		try {
			webServer.start();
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
