package fr.capitaine_max.baritoneweb;

/**
 * État de Baritone, lu par {@link BaritoneBridge#readState()}.
 * Sans dépendance à Baritone ni à Minecraft (testable).
 *
 * @param active        Baritone travaille (trajet ou processus en cours, pause de survie comprise)
 * @param process       nom du processus en cours (ex. « Mine diamond_ore »), ou {@code null}
 * @param goal          objectif lisible (ex. « GoalBlock{x=10,y=64,z=-20} »), ou {@code null}
 * @param etaTicks      temps restant estimé par Baritone, en ticks (20 par seconde), ou {@code null}
 * @param atGoal        le joueur est dans l'objectif
 * @param survivalPause le processus en cours est la pause de survie du mod (défense, repas)
 */
public record BaritoneState(boolean active, String process, String goal, Double etaTicks,
							boolean atGoal, boolean survivalPause) {
	public static final BaritoneState IDLE = new BaritoneState(false, null, null);

	public BaritoneState(boolean active, String process, String goal) {
		this(active, process, goal, null, false, false);
	}

	/**
	 * Raccourcit le nom du processus quand il répète l'objectif, déjà affiché à part.
	 * Ex. « Custom Goal GoalBlock{x=0,y=-60,z=0} » -> « Custom Goal ».
	 */
	public static String shortenProcess(String process, String goal) {
		if (process == null || goal == null || goal.isEmpty() || !process.contains(goal)) {
			return process;
		}
		String shortened = process.replace(goal, "").strip();
		return shortened.isEmpty() ? process : shortened;
	}
}
