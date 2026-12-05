package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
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
 *
 * <p>Sécurité : en-tête Host vérifié sur toutes les routes, code d'accès (en-tête X-Token)
 * exigé sur /api/..., blocage 1 minute après 10 codes faux, aucun en-tête CORS.
 */
public class WebServer {
	public static final int DEFAULT_PORT = 8765;
	/** Taille maximale d'un corps de requête (JSON). */
	static final int MAX_BODY_BYTES = 4096;
	/** Temps maximal d'attente du fil du jeu. */
	private static final long GAME_TIMEOUT_SECONDS = 5;
	/** En-tête qui porte le code d'accès. */
	public static final String TOKEN_HEADER = "X-Token";
	/** Politique de sécurité du contenu : rien d'extérieur, pas d'affichage dans un cadre. */
	private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; script-src 'unsafe-inline'; "
			+ "style-src 'unsafe-inline'; font-src 'self'; connect-src 'self'; img-src 'self' data:; manifest-src 'self'; "
			+ "base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

	/** Fichiers servis sans code d'accès : chemin -> (ressource, type). */
	private static final Map<String, String[]> STATIC_FILES = Map.of(
			"/", new String[]{"/web/index.html", "text/html; charset=utf-8"},
			"/monocraft.woff2", new String[]{"/web/monocraft.woff2", "font/woff2"},
			"/icon-180.png", new String[]{"/web/icon-180.png", "image/png"},
			"/icon-512.png", new String[]{"/web/icon-512.png", "image/png"},
			"/manifest.webmanifest", new String[]{"/web/manifest.webmanifest", "application/manifest+json"});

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

		/** Favoris du monde actuel (JSON, voir {@link Waypoints#toJson}). */
		default CompletableFuture<String> waypoints() {
			return CompletableFuture.failedFuture(new UnsupportedOperationException(Texts.tr("Favoris indisponibles", "Waypoints unavailable")));
		}

		/** Enregistre, rejoint ou supprime un favori (demande déjà vérifiée). */
		default CompletableFuture<ActionResult> waypointAction(Waypoints.Request request) {
			return CompletableFuture.completedFuture(ActionResult.error(Texts.tr("Favoris indisponibles", "Waypoints unavailable")));
		}

		/** Dernières commandes réussies (JSON, voir {@link CommandHistory#toJson()}). */
		default String historyJson() {
			return CommandHistory.instance().toJson();
		}

		/** Journal des événements après le numéro donné (JSON, voir {@link Journal#toJson(long)}). */
		default String journalJson(long afterId) {
			return Journal.instance().toJson(afterId);
		}
	}

	private final String host;
	private final int port;
	private final Backend backend;
	private final AccessToken token;
	private final AttemptLimiter limiter;
	private final HostValidator hostValidator;

	private HttpServer server;
	private ExecutorService executor;

	/**
	 * @param host       adresse d'écoute (127.0.0.1 par défaut)
	 * @param port       port d'écoute (0 = port libre choisi par le système, utile pour les tests)
	 * @param backend    accès au jeu
	 * @param token      code d'accès exigé sur /api/...
	 */
	public WebServer(String host, int port, Backend backend, AccessToken token) {
		this(host, port, backend, token, new AttemptLimiter(), new HostValidator());
	}

	/** Constructeur complet (tests : horloge et adresses locales contrôlées). */
	WebServer(String host, int port, Backend backend, AccessToken token,
			  AttemptLimiter limiter, HostValidator hostValidator) {
		this.host = host;
		this.port = port;
		this.backend = backend;
		this.token = token;
		this.limiter = limiter;
		this.hostValidator = hostValidator;
	}

	public synchronized void start() throws IOException {
		if (server != null) {
			return;
		}
		HttpServer created = HttpServer.create(new InetSocketAddress(InetAddress.getByName(host), port), 0);
		created.createContext("/", guard(this::handleStatic, false));
		created.createContext("/api/", guard(this::handleUnknownApi, true));
		created.createContext("/api/status", guard(this::handleStatus, true));
		created.createContext("/api/command", guard(this::handleCommand, true));
		created.createContext("/api/stop", guard(this::handleStop, true));
		created.createContext("/api/settings", guard(this::handleSettings, true));
		created.createContext("/api/journal", guard(this::handleJournal, true));
		created.createContext("/api/waypoints", guard(this::handleWaypoints, true));
		created.createContext("/api/historique", guard(this::handleHistory, true));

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

	// ----- Sécurité -----

	/**
	 * Vérifie l'en-tête Host (toutes les routes) puis, pour /api/..., le blocage
	 * de l'adresse IP et le code d'accès, avant d'appeler la route.
	 */
	private HttpHandler guard(HttpHandler handler, boolean needsToken) {
		return exchange -> {
			if (!hostValidator.isAllowed(exchange.getRequestHeaders().getFirst("Host"))) {
				try (exchange) {
					sendText(exchange, 403, Texts.tr("Adresse refusée : utilise 127.0.0.1, localhost ou l'IP locale du PC", "Address refused: use 127.0.0.1, localhost or the PC's local IP"));
				}
				return;
			}
			if (needsToken) {
				String ip = exchange.getRemoteAddress().getAddress().getHostAddress();
				if (limiter.isBlocked(ip)) {
					try (exchange) {
						sendResult(exchange, 429, false, Texts.tr("Trop de codes faux : réessaie dans une minute", "Too many wrong codes: try again in a minute"));
					}
					return;
				}
				String given = exchange.getRequestHeaders().getFirst(TOKEN_HEADER);
				if (given == null || given.isEmpty()) {
					// Pas de code : pas compté comme un essai (page ouverte sans le lien)
					try (exchange) {
						sendResult(exchange, 401, false, Texts.tr("Code d'accès manquant : ouvre le lien affiché dans le chat du jeu", "Missing access code: open the link shown in the game chat"));
					}
					return;
				}
				if (!token.matches(given)) {
					boolean blocked = limiter.recordFailure(ip);
					try (exchange) {
						if (blocked) {
							sendResult(exchange, 429, false, Texts.tr("Trop de codes faux : réessaie dans une minute", "Too many wrong codes: try again in a minute"));
						} else {
							sendResult(exchange, 401, false, Texts.tr("Code d'accès invalide : rouvre le lien du chat ou rescanne le QR code", "Invalid access code: reopen the chat link or scan the QR code again"));
						}
					}
					return;
				}
				limiter.recordSuccess(ip);
			}
			handler.handle(exchange);
		};
	}

	// ----- Routes -----

	/** Page web et police : seulement GET, seulement les fichiers prévus. */
	private void handleStatic(HttpExchange exchange) throws IOException {
		try (exchange) {
			String[] file = STATIC_FILES.get(exchange.getRequestURI().getPath());
			if (file == null) {
				sendText(exchange, 404, Texts.tr("Page introuvable", "Page not found"));
				return;
			}
			if (!"GET".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			byte[] content = readResource(file[0]);
			if (content == null) {
				sendText(exchange, 500, Texts.tr("Fichier absent du mod", "File missing from the mod"));
				return;
			}
			send(exchange, 200, file[1], content);
		}
	}

	/** /api/... inconnu (le code d'accès a déjà été vérifié). */
	private void handleUnknownApi(HttpExchange exchange) throws IOException {
		try (exchange) {
			sendResult(exchange, 404, false, Texts.tr("Route inconnue", "Unknown route"));
		}
	}

	private void handleStatus(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"GET".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			sendJson(exchange, 200, backend.statusJson());
		}
	}

	/** POST {"cmd":"mine 64 diamond_ore"} */
	private void handleCommand(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"POST".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			JsonObject body = readJsonObject(exchange);
			if (body == null) {
				sendResult(exchange, ActionResult.error(Texts.tr("Requête invalide : JSON attendu, par exemple {\"cmd\":\"mine 64 diamond_ore\"}", "Invalid request: JSON expected, for example {\"cmd\":\"mine 64 diamond_ore\"}")));
				return;
			}
			JsonElement cmd = body.get("cmd");
			if (cmd == null || !cmd.isJsonPrimitive() || !cmd.getAsJsonPrimitive().isString()) {
				sendResult(exchange, ActionResult.error(Texts.tr("Champ \"cmd\" manquant", "Missing \"cmd\" field")));
				return;
			}
			sendResult(exchange, await(backend.command(cmd.getAsString())));
		}
	}

	/** POST (corps ignoré) : arrête Baritone. */
	private void handleStop(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"POST".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			sendResult(exchange, await(backend.stop()));
		}
	}

	/**
	 * GET : {"favoris":[...]}
	 * POST {"action":"enregistrer","nom":"Mine"} | {"action":"maison"} | {"action":"aller","id":"..."}
	 * | {"action":"supprimer","id":"..."} | {"action":"rentrer"} | {"action":"mort"}
	 */
	private void handleWaypoints(HttpExchange exchange) throws IOException {
		try (exchange) {
			String method = exchange.getRequestMethod();
			if ("GET".equals(method)) {
				try {
					sendJson(exchange, 200, backend.waypoints().get(GAME_TIMEOUT_SECONDS, TimeUnit.SECONDS));
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					sendResult(exchange, ActionResult.error(Texts.tr("Requête interrompue", "Request interrupted")));
				} catch (TimeoutException e) {
					sendResult(exchange, ActionResult.error(Texts.tr("Minecraft ne répond pas (délai dépassé)", "Minecraft is not responding (timed out)")));
				} catch (ExecutionException e) {
					sendResult(exchange, ActionResult.error(Texts.tr("Erreur : ", "Error: ") + ActionResult.describe(e.getCause())));
				}
				return;
			}
			if (!"POST".equals(method)) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			JsonObject body = readJsonObject(exchange);
			Waypoints.Action action = body == null ? null : Waypoints.Action.parse(stringField(body, "action"));
			if (action == null) {
				sendResult(exchange, ActionResult.error(Texts.tr("Action inconnue : enregistrer, maison, aller, supprimer, rentrer ou mort", "Unknown action: enregistrer, maison, aller, supprimer, rentrer or mort")));
				return;
			}
			String name = null;
			String id = null;
			if (action == Waypoints.Action.ENREGISTRER) {
				name = Waypoints.cleanName(stringField(body, "nom"));
				if (name == null) {
					sendResult(exchange, ActionResult.error(Texts.tr("Nom invalide : 1 à ", "Invalid name: 1 to ") + Waypoints.MAX_NAME_LENGTH
							+ Texts.tr(" lettres, chiffres, espaces, _ ' -", " letters, digits, spaces, _ ' -")));
					return;
				}
			}
			if (action == Waypoints.Action.ALLER || action == Waypoints.Action.SUPPRIMER) {
				id = stringField(body, "id");
				if (id == null || id.length() > 100) {
					sendResult(exchange, ActionResult.error(Texts.tr("Favori manquant", "Missing waypoint")));
					return;
				}
			}
			sendResult(exchange, await(backend.waypointAction(new Waypoints.Request(action, name, id))));
		}
	}

	/** GET : {"commandes":[...]} (la plus récente d'abord). */
	private void handleHistory(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"GET".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			sendJson(exchange, 200, backend.historyJson());
		}
	}

	/** Valeur texte d'un champ JSON, ou {@code null}. */
	private static String stringField(JsonObject body, String key) {
		JsonElement value = body.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
	}

	/** GET /api/journal?depuis=<numéro> : événements plus récents que ce numéro (0 = tout). */
	private void handleJournal(HttpExchange exchange) throws IOException {
		try (exchange) {
			if (!"GET".equals(exchange.getRequestMethod())) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			long after = 0;
			String query = exchange.getRequestURI().getRawQuery();
			if (query != null) {
				for (String part : query.split("&")) {
					if (part.startsWith("depuis=")) {
						String value = part.substring("depuis=".length());
						if (!value.matches("\\d{1,18}")) {
							sendResult(exchange, ActionResult.error(Texts.tr("Paramètre « depuis » invalide", "Invalid \"depuis\" parameter")));
							return;
						}
						after = Long.parseLong(value);
					}
				}
			}
			sendJson(exchange, 200, backend.journalJson(after));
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
					sendResult(exchange, ActionResult.error(Texts.tr("Requête interrompue", "Request interrupted")));
					return;
				} catch (TimeoutException e) {
					sendResult(exchange, ActionResult.error(Texts.tr("Minecraft ne répond pas (délai dépassé)", "Minecraft is not responding (timed out)")));
					return;
				} catch (ExecutionException e) {
					sendResult(exchange, ActionResult.error(Texts.tr("Erreur : ", "Error: ") + ActionResult.describe(e.getCause())));
					return;
				}
				JsonObject json = new JsonObject();
				values.forEach(json::addProperty);
				sendJson(exchange, 200, json.toString());
				return;
			}
			if (!"POST".equals(method)) {
				sendText(exchange, 405, Texts.tr("Méthode non autorisée", "Method not allowed"));
				return;
			}
			JsonObject body = readJsonObject(exchange);
			if (body == null || body.isEmpty()) {
				sendResult(exchange, ActionResult.error(Texts.tr("Requête invalide : JSON attendu, par exemple {\"allowBreak\":false}", "Invalid request: JSON expected, for example {\"allowBreak\":false}")));
				return;
			}
			Map<String, Boolean> changes = new LinkedHashMap<>();
			for (Map.Entry<String, JsonElement> entry : body.entrySet()) {
				JsonElement value = entry.getValue();
				if (!ToggleSettings.isKnown(entry.getKey())) {
					sendResult(exchange, ActionResult.error(Texts.tr("Réglage inconnu : ", "Unknown setting: ") + entry.getKey()));
					return;
				}
				if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
					sendResult(exchange, ActionResult.error(Texts.tr("Valeur Oui/Non (true/false) attendue pour ", "Yes/No value (true/false) expected for ") + entry.getKey()));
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
			return ActionResult.error(Texts.tr("Minecraft ne répond pas (délai dépassé)", "Minecraft is not responding (timed out)"));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return ActionResult.error(Texts.tr("Requête interrompue", "Request interrupted"));
		} catch (ExecutionException e) {
			return ActionResult.error(Texts.tr("Erreur : ", "Error: ") + ActionResult.describe(e.getCause()));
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
		int code = result.success() ? 200 : (result.connected() ? 400 : 503);
		if (result.success() && result.message() != null) {
			// Réussi avec avertissement : {"ok":true,"avertissement":"..."}
			JsonObject json = new JsonObject();
			json.addProperty("ok", true);
			json.addProperty("avertissement", result.message());
			sendJson(exchange, code, json.toString());
			return;
		}
		sendResult(exchange, code, result.success(), result.message());
	}

	private static void sendResult(HttpExchange exchange, int code, boolean ok, String message) throws IOException {
		JsonObject json = new JsonObject();
		json.addProperty("ok", ok);
		if (message != null) {
			json.addProperty("erreur", message);
		}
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
		exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
		exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
		exchange.getResponseHeaders().set("Content-Security-Policy", CONTENT_SECURITY_POLICY);
		// -1 = aucun corps (0 voudrait dire « longueur inconnue » pour HttpServer)
		exchange.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
		if (body.length > 0) {
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		}
	}
}
