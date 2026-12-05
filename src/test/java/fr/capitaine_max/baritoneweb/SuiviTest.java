package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.capitaine_max.baritoneweb.StatusEvents.Observation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Journal, progression et événements de suivi (sans le jeu). */
class SuiviTest {
	@Test
	void journalNumeroteEtLimite() {
		AtomicLong now = new AtomicLong(1000);
		Journal journal = new Journal(now::get);
		journal.append(Journal.Type.BARITONE, "Going to: GoalBlock{x=1,y=2,z=3}");
		journal.append(Journal.Type.FIN, "Arrivé à destination");
		assertEquals(2, journal.since(0).size());
		assertEquals(1, journal.since(1).size());
		assertEquals("Arrivé à destination", journal.since(1).get(0).text());

		JsonObject json = JsonParser.parseString(journal.toJson(1)).getAsJsonObject();
		assertEquals(2, json.get("dernier").getAsLong());
		JsonObject entree = json.getAsJsonArray("entrees").get(0).getAsJsonObject();
		assertEquals("fin", entree.get("type").getAsString());
		assertTrue(entree.get("notifier").getAsBoolean());

		for (int i = 0; i < Journal.MAX_ENTRIES + 20; i++) {
			journal.append(Journal.Type.INFO, "message " + i);
		}
		assertEquals(Journal.MAX_ENTRIES, journal.since(0).size());
		assertTrue(journal.append(Journal.Type.INFO, "x".repeat(1000)).text().length() <= Journal.MAX_TEXT_LENGTH + 1);
	}

	@Test
	void progressionVersLObjectif() {
		ProgressTracker tracker = new ProgressTracker();
		assertEquals(0.0, tracker.update("A", 200.0));
		assertEquals(0.5, tracker.update("A", 100.0));
		assertEquals(1.0, tracker.update("A", 0.0));
		// Nouvel objectif : on repart de zéro
		assertEquals(0.0, tracker.update("B", 400.0));
		// Détour (estimation plus longue) : la barre repart de là
		assertEquals(0.0, tracker.update("B", 800.0));
		assertNull(tracker.update(null, null));
	}

	@Test
	void dureeLisible() {
		assertEquals("45 s", ProgressTracker.formatDuration(45));
		assertEquals("1 min 15 s", ProgressTracker.formatDuration(75));
		assertEquals("2 h 05 min", ProgressTracker.formatDuration(7500));
	}

	private static Observation obs(boolean active, boolean pause, boolean atGoal, int free, boolean dead) {
		return new Observation(true, dead, active, pause, active ? "Custom Goal" : null, atGoal, free, 1, 2, 3);
	}

	@Test
	void finDeTache() {
		StatusEvents events = new StatusEvents();
		assertTrue(events.update(obs(false, false, false, 10, false)).isEmpty());
		assertTrue(events.update(obs(true, false, false, 10, false)).isEmpty());
		List<StatusEvents.Event> fin = events.update(obs(false, false, true, 10, false));
		assertEquals(List.of(new StatusEvents.Event(Journal.Type.FIN, "Arrivé à destination")), fin);
		// Arrêt sans être arrivé
		events.update(obs(true, false, false, 10, false));
		assertEquals("Baritone a fini ou s'est arrêté (Custom Goal)",
				events.update(obs(false, false, false, 10, false)).get(0).text());
	}

	@Test
	void pauseDeSurvieSeuleNeDeclenchePasDeFin() {
		StatusEvents events = new StatusEvents();
		events.update(obs(false, false, false, 10, false));
		events.update(obs(true, true, false, 10, false)); // combat alors que Baritone ne faisait rien
		assertTrue(events.update(obs(false, false, false, 10, false)).isEmpty());
		// Combat pendant une vraie tâche : pas de fin au milieu
		events.update(obs(true, false, false, 10, false));
		assertTrue(events.update(obs(true, true, false, 10, false)).isEmpty());
		assertTrue(events.update(obs(true, false, false, 10, false)).isEmpty());
	}

	@Test
	void mortEtInventairePlein() {
		StatusEvents events = new StatusEvents();
		events.update(obs(true, false, false, 1, false));
		assertEquals(Journal.Type.INVENTAIRE, events.update(obs(true, false, false, 0, false)).get(0).type());
		assertTrue(events.update(obs(true, false, false, 0, false)).isEmpty()); // une seule fois
		List<StatusEvents.Event> mort = events.update(obs(false, false, false, 0, true));
		assertEquals(Journal.Type.MORT, mort.get(0).type());
		assertEquals("Tu es mort ! (X 1 Y 2 Z 3)", mort.get(0).text());
	}
}
