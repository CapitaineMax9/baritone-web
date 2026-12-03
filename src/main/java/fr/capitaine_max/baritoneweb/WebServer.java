package fr.capitaine_max.baritoneweb;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * Petit serveur HTTP (com.sun.net.httpserver) qui sert la page web et l'API JSON.
 * Ne dépend pas de Minecraft : l'état du jeu lui est fourni par un {@link Supplier}.
 */
public class WebServer {
	public static final int DEFAULT_PORT = 8765;

	private final String host;
	private final int port;
	private final Supplier<String> statusJson;

	private HttpServer server;
	private ExecutorService executor;

	/**
	 * @param host       adresse d'écoute (127.0.0.1 par défaut)
	 * @param port       port d'écoute (0 = port libre choisi par le système, utile pour les tests)
	 * @param statusJson fournit le JSON de /api/status
	 */
	public WebServer(String host, int port, Supplier<String> statusJson) {
		this.host = host;
		this.port = port;
		this.statusJson = statusJson;
	}

	public synchronized void start() throws IOException {
		if (server != null) {
			return;
		}
		HttpServer created = HttpServer.create(new InetSocketAddress(InetAddress.getByName(host), port), 0);
		created.createContext("/", this::handleRoot);
		created.createContext("/api/status", this::handleStatus);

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
			sendJson(exchange, 200, statusJson.get());
		}
	}

	// ----- Outils -----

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
