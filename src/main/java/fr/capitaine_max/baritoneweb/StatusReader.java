package fr.capitaine_max.baritoneweb;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.util.Locale;

/**
 * Lit l'état du joueur à chaque tick (fil du jeu) et le garde en JSON,
 * prêt à être renvoyé par le serveur web (autre fil) sans toucher au jeu.
 */
public final class StatusReader {
	private static volatile String lastJson = Snapshot.DISCONNECTED.toJson();

	private StatusReader() {
	}

	/** À appeler sur le fil du jeu (fin de chaque tick client). */
	public static void update(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			lastJson = Snapshot.DISCONNECTED.toJson();
			return;
		}
		lastJson = new Snapshot(true, player.getX(), player.getY(), player.getZ()).toJson();
	}

	/** Dernier état connu, lisible depuis n'importe quel fil. */
	public static String json() {
		return lastJson;
	}

	/** Instantané de l'état, sans dépendance à Minecraft (testable). */
	public record Snapshot(boolean connected, double x, double y, double z) {
		public static final Snapshot DISCONNECTED = new Snapshot(false, 0, 0, 0);

		public String toJson() {
			if (!connected) {
				return "{\"connecte\":false}";
			}
			return String.format(Locale.ROOT, "{\"connecte\":true,\"x\":%.2f,\"y\":%.2f,\"z\":%.2f}", x, y, z);
		}
	}
}
