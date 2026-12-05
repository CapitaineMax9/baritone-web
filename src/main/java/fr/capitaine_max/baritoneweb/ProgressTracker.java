package fr.capitaine_max.baritoneweb;

/**
 * Progression vers l'objectif (0 à 1), à partir du temps restant estimé par Baritone :
 * le premier temps connu pour un objectif sert de point de départ. Sans dépendance au jeu.
 */
public final class ProgressTracker {
	/** 75 -> « 1 min 15 s » (même format que la page web). */
	public static String formatDuration(int seconds) {
		int s = Math.max(0, seconds);
		if (s < 60) {
			return s + " s";
		}
		if (s < 3600) {
			return (s / 60) + " min " + String.format("%02d", s % 60) + " s";
		}
		return (s / 3600) + " h " + String.format("%02d", (s % 3600) / 60) + " min";
	}

	private String goal;
	private double initialTicks;

	/**
	 * @return la progression entre 0 et 1, ou {@code null} si elle est inconnue
	 */
	public Double update(String currentGoal, Double etaTicks) {
		if (currentGoal == null || etaTicks == null || etaTicks.isNaN() || etaTicks < 0) {
			if (currentGoal == null) {
				goal = null;
			}
			return null;
		}
		if (!currentGoal.equals(goal)) {
			goal = currentGoal;
			initialTicks = etaTicks;
		}
		// Baritone peut réestimer à la hausse (détour) : la barre repart de là
		initialTicks = Math.max(initialTicks, etaTicks);
		if (initialTicks <= 0) {
			return 1.0;
		}
		return Math.max(0, Math.min(1, 1 - etaTicks / initialTicks));
	}
}
