package fr.capitaine_max.baritoneweb;

import fr.capitaine_max.baritoneweb.CommandBuilder.FollowMode;
import fr.capitaine_max.baritoneweb.CommandBuilder.GotoMode;
import fr.capitaine_max.baritoneweb.CommandBuilder.Ore;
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

	/** Les minerais du menu et ceux de la page doivent être les mêmes, dans le même ordre. */
	@Test
	void memesMineraisQueLaPage() throws Exception {
		String page;
		try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
			assertNotNull(in);
			page = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		int debut = page.indexOf("const MINERAIS = [");
		String bloc = page.substring(debut, page.indexOf("];", debut));
		List<String> dansLaPage = new ArrayList<>();
		Matcher m = Pattern.compile("nom: \"([^\"]+)\", ids: \"([^\"]+)\"").matcher(bloc);
		while (m.find()) {
			dansLaPage.add(m.group(1) + "=" + m.group(2));
		}
		List<String> attendus = Arrays.stream(Ore.values()).map(o -> o.label + "=" + o.ids).toList();
		assertEquals(attendus, dansLaPage);
	}
}
