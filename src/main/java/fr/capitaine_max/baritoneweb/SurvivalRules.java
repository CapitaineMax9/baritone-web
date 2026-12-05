package fr.capitaine_max.baritoneweb;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Règles de survie (défense, repas) sans dépendance au jeu : testables.
 * Le comportement en jeu est dans {@link SurvivalHelper}.
 */
public final class SurvivalRules {
	/** Manger à 7 cuisses ou moins (14 points de faim sur 20). */
	public static final int EAT_THRESHOLD = 14;
	/** Une créature qui nous a frappés reste « ennemie » pendant 10 secondes. */
	public static final long ATTACKER_MEMORY_MILLIS = 10_000;

	/** Nourriture à ne jamais manger toute seule (nocive, ou trop précieuse). */
	public static final Set<String> AVOIDED_FOODS = Set.of(
			"rotten_flesh", "spider_eye", "poisonous_potato", "pufferfish", "chicken",
			"suspicious_stew", "chorus_fruit", "golden_apple", "enchanted_golden_apple");

	private SurvivalRules() {
	}

	public static boolean shouldEat(int foodLevel) {
		return foodLevel <= EAT_THRESHOLD;
	}

	/** Une nourriture de la barre d'objets. */
	public record FoodCandidate(int slot, String id, int nutrition, float saturation) {
	}

	/**
	 * Choisit la meilleure nourriture (nutrition + saturation), sans les aliments à éviter.
	 * @return l'emplacement choisi, ou -1 s'il n'y a rien de mangeable
	 */
	public static int chooseFood(List<FoodCandidate> candidates) {
		int best = -1;
		float bestScore = Float.NEGATIVE_INFINITY;
		for (FoodCandidate c : candidates) {
			if (AVOIDED_FOODS.contains(c.id()) || c.nutrition() <= 0) {
				continue;
			}
			float score = c.nutrition() + c.saturation();
			if (score > bestScore) {
				bestScore = score;
				best = c.slot();
			}
		}
		return best;
	}

	public enum WeaponKind {
		SWORD, AXE, OTHER
	}

	/**
	 * Choisit l'arme : la première épée de la barre d'objets, sinon la première hache,
	 * sinon l'objet actuellement en main.
	 */
	public static int chooseWeapon(List<WeaponKind> hotbar, int currentSlot) {
		for (WeaponKind wanted : new WeaponKind[]{WeaponKind.SWORD, WeaponKind.AXE}) {
			if (currentSlot >= 0 && currentSlot < hotbar.size() && hotbar.get(currentSlot) == wanted) {
				return currentSlot; // déjà en main : on ne change pas
			}
			int index = hotbar.indexOf(wanted);
			if (index >= 0) {
				return index;
			}
		}
		return currentSlot;
	}

	/** Se souvient des créatures qui nous ont frappés récemment (par leur numéro d'entité). */
	public static final class AttackerMemory {
		private final Map<Integer, Long> lastHit = new ConcurrentHashMap<>();

		public void remember(int entityId, long now) {
			lastHit.put(entityId, now);
		}

		public boolean isRecentAttacker(int entityId, long now) {
			Long time = lastHit.get(entityId);
			return time != null && now - time <= ATTACKER_MEMORY_MILLIS;
		}

		public void forgetOld(long now) {
			for (Iterator<Long> it = lastHit.values().iterator(); it.hasNext(); ) {
				if (now - it.next() > ATTACKER_MEMORY_MILLIS) {
					it.remove();
				}
			}
		}

		public void clear() {
			lastHit.clear();
		}
	}

	/** Réglages du mod : se défendre et manger tout seul. */
	public static final class Settings {
		private volatile boolean defend = true;
		private volatile boolean autoEat = true;

		public boolean defend() {
			return defend;
		}

		public void setDefend(boolean value) {
			defend = value;
		}

		public boolean autoEat() {
			return autoEat;
		}

		public void setAutoEat(boolean value) {
			autoEat = value;
		}

		/**
		 * En entrant dans un monde : défense activée en solo, désactivée sur un serveur
		 * (elle peut y être vue comme de la triche).
		 */
		public void onJoin(boolean singleplayer) {
			defend = singleplayer;
		}
	}
}
