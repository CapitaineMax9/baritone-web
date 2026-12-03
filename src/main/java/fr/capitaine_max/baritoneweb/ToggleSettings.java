package fr.capitaine_max.baritoneweb;

import java.util.List;

/**
 * Réglages Baritone Oui/Non proposés par la page web et le menu en jeu.
 * Sans dépendance au jeu : la correspondance avec Baritone est faite dans {@link BaritoneBridge}.
 */
public final class ToggleSettings {
	/** Un réglage : nom Baritone, libellé français (page web) et libellé court (boutons du menu en jeu). */
	public record Entry(String key, String label, String shortLabel) {
	}

	public static final List<Entry> ALL = List.of(
			new Entry("allowBreak", "Casser des blocs", "Casser des blocs"),
			new Entry("allowPlace", "Poser des blocs", "Poser des blocs"),
			new Entry("legitMine", "Minage légitime (ne voit pas à travers les murs)", "Minage légitime"),
			new Entry("allowSprint", "Sprinter", "Sprinter"),
			new Entry("allowParkour", "Parkour (sauts entre blocs)", "Parkour"));

	private ToggleSettings() {
	}

	public static boolean isKnown(String key) {
		for (Entry entry : ALL) {
			if (entry.key().equals(key)) {
				return true;
			}
		}
		return false;
	}
}
