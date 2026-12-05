package fr.capitaine_max.baritoneweb;

import java.util.List;

/**
 * Réglages Baritone Oui/Non proposés par la page web et le menu en jeu.
 * Sans dépendance au jeu : la correspondance avec Baritone est faite dans {@link BaritoneBridge}.
 */
public final class ToggleSettings {
	/**
	 * Un réglage : nom, libellé français (page web), libellé court (boutons du menu en jeu),
	 * origine ({@code baritone} = réglage de Baritone, sinon réglage du mod) et groupe (intertitre de la page).
	 */
	public record Entry(String key, String label, String shortLabel, boolean baritone, String group) {
	}

	public static final String MOVE = "Déplacements";
	public static final String MINE = "Minage et outils";
	public static final String FARM = "Farm";
	public static final String DISPLAY = "Affichage et divers";
	public static final String SURVIVAL = "Survie";
	public static final String ACCESS = "Accès";

	public static final List<Entry> ALL = List.of(
			new Entry("allowBreak", "Casser des blocs", "Casser blocs", true, MOVE),
			new Entry("allowPlace", "Poser des blocs", "Poser blocs", true, MOVE),
			new Entry("allowSprint", "Sprinter", "Sprinter", true, MOVE),
			new Entry("allowParkour", "Parkour (sauts entre blocs)", "Parkour", true, MOVE),
			new Entry("avoidance", "Contourner les monstres sur le trajet", "Contourner", true, MOVE),
			new Entry("allowWaterBucketFall", "Seau d'eau pendant une chute", "Seau d'eau", true, MOVE),
			new Entry("allowDiagonalAscend", "Monter en diagonale", "Monter diago.", true, MOVE),
			new Entry("allowDiagonalDescend", "Descendre en diagonale (un peu risqué)", "Descendre diago.", true, MOVE),
			new Entry("sprintInWater", "Sprinter dans l'eau", "Sprint eau", true, MOVE),
			new Entry("legitMine", "Minage légitime (ne voit pas à travers les murs)", "Minage légitime", true, MINE),
			new Entry("allowDownward", "Creuser sous ses pieds", "Creuser dessous", true, MINE),
			new Entry("mineScanDroppedItems", "Ramasser les objets minés", "Ramasser objets", true, MINE),
			new Entry("autoTool", "Prendre le bon outil", "Bon outil", true, MINE),
			new Entry("allowInventory", "Ranger des objets de l'inventaire dans la barre", "Utiliser inventaire", true, MINE),
			new Entry("replantCrops", "Replanter les cultures", "Replanter", true, FARM),
			new Entry("replantNetherWart", "Replanter les verrues du Nether", "Replanter verrues", true, FARM),
			new Entry("renderPath", "Afficher le chemin", "Afficher chemin", true, DISPLAY),
			new Entry("renderGoal", "Afficher l'objectif", "Afficher objectif", true, DISPLAY),
			new Entry("freeLook", "Caméra libre (tu regardes où tu veux pendant qu'il avance)", "Caméra libre", true, DISPLAY),
			new Entry("disconnectOnArrival", "Se déconnecter du serveur à l'arrivée", "Déco à l'arrivée", true, DISPLAY),
			new Entry("censorCoordinates", "Cacher les coordonnées dans le chat", "Cacher coords", true, DISPLAY),
			new Entry("defend", "Se défendre (monstres et créatures qui l'attaquent)", "Se défendre", false, SURVIVAL),
			new Entry("autoEat", "Manger tout seul (faim à 7 cuisses ou moins)", "Manger seul", false, SURVIVAL),
			new Entry("keepToken", "Garder le même code d'accès (pour l'icône sur l'écran d'accueil)", "Garder le code", false, ACCESS));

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
