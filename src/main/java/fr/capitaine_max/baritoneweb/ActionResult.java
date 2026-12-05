package fr.capitaine_max.baritoneweb;

/**
 * Résultat d'une action demandée à Baritone (commande, stop, réglage…).
 *
 * @param success   l'action a été acceptée
 * @param connected un monde était chargé (sinon : « Minecraft non connecté »)
 * @param message   message d'erreur en français (ou avertissement si {@code success}), ou {@code null}
 */
public record ActionResult(boolean success, boolean connected, String message) {
	public static ActionResult ok() {
		return new ActionResult(true, true, null);
	}

	/** Réussi, avec un avertissement à afficher (ex. défense activée sur un serveur). */
	public static ActionResult okWithWarning(String warning) {
		return new ActionResult(true, true, warning);
	}

	public static ActionResult error(String message) {
		return new ActionResult(false, true, message);
	}

	public static ActionResult notConnected() {
		return new ActionResult(false, false, Texts.tr("Minecraft non connecté (aucun monde chargé)", "Minecraft not connected (no world loaded)"));
	}

	/** Texte lisible d'une erreur Java (le message peut être absent). */
	public static String describe(Throwable t) {
		if (t == null) {
			return "inconnue";
		}
		return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
	}
}
