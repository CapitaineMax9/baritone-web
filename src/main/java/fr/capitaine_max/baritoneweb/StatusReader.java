package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Lit l'état du joueur et de Baritone à chaque tick (fil du jeu) et le garde en JSON,
 * prêt à être renvoyé par le serveur web (autre fil) sans toucher au jeu.
 */
public final class StatusReader {
	private static volatile Snapshot lastSnapshot = Snapshot.DISCONNECTED;
	private static volatile String lastJson = Snapshot.DISCONNECTED.toJson();
	/** Pour n'écrire l'erreur Baritone qu'une fois dans le journal, et pas à chaque tick. */
	private static boolean baritoneErrorLogged = false;

	private StatusReader() {
	}

	/** À appeler sur le fil du jeu (fin de chaque tick client). */
	public static void update(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			lastSnapshot = Snapshot.DISCONNECTED;
			lastJson = Snapshot.DISCONNECTED.toJson();
			return;
		}
		Snapshot snapshot = new Snapshot(true,
				player.getX(), player.getY(), player.getZ(),
				player.getHealth(), player.getFoodData().getFoodLevel(),
				readBaritone());
		lastSnapshot = snapshot;
		lastJson = snapshot.toJson();
	}

	private static BaritoneState readBaritone() {
		try {
			BaritoneState state = BaritoneBridge.readState();
			baritoneErrorLogged = false;
			return state;
		} catch (Throwable t) {
			// Ne jamais faire planter le jeu à cause de l'affichage de l'état.
			if (!baritoneErrorLogged) {
				BaritoneWebMod.LOGGER.error("Baritone Web : impossible de lire l'état de Baritone", t);
				baritoneErrorLogged = true;
			}
			return BaritoneState.IDLE;
		}
	}

	/** Dernier état connu en JSON, lisible depuis n'importe quel fil. */
	public static String json() {
		return lastJson;
	}

	/** Dernier état connu (menu en jeu). */
	public static Snapshot snapshot() {
		return lastSnapshot;
	}

	/**
	 * Instantané de l'état, sans dépendance à Minecraft (testable).
	 * JSON : {"connecte","x","y","z","vie","faim","actif","processus","objectif"}.
	 */
	public record Snapshot(boolean connected, double x, double y, double z,
						   float health, int food, BaritoneState baritone) {
		public static final Snapshot DISCONNECTED =
				new Snapshot(false, 0, 0, 0, 0, 0, BaritoneState.IDLE);

		public String toJson() {
			JsonObject json = new JsonObject();
			json.addProperty("connecte", connected);
			if (connected) {
				json.addProperty("x", round2(x));
				json.addProperty("y", round2(y));
				json.addProperty("z", round2(z));
				json.addProperty("vie", round2(health));
				json.addProperty("faim", food);
				json.addProperty("actif", baritone.active());
				addNullable(json, "processus", baritone.process());
				addNullable(json, "objectif", baritone.goal());
			}
			return json.toString();
		}

		private static double round2(double value) {
			return Math.round(value * 100.0) / 100.0;
		}

		private static void addNullable(JsonObject json, String key, String value) {
			if (value == null) {
				json.add(key, JsonNull.INSTANCE);
			} else {
				json.addProperty(key, value);
			}
		}
	}
}
