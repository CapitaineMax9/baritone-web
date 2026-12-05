package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Lit l'état du joueur et de Baritone à chaque tick (fil du jeu) et le garde en JSON,
 * prêt à être renvoyé par le serveur web (autre fil) sans toucher au jeu.
 */
public final class StatusReader {
	private static volatile Snapshot lastSnapshot = Snapshot.DISCONNECTED;
	private static volatile String lastJson = Snapshot.DISCONNECTED.toJson();
	/** Pour n'écrire l'erreur Baritone qu'une fois dans le journal, et pas à chaque tick. */
	private static boolean baritoneErrorLogged = false;
	private static final ProgressTracker PROGRESS = new ProgressTracker();
	private static final StatusEvents EVENTS = new StatusEvents();

	private StatusReader() {
	}

	/** À appeler sur le fil du jeu (fin de chaque tick client). */
	public static void update(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			lastSnapshot = Snapshot.DISCONNECTED;
			lastJson = Snapshot.DISCONNECTED.toJson();
			EVENTS.update(new StatusEvents.Observation(false, false, false, false, null, false, 0, 0, 0, 0));
			return;
		}
		BaritoneState baritone = readBaritone();
		Inventory inventory = player.getInventory();
		int free = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			if (inventory.getItem(i).isEmpty()) {
				free++;
			}
		}
		Double progress = PROGRESS.update(baritone.goal(), baritone.etaTicks());
		Snapshot snapshot = new Snapshot(true,
				player.getX(), player.getY(), player.getZ(),
				player.getHealth(), player.getFoodData().getFoodLevel(),
				baritone, free, Inventory.INVENTORY_SIZE, progress);
		lastSnapshot = snapshot;
		lastJson = snapshot.toJson();

		// Événements : fin de tâche, mort, inventaire plein -> journal + message dans le jeu
		for (StatusEvents.Event event : EVENTS.update(new StatusEvents.Observation(true, player.isDeadOrDying(),
				baritone.active(), baritone.survivalPause(), baritone.process(), baritone.atGoal(), free,
				(long) Math.floor(player.getX()), (long) Math.floor(player.getY()), (long) Math.floor(player.getZ())))) {
			Journal.add(event.type(), event.text());
			player.sendOverlayMessage(Component.literal(Texts.tr("Baritone Web : ", "Baritone Web: ") + event.text()).withStyle(ChatFormatting.GOLD));
		}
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
	 * JSON : {"connecte","langue","x","y","z","vie","faim","actif","processus","objectif",
	 * "tempsRestant" (secondes ou null),"progression" (0 à 1 ou null),"placesLibres","placesTotal"}.
	 */
	public record Snapshot(boolean connected, double x, double y, double z,
						   float health, int food, BaritoneState baritone,
						   int freeSlots, int totalSlots, Double progress) {
		public static final Snapshot DISCONNECTED =
				new Snapshot(false, 0, 0, 0, 0, 0, BaritoneState.IDLE, 0, 0, null);

		/** Temps restant en secondes (arrondi), ou {@code null}. */
		public Integer etaSeconds() {
			Double ticks = baritone.etaTicks();
			return ticks == null || ticks.isNaN() || ticks < 0 ? null : (int) Math.round(ticks / 20.0);
		}

		public String toJson() {
			JsonObject json = new JsonObject();
			json.addProperty("connecte", connected);
			json.addProperty("langue", Texts.language()); // la page s'affiche dans la langue du jeu
			if (connected) {
				json.addProperty("x", round2(x));
				json.addProperty("y", round2(y));
				json.addProperty("z", round2(z));
				json.addProperty("vie", round2(health));
				json.addProperty("faim", food);
				json.addProperty("actif", baritone.active());
				addNullable(json, "processus", baritone.process());
				addNullable(json, "objectif", baritone.goal());
				Integer eta = etaSeconds();
				if (eta == null) {
					json.add("tempsRestant", JsonNull.INSTANCE);
				} else {
					json.addProperty("tempsRestant", eta);
				}
				if (progress == null) {
					json.add("progression", JsonNull.INSTANCE);
				} else {
					json.addProperty("progression", round2(progress));
				}
				json.addProperty("placesLibres", freeSlots);
				json.addProperty("placesTotal", totalSlots);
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
