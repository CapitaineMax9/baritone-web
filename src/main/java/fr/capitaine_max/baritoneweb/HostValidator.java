package fr.capitaine_max.baritoneweb;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Vérifie l'en-tête Host : seulement 127.0.0.1, localhost ou une IP locale du PC.
 * Protège contre le « DNS rebinding » (un site web qui ferait parler le navigateur au mod).
 */
public final class HostValidator {
	private static final Logger LOGGER = LoggerFactory.getLogger("baritoneweb");
	private static final long REFRESH_MILLIS = 10_000;

	private final Supplier<Set<String>> localAddresses;
	private volatile Set<String> cached = Set.of();
	private volatile long cachedAt = 0;

	/** Utilise les adresses IPv4 réelles des cartes réseau du PC. */
	public HostValidator() {
		this(HostValidator::readLocalIpv4Addresses);
	}

	/** Adresses locales injectables (tests). */
	HostValidator(Supplier<Set<String>> localAddresses) {
		this.localAddresses = localAddresses;
	}

	/** @param hostHeader valeur de l'en-tête Host (ex. « 127.0.0.1:8765 »), peut être {@code null} */
	public boolean isAllowed(String hostHeader) {
		if (hostHeader == null) {
			return false;
		}
		String host = stripPort(hostHeader.strip().toLowerCase(Locale.ROOT));
		if (host == null) {
			return false;
		}
		if (host.equals("127.0.0.1") || host.equals("localhost")) {
			return true;
		}
		// Seulement une adresse IPv4 écrite en chiffres (jamais un nom de domaine)
		if (!host.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
			return false;
		}
		long now = System.currentTimeMillis();
		if (cached.contains(host)) {
			return true;
		}
		// L'IP a pu changer (Wi-Fi) : on relit les cartes réseau, au plus toutes les 10 s
		if (now - cachedAt > REFRESH_MILLIS) {
			cached = Set.copyOf(localAddresses.get());
			cachedAt = now;
		}
		return cached.contains(host);
	}

	/** « hôte:port » -> « hôte » ; {@code null} si le format est invalide. */
	static String stripPort(String hostAndPort) {
		if (hostAndPort.isEmpty()) {
			return null;
		}
		int colon = hostAndPort.lastIndexOf(':');
		if (colon < 0) {
			return hostAndPort;
		}
		String port = hostAndPort.substring(colon + 1);
		if (!port.matches("\\d{1,5}")) {
			return null;
		}
		String host = hostAndPort.substring(0, colon);
		return host.isEmpty() || host.contains(":") ? null : host;
	}

	/** Adresses IPv4 des cartes réseau actives (hors boucle locale). */
	public static Set<String> readLocalIpv4Addresses() {
		Set<String> result = new HashSet<>();
		try {
			for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
				if (!nif.isUp() || nif.isLoopback()) {
					continue;
				}
				for (InetAddress address : Collections.list(nif.getInetAddresses())) {
					if (address instanceof Inet4Address) {
						result.add(address.getHostAddress());
					}
				}
			}
		} catch (SocketException e) {
			LOGGER.warn("Baritone Web : impossible de lire les adresses réseau", e);
		}
		return result;
	}
}
