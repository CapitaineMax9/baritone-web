package fr.capitaine_max.baritoneweb;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import net.minecraft.client.Minecraft;

import java.util.concurrent.CompletableFuture;

/**
 * Seule classe qui appelle Baritone.
 * Toutes les actions sont exécutées sur le fil du jeu ; les méthodes peuvent donc
 * être appelées depuis n'importe quel fil (serveur web, menu en jeu…).
 */
public final class BaritoneBridge {
	private BaritoneBridge() {
	}

	/**
	 * Exécute une commande Baritone, par exemple {@code "mine 64 diamond_ore"}.
	 * Le « # » de début (comme dans le chat) est accepté et retiré.
	 */
	public static CompletableFuture<ActionResult> executeCommand(String rawCommand) {
		String command = CommandValidator.normalize(rawCommand);
		if (command == null) {
			return CompletableFuture.completedFuture(ActionResult.error(CommandValidator.INVALID_MESSAGE));
		}
		return onGameThread(baritone -> baritone.getCommandManager().execute(command)
				? ActionResult.ok()
				: ActionResult.error("Commande inconnue ou invalide : " + command));
	}

	/** Arrête tout ce que fait Baritone (trajet, minage, suivi…). */
	public static CompletableFuture<ActionResult> stop() {
		return onGameThread(baritone -> {
			baritone.getPathingBehavior().cancelEverything();
			return ActionResult.ok();
		});
	}

	// ----- Outils -----

	private interface BaritoneAction {
		ActionResult run(IBaritone baritone);
	}

	/** Lance l'action sur le fil du jeu, seulement si un monde est chargé. */
	private static CompletableFuture<ActionResult> onGameThread(BaritoneAction action) {
		Minecraft client = Minecraft.getInstance();
		CompletableFuture<ActionResult> future = new CompletableFuture<>();
		client.execute(() -> {
			try {
				if (client.player == null || client.level == null) {
					future.complete(ActionResult.notConnected());
					return;
				}
				future.complete(action.run(BaritoneAPI.getProvider().getPrimaryBaritone()));
			} catch (Throwable t) {
				BaritoneWebMod.LOGGER.error("Baritone Web : erreur lors d'une action Baritone", t);
				future.complete(ActionResult.error("Erreur de Baritone : " + ActionResult.describe(t)));
			}
		});
		return future;
	}
}
