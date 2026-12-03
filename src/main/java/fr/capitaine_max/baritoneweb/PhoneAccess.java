package fr.capitaine_max.baritoneweb;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Outils de l'accès téléphone, sans dépendance au jeu (testables) :
 * choix de l'adresse Wi-Fi du PC et adresse de la page pour le QR code.
 */
public final class PhoneAccess {
	private PhoneAccess() {
	}

	/**
	 * Adresses utilisables par un téléphone sur le même réseau, la plus probable d'abord
	 * (box internet en 192.168.x.x, puis 10.x.x.x, puis 172.16 à 172.31.x.x, puis le reste).
	 * Les adresses automatiques 169.254.x.x (pas de vrai réseau) sont écartées.
	 */
	public static List<String> lanAddresses(Collection<String> ipv4) {
		List<String> result = new ArrayList<>();
		for (String ip : ipv4) {
			if (!ip.startsWith("169.254.") && !ip.startsWith("127.") && !ip.equals("0.0.0.0")) {
				result.add(ip);
			}
		}
		result.sort(Comparator.comparingInt(PhoneAccess::rank).thenComparing(Comparator.naturalOrder()));
		return result;
	}

	static int rank(String ip) {
		if (ip.startsWith("192.168.")) {
			return 0;
		}
		if (ip.startsWith("10.")) {
			return 1;
		}
		if (ip.startsWith("172.")) {
			String[] parts = ip.split("\\.");
			try {
				int second = Integer.parseInt(parts[1]);
				if (second >= 16 && second <= 31) {
					return 2;
				}
			} catch (RuntimeException ignored) {
				// adresse mal formée : en dernier
			}
		}
		return 3;
	}

	/** Adresse de la page avec le code d'accès, ex. http://192.168.1.20:8765/?t=... */
	public static String url(String host, int port, String token) {
		return "http://" + host + ":" + port + "/?t=" + token;
	}
}
