package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CommandValidatorTest {
	@Test
	void commandeNormale() {
		assertEquals("mine 64 diamond_ore", CommandValidator.normalize("mine 64 diamond_ore"));
	}

	@Test
	void retireLeDieseEtLesEspaces() {
		assertEquals("goto 10 64 -20", CommandValidator.normalize("  #goto 10 64 -20 "));
		assertEquals("stop", CommandValidator.normalize("# stop"));
	}

	@Test
	void refuseLesCommandesVides() {
		assertNull(CommandValidator.normalize(null));
		assertNull(CommandValidator.normalize(""));
		assertNull(CommandValidator.normalize("   "));
		assertNull(CommandValidator.normalize("#"));
	}

	@Test
	void refuseLesRetoursALaLigne() {
		assertNull(CommandValidator.normalize("mine diamond_ore\nstop"));
		assertNull(CommandValidator.normalize("goto\t1 2 3"));
	}

	@Test
	void refuseLesCommandesTropLongues() {
		assertEquals(256, CommandValidator.normalize("a".repeat(256)).length());
		assertNull(CommandValidator.normalize("a".repeat(257)));
	}
}
