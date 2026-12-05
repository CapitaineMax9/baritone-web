package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebServerTest {
	static final String TOKEN = "bon-code-de-test";
	private final AtomicReference<String> status = new AtomicReference<>("{\"connecte\":false}");
	/** Commandes reçues par le faux jeu. */
	private final List<String> commands = new ArrayList<>();
	private int stops = 0;
	/** Réponse renvoyée par le faux jeu. */
	private ActionResult nextResult = ActionResult.ok();

	/** Faux jeu : enregistre les appels au lieu d'appeler Baritone. */
	private final WebServer.Backend fakeGame = new WebServer.Backend() {
		@Override
		public String statusJson() {
			return status.get();
		}

		@Override
		public CompletableFuture<ActionResult> command(String command) {
			commands.add(command);
			return CompletableFuture.completedFuture(nextResult);
		}

		@Override
		public CompletableFuture<ActionResult> stop() {
			stops++;
			return CompletableFuture.completedFuture(nextResult);
		}

		@Override
		public CompletableFuture<Map<String, Boolean>> settings() {
			return CompletableFuture.completedFuture(new LinkedHashMap<>(settings));
		}

		@Override
		public CompletableFuture<ActionResult> updateSettings(Map<String, Boolean> changes) {
			settings.putAll(changes);
			return CompletableFuture.completedFuture(nextResult);
		}

		@Override
		public CompletableFuture<String> waypoints() {
			return CompletableFuture.completedFuture("{\"favoris\":[]}");
		}

		@Override
		public CompletableFuture<ActionResult> waypointAction(Waypoints.Request request) {
			waypointRequests.add(request);
			return CompletableFuture.completedFuture(nextResult);
		}
	};
	/** Demandes de favoris reçues par le faux jeu. */
	private final List<Waypoints.Request> waypointRequests = new ArrayList<>();
	/** Réglages du faux jeu. */
	private final Map<String, Boolean> settings = new LinkedHashMap<>(Map.of("allowBreak", true));
	// Sans proxy : le serveur de test écoute en local.
	private final HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
	private WebServer server;

	@BeforeEach
	void start() throws Exception {
		server = new WebServer("127.0.0.1", 0, fakeGame, new AccessToken(TOKEN),
				new AttemptLimiter(), new HostValidator(() -> Set.of("192.168.1.20")));
		server.start();
	}

	@AfterEach
	void stop() {
		server.stop();
	}

	private HttpResponse<String> post(String path, String body) throws Exception {
		URI uri = URI.create("http://127.0.0.1:" + server.getPort() + path);
		return http.send(HttpRequest.newBuilder(uri).header("X-Token", TOKEN).POST(HttpRequest.BodyPublishers.ofString(body)).build(),
				HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> get(String path) throws Exception {
		URI uri = URI.create("http://127.0.0.1:" + server.getPort() + path);
		return http.send(HttpRequest.newBuilder(uri).header("X-Token", TOKEN).GET().build(), HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void statusRenvoieLeJsonFourni() throws Exception {
		HttpResponse<String> r = get("/api/status");
		assertEquals(200, r.statusCode());
		assertEquals("{\"connecte\":false}", r.body());
		assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));

		// La valeur change en direct (fournie par StatusReader dans le jeu).
		status.set("{\"connecte\":true,\"x\":1.5}");
		assertEquals("{\"connecte\":true,\"x\":1.5}", get("/api/status").body());
	}

	@Test
	void statusRefuseLePost() throws Exception {
		URI uri = URI.create("http://127.0.0.1:" + server.getPort() + "/api/status");
		HttpResponse<String> r = http.send(
				HttpRequest.newBuilder(uri).header("X-Token", TOKEN).POST(HttpRequest.BodyPublishers.noBody()).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(405, r.statusCode());
	}

	@Test
	void reglagesLectureEtModification() throws Exception {
		HttpResponse<String> r = get("/api/settings");
		assertEquals(200, r.statusCode());
		assertEquals("{\"allowBreak\":true}", r.body());

		r = post("/api/settings", "{\"allowBreak\":false,\"allowParkour\":true}");
		assertEquals(200, r.statusCode());
		assertEquals(Map.of("allowBreak", false, "allowParkour", true), settings);
	}

	@Test
	void reglageAvecAvertissement() throws Exception {
		nextResult = ActionResult.okWithWarning("Attention : triche possible");
		HttpResponse<String> r = post("/api/settings", "{\"defend\":true}");
		assertEquals(200, r.statusCode());
		assertEquals("{\"ok\":true,\"avertissement\":\"Attention : triche possible\"}", r.body());
	}

	@Test
	void reglagesInvalidesRefuses() throws Exception {
		assertEquals(400, post("/api/settings", "{\"toutCasser\":true}").statusCode());
		assertEquals(400, post("/api/settings", "{\"allowBreak\":\"oui\"}").statusCode());
		assertEquals(400, post("/api/settings", "{\"allowBreak\":1}").statusCode());
		assertEquals(400, post("/api/settings", "{}").statusCode());
		assertEquals(400, post("/api/settings", "pas du json").statusCode());
		// Un réglage valide + un invalide : rien n'est modifié
		assertEquals(400, post("/api/settings", "{\"allowBreak\":false,\"x\":true}").statusCode());
		assertEquals(Map.of("allowBreak", true), settings);
		assertEquals(405, http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/api/settings"))
				.header("X-Token", TOKEN).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
	}

	@Test
	void journalDepuisUnNumero() throws Exception {
		HttpResponse<String> r = get("/api/journal?depuis=0");
		assertEquals(200, r.statusCode());
		assertTrue(r.body().contains("\"entrees\""));
		assertEquals(400, get("/api/journal?depuis=abc").statusCode());
		assertEquals(400, get("/api/journal?depuis=-1").statusCode());
	}

	@Test
	void favoris() throws Exception {
		assertEquals("{\"favoris\":[]}", get("/api/waypoints").body());
		assertEquals(200, post("/api/waypoints", "{\"action\":\"enregistrer\",\"nom\":\" Mine  1 \"}").statusCode());
		assertEquals(200, post("/api/waypoints", "{\"action\":\"aller\",\"id\":\"user:1:2:3:4\"}").statusCode());
		assertEquals(200, post("/api/waypoints", "{\"action\":\"rentrer\"}").statusCode());
		assertEquals(List.of(
				new Waypoints.Request(Waypoints.Action.ENREGISTRER, "Mine 1", null),
				new Waypoints.Request(Waypoints.Action.ALLER, null, "user:1:2:3:4"),
				new Waypoints.Request(Waypoints.Action.RENTRER, null, null)), waypointRequests);
	}

	@Test
	void favorisInvalides() throws Exception {
		assertEquals(400, post("/api/waypoints", "{\"action\":\"formater\"}").statusCode());
		assertEquals(400, post("/api/waypoints", "{\"action\":\"enregistrer\",\"nom\":\"<b>\"}").statusCode());
		assertEquals(400, post("/api/waypoints", "{\"action\":\"enregistrer\"}").statusCode());
		assertEquals(400, post("/api/waypoints", "{\"action\":\"supprimer\"}").statusCode());
		assertTrue(waypointRequests.isEmpty());
	}

	@Test
	void historique() throws Exception {
		HttpResponse<String> r = get("/api/historique");
		assertEquals(200, r.statusCode());
		assertTrue(r.body().startsWith("{\"commandes\":["));
		assertEquals(405, post("/api/historique", "{}").statusCode());
	}

	@Test
	void racineRenvoieLaPage() throws Exception {
		HttpResponse<String> r = get("/");
		assertEquals(200, r.statusCode());
		assertTrue(r.body().contains("Baritone Web"));
	}

	@Test
	void cheminInconnuRenvoie404() throws Exception {
		assertEquals(404, get("/nimporte-quoi").statusCode());
		assertEquals(404, get("/api/nimporte-quoi").statusCode());
		assertEquals(404, get("/web/index.html").statusCode());
	}

	@Test
	void policeServie() throws Exception {
		HttpResponse<byte[]> r = http.send(HttpRequest.newBuilder(
				URI.create("http://127.0.0.1:" + server.getPort() + "/monocraft.woff2")).GET().build(),
				HttpResponse.BodyHandlers.ofByteArray());
		assertEquals(200, r.statusCode());
		assertEquals("font/woff2", r.headers().firstValue("Content-Type").orElse(""));
		// Signature d'un fichier WOFF2 : « wOF2 »
		assertEquals("wOF2", new String(r.body(), 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
	}

	@Test
	void iconeEtManifeste() throws Exception {
		HttpResponse<byte[]> icone = http.send(HttpRequest.newBuilder(
				URI.create("http://127.0.0.1:" + server.getPort() + "/icon-180.png")).GET().build(),
				HttpResponse.BodyHandlers.ofByteArray());
		assertEquals(200, icone.statusCode());
		assertEquals("image/png", icone.headers().firstValue("Content-Type").orElse(""));
		HttpResponse<String> manifeste = get("/manifest.webmanifest");
		assertEquals(200, manifeste.statusCode());
		assertTrue(manifeste.body().contains("\"standalone\""));
		// Jamais le code d'accès dans le manifeste (il se télécharge sans code)
		assertFalse(manifeste.body().contains("?t="));
		assertTrue(get("/").headers().firstValue("Content-Security-Policy").orElse("").contains("manifest-src 'self'"));
	}

	@Test
	void enTetesDeSecurite() throws Exception {
		HttpResponse<String> r = get("/");
		assertTrue(r.headers().firstValue("Content-Security-Policy").orElse("").contains("frame-ancestors 'none'"));
		assertEquals("DENY", r.headers().firstValue("X-Frame-Options").orElse(""));
		assertEquals("no-referrer", r.headers().firstValue("Referrer-Policy").orElse(""));
	}

	@Test
	void aucunEnTeteCors() throws Exception {
		assertFalse(get("/api/status").headers().firstValue("Access-Control-Allow-Origin").isPresent());
	}

	@Test
	void commandeTransmiseAuJeu() throws Exception {
		HttpResponse<String> r = post("/api/command", "{\"cmd\":\"mine 64 diamond_ore\"}");
		assertEquals(200, r.statusCode());
		assertEquals("{\"ok\":true}", r.body());
		assertEquals(List.of("mine 64 diamond_ore"), commands);
	}

	@Test
	void commandeRefuseeParBaritone() throws Exception {
		nextResult = ActionResult.error("Commande inconnue ou invalide : blabla");
		HttpResponse<String> r = post("/api/command", "{\"cmd\":\"blabla\"}");
		assertEquals(400, r.statusCode());
		assertTrue(r.body().contains("\"ok\":false"));
		assertTrue(r.body().contains("Commande inconnue"));
	}

	@Test
	void commandeSansMondeCharge() throws Exception {
		nextResult = ActionResult.notConnected();
		assertEquals(503, post("/api/command", "{\"cmd\":\"mine diamond_ore\"}").statusCode());
	}

	@Test
	void commandeJsonInvalide() throws Exception {
		assertEquals(400, post("/api/command", "pas du json").statusCode());
		assertEquals(400, post("/api/command", "{\"autre\":1}").statusCode());
		assertEquals(400, post("/api/command", "{\"cmd\":42}").statusCode());
		assertEquals(400, post("/api/command", "[1,2]").statusCode());
		assertEquals(400, post("/api/command", "").statusCode());
		assertTrue(commands.isEmpty());
	}

	@Test
	void commandeCorpsTropGros() throws Exception {
		String enorme = "{\"cmd\":\"" + "a".repeat(WebServer.MAX_BODY_BYTES) + "\"}";
		assertEquals(400, post("/api/command", enorme).statusCode());
		assertTrue(commands.isEmpty());
	}

	@Test
	void commandeRefuseLeGet() throws Exception {
		assertEquals(405, get("/api/command").statusCode());
	}

	@Test
	void stopTransmisAuJeu() throws Exception {
		HttpResponse<String> r = post("/api/stop", "");
		assertEquals(200, r.statusCode());
		assertEquals(1, stops);
		assertEquals(405, get("/api/stop").statusCode());
		assertEquals(1, stops);
	}
}
