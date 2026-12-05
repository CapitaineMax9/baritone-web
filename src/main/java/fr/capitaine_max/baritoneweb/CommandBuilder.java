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
			return isOk() ? String.join(" puis #", commands) : null;
		}
	}

	public enum GotoMode {
		XYZ("X Y Z"), XZ("X Z"), Y("Hauteur Y"), BLOCK("Un bloc"), SURFACE("Surface"), ELYTRA("Élytres");

		public final String label;

		GotoMode(String label) {
			this.label = label;
		}
	}

	public enum ExploreMode {
		EXPLORE("Explorer"), TUNNEL("Tunnel");

		public final String label;

		ExploreMode(String label) {
			this.label = label;
		}
	}

	public enum FollowMode {
		PLAYER("Un joueur"), PLAYERS("Tous les joueurs"), ENTITY("Une entité"), ENTITIES("Toutes les entités");

		public final String label;

		FollowMode(String label) {
			this.label = label;
		}
	}

	/** Minerais proposés (même liste que MINERAIS dans index.html). */
	public enum Ore {
		DIAMOND("Diamant", "diamond_ore deepslate_diamond_ore", true),
		IRON("Fer", "iron_ore deepslate_iron_ore", false),
		GOLD("Or", "gold_ore deepslate_gold_ore", false),
		COAL("Charbon", "coal_ore deepslate_coal_ore", false),
		COPPER("Cuivre", "copper_ore deepslate_copper_ore", false),
		REDSTONE("Redstone", "redstone_ore deepslate_redstone_ore", false),
		LAPIS("Lapis-lazuli", "lapis_ore deepslate_lapis_ore", false),
		EMERALD("Émeraude", "emerald_ore deepslate_emerald_ore", false),
		QUARTZ("Quartz (Nether)", "nether_quartz_ore", false),
		ANCIENT_DEBRIS("Débris antiques", "ancient_debris", false);

		public final String label;
		public final String ids;
		public final boolean checkedByDefault;

		Ore(String label, String ids, boolean checkedByDefault) {
			this.label = label;
			this.ids = ids;
			this.checkedByDefault = checkedByDefault;
		}
	}

	/** Bois proposés dans l'onglet Bûcheron (même liste que BOIS dans index.html). */
	public enum Wood {
		OAK("Chêne", "oak_log", true),
		BIRCH("Bouleau", "birch_log", false),
		SPRUCE("Sapin", "spruce_log", false),
		JUNGLE("Jungle", "jungle_log", false),
		ACACIA("Acacia", "acacia_log", false),
		DARK_OAK("Chêne noir", "dark_oak_log", false),
		MANGROVE("Palétuvier", "mangrove_log", false),
		CHERRY("Cerisier", "cherry_log", false),
		PALE_OAK("Chêne pâle", "pale_oak_log", false),
		POPLAR("Peuplier", "poplar_log", false),
		CRIMSON("Carmin", "crimson_stem", false),
		WARPED("Biscornu", "warped_stem", false);

		public final String label;
		public final String ids;
		public final boolean checkedByDefault;

		Wood(String label, String ids, boolean checkedByDefault) {
			this.label = label;
			this.ids = ids;
			this.checkedByDefault = checkedByDefault;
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
				return Result.error("Indique X et Z de la destination");
			}
			if (!isCoord(xs) || !isCoord(zs)) {
				return Result.error("X et Z doivent être des nombres entiers ou ~");
			}
			// L'objectif d'abord, puis le vol (Baritone vole vers l'objectif en cours)
			return Result.ok("goal " + xs + " " + zs, "elytra");
		}
		if (mode == GotoMode.BLOCK) {
			String b = block.strip().toLowerCase(Locale.ROOT);
			if (b.isEmpty()) {
				return Result.error("Indique un bloc (ex. crafting_table)");
			}
			if (!NAME.matcher(b).matches()) {
				return Result.error("Nom de bloc invalide (lettres minuscules, chiffres, _ )");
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
				return Result.error("Indique " + String.join(", ", Arrays.stream(names).map(s -> s.toUpperCase(Locale.ROOT)).toList()));
			}
			if (!isCoord(v)) {
				return Result.error(n.toUpperCase(Locale.ROOT) + " doit être un nombre entier ou ~");
			}
			values.add(v);
		}
		return Result.ok("goto " + String.join(" ", values));
	}

	public static Result mine(Collection<Ore> ores, String quantity) {
		if (ores.isEmpty()) {
			return Result.error("Coche au moins un minerai");
		}
		String q = quantity.strip();
		if (!q.isEmpty() && !POSITIVE_INT.matcher(q).matches()) {
			return Result.error("La quantité doit être un nombre entier positif");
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
			return Result.error("Coche au moins un bois");
		}
		String q = quantity.strip();
		if (!q.isEmpty() && !POSITIVE_INT.matcher(q).matches()) {
			return Result.error("La quantité doit être un nombre entier positif");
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
			return Result.error("Tape une commande Baritone (ex. mine diamond_ore)");
		}
		String command = CommandValidator.normalize(text);
		return command == null ? Result.error(CommandValidator.INVALID_MESSAGE) : Result.ok(command);
	}

	public static Result farm(String radius) {
		String r = radius.strip();
		if (!r.isEmpty() && !POSITIVE_INT.matcher(r).matches()) {
			return Result.error("Le rayon doit être un nombre entier positif");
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
					return Result.error("Indique au moins un pseudo");
				}
				if (!p.stream().allMatch(s -> PLAYER.matcher(s).matches())) {
					return Result.error("Pseudo invalide (1 à 16 lettres, chiffres ou _)");
				}
				return Result.ok("follow player " + String.join(" ", p));
			}
			default: {
				List<String> e = words(entities.toLowerCase(Locale.ROOT));
				if (e.isEmpty()) {
					return Result.error("Indique au moins un type d'entité (ex. cow)");
				}
				if (!e.stream().allMatch(s -> NAME.matcher(s).matches())) {
					return Result.error("Type d'entité invalide (lettres minuscules, chiffres, _ )");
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
			return Result.error("Indique X et Z, ou aucun des deux");
		}
		if (!isCoord(xs) || !isCoord(zs)) {
			return Result.error("X et Z doivent être des nombres entiers ou ~");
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
			return Result.error("Indique hauteur, largeur et longueur, ou aucune des trois");
		}
		if (!sizes.stream().allMatch(s -> POSITIVE_INT.matcher(s).matches())) {
			return Result.error("Les tailles doivent être des nombres entiers positifs");
		}
		int h = Integer.parseInt(sizes.get(0)), w = Integer.parseInt(sizes.get(1)), d = Integer.parseInt(sizes.get(2));
		if (h < 2 || h > 64 || w < 1 || w > 32 || d < 1 || d > 1000) {
			return Result.error("Hauteur 2 à 64, largeur 1 à 32, longueur 1 à 1000");
		}
		return Result.ok("tunnel " + h + " " + w + " " + d);
	}

	public static Result build(String file, String x, String y, String z) {
		String f = file.strip();
		if (f.isEmpty()) {
			return Result.error("Indique le nom du fichier");
		}
		if (f.chars().anyMatch(Character::isWhitespace) || f.length() > 100) {
			return Result.error("Nom de fichier sans espace (100 caractères max)");
		}
		List<String> c = List.of(x.strip(), y.strip(), z.strip());
		long filled = c.stream().filter(s -> !s.isEmpty()).count();
		if (filled == 0) {
			return Result.ok("build " + f);
		}
		if (filled != 3) {
			return Result.error("Indique X, Y et Z, ou aucun des trois");
		}
		if (!c.stream().allMatch(CommandBuilder::isCoord)) {
			return Result.error("X, Y et Z doivent être des nombres entiers ou ~");
		}
		return Result.ok("build " + f + " " + String.join(" ", c));
	}
}
