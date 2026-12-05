package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Langue des textes : français si le jeu est en français, sinon anglais. */
class TextsTest {
	@AfterEach
	void remettreLeFrancais() {
		Texts.setGameLanguage("fr_fr");
	}

	@Test
	void langueDuJeu() {
		Texts.setGameLanguage("fr_ca");
		assertFalse(Texts.isEnglish());
		assertEquals("fr", Texts.language());
		Texts.setGameLanguage("en_us");
		assertTrue(Texts.isEnglish());
		Texts.setGameLanguage("de_de"); // autre langue : anglais
		assertEquals("en", Texts.language());
		assertEquals("Hello", Texts.tr("Bonjour", "Hello"));
	}

	@Test
	void messagesEnAnglais() {
		Texts.setGameLanguage("en_us");
		assertEquals("Tick at least one ore", CommandBuilder.mine(Set.of(), "").error());
		assertEquals("goal 1 2 then #elytra", CommandBuilder.goTo(CommandBuilder.GotoMode.ELYTRA, "1", "", "2", "").command());
		assertEquals("Diamond", CommandBuilder.Ore.DIAMOND.label());
		assertEquals("Death", new Waypoints.Info("death", Waypoints.Type.MORT, 0, 0, 0, 1).displayName());
		assertEquals("Break blocks", ToggleSettings.find("allowBreak").displayLabel());
		assertEquals("Movement", ToggleSettings.find("allowBreak").displayGroup());
		assertEquals("Minecraft not connected (no world loaded)", ActionResult.notConnected().message());
		assertTrue(CommandValidator.invalidMessage().startsWith("Empty command"));
	}
}
