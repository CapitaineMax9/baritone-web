package fr.capitaine_max.baritoneweb;

import java.util.List;

/**
 * Réglages Baritone Oui/Non proposés par la page web et le menu en jeu.
 * Sans dépendance au jeu : la correspondance avec Baritone est faite dans {@link BaritoneBridge}.
 */
public final class ToggleSettings {
	/**
	 * Un réglage : nom, libellé français (page web), libellé court (boutons du menu en jeu), les mêmes en anglais,
	 * origine ({@code baritone} = réglage de Baritone, sinon réglage du mod) et groupe (intertitre de la page).
	 */
	public record Entry(String key, String label, String shortLabel, String labelEn, String shortLabelEn,
						boolean baritone, String group) {
		/** Libellé dans la langue du jeu. */
		public String displayLabel() {
			return Texts.tr(label, labelEn);
		}

		/** Libellé court (menu en jeu) dans la langue du jeu. */
		public String displayShortLabel() {
			return Texts.tr(shortLabel, shortLabelEn);
		}

		/** Groupe dans la langue du jeu. */
		public String displayGroup() {
			return groupLabel(group);
		}
	}

	public static final String MOVE = "Déplacements";
	public static final String MINE = "Minage et outils";
	public static final String FARM = "Farm";
	public static final String DISPLAY = "Affichage et divers";
	public static final String SURVIVAL = "Survie";
	public static final String ACCESS = "Accès";

	/** Nom d'un groupe dans la langue du jeu. */
	public static String groupLabel(String group) {
		return Texts.tr(group, groupEnglish(group));
	}

	/** Nom anglais d'un groupe. */
	public static String groupEnglish(String group) {
		return switch (group) {
			case MOVE -> "Movement";
			case MINE -> "Mining and tools";
			case FARM -> "Farm";
			case DISPLAY -> "Display and misc";
			case SURVIVAL -> "Survival";
			case ACCESS -> "Access";
			default -> group;
		};
	}

	public static final List<Entry> ALL = List.of(
			new Entry("allowBreak", "Casser des blocs", "Casser blocs", "Break blocks", "Break blocks", true, MOVE),
			new Entry("allowPlace", "Poser des blocs", "Poser blocs", "Place blocks", "Place blocks", true, MOVE),
			new Entry("allowSprint", "Sprinter", "Sprinter", "Sprint", "Sprint", true, MOVE),
			new Entry("allowParkour", "Parkour (sauts entre blocs)", "Parkour", "Parkour (jumps between blocks)", "Parkour", true, MOVE),
			new Entry("avoidance", "Contourner les monstres sur le trajet", "Contourner", "Avoid monsters on the way", "Avoid mobs", true, MOVE),
			new Entry("allowWaterBucketFall", "Seau d'eau pendant une chute", "Seau d'eau", "Water bucket when falling", "Water bucket", true, MOVE),
			new Entry("allowDiagonalAscend", "Monter en diagonale", "Monter diago.", "Go up diagonally", "Diag. up", true, MOVE),
			new Entry("allowDiagonalDescend", "Descendre en diagonale (un peu risqué)", "Descendre diago.", "Go down diagonally (a bit risky)", "Diag. down", true, MOVE),
			new Entry("sprintInWater", "Sprinter dans l'eau", "Sprint eau", "Sprint in water", "Water sprint", true, MOVE),
			new Entry("legitMine", "Minage légitime (ne voit pas à travers les murs)", "Minage légitime", "Legit mining (doesn't see through walls)", "Legit mining", true, MINE),
			new Entry("allowDownward", "Creuser sous ses pieds", "Creuser dessous", "Dig below its feet", "Dig down", true, MINE),
			new Entry("mineScanDroppedItems", "Ramasser les objets minés", "Ramasser objets", "Pick up mined items", "Pick up items", true, MINE),
			new Entry("autoTool", "Prendre le bon outil", "Bon outil", "Use the right tool", "Right tool", true, MINE),
			new Entry("allowInventory", "Ranger des objets de l'inventaire dans la barre", "Utiliser inventaire", "Move items from the inventory to the hotbar", "Use inventory", true, MINE),
			new Entry("replantCrops", "Replanter les cultures", "Replanter", "Replant crops", "Replant", true, FARM),
			new Entry("replantNetherWart", "Replanter les verrues du Nether", "Replanter verrues", "Replant Nether wart", "Replant wart", true, FARM),
			new Entry("renderPath", "Afficher le chemin", "Afficher chemin", "Show the path", "Show path", true, DISPLAY),
			new Entry("renderGoal", "Afficher l'objectif", "Afficher objectif", "Show the goal", "Show goal", true, DISPLAY),
			new Entry("freeLook", "Caméra libre (tu regardes où tu veux pendant qu'il avance)", "Caméra libre", "Free look (look anywhere while it walks)", "Free look", true, DISPLAY),
			new Entry("disconnectOnArrival", "Se déconnecter du serveur à l'arrivée", "Déco à l'arrivée", "Disconnect from the server on arrival", "Quit on arrival", true, DISPLAY),
			new Entry("censorCoordinates", "Cacher les coordonnées dans le chat", "Cacher coords", "Hide coordinates in the chat", "Hide coords", true, DISPLAY),
			new Entry("defend", "Se défendre (monstres et créatures qui l'attaquent)", "Se défendre", "Defend itself (monsters and creatures attacking it)", "Defend", false, SURVIVAL),
			new Entry("autoEat", "Manger tout seul (faim à 7 cuisses ou moins)", "Manger seul", "Eat by itself (hunger at 7 drumsticks or less)", "Auto eat", false, SURVIVAL),
			new Entry("keepToken", "Garder le même code d'accès (pour l'icône sur l'écran d'accueil)", "Garder le code", "Keep the same access code (for the home screen icon)", "Keep code", false, ACCESS));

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
