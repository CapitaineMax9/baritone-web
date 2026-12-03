package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Code d'accès, blocage après 10 codes faux, vérification de l'en-tête Host (serveur réel). */
class SecurityTest {
	private static final String TOKEN = "bon-code-de-test";

	private final AtomicLong now = new AtomicLong(1_000_000);
	private final HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
	private int commands = 0;
	private WebServer server;

	private final WebServer.Backend fakeGame = new WebServer.Backend() {
		@Override
		public String statusJson() {
			return "{\"connecte\":false}";
		}

		@Override
		public CompletableFuture<ActionResult> command(String command) {
			commands++;
			return CompletableFuture.completedFuture(ActionResult.ok());
		}

		@Override
		public CompletableFuture<ActionResult> stop() {
			return CompletableFuture.completedFuture(ActionResult.ok());
		}

		@Override
		public CompletableFuture<Map<String, Boolean>> settings() {
			return CompletableFuture.completedFuture(Map.of());
		}

		@Override
		public CompletableFuture<ActionResult> updateSettings(Map<String, Boolean> changes) {
			return CompletableFuture.completedFuture(ActionResult.ok());
		}
	};

	@BeforeEach
	void start() throws Exception {
		server = new WebServer("127.0.0.1", 0, fakeGame, new AccessToken(TOKEN),
				new AttemptLimiter(now::get), new HostValidator(() -> Set.of("192.168.1.20")));
		server.start();
	}

	@AfterEach
	void stop() {
		server.stop();
	}

	private int status(String token) throws Exception {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/api/status"));
		if (token != null) {
			b.header("X-Token", token);
		}
		return http.send(b.GET().build(), HttpResponse.BodyHandlers.discarding()).statusCode();
	}

	/** Requête brute pour choisir librement l'en-tête Host (HttpClient l'interdit). */
	private String rawGet(String path, String host) throws Exception {
		try (Socket socket = new Socket("127.0.0.1", server.getPort())) {
			OutputStream out = socket.getOutputStream();
			String request = "GET " + path + " HTTP/1.1\r\n"
					+ (host == null ? "" : "Host: " + host + "\r\n")
					+ "X-Token: " + TOKEN + "\r\nConnection: close\r\n\r\n";
			out.write(request.getBytes(StandardCharsets.US_ASCII));
			out.flush();
			InputStream in = socket.getInputStream();
			String response = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			return response.substring(0, response.indexOf("\r\n")); // ligne de statut
		}
	}

	@Test
	void codeJusteAccepte() throws Exception {
		assertEquals(200, status(TOKEN));
	}

	@Test
	void codeManquantRefuseSansCompter() throws Exception {
		for (int i = 0; i < 20; i++) {
			assertEquals(401, status(null));
			assertEquals(401, status(""));
		}
		// Pas de blocage : un code manquant n'est pas un essai
		assertEquals(200, status(TOKEN));
	}

	@Test
	void dixCodesFauxBloquentUneMinute() throws Exception {
		for (int i = 0; i < 9; i++) {
			assertEquals(401, status("faux-" + i));
		}
		assertEquals(429, status("faux-10"));
		// Même avec le bon code : bloqué
		assertEquals(429, status(TOKEN));

		now.addAndGet(59_000);
		assertEquals(429, status(TOKEN));
		now.addAndGet(2_000);
		assertEquals(200, status(TOKEN));
	}

	@Test
	void codeJusteRemetLeCompteurAZero() throws Exception {
		for (int i = 0; i < 9; i++) {
			assertEquals(401, status("faux"));
		}
		assertEquals(200, status(TOKEN));
		for (int i = 0; i < 9; i++) {
			assertEquals(401, status("faux"));
		}
		assertEquals(200, status(TOKEN));
	}

	@Test
	void commandeRefuseeSansCode() throws Exception {
		HttpResponse<String> r = http.send(HttpRequest.newBuilder(
						URI.create("http://127.0.0.1:" + server.getPort() + "/api/command"))
				.POST(HttpRequest.BodyPublishers.ofString("{\"cmd\":\"mine diamond_ore\"}")).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(401, r.statusCode());
		assertTrue(r.body().contains("\"ok\":false"));
		assertEquals(0, commands);
	}

	@Test
	void pageEtPoliceSansCode() throws Exception {
		assertEquals(200, http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/")).GET().build(),
				HttpResponse.BodyHandlers.discarding()).statusCode());
	}

	@Test
	void enTeteHostVerifie() throws Exception {
		int port = server.getPort();
		assertEquals("HTTP/1.1 200 OK", rawGet("/api/status", "127.0.0.1:" + port));
		assertEquals("HTTP/1.1 200 OK", rawGet("/api/status", "localhost:" + port));
		assertEquals("HTTP/1.1 200 OK", rawGet("/api/status", "LOCALHOST"));
		assertEquals("HTTP/1.1 200 OK", rawGet("/api/status", "192.168.1.20:" + port));
		// DNS rebinding : nom de domaine d'un site extérieur
		assertTrue(rawGet("/api/status", "evil.example.com:" + port).contains("403"));
		assertTrue(rawGet("/", "evil.example.com").contains("403"));
		// IP qui n'est pas celle du PC
		assertTrue(rawGet("/api/status", "192.168.1.99:" + port).contains("403"));
		assertTrue(rawGet("/api/status", "127.0.0.1.evil.com").contains("403"));
		assertTrue(rawGet("/api/status", "127.0.0.1:abc").contains("403"));
	}

	@Test
	void aucunEnTeteCors() throws Exception {
		HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/api/status"))
				.header("X-Token", TOKEN).header("Origin", "https://evil.example.com").GET().build(),
				HttpResponse.BodyHandlers.ofString());
		assertFalse(r.headers().firstValue("Access-Control-Allow-Origin").isPresent());
		assertFalse(r.headers().firstValue("Access-Control-Allow-Headers").isPresent());
	}
}
