package fr.capitaine_max.baritoneweb;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Construit les commandes Baritone à partir des champs du menu en jeu.
 * Mêmes règles et mêmes messages que la page web (constructeurs JS de index.html).
 * Sans dépendance au jeu : testable.
 */
public final class CommandBuilder {
	private static final Pattern COORD = Pattern.compile("~(-?\\d+)?|-?\\d{1,8}");
	private static final Pattern POSITIVE_INT = Pattern.compile("\\d{1,6}");
	private static final Pattern NAME = Pattern.compile("[a-z0-9_.\\-]+(:[a-z0-9_./\\-]+)?");
	private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{1,16}");

	private CommandBuilder() {
	}

	/**
	 * Commande(s) prête(s) à envoyer dans l'ordre ({@code commands}) ou explication de l'erreur ({@code error}).
	 */
	public record Result(List<String> commands, String error) {
		static Result ok(String... commands) {
			return new Result(List.of(commands), null);
		}

		static Result error(String error) {
			return new Result(List.of(), error);
		}

		public boolean isOk() {
			return error == null && !commands.isEmpty();
		}

		/** Texte affiché : « goto 1 2 3 », ou « goal 1 2 puis #elytra » pour plusieurs commandes. */
		public String command() {
			return isOk() ? String.join(Texts.tr(" puis #", " then #"), commands) : null;
		}
	}

	public enum GotoMode {
		XYZ("X Y Z", "X Y Z"), XZ("X Z", "X Z"), Y("Hauteur Y", "Height Y"), BLOCK("Un bloc", "A block"),
		SURFACE("Surface", "Surface"), ELYTRA("Élytres", "Elytra");

		public final String fr;
		public final String en;

		GotoMode(String fr, String en) {
			this.fr = fr;
			this.en = en;
		}

		public String label() {
			return Texts.tr(fr, en);
		}
	}

	public enum ExploreMode {
		EXPLORE("Explorer", "Explore"), TUNNEL("Tunnel", "Tunnel");

		public final String fr;
		public final String en;

		ExploreMode(String fr, String en) {
			this.fr = fr;
			this.en = en;
		}

		public String label() {
			return Texts.tr(fr, en);
		}
	}

	public enum FollowMode {
		PLAYER("Un joueur", "A player"), PLAYERS("Tous les joueurs", "All players"),
		ENTITY("Une entité", "An entity"), ENTITIES("Toutes les entités", "All entities");

		public final String fr;
		public final String en;

		FollowMode(String fr, String en) {
			this.fr = fr;
			this.en = en;
		}

		public String label() {
			return Texts.tr(fr, en);
		}
	}

	/** Minerais proposés (même liste que MINERAIS dans index.html). */
	public enum Ore {
		DIAMOND("Diamant", "Diamond", "diamond_ore deepslate_diamond_ore", true),
		IRON("Fer", "Iron", "iron_ore deepslate_iron_ore", false),
		GOLD("Or", "Gold", "gold_ore deepslate_gold_ore", false),
		COAL("Charbon", "Coal", "coal_ore deepslate_coal_ore", false),
		COPPER("Cuivre", "Copper", "copper_ore deepslate_copper_ore", false),
		REDSTONE("Redstone", "Redstone", "redstone_ore deepslate_redstone_ore", false),
		LAPIS("Lapis-lazuli", "Lapis lazuli", "lapis_ore deepslate_lapis_ore", false),
		EMERALD("Émeraude", "Emerald", "emerald_ore deepslate_emerald_ore", false),
		QUARTZ("Quartz (Nether)", "Quartz (Nether)", "nether_quartz_ore", false),
		ANCIENT_DEBRIS("Débris antiques", "Ancient debris", "ancient_debris", false);

		public final String fr;
		public final String en;
		public final String ids;
		public final boolean checkedByDefault;

		Ore(String fr, String en, String ids, boolean checkedByDefault) {
			this.fr = fr;
			this.en = en;
			this.ids = ids;
			this.checkedByDefault = checkedByDefault;
		}

		public String label() {
			return Texts.tr(fr, en);
		}
	}

	/** Bois proposés dans l'onglet Bûcheron (même liste que BOIS dans index.html). */
	public enum Wood {
		OAK("Chêne", "Oak", "oak_log", true),
		BIRCH("Bouleau", "Birch", "birch_log", false),
		SPRUCE("Sapin", "Spruce", "spruce_log", false),
		JUNGLE("Jungle", "Jungle", "jungle_log", false),
		ACACIA("Acacia", "Acacia", "acacia_log", false),
		DARK_OAK("Chêne noir", "Dark oak", "dark_oak_log", false),
		MANGROVE("Palétuvier", "Mangrove", "mangrove_log", false),
		CHERRY("Cerisier", "Cherry", "cherry_log", false),
		PALE_OAK("Chêne pâle", "Pale oak", "pale_oak_log", false),
		POPLAR("Peuplier", "Poplar", "poplar_log", false),
		CRIMSON("Carmin", "Crimson", "crimson_stem", false),
		WARPED("Biscornu", "Warped", "warped_stem", false);

		public final String fr;
		public final String en;
		public final String ids;
		public final boolean checkedByDefault;

		Wood(String fr, String en, String ids, boolean checkedByDefault) {
			this.fr = fr;
			this.en = en;
			this.ids = ids;
			this.checkedByDefault = checkedByDefault;
		}

		public String label() {
			return Texts.tr(fr, en);
		}
	}

	static boolean isCoord(String v) {
		return COORD.matcher(v).matches();
	}

	private static List<String> words(String v) {
		String t = v.strip();
		return t.isEmpty() ? List.of() : Arrays.asList(t.split("\\s+"));
	}

	public static Result goTo(GotoMode mode, String x, String y, String z, String block) {
		if (mode == GotoMode.SURFACE) {
			return Result.ok("surface");
		}
		if (mode == GotoMode.ELYTRA) {
			String xs = x.strip(), zs = z.strip();
			if (xs.isEmpty() || zs.isEmpty()) {
				return Result.error(Texts.tr("Indique X et Z de la destination", "Enter the destination X and Z"));
			}
			if (!isCoord(xs) || !isCoord(zs)) {
				return Result.error(Texts.tr("X et Z doivent être des nombres entiers ou ~", "X and Z must be whole numbers or ~"));
			}
			// L'objectif d'abord, puis le vol (Baritone vole vers l'objectif en cours)
			return Result.ok("goal " + xs + " " + zs, "elytra");
		}
		if (mode == GotoMode.BLOCK) {
			String b = block.strip().toLowerCase(Locale.ROOT);
			if (b.isEmpty()) {
				return Result.error(Texts.tr("Indique un bloc (ex. crafting_table)", "Enter a block (e.g. crafting_table)"));
			}
			if (!NAME.matcher(b).matches()) {
				return Result.error(Texts.tr("Nom de bloc invalide (lettres minuscules, chiffres, _ )", "Invalid block name (lowercase letters, digits, _ )"));
			}
			return Result.ok("goto " + b);
		}
		String[] names = switch (mode) {
			case XYZ -> new String[]{"x", "y", "z"};
			case XZ -> new String[]{"x", "z"};
			default -> new String[]{"y"};
		};
		List<String> values = new ArrayList<>();
		for (String n : names) {
			String v = (switch (n) {
				case "x" -> x;
				case "y" -> y;
				default -> z;
			}).strip();
			if (v.isEmpty()) {
				return Result.error(Texts.tr("Indique ", "Enter ") + String.join(", ", Arrays.stream(names).map(s -> s.toUpperCase(Locale.ROOT)).toList()));
			}
			if (!isCoord(v)) {
				return Result.error(n.toUpperCase(Locale.ROOT) + Texts.tr(" doit être un nombre entier ou ~", " must be a whole number or ~"));
			}
			values.add(v);
		}
		return Result.ok("goto " + String.join(" ", values));
	}

	public static Result mine(Collection<Ore> ores, String quantity) {
		if (ores.isEmpty()) {
			return Result.error(Texts.tr("Coche au moins un minerai", "Tick at least one ore"));
		}
		String q = quantity.strip();
		if (!q.isEmpty() && !POSITIVE_INT.matcher(q).matches()) {
			return Result.error(Texts.tr("La quantité doit être un nombre entier positif", "The amount must be a positive whole number"));
		}
		List<String> ids = new ArrayList<>();
		for (Ore ore : Ore.values()) { // ordre fixe, comme sur la page
			if (ores.contains(ore)) {
				ids.add(ore.ids);
			}
		}
		return Result.ok("mine " + (!q.isEmpty() && !q.equals("0") ? q + " " : "") + String.join(" ", ids));
	}

	/** Bûcheron : Baritone « mine » les troncs choisis (il coupe les arbres). */
	public static Result chop(Collection<Wood> woods, String quantity) {
		if (woods.isEmpty()) {
			return Result.error(Texts.tr("Coche au moins un bois", "Tick at least one wood"));
		}
		String q = quantity.strip();
		if (!q.isEmpty() && !POSITIVE_INT.matcher(q).matches()) {
			return Result.error(Texts.tr("La quantité doit être un nombre entier positif", "The amount must be a positive whole number"));
		}
		List<String> ids = new ArrayList<>();
		for (Wood wood : Wood.values()) { // ordre fixe, comme sur la page
			if (woods.contains(wood)) {
				ids.add(wood.ids);
			}
		}
		return Result.ok("mine " + (!q.isEmpty() && !q.equals("0") ? q + " " : "") + String.join(" ", ids));
	}

	/** Commande libre : n'importe quelle commande Baritone, avec ou sans « # ». */
	public static Result free(String text) {
		if (text == null || text.strip().isEmpty() || text.strip().equals("#")) {
			return Result.error(Texts.tr("Tape une commande Baritone (ex. mine diamond_ore)", "Type a Baritone command (e.g. mine diamond_ore)"));
		}
		String command = CommandValidator.normalize(text);
		return command == null ? Result.error(CommandValidator.invalidMessage()) : Result.ok(command);
	}

	public static Result farm(String radius) {
		String r = radius.strip();
		if (!r.isEmpty() && !POSITIVE_INT.matcher(r).matches()) {
			return Result.error(Texts.tr("Le rayon doit être un nombre entier positif", "The radius must be a positive whole number"));
		}
		return Result.ok("farm" + (!r.isEmpty() && !r.equals("0") ? " " + r : ""));
	}

	public static Result follow(FollowMode mode, String players, String entities) {
		switch (mode) {
			case PLAYERS:
				return Result.ok("follow players");
			case ENTITIES:
				return Result.ok("follow entities");
			case PLAYER: {
				List<String> p = words(players);
				if (p.isEmpty()) {
					return Result.error(Texts.tr("Indique au moins un pseudo", "Enter at least one player name"));
				}
				if (!p.stream().allMatch(s -> PLAYER.matcher(s).matches())) {
					return Result.error(Texts.tr("Pseudo invalide (1 à 16 lettres, chiffres ou _)", "Invalid player name (1 to 16 letters, digits or _)"));
				}
				return Result.ok("follow player " + String.join(" ", p));
			}
			default: {
				List<String> e = words(entities.toLowerCase(Locale.ROOT));
				if (e.isEmpty()) {
					return Result.error(Texts.tr("Indique au moins un type d'entité (ex. cow)", "Enter at least one entity type (e.g. cow)"));
				}
				if (!e.stream().allMatch(s -> NAME.matcher(s).matches())) {
					return Result.error(Texts.tr("Type d'entité invalide (lettres minuscules, chiffres, _ )", "Invalid entity type (lowercase letters, digits, _ )"));
				}
				return Result.ok("follow entity " + String.join(" ", e));
			}
		}
	}

	public static Result explore(String x, String z) {
		String xs = x.strip(), zs = z.strip();
		if (xs.isEmpty() && zs.isEmpty()) {
			return Result.ok("explore");
		}
		if (xs.isEmpty() || zs.isEmpty()) {
			return Result.error(Texts.tr("Indique X et Z, ou aucun des deux", "Enter both X and Z, or neither"));
		}
		if (!isCoord(xs) || !isCoord(zs)) {
			return Result.error(Texts.tr("X et Z doivent être des nombres entiers ou ~", "X and Z must be whole numbers or ~"));
		}
		return Result.ok("explore " + xs + " " + zs);
	}

	/** Tunnel tout droit devant : 1×2 par défaut, ou hauteur (2-64), largeur (1-32), longueur (1-1000). */
	public static Result tunnel(String height, String width, String depth) {
		List<String> sizes = List.of(height.strip(), width.strip(), depth.strip());
		long filled = sizes.stream().filter(s -> !s.isEmpty()).count();
		if (filled == 0) {
			return Result.ok("tunnel");
		}
		if (filled != 3) {
			return Result.error(Texts.tr("Indique hauteur, largeur et longueur, ou aucune des trois", "Enter height, width and length, or none of them"));
		}
		if (!sizes.stream().allMatch(s -> POSITIVE_INT.matcher(s).matches())) {
			return Result.error(Texts.tr("Les tailles doivent être des nombres entiers positifs", "Sizes must be positive whole numbers"));
		}
		int h = Integer.parseInt(sizes.get(0)), w = Integer.parseInt(sizes.get(1)), d = Integer.parseInt(sizes.get(2));
		if (h < 2 || h > 64 || w < 1 || w > 32 || d < 1 || d > 1000) {
			return Result.error(Texts.tr("Hauteur 2 à 64, largeur 1 à 32, longueur 1 à 1000", "Height 2 to 64, width 1 to 32, length 1 to 1000"));
		}
		return Result.ok("tunnel " + h + " " + w + " " + d);
	}

	public static Result build(String file, String x, String y, String z) {
		String f = file.strip();
		if (f.isEmpty()) {
			return Result.error(Texts.tr("Indique le nom du fichier", "Enter the file name"));
		}
		if (f.chars().anyMatch(Character::isWhitespace) || f.length() > 100) {
			return Result.error(Texts.tr("Nom de fichier sans espace (100 caractères max)", "File name without spaces (100 characters max)"));
		}
		List<String> c = List.of(x.strip(), y.strip(), z.strip());
		long filled = c.stream().filter(s -> !s.isEmpty()).count();
		if (filled == 0) {
			return Result.ok("build " + f);
		}
		if (filled != 3) {
			return Result.error(Texts.tr("Indique X, Y et Z, ou aucun des trois", "Enter X, Y and Z, or none of them"));
		}
		if (!c.stream().allMatch(CommandBuilder::isCoord)) {
			return Result.error(Texts.tr("X, Y et Z doivent être des nombres entiers ou ~", "X, Y and Z must be whole numbers or ~"));
		}
		return Result.ok("build " + f + " " + String.join(" ", c));
	}
}
