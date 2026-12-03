package fr.capitaine_max.baritoneweb;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.behavior.IPathingBehavior;
import baritone.api.pathing.goals.Goal;
import baritone.api.process.IBaritoneProcess;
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

	/**
	 * État actuel de Baritone. À appeler <b>uniquement sur le fil du jeu</b> (StatusReader, à chaque tick).
	 */
	public static BaritoneState readState() {
		IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
		IPathingBehavior pathing = baritone.getPathingBehavior();
		IBaritoneProcess process = baritone.getPathingControlManager().mostRecentInControl().orElse(null);

		// Objectif du trajet en cours (minage, suivi…). Pendant un « goto » dont le trajet
		// n'est pas encore calculé, on prend l'objectif du « goto » (seulement s'il est en cours,
		// sinon on afficherait un ancien objectif déjà atteint).
		Goal goal = pathing.getGoal();
		if (goal == null && process == baritone.getCustomGoalProcess()) {
			goal = baritone.getCustomGoalProcess().getGoal();
		}
		return new BaritoneState(
				pathing.isPathing() || process != null,
				process == null ? null : process.displayName(),
				goal == null ? null : goal.toString());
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
