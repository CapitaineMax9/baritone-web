package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebServerTest {
	private final AtomicReference<String> status = new AtomicReference<>("{\"connecte\":false}");
	// Sans proxy : le serveur de test écoute en local.
	private final HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
	private WebServer server;

	@BeforeEach
	void start() throws Exception {
		server = new WebServer("127.0.0.1", 0, status::get);
		server.start();
	}

	@AfterEach
	void stop() {
		server.stop();
	}

	private HttpResponse<String> get(String path) throws Exception {
		URI uri = URI.create("http://127.0.0.1:" + server.getPort() + path);
		return http.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void statusRenvoieLeJsonFourni() throws Exception {
		HttpResponse<String> r = get("/api/status");
		assertEquals(200, r.statusCode());
		assertEquals("{\"connecte\":false}", r.body());
		assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));

		// La valeur change en direct (fournie par StatusReader dans le jeu).
		status.set(new StatusReader.Snapshot(true, 12.345, 64, -7.5).toJson());
		assertEquals("{\"connecte\":true,\"x\":12.35,\"y\":64.00,\"z\":-7.50}", get("/api/status").body());
	}

	@Test
	void statusRefuseLePost() throws Exception {
		URI uri = URI.create("http://127.0.0.1:" + server.getPort() + "/api/status");
		HttpResponse<String> r = http.send(
				HttpRequest.newBuilder(uri).POST(HttpRequest.BodyPublishers.noBody()).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(405, r.statusCode());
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
	}

	@Test
	void aucunEnTeteCors() throws Exception {
		assertFalse(get("/api/status").headers().firstValue("Access-Control-Allow-Origin").isPresent());
	}

	@Test
	void snapshotDeconnecte() {
		assertEquals("{\"connecte\":false}", StatusReader.Snapshot.DISCONNECTED.toJson());
	}
}
