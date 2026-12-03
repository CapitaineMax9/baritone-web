package fr.capitaine_max.baritoneweb;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Bloque une adresse IP pendant 1 minute après 10 codes d'accès faux.
 * Un code juste remet le compteur à zéro.
 */
public final class AttemptLimiter {
	public static final int MAX_FAILURES = 10;
	public static final long BLOCK_MILLIS = 60_000;
	/** Au-delà, on fait le ménage des vieilles entrées (mémoire bornée). */
	private static final int CLEANUP_THRESHOLD = 1000;

	private static final class Entry {
		int failures;
		long blockedUntil;
		long lastSeen;
	}

	private final Map<String, Entry> entries = new ConcurrentHashMap<>();
	private final LongSupplier clock;

	public AttemptLimiter() {
		this(System::currentTimeMillis);
	}

	/** Horloge injectable (tests). */
	AttemptLimiter(LongSupplier clock) {
		this.clock = clock;
	}

	/** L'adresse est-elle bloquée en ce moment ? */
	public boolean isBlocked(String ip) {
		Entry entry = entries.get(ip);
		if (entry == null) {
			return false;
		}
		synchronized (entry) {
			return entry.blockedUntil > clock.getAsLong();
		}
	}

	/**
	 * Enregistre un code faux.
	 * @return {@code true} si l'adresse vient d'être bloquée
	 */
	public boolean recordFailure(String ip) {
		long now = clock.getAsLong();
		if (entries.size() > CLEANUP_THRESHOLD) {
			cleanup(now);
		}
		Entry entry = entries.computeIfAbsent(ip, k -> new Entry());
		synchronized (entry) {
			entry.lastSeen = now;
			if (entry.blockedUntil > now) {
				return true;
			}
			entry.failures++;
			if (entry.failures >= MAX_FAILURES) {
				entry.failures = 0;
				entry.blockedUntil = now + BLOCK_MILLIS;
				return true;
			}
			return false;
		}
	}

	/** Code juste : on oublie les erreurs passées. */
	public void recordSuccess(String ip) {
		entries.remove(ip);
	}

	private void cleanup(long now) {
		for (Iterator<Map.Entry<String, Entry>> it = entries.entrySet().iterator(); it.hasNext(); ) {
			Entry entry = it.next().getValue();
			synchronized (entry) {
				if (entry.blockedUntil <= now && now - entry.lastSeen > BLOCK_MILLIS) {
					it.remove();
				}
			}
		}
	}
}
