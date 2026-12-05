package fr.capitaine_max.baritoneweb;

import java.util.List;

/**
 * Réglages Baritone Oui/Non proposés par la page web et le menu en jeu.
 * Sans dépendance au jeu : la correspondance avec Baritone est faite dans {@link BaritoneBridge}.
 */
public final class ToggleSettings {
	/**
	 * Un réglage : nom, libellé français (page web), libellé court (boutons du menu en jeu)
	 * et origine ({@code baritone} = réglage de Baritone, sinon réglage du mod).
	 */
	public record Entry(String key, String label, String shortLabel, boolean baritone) {
	}

	public static final List<Entry> ALL = List.of(
			new Entry("allowBreak", "Casser des blocs", "Casser blocs", true),
			new Entry("allowPlace", "Poser des blocs", "Poser blocs", true),
			new Entry("legitMine", "Minage légitime (ne voit pas à travers les murs)", "Minage légitime", true),
			new Entry("allowSprint", "Sprinter", "Sprinter", true),
			new Entry("allowParkour", "Parkour (sauts entre blocs)", "Parkour", true),
			new Entry("avoidance", "Contourner les monstres sur le trajet", "Contourner", true),
			new Entry("defend", "Se défendre (monstres et créatures qui l'attaquent)", "Se défendre", false),
			new Entry("autoEat", "Manger tout seul (faim à 7 cuisses ou moins)", "Manger seul", false),
			new Entry("keepToken", "Garder le même code d'accès (pour l'icône sur l'écran d'accueil)", "Garder le code", false));

	private ToggleSettings() {
	}

	public static Entry find(String key) {
		for (Entry entry : ALL) {
			if (entry.key().equals(key)) {
				return entry;
			}
		}
		return null;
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
