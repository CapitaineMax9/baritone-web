package fr.capitaine_max.baritoneweb;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Code d'accès (jeton) exigé sur toutes les routes /api/...
 * 32 caractères aléatoires (SecureRandom), recréé à chaque lancement du jeu
 * ou avec le bouton « Nouveau code ».
 */
public final class AccessToken {
	public static final int LENGTH = 32;
	private static final char[] ALPHABET =
			"ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789".toCharArray();
	private static final SecureRandom RANDOM = new SecureRandom();

	private volatile String value;

	/** Crée un code aléatoire. */
	public AccessToken() {
		this.value = generate();
	}

	/** Code fixe (tests). */
	AccessToken(String value) {
		this.value = value;
	}

	public String value() {
		return value;
	}

	/** Remplace le code : l'ancien ne marche plus. */
	public String regenerate() {
		value = generate();
		return value;
	}

	/** Comparaison en temps constant (ne révèle pas combien de caractères sont justes). */
	public boolean matches(String candidate) {
		if (candidate == null) {
			return false;
		}
		return MessageDigest.isEqual(
				value.getBytes(StandardCharsets.UTF_8),
				candidate.getBytes(StandardCharsets.UTF_8));
	}

	private static String generate() {
		// Alphabet sans caractères ambigus (0/O, 1/l/I) : plus facile à recopier à la main.
		char[] chars = new char[LENGTH];
		for (int i = 0; i < LENGTH; i++) {
			chars[i] = ALPHABET[RANDOM.nextInt(ALPHABET.length)];
		}
		return new String(chars);
	}
}
