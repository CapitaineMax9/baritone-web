package fr.capitaine_max.baritoneweb;

import java.util.ArrayList;
import java.util.List;

/**
 * Détecte les événements à signaler (fin de tâche, mort, inventaire plein) en comparant
 * deux états successifs. Sans dépendance au jeu : testable.
 */
public final class StatusEvents {
	/** Ce qu'on observe à un tick. */
	public record Observation(boolean connected, boolean dead, boolean active, boolean survivalPause,
							  String process, boolean atGoal, int freeSlots, long x, long y, long z) {
	}

	/** Un événement à écrire dans le journal. */
	public record Event(Journal.Type type, String text) {
	}

	private Observation previous;
	/** Une vraie tâche (pas seulement la pause de survie) a eu lieu depuis le dernier repos. */
	private boolean hadTask;
	private String lastTaskName;

	public List<Event> update(Observation now) {
		List<Event> events = new ArrayList<>();
		Observation before = previous;
		previous = now;
		if (!now.connected()) {
			hadTask = false;
			return events;
		}
		if (now.active() && !now.survivalPause()) {
			hadTask = true;
			if (now.process() != null) {
				lastTaskName = now.process();
			}
		}
		if (before == null || !before.connected()) {
			return events;
		}
		if (now.dead() && !before.dead()) {
			events.add(new Event(Journal.Type.MORT,
					Texts.tr("Tu es mort ! (X ", "You died! (X ") + now.x() + " Y " + now.y() + " Z " + now.z() + ")"));
			hadTask = false;
			return events;
		}
		if (before.active() && !now.active() && hadTask && !now.dead()) {
			if (now.atGoal()) {
				events.add(new Event(Journal.Type.FIN, Texts.tr("Arrivé à destination", "Arrived at destination")));
			} else {
				events.add(new Event(Journal.Type.FIN,
						Texts.tr("Baritone a fini ou s'est arrêté", "Baritone finished or stopped") + (lastTaskName != null ? " (" + lastTaskName + ")" : "")));
			}
			hadTask = false;
		}
		if (now.freeSlots() == 0 && before.freeSlots() > 0 && now.active()) {
			events.add(new Event(Journal.Type.INVENTAIRE, Texts.tr("Inventaire plein !", "Inventory full!")));
		}
		return events;
	}
}
