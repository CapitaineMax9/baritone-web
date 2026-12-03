package fr.capitaine_max.baritoneweb;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.Settings;
import baritone.api.behavior.IPathingBehavior;
import baritone.api.pathing.goals.Goal;
import baritone.api.process.IBaritoneProcess;
import baritone.api.utils.SettingsUtil;
import net.minecraft.client.Minecraft;

import java.util.LinkedHashMap;
import java.util.Map;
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
		return onGameThread(true, baritone -> baritone.getCommandManager().execute(command)
				? ActionResult.ok()
				: ActionResult.error("Commande inconnue ou invalide : " + command));
	}

	/** Arrête tout ce que fait Baritone (trajet, minage, suivi…). */
	public static CompletableFuture<ActionResult> stop() {
		return onGameThread(true, baritone -> {
			baritone.getPathingBehavior().cancelEverything();
			return ActionResult.ok();
		});
	}

	/** Valeurs actuelles des réglages Oui/Non ({@link ToggleSettings}), dans l'ordre d'affichage. */
	public static CompletableFuture<Map<String, Boolean>> readSettings() {
		CompletableFuture<Map<String, Boolean>> future = new CompletableFuture<>();
		Minecraft.getInstance().execute(() -> {
			try {
				future.complete(readSettingsNow());
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	/** Comme {@link #readSettings()}, mais <b>uniquement sur le fil du jeu</b> (menu en jeu). */
	public static Map<String, Boolean> readSettingsNow() {
		Map<String, Boolean> values = new LinkedHashMap<>();
		for (ToggleSettings.Entry entry : ToggleSettings.ALL) {
			values.put(entry.key(), toggle(entry.key()).value);
		}
		return values;
	}

	/**
	 * Modifie des réglages Oui/Non puis les sauvegarde (comme « #set »), même sans monde chargé.
	 * Les noms doivent avoir été vérifiés avec {@link ToggleSettings#isKnown(String)}.
	 */
	public static CompletableFuture<ActionResult> updateSettings(Map<String, Boolean> changes) {
		Map<String, Boolean> copy = new LinkedHashMap<>(changes);
		return onGameThread(false, baritone -> {
			for (Map.Entry<String, Boolean> change : copy.entrySet()) {
				toggle(change.getKey()).value = change.getValue();
			}
			SettingsUtil.save(BaritoneAPI.getSettings());
			return ActionResult.ok();
		});
	}

	/** Réglage Baritone correspondant à un nom de {@link ToggleSettings}. */
	private static Settings.Setting<Boolean> toggle(String key) {
		Settings settings = BaritoneAPI.getSettings();
		return switch (key) {
			case "allowBreak" -> settings.allowBreak;
			case "allowPlace" -> settings.allowPlace;
			case "legitMine" -> settings.legitMine;
			case "allowSprint" -> settings.allowSprint;
			case "allowParkour" -> settings.allowParkour;
			default -> throw new IllegalArgumentException("Réglage inconnu : " + key);
		};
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
		String goalText = goal == null ? null : goal.toString();
		return new BaritoneState(
				pathing.isPathing() || process != null,
				process == null ? null : BaritoneState.shortenProcess(process.displayName(), goalText),
				goalText);
	}

	// ----- Outils -----

	private interface BaritoneAction {
		ActionResult run(IBaritone baritone);
	}

	/**
	 * Lance l'action sur le fil du jeu.
	 * @param needsWorld refuser l'action (« Minecraft non connecté ») si aucun monde n'est chargé
	 */
	private static CompletableFuture<ActionResult> onGameThread(boolean needsWorld, BaritoneAction action) {
		Minecraft client = Minecraft.getInstance();
		CompletableFuture<ActionResult> future = new CompletableFuture<>();
		client.execute(() -> {
			try {
				if (needsWorld && (client.player == null || client.level == null)) {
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
