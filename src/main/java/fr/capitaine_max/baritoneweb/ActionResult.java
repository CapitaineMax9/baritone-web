package fr.capitaine_max.baritoneweb;

/**
 * Résultat d'une action demandée à Baritone (commande, stop, réglage…).
 *
 * @param success   l'action a été acceptée
 * @param connected un monde était chargé (sinon : « Minecraft non connecté »)
 * @param message   message d'erreur en français, ou {@code null} si tout va bien
 */
public record ActionResult(boolean success, boolean connected, String message) {
	public static ActionResult ok() {
		return new ActionResult(true, true, null);
	}

	public static ActionResult error(String message) {
		return new ActionResult(false, true, message);
	}

	public static ActionResult notConnected() {
		return new ActionResult(false, false, "Minecraft non connecté (aucun monde chargé)");
	}

	/** Texte lisible d'une erreur Java (le message peut être absent). */
	public static String describe(Throwable t) {
		if (t == null) {
			return "inconnue";
		}
		return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
	}
}
