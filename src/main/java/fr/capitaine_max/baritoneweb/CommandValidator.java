package fr.capitaine_max.baritoneweb;

/**
 * Vérifie et nettoie une commande Baritone reçue de l'extérieur (page web, menu).
 * Sans dépendance au jeu : testable.
 */
public final class CommandValidator {
	public static final int MAX_LENGTH = 256;
	/** Message d'erreur dans la langue du jeu. */
	public static String invalidMessage() {
		return Texts.tr("Commande vide, trop longue (" + MAX_LENGTH + " caractères max) ou avec des caractères interdits",
				"Empty command, too long (" + MAX_LENGTH + " characters max) or with forbidden characters");
	}

	private CommandValidator() {
	}

	/**
	 * @return la commande nettoyée (sans « # » de début, sans espaces autour),
	 * ou {@code null} si elle est refusée
	 */
	public static String normalize(String raw) {
		if (raw == null) {
			return null;
		}
		String command = raw.strip();
		if (command.startsWith("#")) {
			command = command.substring(1).strip();
		}
		if (command.isEmpty() || command.length() > MAX_LENGTH) {
			return null;
		}
		for (int i = 0; i < command.length(); i++) {
			// Pas de retour à la ligne ni de caractère de contrôle : une seule commande à la fois.
			if (Character.isISOControl(command.charAt(i))) {
				return null;
			}
		}
		return command;
	}
}
