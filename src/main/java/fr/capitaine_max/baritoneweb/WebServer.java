package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Petit serveur HTTP (com.sun.net.httpserver) qui sert la page web et l'API JSON.
 * Ne dépend pas de Minecraft : il passe par un {@link Backend} (BaritoneBridge dans le jeu,
 * un faux dans les tests).
 */
public class WebServer {
	public static final int DEFAULT_PORT = 8765;
	/** Taille maximale d'un corps de requête (JSON). */
	static final int MAX_BODY_BYTES = 4096;
	/** Temps maximal d'attente du fil du jeu. */
	private static final long GAME_TIMEOUT_SECONDS = 5;

	/** Ce que le serveur web sait demander au jeu. */
	public interface Backend {
		/** JSON de /api/status. */
		String statusJson();

		CompletableFuture<ActionResult> command(String command);

		CompletableFuture<ActionResult> stop();

		/** Valeurs des réglages Oui/Non, dans l'ordre de {@link ToggleSettings#ALL}. */
		CompletableFuture<Map<String, Boolean>> settings();

		/** Modifie des réglages (noms déjà vérifiés). */
		CompletableFuture<ActionResult> updateSettings(Map<String, Boolean> changes);
	}

	private final String host;
	private final int port;
	private final Backend backend;

	private HttpServer server;
	private ExecutorService executor;

	/**
	 * @param host       adresse d'écoute (127.0.0.1 par défaut)
	 * @param port       port d'écoute (0 = port libre choisi par le système, utile pour les tests)
	 * @param backend    accès au jeu
	 */
	public WebServer(String host, int port, Backend backend) {
		this.host = host;
		this.port = port;
		this.backend = backend;
	}

	public synchronized void start() throws IOException {
		if (server != null) {
			return;
		}
		HttpServer created = HttpServer.create(new InetSocketAddress(InetAddress.getByName(host), port), 0);
		created.createContext("/", this::handleRoot);
		created.createContext("/api/status", this::handleStatus);
		created.createContext("/api/command", this::handleCommand);
		created.createContext("/api/stop", this::handleStop);
		created.createContext("/api/settings", this::handleSettings);

		executor = Executors.newFixedThreadPool(2, runnable -> {
			Thread thread = new Thread(runnable, "BaritoneWeb-HTTP");
			thread.setDaemon(true);
			return thread;
		});
		created.setExecutor(executor);
		created.start();
		server = created;
	}

	public synchronized void stop() {
		if (server != null) {
			server.stop(0);
			server = null;
		}
		if (executor != null) {
			executor.shutdownNow();
			executor = null;
		}
	}

	/** Port réellement utilisé (utile quand on a demandé le port 0). */
	public synchronized int getPort() {
		return server == null ? port : server.getAddress().getPort();
	}

	// ----- Routes -----

	private void handleRoot(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"/".equals(exchange.getRequestURI().getPath())) {
				sendText(exchange, 404, "Page introuvable");
				return;
			}
			if (!"GET".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, "Méthode non autorisée");
				return;
			}
			byte[] page = readResource("/web/index.html");
			if (page == null) {
				sendText(exchange, 500, "Page web absente du mod");
				return;
			}
			send(exchange, 200, "text/html; charset=utf-8", page);
		}
	}

	private void handleStatus(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"GET".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, "Méthode non autorisée");
				return;
			}
			sendJson(exchange, 200, backend.statusJson());
		}
	}

	/** POST {"cmd":"mine 64 diamond_ore"} */
	private void handleCommand(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"POST".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, "Méthode non autorisée");
				return;
			}
			JsonObject body = readJsonObject(exchange);
			if (body == null) {
				sendResult(exchange, ActionResult.error("Requête invalide : JSON attendu, par exemple {\"cmd\":\"mine 64 diamond_ore\"}"));
				return;
			}
			JsonElement cmd = body.get("cmd");
			if (cmd == null || !cmd.isJsonPrimitive() || !cmd.getAsJsonPrimitive().isString()) {
				sendResult(exchange, ActionResult.error("Champ \"cmd\" manquant"));
				return;
			}
			sendResult(exchange, await(backend.command(cmd.getAsString())));
		}
	}

	/** POST (corps ignoré) : arrête Baritone. */
	private void handleStop(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"POST".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, "Méthode non autorisée");
				return;
			}
			sendResult(exchange, await(backend.stop()));
		}
	}

	/**
	 * GET : {"allowBreak":true,...}
	 * POST {"allowBreak":false} : modifie un ou plusieurs réglages.
	 */
	private void handleSettings(HttpExchange exchange) throws IOException {
		try (exchange) {
			String method = exchange.getRequestMethod();
			if ("GET".equals(method)) {
				Map<String, Boolean> values;
				try {
					values = backend.settings().get(GAME_TIMEOUT_SECONDS, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					sendResult(exchange, ActionResult.error("Requête interrompue"));
					return;
				} catch (TimeoutException e) {
					sendResult(exchange, ActionResult.error("Minecraft ne répond pas (délai dépassé)"));
					return;
				} catch (ExecutionException e) {
					sendResult(exchange, ActionResult.error("Erreur : " + ActionResult.describe(e.getCause())));
					return;
				}
				JsonObject json = new JsonObject();
				values.forEach(json::addProperty);
				sendJson(exchange, 200, json.toString());
				return;
			}
			if (!"POST".equals(method)) {
				sendText(exchange, 405, "Méthode non autorisée");
				return;
			}
			JsonObject body = readJsonObject(exchange);
			if (body == null || body.isEmpty()) {
				sendResult(exchange, ActionResult.error("Requête invalide : JSON attendu, par exemple {\"allowBreak\":false}"));
				return;
			}
			Map<String, Boolean> changes = new LinkedHashMap<>();
			for (Map.Entry<String, JsonElement> entry : body.entrySet()) {
				JsonElement value = entry.getValue();
				if (!ToggleSettings.isKnown(entry.getKey())) {
					sendResult(exchange, ActionResult.error("Réglage inconnu : " + entry.getKey()));
					return;
				}
				if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
					sendResult(exchange, ActionResult.error("Valeur Oui/Non (true/false) attendue pour " + entry.getKey()));
					return;
				}
				changes.put(entry.getKey(), value.getAsBoolean());
			}
			sendResult(exchange, await(backend.updateSettings(changes)));
		}
	}

	// ----- Outils -----

	/** Attend la réponse du fil du jeu, sans bloquer indéfiniment. */
	private static ActionResult await(CompletableFuture<ActionResult> future) {
		try {
			return future.get(GAME_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (TimeoutException e) {
			return ActionResult.error("Minecraft ne répond pas (délai dépassé)");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return ActionResult.error("Requête interrompue");
		} catch (ExecutionException e) {
			return ActionResult.error("Erreur : " + ActionResult.describe(e.getCause()));
		}
	}

	/**
	 * Lit le corps en JSON (objet), en refusant les corps trop gros.
	 * @return l'objet, ou {@code null} si le corps est absent, trop gros ou invalide
	 */
	private static JsonObject readJsonObject(HttpExchange exchange) throws IOException {
		byte[] raw;
		try (InputStream in = exchange.getRequestBody()) {
			raw = in.readNBytes(MAX_BODY_BYTES + 1);
		}
		if (raw.length == 0 || raw.length > MAX_BODY_BYTES) {
			return null;
		}
		try {
			JsonElement element = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8));
			return element.isJsonObject() ? element.getAsJsonObject() : null;
		} catch (JsonParseException e) {
			return null;
		}
	}

	/**
	 * Réponse d'une action : {"ok":true} ou {"ok":false,"erreur":"..."}.
	 * Codes : 200 réussi, 400 refusé, 503 Minecraft non connecté.
	 */
	private static void sendResult(HttpExchange exchange, ActionResult result) throws IOException {
		JsonObject json = new JsonObject();
		json.addProperty("ok", result.success());
		if (result.message() != null) {
			json.addProperty("erreur", result.message());
		}
		int code = result.success() ? 200 : (result.connected() ? 400 : 503);
		sendJson(exchange, code, json.toString());
	}

	private static byte[] readResource(String path) throws IOException {
		try (InputStream in = WebServer.class.getResourceAsStream(path)) {
			return in == null ? null : in.readAllBytes();
		}
	}

	static void sendJson(HttpExchange exchange, int code, String json) throws IOException {
		send(exchange, code, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
	}

	static void sendText(HttpExchange exchange, int code, String text) throws IOException {
		send(exchange, code, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
	}

	private static void send(HttpExchange exchange, int code, String contentType, byte[] body) throws IOException {
		exchange.getResponseHeaders().set("Content-Type", contentType);
		exchange.getResponseHeaders().set("Cache-Control", "no-store");
		exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
		// -1 = aucun corps (0 voudrait dire « longueur inconnue » pour HttpServer)
		exchange.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
		if (body.length > 0) {
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		}
	}
}
