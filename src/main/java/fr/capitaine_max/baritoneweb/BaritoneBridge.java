package fr.capitaine_max.baritoneweb;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.Settings;
import baritone.api.behavior.IPathingBehavior;
import baritone.api.pathing.goals.Goal;
import baritone.api.process.IBaritoneProcess;
import baritone.api.process.PathingCommand;
import baritone.api.process.PathingCommandType;
import baritone.api.utils.SettingsUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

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
			values.put(entry.key(), entry.baritone() ? toggle(entry.key()).value : modSetting(entry.key()));
		}
		return values;
	}

	/** Réglages du mod (pas de Baritone) : défense et repas automatiques. */
	private static boolean modSetting(String key) {
		return switch (key) {
			case "defend" -> SurvivalHelper.SETTINGS.defend();
			case "autoEat" -> SurvivalHelper.SETTINGS.autoEat();
			default -> throw new IllegalArgumentException("Réglage inconnu : " + key);
		};
	}

	private static void setModSetting(String key, boolean value) {
		switch (key) {
			case "defend" -> SurvivalHelper.SETTINGS.setDefend(value);
			case "autoEat" -> SurvivalHelper.SETTINGS.setAutoEat(value);
			default -> throw new IllegalArgumentException("Réglage inconnu : " + key);
		}
	}

	/**
	 * Modifie des réglages Oui/Non puis les sauvegarde (comme « #set »), même sans monde chargé.
	 * Les noms doivent avoir été vérifiés avec {@link ToggleSettings#isKnown(String)}.
	 */
	public static CompletableFuture<ActionResult> updateSettings(Map<String, Boolean> changes) {
		Map<String, Boolean> copy = new LinkedHashMap<>(changes);
		return onGameThread(false, baritone -> {
			boolean baritoneChanged = false;
			String warning = null;
			for (Map.Entry<String, Boolean> change : copy.entrySet()) {
				ToggleSettings.Entry entry = ToggleSettings.find(change.getKey());
				if (entry.baritone()) {
					toggle(entry.key()).value = change.getValue();
					baritoneChanged = true;
				} else {
					setModSetting(entry.key(), change.getValue());
					if (entry.key().equals("defend") && change.getValue() && !Minecraft.getInstance().hasSingleplayerServer()
							&& Minecraft.getInstance().player != null) {
						warning = "Attention : sur un serveur, la défense automatique peut être vue comme de la triche"
								+ " (risque de bannissement).";
					}
				}
			}
			if (baritoneChanged) {
				SettingsUtil.save(BaritoneAPI.getSettings());
			}
			return warning == null ? ActionResult.ok() : ActionResult.okWithWarning(warning);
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
			case "avoidance" -> settings.avoidance;
			default -> throw new IllegalArgumentException("Réglage inconnu : " + key);
		};
	}

	/** Dernier objectif connu : sert à savoir si on est « arrivé » quand Baritone s'arrête (l'objectif disparaît). */
	private static Goal lastGoal;
	private static boolean logHooked = false;

	/**
	 * État actuel de Baritone. À appeler <b>uniquement sur le fil du jeu</b> (StatusReader, à chaque tick).
	 */
	public static BaritoneState readState() {
		IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
		hookBaritoneLog();
		IPathingBehavior pathing = baritone.getPathingBehavior();
		// Un processus qui vient de rendre la main (ex. fin d'un combat) s'appelle « INACTIVE » : on l'ignore
		IBaritoneProcess process = baritone.getPathingControlManager().mostRecentInControl()
				.filter(IBaritoneProcess::isActive).orElse(null);

		// Objectif du trajet en cours (minage, suivi…). Pendant un « goto » dont le trajet
		// n'est pas encore calculé, on prend l'objectif du « goto » (seulement s'il est en cours,
		// sinon on afficherait un ancien objectif déjà atteint).
		Goal goal = pathing.getGoal();
		if (goal == null && process == baritone.getCustomGoalProcess()) {
			goal = baritone.getCustomGoalProcess().getGoal();
		}
		if (goal != null) {
			lastGoal = goal;
		}
		Minecraft client = Minecraft.getInstance();
		boolean atGoal = lastGoal != null && client.player != null && lastGoal.isInGoal(client.player.blockPosition());
		Double eta = pathing.estimatedTicksToGoal().orElse(null);

		String goalText = goal == null ? null : goal.toString();
		return new BaritoneState(
				pathing.isPathing() || process != null,
				process == null ? null : BaritoneState.shortenProcess(process.displayName(), goalText),
				goalText,
				goal == null ? null : eta,
				atGoal,
				process instanceof SurvivalPause);
	}

	/** Recopie les messages de Baritone (ceux du chat) dans le journal du mod, une seule fois. */
	private static void hookBaritoneLog() {
		if (logHooked) {
			return;
		}
		logHooked = true;
		Settings.Setting<Consumer<Component>> logger = BaritoneAPI.getSettings().logger;
		Consumer<Component> original = logger.value;
		logger.value = message -> {
			try {
				String text = message.getString().strip();
				if (text.startsWith("[Baritone]")) {
					text = text.substring("[Baritone]".length()).strip();
				}
				if (!text.isEmpty()) {
					Journal.add(Journal.Type.BARITONE, text);
				}
			} catch (Throwable ignored) {
				// le journal ne doit jamais empêcher le message d'arriver dans le chat
			}
			original.accept(message);
		};
	}

	/**
	 * Enregistre auprès de Baritone un processus prioritaire qui le met en pause pendant
	 * un combat ou un repas ({@link SurvivalHelper}). À appeler sur le fil du jeu, dans un monde.
	 * @return {@code true} si c'est fait
	 */
	public static boolean registerSurvivalPause() {
		try {
			BaritoneAPI.getProvider().getPrimaryBaritone().getPathingControlManager().registerProcess(new SurvivalPause());
			return true;
		} catch (Throwable t) {
			BaritoneWebMod.LOGGER.error("Baritone Web : impossible d'enregistrer la pause de survie", t);
			return false;
		}
	}

	/** Met Baritone en pause tant que {@link SurvivalHelper} se bat ou mange ; il reprend ensuite tout seul. */
	private static final class SurvivalPause implements IBaritoneProcess {
		@Override
		public boolean isActive() {
			return SurvivalHelper.isBusy();
		}

		@Override
		public PathingCommand onTick(boolean calcFailed, boolean isSafeToCancel) {
			return new PathingCommand(null, PathingCommandType.REQUEST_PAUSE);
		}

		@Override
		public boolean isTemporary() {
			return true;
		}

		@Override
		public void onLostControl() {
		}

		@Override
		public double priority() {
			return 10; // au-dessus de tous les processus de Baritone (le plus haut est 5.1)
		}

		@Override
		public String displayName0() {
			String activity = SurvivalHelper.activity();
			return activity != null ? activity : "Survie";
		}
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
