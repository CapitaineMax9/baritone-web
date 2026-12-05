package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModConfigTest {
	@TempDir
	Path dossier;

	private Path fichier() {
		return dossier.resolve("config").resolve("baritoneweb.json");
	}

	@Test
	void parDefautCodeNonGarde() {
		ModConfig config = new ModConfig(fichier()).load();
		assertFalse(config.keepToken());
		assertNull(config.token());
	}

	@Test
	void codeGardeDUnLancementALAutre() throws Exception {
		String code = new AccessToken().value();
		new ModConfig(fichier()).load().setKeepToken(true, code);
		ModConfig relu = new ModConfig(fichier()).load();
		assertTrue(relu.keepToken());
		assertEquals(code, relu.token());
		assertEquals(code, AccessToken.fromSaved(relu.token()).value());

		// Nouveau code : enregistré aussi
		String nouveau = new AccessToken().value();
		relu.tokenChanged(nouveau);
		assertEquals(nouveau, new ModConfig(fichier()).load().token());
	}

	@Test
	void desactiverEffaceLeCode() throws Exception {
		ModConfig config = new ModConfig(fichier()).load();
		config.setKeepToken(true, new AccessToken().value());
		config.setKeepToken(false, "ignoré");
		String contenu = Files.readString(fichier(), StandardCharsets.UTF_8);
		assertFalse(contenu.contains("code\""), contenu);
		assertNull(new ModConfig(fichier()).load().token());
		// Option coupée : un nouveau code n'est pas écrit
		config.tokenChanged(new AccessToken().value());
		assertFalse(Files.readString(fichier(), StandardCharsets.UTF_8).contains("\"code\""));
	}

	@Test
	void fichierAbimeOuCodeInvalide() throws Exception {
		Files.createDirectories(fichier().getParent());
		Files.writeString(fichier(), "{pas du json");
		assertFalse(new ModConfig(fichier()).load().keepToken());
		Files.writeString(fichier(), "{\"garderCode\":true,\"code\":\"trop-court\"}");
		ModConfig config = new ModConfig(fichier()).load();
		assertTrue(config.keepToken());
		assertNull(config.token()); // invalide : un nouveau code sera créé
		assertNotEquals("trop-court", AccessToken.fromSaved(config.token()).value());
	}

	@Test
	void validiteDuCode() {
		assertTrue(AccessToken.isValid(new AccessToken().value()));
		assertFalse(AccessToken.isValid("abc"));
		assertFalse(AccessToken.isValid("a".repeat(31) + "!"));
		assertFalse(AccessToken.isValid(null));
	}
}
