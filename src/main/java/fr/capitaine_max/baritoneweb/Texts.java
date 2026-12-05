package fr.capitaine_max.baritoneweb;

import java.util.Locale;

/**
 * Langue des textes du mod : français si Minecraft est en français, sinon anglais.
 * Chaque texte est écrit dans les deux langues là où il est utilisé : {@code Texts.tr("Bonjour", "Hello")}.
 * Sans dépendance au jeu : la langue est donnée par {@link BaritoneWebMod} à chaque tick.
 */
public final class Texts {
	private static volatile boolean english = false;

	private Texts() {
	}

	/** @param languageCode code de langue de Minecraft (ex. « fr_fr », « en_us », « de_de ») */
	public static void setGameLanguage(String languageCode) {
		english = languageCode == null || !languageCode.toLowerCase(Locale.ROOT).startsWith("fr");
	}

	public static boolean isEnglish() {
		return english;
	}

	/** « fr » ou « en » (donné à la page web dans /api/status). */
	public static String language() {
		return english ? "en" : "fr";
	}

	/** Le texte dans la langue du jeu. */
	public static String tr(String french, String english) {
		return Texts.english ? english : french;
	}
}
