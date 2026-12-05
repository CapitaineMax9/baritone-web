package fr.capitaine_max.baritoneweb;

import fr.capitaine_max.baritoneweb.CommandBuilder.FollowMode;
import fr.capitaine_max.baritoneweb.CommandBuilder.GotoMode;
import fr.capitaine_max.baritoneweb.CommandBuilder.Ore;
import fr.capitaine_max.baritoneweb.CommandBuilder.Wood;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mêmes commandes que la page web (voir test_page.js / constructeurs JS). */
class CommandBuilderTest {
	private static String ok(CommandBuilder.Result r) {
		assertEquals(null, r.error(), "erreur inattendue");
		return r.command();
	}

	private static String err(CommandBuilder.Result r) {
		assertFalse(r.isOk(), "commande inattendue : " + r.command());
		return r.error();
	}

	@Test
	void allerA() {
		assertEquals("goto 123 64 -251", ok(CommandBuilder.goTo(GotoMode.XYZ, "123", " 64 ", "-251", "")));
		assertEquals("goto ~ ~-10", ok(CommandBuilder.goTo(GotoMode.XZ, "~", "", "~-10", "")));
		assertEquals("goto 12", ok(CommandBuilder.goTo(GotoMode.Y, "", "12", "", "")));
		assertEquals("goto crafting_table", ok(CommandBuilder.goTo(GotoMode.BLOCK, "", "", "", "Crafting_Table")));
		assertEquals("Indique X, Y, Z", err(CommandBuilder.goTo(GotoMode.XYZ, "", "", "", "")));
		assertEquals("Z doit être un nombre entier ou ~", err(CommandBuilder.goTo(GotoMode.XYZ, "1", "2", "trois", "")));
		assertEquals("Nom de bloc invalide (lettres minuscules, chiffres, _ )", err(CommandBuilder.goTo(GotoMode.BLOCK, "", "", "", "a b")));
		err(CommandBuilder.goTo(GotoMode.XYZ, "1", "2", "123456789", ""));
	}

	@Test
	void miner() {
		assertEquals("mine 64 diamond_ore deepslate_diamond_ore iron_ore deepslate_iron_ore",
				ok(CommandBuilder.mine(Set.of(Ore.IRON, Ore.DIAMOND), "64")));
		assertEquals("mine ancient_debris", ok(CommandBuilder.mine(Set.of(Ore.ANCIENT_DEBRIS), "")));
		assertEquals("mine ancient_debris", ok(CommandBuilder.mine(Set.of(Ore.ANCIENT_DEBRIS), "0")));
		assertEquals("Coche au moins un minerai", err(CommandBuilder.mine(Set.of(), "")));
		assertEquals("La quantité doit être un nombre entier positif", err(CommandBuilder.mine(Set.of(Ore.COAL), "-3")));
	}

	@Test
	void surfaceElytresTunnel() {
		assertEquals("surface", ok(CommandBuilder.goTo(GotoMode.SURFACE, "", "", "", "")));
		CommandBuilder.Result vol = CommandBuilder.goTo(GotoMode.ELYTRA, "1000", "", "-2000", "");
		assertEquals(List.of("goal 1000 -2000", "elytra"), vol.commands());
		assertEquals("goal 1000 -2000 puis #elytra", vol.command());
		assertEquals("Indique X et Z de la destination", err(CommandBuilder.goTo(GotoMode.ELYTRA, "10", "", "", "")));

		assertEquals("tunnel", ok(CommandBuilder.tunnel("", "", "")));
		assertEquals("tunnel 3 3 50", ok(CommandBuilder.tunnel("3", " 3", "50 ")));
		assertEquals("Indique hauteur, largeur et longueur, ou aucune des trois", err(CommandBuilder.tunnel("3", "", "")));
		assertEquals("Hauteur 2 à 64, largeur 1 à 32, longueur 1 à 1000", err(CommandBuilder.tunnel("1", "1", "10")));
		err(CommandBuilder.tunnel("3", "x", "10"));
	}

	@Test
	void commandeLibre() {
		assertEquals("tunnel", ok(CommandBuilder.free("  #tunnel ")));
		assertEquals("wp goto maison", ok(CommandBuilder.free("wp goto maison")));
		assertEquals("Tape une commande Baritone (ex. mine diamond_ore)", err(CommandBuilder.free(" # ")));
		assertEquals(CommandValidator.invalidMessage(), err(CommandBuilder.free("mine\nstop")));
	}

	@Test
	void historique() {
		CommandHistory h = new CommandHistory();
		h.add("mine diamond_ore");
		h.add("goto 1 2 3");
		h.add("mine diamond_ore"); // remonte en tête, sans doublon
		assertEquals(List.of("mine diamond_ore", "goto 1 2 3"), h.list());
		for (int i = 0; i < 30; i++) {
			h.add("goto " + i);
		}
		assertEquals(CommandHistory.MAX, h.list().size());
		assertEquals("goto 29", h.list().get(0));
		assertTrue(h.toJson().startsWith("{\"commandes\":[\"goto 29\""));
	}

	@Test
	void bucheron() {
		assertEquals("mine 32 oak_log birch_log", ok(CommandBuilder.chop(Set.of(Wood.BIRCH, Wood.OAK), "32")));
		assertEquals("mine crimson_stem", ok(CommandBuilder.chop(Set.of(Wood.CRIMSON), "")));
		assertEquals("Coche au moins un bois", err(CommandBuilder.chop(Set.of(), "")));
		assertEquals("La quantité doit être un nombre entier positif", err(CommandBuilder.chop(Set.of(Wood.OAK), "beaucoup")));
	}

	@Test
	void farmSuivreExplorerConstruire() {
		assertEquals("farm", ok(CommandBuilder.farm("")));
		assertEquals("farm 30", ok(CommandBuilder.farm("30")));
		err(CommandBuilder.farm("trente"));

		assertEquals("follow player Steve Alex", ok(CommandBuilder.follow(FollowMode.PLAYER, " Steve  Alex ", "")));
		assertEquals("follow players", ok(CommandBuilder.follow(FollowMode.PLAYERS, "", "")));
		assertEquals("follow entity cow pig", ok(CommandBuilder.follow(FollowMode.ENTITY, "", "Cow pig")));
		assertEquals("follow entities", ok(CommandBuilder.follow(FollowMode.ENTITIES, "", "")));
		err(CommandBuilder.follow(FollowMode.PLAYER, "nom-avec-tiret", ""));
		err(CommandBuilder.follow(FollowMode.PLAYER, "", ""));

		assertEquals("explore", ok(CommandBuilder.explore("", "")));
		assertEquals("explore 10 -20", ok(CommandBuilder.explore("10", "-20")));
		assertEquals("Indique X et Z, ou aucun des deux", err(CommandBuilder.explore("10", "")));

		assertEquals("build maison", ok(CommandBuilder.build("maison", "", "", "")));
		assertEquals("build maison 1 2 3", ok(CommandBuilder.build("maison", "1", "2", "3")));
		assertEquals("Indique X, Y et Z, ou aucun des trois", err(CommandBuilder.build("maison", "1", "", "")));
		assertEquals("Nom de fichier sans espace (100 caractères max)", err(CommandBuilder.build("ma maison", "", "", "")));
	}

	private static String page() throws Exception {
		try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
			assertNotNull(in);
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** Liste « nom=ids » d'un tableau JS de la page (MINERAIS, BOIS). */
	private static List<String> listeDeLaPage(String page, String constante) {
		int debut = page.indexOf("const " + constante + " = [");
		assertTrue(debut >= 0, constante + " absent de la page");
		String bloc = page.substring(debut, page.indexOf("];", debut));
		List<String> dansLaPage = new ArrayList<>();
		Matcher m = Pattern.compile("nom: \"([^\"]+)\", en: \"([^\"]+)\", ids: \"([^\"]+)\"").matcher(bloc);
		while (m.find()) {
			dansLaPage.add(m.group(1) + "/" + m.group(2) + "=" + m.group(3));
		}
		return dansLaPage;
	}

	/** Les bois du menu et ceux de la page doivent être les mêmes, dans le même ordre. */
	@Test
	void memesBoisQueLaPage() throws Exception {
		List<String> attendus = Arrays.stream(Wood.values()).map(w -> w.fr + "/" + w.en + "=" + w.ids).toList();
		assertEquals(attendus, listeDeLaPage(page(), "BOIS"));
	}

	/** Les minerais du menu et ceux de la page doivent être les mêmes, dans le même ordre. */
	@Test
	void memesMineraisQueLaPage() throws Exception {
		String page = page();
		int debut = page.indexOf("const MINERAIS = [");
		String bloc = page.substring(debut, page.indexOf("];", debut));
		List<String> dansLaPage = new ArrayList<>();
		Matcher m = Pattern.compile("nom: \"([^\"]+)\", en: \"([^\"]+)\", ids: \"([^\"]+)\"").matcher(bloc);
		while (m.find()) {
			dansLaPage.add(m.group(1) + "/" + m.group(2) + "=" + m.group(3));
		}
		List<String> attendus = Arrays.stream(Ore.values()).map(o -> o.fr + "/" + o.en + "=" + o.ids).toList();
		assertEquals(attendus, dansLaPage);
	}
}
