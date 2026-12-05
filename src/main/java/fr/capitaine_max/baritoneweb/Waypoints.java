package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Favoris (waypoints de Baritone) sans dépendance au jeu : noms, identifiants, tri, JSON.
 * Les waypoints eux-mêmes sont lus et modifiés par {@link BaritoneBridge}.
 */
public final class Waypoints {
	public static final int MAX_NAME_LENGTH = 32;
	/** Morts affichées au plus (les plus récentes). */
	public static final int MAX_DEATHS = 3;
	private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N} _'\\-]{1," + MAX_NAME_LENGTH + "}");

	private Waypoints() {
	}

	/** Type de favori, avec son nom Baritone (tag) et son libellé français. */
	public enum Type {
		MAISON("home", "Maison", "Home"), FAVORI("user", "Favori", "Waypoint"), LIT("bed", "Lit", "Bed"),
		MORT("death", "Mort", "Death");

		public final String baritoneTag;
		public final String fr;
		public final String en;

		Type(String baritoneTag, String fr, String en) {
			this.baritoneTag = baritoneTag;
			this.fr = fr;
			this.en = en;
		}

		/** Libellé dans la langue du jeu. */
		public String label() {
			return Texts.tr(fr, en);
		}

		public static Type fromBaritoneTag(String tag) {
			for (Type type : values()) {
				if (type.baritoneTag.equalsIgnoreCase(tag)) {
					return type;
				}
			}
			return FAVORI;
		}
	}

	/** Un favori lu dans Baritone. */
	public record Info(String name, Type type, int x, int y, int z, long timestamp) {
		/** Identifiant stable pour « Y aller » et « Supprimer ». */
		public String id() {
			return type.baritoneTag + ":" + x + ":" + y + ":" + z + ":" + timestamp;
		}

		/**
		 * Nom affiché : le nom donné, sinon le type (ex. « Maison »). Baritone nomme ses morts « death » :
		 * un nom égal au tag anglais est remplacé par le libellé français.
		 */
		public String displayName() {
			return name == null || name.isBlank() || name.equalsIgnoreCase(type.baritoneTag) ? type.label() : name;
		}
	}

	/** Actions possibles sur les favoris. */
	public enum Action {
		ENREGISTRER, MAISON_ICI, ALLER, SUPPRIMER, RENTRER, RETOUR_MORT;

		public static Action parse(String value) {
			if (value == null) {
				return null;
			}
			return switch (value.toLowerCase(Locale.ROOT)) {
				case "enregistrer" -> ENREGISTRER;
				case "maison" -> MAISON_ICI;
				case "aller" -> ALLER;
				case "supprimer" -> SUPPRIMER;
				case "rentrer" -> RENTRER;
				case "mort" -> RETOUR_MORT;
				default -> null;
			};
		}
	}

	/** Demande venant de la page ou du menu, déjà vérifiée. */
	public record Request(Action action, String name, String id) {
	}

	/**
	 * @return le nom nettoyé (lettres, chiffres, espaces, _ ' -, 32 caractères max),
	 * ou {@code null} s'il est refusé
	 */
	public static String cleanName(String raw) {
		if (raw == null) {
			return null;
		}
		String name = raw.strip().replaceAll("\\s+", " ");
		return NAME.matcher(name).matches() ? name : null;
	}

	/** Maison (la plus récente d'abord), favoris (par nom), lits, puis les 3 dernières morts. */
	public static List<Info> sorted(Collection<Info> all) {
		List<Info> result = new ArrayList<>();
		for (Type type : Type.values()) {
			List<Info> ofType = new ArrayList<>(all.stream().filter(w -> w.type() == type).toList());
			if (type == Type.FAVORI) {
				ofType.sort(Comparator.comparing((Info w) -> w.displayName().toLowerCase(Locale.ROOT))
						.thenComparing(Info::timestamp));
			} else {
				ofType.sort(Comparator.comparingLong(Info::timestamp).reversed());
			}
			if (type == Type.MORT && ofType.size() > MAX_DEATHS) {
				ofType = ofType.subList(0, MAX_DEATHS);
			}
			result.addAll(ofType);
		}
		return result;
	}

	/** {"favoris":[{"id","nom","type","libelleType","x","y","z","distance","date"}]} */
	public static String toJson(List<Info> waypoints, double px, double py, double pz) {
		JsonArray array = new JsonArray();
		for (Info w : waypoints) {
			JsonObject json = new JsonObject();
			json.addProperty("id", w.id());
			json.addProperty("nom", w.displayName());
			json.addProperty("type", w.type().name().toLowerCase(Locale.ROOT));
			json.addProperty("libelleType", w.type().label());
			json.addProperty("x", w.x());
			json.addProperty("y", w.y());
			json.addProperty("z", w.z());
			json.addProperty("distance", Math.round(distance(w, px, py, pz)));
			json.addProperty("date", w.timestamp());
			array.add(json);
		}
		JsonObject result = new JsonObject();
		result.add("favoris", array);
		return result.toString();
	}

	public static double distance(Info w, double px, double py, double pz) {
		double dx = w.x() + 0.5 - px;
		double dy = w.y() - py;
		double dz = w.z() + 0.5 - pz;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
