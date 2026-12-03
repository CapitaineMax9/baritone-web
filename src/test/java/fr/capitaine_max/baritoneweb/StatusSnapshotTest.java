package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusSnapshotTest {
	private static JsonObject parse(StatusReader.Snapshot snapshot) {
		return JsonParser.parseString(snapshot.toJson()).getAsJsonObject();
	}

	@Test
	void deconnecte() {
		assertEquals("{\"connecte\":false}", StatusReader.Snapshot.DISCONNECTED.toJson());
	}

	@Test
	void joueurAuReposTousLesChamps() {
		JsonObject json = parse(new StatusReader.Snapshot(true, 12.345, 64, -7.5, 19.5f, 17, BaritoneState.IDLE));
		assertTrue(json.get("connecte").getAsBoolean());
		assertEquals(12.35, json.get("x").getAsDouble());
		assertEquals(64.0, json.get("y").getAsDouble());
		assertEquals(-7.5, json.get("z").getAsDouble());
		assertEquals(19.5, json.get("vie").getAsDouble());
		assertEquals(17, json.get("faim").getAsInt());
		assertFalse(json.get("actif").getAsBoolean());
		// Champs présents mais null quand Baritone ne fait rien
		assertTrue(json.has("processus") && json.get("processus").isJsonNull());
		assertTrue(json.has("objectif") && json.get("objectif").isJsonNull());
	}

	@Test
	void baritoneActif() {
		BaritoneState state = new BaritoneState(true, "Mine diamond_ore", "GoalBlock{x=1,y=2,z=3}");
		JsonObject json = parse(new StatusReader.Snapshot(true, 0, 0, 0, 20f, 20, state));
		assertTrue(json.get("actif").getAsBoolean());
		assertEquals("Mine diamond_ore", json.get("processus").getAsString());
		assertEquals("GoalBlock{x=1,y=2,z=3}", json.get("objectif").getAsString());
	}

	@Test
	void processusRaccourciQuandIlRepeteLObjectif() {
		String goal = "GoalBlock{x=0,y=-60,z=0}";
		assertEquals("Custom Goal", BaritoneState.shortenProcess("Custom Goal " + goal, goal));
		assertEquals("Mine diamond_ore", BaritoneState.shortenProcess("Mine diamond_ore", goal));
		assertEquals("Mine", BaritoneState.shortenProcess("Mine", null));
		assertEquals(null, BaritoneState.shortenProcess(null, goal));
		// Ne jamais renvoyer un nom vide
		assertEquals(goal, BaritoneState.shortenProcess(goal, goal));
	}

	@Test
	void caracteresSpeciauxEchappes() {
		BaritoneState state = new BaritoneState(true, "Nom \"bizarre\" \\ <script>", null);
		JsonObject json = parse(new StatusReader.Snapshot(true, 0, 0, 0, 20f, 20, state));
		assertEquals("Nom \"bizarre\" \\ <script>", json.get("processus").getAsString());
	}
}
