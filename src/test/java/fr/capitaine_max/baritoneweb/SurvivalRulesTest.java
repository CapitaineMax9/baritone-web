package fr.capitaine_max.baritoneweb;

import fr.capitaine_max.baritoneweb.SurvivalRules.FoodCandidate;
import fr.capitaine_max.baritoneweb.SurvivalRules.WeaponKind;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurvivalRulesTest {
	@Test
	void mangeASeptCuissesOuMoins() {
		assertTrue(SurvivalRules.shouldEat(14));
		assertTrue(SurvivalRules.shouldEat(3));
		assertFalse(SurvivalRules.shouldEat(15));
		assertFalse(SurvivalRules.shouldEat(20));
	}

	@Test
	void choisitLaMeilleureNourriture() {
		List<FoodCandidate> barre = List.of(
				new FoodCandidate(0, "bread", 5, 6.0f),
				new FoodCandidate(3, "cooked_beef", 8, 12.8f),
				new FoodCandidate(5, "apple", 4, 2.4f));
		assertEquals(3, SurvivalRules.chooseFood(barre));
	}

	@Test
	void evitLaNourritureNocifEtPrecieuse() {
		List<FoodCandidate> barre = List.of(
				new FoodCandidate(0, "rotten_flesh", 4, 0.8f),
				new FoodCandidate(1, "golden_apple", 4, 9.6f),
				new FoodCandidate(2, "spider_eye", 2, 3.2f),
				new FoodCandidate(7, "carrot", 3, 3.6f));
		assertEquals(7, SurvivalRules.chooseFood(barre));
		assertEquals(-1, SurvivalRules.chooseFood(List.of(new FoodCandidate(0, "rotten_flesh", 4, 0.8f))));
		assertEquals(-1, SurvivalRules.chooseFood(List.of()));
	}

	@Test
	void choisitEpeePuisHache() {
		List<WeaponKind> barre = List.of(WeaponKind.OTHER, WeaponKind.AXE, WeaponKind.OTHER, WeaponKind.SWORD);
		assertEquals(3, SurvivalRules.chooseWeapon(barre, 0));
		assertEquals(1, SurvivalRules.chooseWeapon(List.of(WeaponKind.OTHER, WeaponKind.AXE), 0));
		// Rien de mieux : on garde l'objet en main
		assertEquals(2, SurvivalRules.chooseWeapon(List.of(WeaponKind.OTHER, WeaponKind.OTHER, WeaponKind.OTHER), 2));
		// Déjà une épée en main : on la garde
		assertEquals(4, SurvivalRules.chooseWeapon(List.of(WeaponKind.SWORD, WeaponKind.OTHER, WeaponKind.OTHER, WeaponKind.OTHER, WeaponKind.SWORD), 4));
	}

	@Test
	void memoireDesAttaquants() {
		SurvivalRules.AttackerMemory memoire = new SurvivalRules.AttackerMemory();
		memoire.remember(42, 1000);
		assertTrue(memoire.isRecentAttacker(42, 1000 + SurvivalRules.ATTACKER_MEMORY_MILLIS));
		assertFalse(memoire.isRecentAttacker(42, 1001 + SurvivalRules.ATTACKER_MEMORY_MILLIS));
		assertFalse(memoire.isRecentAttacker(7, 1000));
		memoire.forgetOld(1001 + SurvivalRules.ATTACKER_MEMORY_MILLIS);
		assertFalse(memoire.isRecentAttacker(42, 1000));
	}

	@Test
	void defenseSelonLeTypeDePartie() {
		SurvivalRules.Settings reglages = new SurvivalRules.Settings();
		reglages.onJoin(false);
		assertFalse(reglages.defend());
		reglages.onJoin(true);
		assertTrue(reglages.defend());
		assertTrue(reglages.autoEat());
	}
}
