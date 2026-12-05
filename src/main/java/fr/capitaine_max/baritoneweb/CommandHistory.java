package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Dernières commandes Baritone réussies (page, téléphone ou menu), la plus récente d'abord,
 * sans doublon. Gardées pendant la partie seulement. Sans dépendance au jeu : testable.
 */
public final class CommandHistory {
	public static final int MAX = 20;
	private static final CommandHistory INSTANCE = new CommandHistory();

	private final LinkedList<String> commands = new LinkedList<>();

	public static CommandHistory instance() {
		return INSTANCE;
	}

	public synchronized void add(String command) {
		if (command == null || command.isBlank()) {
			return;
		}
		commands.remove(command);
		commands.addFirst(command);
		while (commands.size() > MAX) {
			commands.removeLast();
		}
	}

	public synchronized List<String> list() {
		return new ArrayList<>(commands);
	}

	/** {"commandes":["mine 64 diamond_ore", ...]} */
	public synchronized String toJson() {
		JsonArray array = new JsonArray();
		commands.forEach(array::add);
		JsonObject json = new JsonObject();
		json.add("commandes", array);
		return json.toString();
	}
}
