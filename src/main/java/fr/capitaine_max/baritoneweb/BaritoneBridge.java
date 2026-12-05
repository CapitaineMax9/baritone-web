package fr.capitaine_max.baritoneweb;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.Settings;
import baritone.api.behavior.IPathingBehavior;
import baritone.api.cache.IWaypoint;
import baritone.api.cache.IWaypointCollection;
import baritone.api.cache.IWorldData;
import baritone.api.cache.Waypoint;
import baritone.api.pathing.goals.GoalBlock;
import baritone.api.utils.BetterBlockPos;
import baritone.api.pathing.goals.Goal;
import baritone.api.process.IBaritoneProcess;
import baritone.api.process.PathingCommand;
import baritone.api.process.PathingCommandType;
import baritone.api.utils.SettingsUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
			return CompletableFuture.completedFuture(ActionResult.error(CommandValidator.invalidMessage()));
		}
		return onGameThread(true, baritone -> {
			if (!baritone.getCommandManager().execute(command)) {
				return ActionResult.error(Texts.tr("Commande inconnue ou invalide : ", "Unknown or invalid command: ") + command);
			}
			CommandHistory.instance().add(command);
			return ActionResult.ok();
		});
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
			case "keepToken" -> BaritoneWebMod.isKeepToken();
			default -> throw new IllegalArgumentException("Réglage inconnu : " + key);
		};
	}

	private static void setModSetting(String key, boolean value) {
		switch (key) {
			case "defend" -> SurvivalHelper.SETTINGS.setDefend(value);
			case "autoEat" -> SurvivalHelper.SETTINGS.setAutoEat(value);
			case "keepToken" -> BaritoneWebMod.setKeepToken(value);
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
					if (entry.key().equals("keepToken") && change.getValue()) {
						warning = Texts.tr("Code gardé : il reste valable même après avoir fermé le jeu. ", "Code kept: it stays valid even after closing the game. ")
								+ Texts.tr("« Nouveau code » (écran Téléphone) pour le changer.", "\"New code\" (Phone screen) to change it.");
					}
					if (entry.key().equals("defend") && change.getValue() && !Minecraft.getInstance().hasSingleplayerServer()
							&& Minecraft.getInstance().player != null) {
						warning = Texts.tr("Attention : sur un serveur, la défense automatique peut être vue comme de la triche", "Warning: on a server, automatic defense may be seen as cheating")
								+ Texts.tr(" (risque de bannissement).", " (risk of being banned).");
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
			case "allowWaterBucketFall" -> settings.allowWaterBucketFall;
			case "allowDiagonalAscend" -> settings.allowDiagonalAscend;
			case "allowDiagonalDescend" -> settings.allowDiagonalDescend;
			case "sprintInWater" -> settings.sprintInWater;
			case "allowDownward" -> settings.allowDownward;
			case "mineScanDroppedItems" -> settings.mineScanDroppedItems;
			case "autoTool" -> settings.autoTool;
			case "allowInventory" -> settings.allowInventory;
			case "replantCrops" -> settings.replantCrops;
			case "replantNetherWart" -> settings.replantNetherWart;
			case "renderPath" -> settings.renderPath;
			case "renderGoal" -> settings.renderGoal;
			case "freeLook" -> settings.freeLook;
			case "disconnectOnArrival" -> settings.disconnectOnArrival;
			case "censorCoordinates" -> settings.censorCoordinates;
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
				// Lignes sans texte utile (séparateurs « -- », pagination « << | >> 1/1 ») : pas dans le journal
				if (!text.isEmpty() && !text.matches("[-<>|/\\d\\s]+")) {
					Journal.add(Journal.Type.BARITONE, text);
				}
			} catch (Throwable ignored) {
				// le journal ne doit jamais empêcher le message d'arriver dans le chat
			}
			original.accept(message);
		};
	}

	// ----- Favoris (waypoints de Baritone) -----

	/** Favoris du monde actuel en JSON (voir {@link Waypoints#toJson}). */
	public static CompletableFuture<String> waypointsJson() {
		CompletableFuture<String> future = new CompletableFuture<>();
		Minecraft client = Minecraft.getInstance();
		client.execute(() -> {
			try {
				if (client.player == null || client.level == null) {
					future.complete("{\"favoris\":[]}");
					return;
				}
				future.complete(Waypoints.toJson(readWaypoints(), client.player.getX(), client.player.getY(), client.player.getZ()));
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	/** Favoris triés (maison, favoris, lits, dernières morts). <b>Fil du jeu uniquement.</b> */
	public static List<Waypoints.Info> readWaypoints() {
		IWaypointCollection collection = waypointCollection(BaritoneAPI.getProvider().getPrimaryBaritone());
		if (collection == null) {
			return List.of();
		}
		List<Waypoints.Info> all = new ArrayList<>();
		for (IWaypoint waypoint : collection.getAllWaypoints()) {
			all.add(toInfo(waypoint));
		}
		return Waypoints.sorted(all);
	}

	/** Enregistre, rejoint ou supprime un favori (demande déjà vérifiée). */
	public static CompletableFuture<ActionResult> waypointAction(Waypoints.Request request) {
		return onGameThread(true, baritone -> {
			IWaypointCollection collection = waypointCollection(baritone);
			if (collection == null) {
				return ActionResult.error(Texts.tr("Favoris indisponibles : le monde n'est pas encore chargé", "Waypoints unavailable: the world is not loaded yet"));
			}
			switch (request.action()) {
				case ENREGISTRER, MAISON_ICI -> {
					boolean home = request.action() == Waypoints.Action.MAISON_ICI;
					net.minecraft.core.BlockPos pos = Minecraft.getInstance().player.blockPosition();
					String name = home ? "" : request.name();
					collection.addWaypoint(new Waypoint(name, home ? IWaypoint.Tag.HOME : IWaypoint.Tag.USER,
							new BetterBlockPos(pos.getX(), pos.getY(), pos.getZ())));
					Journal.add(Journal.Type.INFO, (home ? Texts.tr("Maison enregistrée", "Home saved") : Texts.tr("Favori enregistré : ", "Waypoint saved: ") + name)
							+ " (X " + pos.getX() + " Y " + pos.getY() + " Z " + pos.getZ() + ")");
					return ActionResult.ok();
				}
				case ALLER -> {
					IWaypoint waypoint = findWaypoint(collection, request.id());
					return waypoint == null ? ActionResult.error(Texts.tr("Favori introuvable (supprimé ?)", "Waypoint not found (deleted?)")) : goTo(baritone, waypoint);
				}
				case SUPPRIMER -> {
					IWaypoint waypoint = findWaypoint(collection, request.id());
					if (waypoint == null) {
						return ActionResult.error(Texts.tr("Favori introuvable (déjà supprimé ?)", "Waypoint not found (already deleted?)"));
					}
					collection.removeWaypoint(waypoint);
					Journal.add(Journal.Type.INFO, Texts.tr("Favori supprimé : ", "Waypoint deleted: ") + toInfo(waypoint).displayName());
					return ActionResult.ok();
				}
				case RENTRER -> {
					IWaypoint home = collection.getMostRecentByTag(IWaypoint.Tag.HOME);
					return home == null ? ActionResult.error(Texts.tr("Pas encore de maison : utilise « Maison ici »", "No home yet: use \"Home here\"")) : goTo(baritone, home);
				}
				case RETOUR_MORT -> {
					IWaypoint death = collection.getMostRecentByTag(IWaypoint.Tag.DEATH);
					return death == null ? ActionResult.error(Texts.tr("Aucune mort enregistrée", "No death recorded")) : goTo(baritone, death);
				}
				default -> {
					return ActionResult.error(Texts.tr("Action inconnue", "Unknown action"));
				}
			}
		});
	}

	private static IWaypointCollection waypointCollection(IBaritone baritone) {
		IWorldData world = baritone.getWorldProvider().getCurrentWorld();
		return world == null ? null : world.getWaypoints();
	}

	private static Waypoints.Info toInfo(IWaypoint waypoint) {
		BetterBlockPos pos = waypoint.getLocation();
		return new Waypoints.Info(waypoint.getName(), Waypoints.Type.fromBaritoneTag(waypoint.getTag().getName()),
				pos.x, pos.y, pos.z, waypoint.getCreationTimestamp());
	}

	private static IWaypoint findWaypoint(IWaypointCollection collection, String id) {
		for (IWaypoint waypoint : collection.getAllWaypoints()) {
			if (toInfo(waypoint).id().equals(id)) {
				return waypoint;
			}
		}
		return null;
	}

	private static ActionResult goTo(IBaritone baritone, IWaypoint waypoint) {
		baritone.getCustomGoalProcess().setGoalAndPath(new GoalBlock(waypoint.getLocation()));
		Waypoints.Info info = toInfo(waypoint);
		Journal.add(Journal.Type.INFO, Texts.tr("En route vers « ", "Heading to \"") + info.displayName() + Texts.tr(" » (X ", "\" (X ") + info.x()
				+ " Y " + info.y() + " Z " + info.z() + ")");
		return ActionResult.ok();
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
			return activity != null ? activity : Texts.tr("Survie", "Survival");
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
				future.complete(ActionResult.error(Texts.tr("Erreur de Baritone : ", "Baritone error: ") + ActionResult.describe(t)));
			}
		});
		return future;
	}
}
