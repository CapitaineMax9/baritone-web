package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.capitaine_max.baritoneweb.Waypoints.Info;
import fr.capitaine_max.baritoneweb.Waypoints.Type;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WaypointsTest {
	@Test
	void nomsAcceptesEtRefuses() {
		assertEquals("Mine de diamants", Waypoints.cleanName("  Mine   de diamants "));
		assertEquals("Base_Nether-2", Waypoints.cleanName("Base_Nether-2"));
		assertEquals("Château d'eau", Waypoints.cleanName("Château d'eau"));
		assertNull(Waypoints.cleanName(""));
		assertNull(Waypoints.cleanName("   "));
		assertNull(Waypoints.cleanName(null));
		assertNull(Waypoints.cleanName("a".repeat(33)));
		assertNull(Waypoints.cleanName("<script>"));
		assertNull(Waypoints.cleanName("nom;stop"));
	}

	@Test
	void triMaisonFavorisLitsMorts() {
		List<Info> tous = List.of(
				new Info("", Type.MORT, 1, 1, 1, 100),
				new Info("zeta", Type.FAVORI, 2, 2, 2, 50),
				new Info("", Type.MORT, 3, 3, 3, 400),
				new Info("", Type.MAISON, 4, 4, 4, 10),
				new Info("alpha", Type.FAVORI, 5, 5, 5, 60),
				new Info("", Type.MORT, 6, 6, 6, 300),
				new Info("", Type.MORT, 7, 7, 7, 200),
				new Info("", Type.LIT, 8, 8, 8, 70));
		List<String> ordre = Waypoints.sorted(tous).stream().map(w -> w.displayName() + "@" + w.x()).toList();
		assertEquals(List.of("Maison@4", "alpha@5", "zeta@2", "Lit@8", "Mort@3", "Mort@6", "Mort@7"), ordre);
	}

	@Test
	void identifiantEtJson() {
		Info mine = new Info("Mine", Type.FAVORI, 10, -58, -20, 1234);
		assertEquals("user:10:-58:-20:1234", mine.id());
		JsonObject json = JsonParser.parseString(Waypoints.toJson(List.of(mine), 10.5, -58, -10.5)).getAsJsonObject();
		JsonArray favoris = json.getAsJsonArray("favoris");
		JsonObject f = favoris.get(0).getAsJsonObject();
		assertEquals("Mine", f.get("nom").getAsString());
		assertEquals("favori", f.get("type").getAsString());
		assertEquals("Favori", f.get("libelleType").getAsString());
		assertEquals(9, f.get("distance").getAsLong()); // centre du bloc Z -19,5 contre -10,5
	}

	@Test
	void nomsAnglaisDeBaritoneTraduits() {
		assertEquals("Mort", new Info("death", Type.MORT, 0, 0, 0, 1).displayName());
		assertEquals("Maison", new Info("", Type.MAISON, 0, 0, 0, 1).displayName());
		assertEquals("Ma base", new Info("Ma base", Type.MAISON, 0, 0, 0, 1).displayName());
	}

	@Test
	void actions() {
		assertEquals(Waypoints.Action.ENREGISTRER, Waypoints.Action.parse("enregistrer"));
		assertEquals(Waypoints.Action.RETOUR_MORT, Waypoints.Action.parse("MORT"));
		assertNull(Waypoints.Action.parse("formater"));
		assertNull(Waypoints.Action.parse(null));
		assertEquals(Type.MAISON, Type.fromBaritoneTag("HOME"));
		assertEquals(Type.FAVORI, Type.fromBaritoneTag("inconnu"));
	}
}
