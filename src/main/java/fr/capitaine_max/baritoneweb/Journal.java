package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Journal des derniers événements (messages de Baritone, fin de tâche, défense, repas…),
 * lu par la page web avec /api/journal?depuis=<id>. Sans dépendance au jeu : testable.
 * Utilisable depuis n'importe quel fil.
 */
public final class Journal {
	public static final int MAX_ENTRIES = 100;
	public static final int MAX_TEXT_LENGTH = 300;

	/** Type d'événement ; {@code notify} = la page affiche un bandeau, joue un son et fait vibrer. */
	public enum Type {
		BARITONE(false), INFO(false), DEFENSE(false), REPAS(false),
		FIN(true), MORT(true), INVENTAIRE(true);

		public final boolean notify;

		Type(boolean notify) {
			this.notify = notify;
		}
	}

	public record Entry(long id, long time, Type type, String text) {
	}

	private static final Journal INSTANCE = new Journal(System::currentTimeMillis);

	private final Deque<Entry> entries = new ArrayDeque<>();
	private final LongSupplier clock;
	private long nextId = 1;

	Journal(LongSupplier clock) {
		this.clock = clock;
	}

	/** Ajoute un événement au journal du mod. */
	public static void add(Type type, String text) {
		INSTANCE.append(type, text);
	}

	public static Journal instance() {
		return INSTANCE;
	}

	public synchronized Entry append(Type type, String text) {
		String clean = text == null ? "" : text.strip();
		if (clean.length() > MAX_TEXT_LENGTH) {
			clean = clean.substring(0, MAX_TEXT_LENGTH) + "…";
		}
		Entry entry = new Entry(nextId++, clock.getAsLong(), type, clean);
		entries.addLast(entry);
		while (entries.size() > MAX_ENTRIES) {
			entries.removeFirst();
		}
		return entry;
	}

	/** Événements dont le numéro est plus grand que {@code afterId} (0 = tout le journal). */
	public synchronized List<Entry> since(long afterId) {
		List<Entry> result = new ArrayList<>();
		for (Entry entry : entries) {
			if (entry.id() > afterId) {
				result.add(entry);
			}
		}
		return result;
	}

	/** {"dernier":<id>,"entrees":[{"id","heure","type","texte","notifier"}]} */
	public synchronized String toJson(long afterId) {
		JsonArray array = new JsonArray();
		for (Entry entry : since(afterId)) {
			JsonObject json = new JsonObject();
			json.addProperty("id", entry.id());
			json.addProperty("heure", entry.time());
			json.addProperty("type", entry.type().name().toLowerCase());
			json.addProperty("texte", entry.text());
			json.addProperty("notifier", entry.type().notify);
			array.add(json);
		}
		JsonObject result = new JsonObject();
		result.addProperty("dernier", nextId - 1);
		result.add("entrees", array);
		return result.toString();
	}
}
