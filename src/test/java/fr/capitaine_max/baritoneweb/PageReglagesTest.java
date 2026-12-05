package fr.capitaine_max.baritoneweb;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** La liste des réglages de la page web doit rester identique à ToggleSettings. */
class PageReglagesTest {
	@Test
	void memesReglagesQueToggleSettings() throws Exception {
		String page;
		try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
			assertNotNull(in, "web/index.html absent");
			page = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		int debut = page.indexOf("const REGLAGES = [");
		int fin = page.indexOf("];", debut);
		String bloc = page.substring(debut, fin);

		List<String> dansLaPage = new ArrayList<>();
		Matcher m = Pattern.compile("\\[\"(\\w+)\", \"([^\"]+)\", \"([^\"]+)\", \"([^\"]+)\", \"([^\"]+)\"]").matcher(bloc);
		while (m.find()) {
			dansLaPage.add(m.group(1) + "=" + m.group(2) + " [" + m.group(3) + "] / " + m.group(4) + " [" + m.group(5) + "]");
		}
		List<String> attendus = ToggleSettings.ALL.stream().map(e -> e.key() + "=" + e.label() + " [" + e.group() + "] / " + e.labelEn() + " [" + ToggleSettings.groupEnglish(e.group()) + "]").toList();
		assertEquals(attendus, dansLaPage);
	}
}
