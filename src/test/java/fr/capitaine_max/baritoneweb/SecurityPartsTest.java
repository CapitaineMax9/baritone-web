package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests des briques de sécurité, sans serveur. */
class SecurityPartsTest {
	@Test
	void jetonDe32CaracteresAleatoires() {
		Set<String> vus = new HashSet<>();
		for (int i = 0; i < 100; i++) {
			String t = new AccessToken().value();
			assertEquals(32, t.length());
			assertTrue(t.matches("[A-Za-z0-9]{32}"));
			vus.add(t);
		}
		assertEquals(100, vus.size());
	}

	@Test
	void nouveauCodeRemplaceLAncien() {
		AccessToken token = new AccessToken();
		String ancien = token.value();
		String nouveau = token.regenerate();
		assertNotEquals(ancien, nouveau);
		assertFalse(token.matches(ancien));
		assertTrue(token.matches(nouveau));
		assertFalse(token.matches(null));
		assertFalse(token.matches(nouveau.substring(1)));
	}

	@Test
	void limiteurParAdresse() {
		AtomicLong now = new AtomicLong(0);
		AttemptLimiter limiter = new AttemptLimiter(now::get);
		for (int i = 0; i < 9; i++) {
			assertFalse(limiter.recordFailure("1.1.1.1"));
		}
		assertTrue(limiter.recordFailure("1.1.1.1"));
		assertTrue(limiter.isBlocked("1.1.1.1"));
		// Une autre adresse n'est pas touchée
		assertFalse(limiter.isBlocked("2.2.2.2"));
		now.set(AttemptLimiter.BLOCK_MILLIS);
		assertFalse(limiter.isBlocked("1.1.1.1"));
		// Après le blocage, le compteur repart de zéro
		assertFalse(limiter.recordFailure("1.1.1.1"));
	}

	@Test
	void hostSansPort() {
		assertEquals("127.0.0.1", HostValidator.stripPort("127.0.0.1:8765"));
		assertEquals("localhost", HostValidator.stripPort("localhost"));
		assertNull(HostValidator.stripPort("127.0.0.1:"));
		assertNull(HostValidator.stripPort(":8765"));
		assertNull(HostValidator.stripPort("[::1]:8765"));
		assertNull(HostValidator.stripPort(""));
	}

	@Test
	void hostAutorises() {
		HostValidator v = new HostValidator(() -> Set.of("10.0.0.5"));
		assertTrue(v.isAllowed("127.0.0.1:8765"));
		assertTrue(v.isAllowed("localhost:8765"));
		assertTrue(v.isAllowed("10.0.0.5:8765"));
		assertFalse(v.isAllowed(null));
		assertFalse(v.isAllowed("10.0.0.6:8765"));
		assertFalse(v.isAllowed("exemple.fr"));
		assertFalse(v.isAllowed("127.0.0.2"));
		assertFalse(v.isAllowed("0.0.0.0:8765"));
	}
}
