package fr.capitaine_max.baritoneweb;

import fr.capitaine_max.baritoneweb.SurvivalRules.FoodCandidate;
import fr.capitaine_max.baritoneweb.SurvivalRules.WeaponKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Survie automatique, à chaque tick sur le fil du jeu :
 * <ul>
 *   <li>défense : frappe les monstres et les créatures qui viennent de nous frapper ;</li>
 *   <li>repas : mange quand la faim tombe à 7 cuisses ou moins.</li>
 * </ul>
 * Pendant ce temps, Baritone est mis en pause (processus prioritaire enregistré par {@link BaritoneBridge}),
 * puis reprend tout seul ce qu'il faisait.
 */
public final class SurvivalHelper {
	public static final SurvivalRules.Settings SETTINGS = new SurvivalRules.Settings();

	private enum State {
		IDLE, FIGHTING, EATING
	}

	private static final int EAT_TIMEOUT_TICKS = 100; // 5 s : sécurité si le repas est interrompu
	private static final int NO_FOOD_WARNING_TICKS = 1200; // rappel « pas de nourriture » au plus toutes les minutes
	private static final int SLOT_RESTORE_DELAY_TICKS = 20;

	private static final SurvivalRules.AttackerMemory ATTACKERS = new SurvivalRules.AttackerMemory();
	private static State state = State.IDLE;
	private static String targetName = null;
	private static int previousSlot = -1;
	private static int eatTicks = 0;
	private static int idleTicks = 0;
	private static int noFoodCooldown = 0;
	private static boolean pauseRegistered = false;
	/** Pour ne pas noyer le journal : une ligne par type de créature toutes les 10 s au plus. */
	private static final long DEFENSE_LOG_INTERVAL_MILLIS = 10_000;
	private static String lastDefenseLogged = null;
	private static long lastDefenseLogTime = 0;

	private SurvivalHelper() {
	}

	/** À appeler en entrant dans un monde. */
	public static void onJoin(Minecraft client) {
		SETTINGS.onJoin(client.hasSingleplayerServer());
		reset(client);
	}

	/** Nom affiché comme « processus » Baritone pendant la pause, ou {@code null} si rien en cours. */
	public static String activity() {
		return switch (state) {
			case FIGHTING -> Texts.tr("Défense", "Defense") + (targetName != null ? " (" + targetName + ")" : "");
			case EATING -> Texts.tr("Repas", "Eating");
			default -> null;
		};
	}

	public static boolean isBusy() {
		return state != State.IDLE;
	}

	/** À appeler à la fin de chaque tick client. */
	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null || client.gameMode == null || player.isDeadOrDying()) {
			reset(client);
			return;
		}
		if (!pauseRegistered) {
			pauseRegistered = BaritoneBridge.registerSurvivalPause();
		}
		long now = System.currentTimeMillis();
		rememberAttacker(player, now);
		ATTACKERS.forgetOld(now);
		if (noFoodCooldown > 0) {
			noFoodCooldown--;
		}

		// 1. Défense (prioritaire, même pendant un repas)
		LivingEntity target = SETTINGS.defend() ? findTarget(client, player, now) : null;
		if (target != null) {
			if (state == State.EATING) {
				stopEating(client);
			}
			fight(client, player, target);
			return;
		}
		if (state == State.FIGHTING) {
			state = State.IDLE;
			targetName = null;
			idleTicks = 0;
		}

		// 2. Repas
		if (state == State.EATING) {
			continueEating(client, player);
			return;
		}
		if (SETTINGS.autoEat() && SurvivalRules.shouldEat(player.getFoodData().getFoodLevel()) && player.canEat(false)) {
			startEating(client, player);
			if (state == State.EATING) {
				return;
			}
		}

		// 3. Au calme : on remet l'objet que le joueur avait en main
		if (previousSlot >= 0 && ++idleTicks >= SLOT_RESTORE_DELAY_TICKS) {
			player.getInventory().setSelectedSlot(previousSlot);
			previousSlot = -1;
		}
	}

	// ----- Défense -----

	/** La créature qui nous a frappés ce tick-ci est retenue comme ennemie pendant 10 s. */
	private static void rememberAttacker(LocalPlayer player, long now) {
		if (player.hurtTime <= 0) {
			return;
		}
		DamageSource source = player.getLastDamageSource();
		Entity attacker = source == null ? null : source.getEntity();
		if (attacker instanceof Mob) { // jamais les joueurs
			ATTACKERS.remember(attacker.getId(), now);
		}
	}

	/** Cible la plus proche à portée de coup, visible. */
	private static LivingEntity findTarget(Minecraft client, LocalPlayer player, long now) {
		double range = player.entityInteractionRange();
		Vec3 eyes = player.getEyePosition();
		AABB area = player.getBoundingBox().inflate(range + 4.0); // grosses créatures (slimes, golems)
		return client.level.getEntities(player, area, e -> isTarget(e, now)).stream()
				.map(e -> (LivingEntity) e)
				.filter(e -> reachDistance(eyes, e) <= range && player.hasLineOfSight(e))
				.min(Comparator.comparingDouble(e -> reachDistance(eyes, e)))
				.orElse(null);
	}

	/**
	 * Distance des yeux jusqu'au point le plus proche de la créature (comme la portée du jeu),
	 * et non jusqu'à son centre : un gros slime est à portée bien avant que son centre le soit.
	 */
	private static double reachDistance(Vec3 eyes, Entity entity) {
		return eyes.distanceTo(closestPoint(eyes, entity.getBoundingBox()));
	}

	private static Vec3 closestPoint(Vec3 from, AABB box) {
		return new Vec3(
				Mth.clamp(from.x, box.minX, box.maxX),
				Mth.clamp(from.y, box.minY, box.maxY),
				Mth.clamp(from.z, box.minZ, box.maxZ));
	}

	/**
	 * Monstre (sauf les neutres qu'il vaut mieux ne pas provoquer : endermen, piglins…),
	 * ou n'importe quelle créature qui vient de nous frapper (loup, abeille, golem…). Jamais un joueur.
	 */
	private static boolean isTarget(Entity entity, long now) {
		if (!(entity instanceof Mob mob) || !mob.isAlive() || entity instanceof Player) {
			return false;
		}
		if (ATTACKERS.isRecentAttacker(entity.getId(), now)) {
			return true;
		}
		return entity instanceof Enemy && !(entity instanceof NeutralMob) && !(entity instanceof AbstractPiglin);
	}

	private static void fight(Minecraft client, LocalPlayer player, LivingEntity target) {
		String name = target.getName().getString();
		long now = System.currentTimeMillis();
		if (!name.equals(lastDefenseLogged) || now - lastDefenseLogTime > DEFENSE_LOG_INTERVAL_MILLIS) {
			Journal.add(Journal.Type.DEFENSE, Texts.tr("Défense : ", "Defense: ") + name);
			lastDefenseLogged = name;
			lastDefenseLogTime = now;
		}
		if (state != State.FIGHTING) {
			state = State.FIGHTING;
			if (previousSlot < 0) {
				previousSlot = player.getInventory().getSelectedSlot();
			}
		}
		idleTicks = 0;
		targetName = target.getName().getString();

		Inventory inventory = player.getInventory();
		List<WeaponKind> hotbar = new ArrayList<>();
		for (int i = 0; i < Inventory.SELECTION_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			hotbar.add(stack.is(ItemTags.SWORDS) ? WeaponKind.SWORD : stack.is(ItemTags.AXES) ? WeaponKind.AXE : WeaponKind.OTHER);
		}
		inventory.setSelectedSlot(SurvivalRules.chooseWeapon(hotbar, inventory.getSelectedSlot()));

		lookAt(player, target);
		// Coup seulement quand l'attaque est rechargée (dégâts complets), comme un joueur
		if (player.getAttackStrengthScale(0.5f) >= 0.95f) {
			client.gameMode.attack(player, target);
			ItemStack weapon = inventory.getSelectedItem();
			player.swing(InteractionHand.MAIN_HAND,
					weapon.getOrDefault(DataComponents.ATTACK_ANIMATION, SwingAnimation.DEFAULT), false);
		}
	}

	private static void lookAt(LocalPlayer player, LivingEntity target) {
		Vec3 eyes = player.getEyePosition();
		// Viser le point le plus proche (un peu vers l'intérieur) : touche aussi les grosses créatures
		AABB box = target.getBoundingBox();
		Vec3 aim = closestPoint(eyes, box.deflate(Math.min(0.2, box.getXsize() / 4)));
		double dx = aim.x - eyes.x;
		double dy = aim.y - eyes.y;
		double dz = aim.z - eyes.z;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		player.setYRot((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f);
		player.setXRot((float) -(Mth.atan2(dy, horizontal) * Mth.RAD_TO_DEG));
	}

	// ----- Repas -----

	private static void startEating(Minecraft client, LocalPlayer player) {
		Inventory inventory = player.getInventory();
		List<FoodCandidate> candidates = new ArrayList<>();
		for (int i = 0; i < Inventory.SELECTION_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			FoodProperties food = stack.get(DataComponents.FOOD);
			if (food != null) {
				String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
				candidates.add(new FoodCandidate(i, id, food.nutrition(), food.saturation()));
			}
		}
		int slot = SurvivalRules.chooseFood(candidates);
		if (slot < 0) {
			if (noFoodCooldown == 0) {
				Journal.add(Journal.Type.REPAS, Texts.tr("Faim ! Pas de nourriture dans la barre d'objets", "Hungry! No food in the hotbar"));
				noFoodCooldown = NO_FOOD_WARNING_TICKS;
			}
			return;
		}
		if (previousSlot < 0) {
			previousSlot = inventory.getSelectedSlot();
		}
		inventory.setSelectedSlot(slot);
		client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
		// Garder le clic droit enfoncé (sinon le jeu arrête de manger quand aucun écran n'est ouvert)
		client.options.keyUse.setDown(true);
		state = State.EATING;
		eatTicks = 0;
		Journal.add(Journal.Type.REPAS, Texts.tr("Repas : ", "Eating: ") + inventory.getItem(slot).getHoverName().getString());
	}

	private static void continueEating(Minecraft client, LocalPlayer player) {
		eatTicks++;
		if (!player.isUsingItem() || eatTicks > EAT_TIMEOUT_TICKS) {
			stopEating(client);
			idleTicks = 0;
		}
	}

	private static void stopEating(Minecraft client) {
		client.options.keyUse.setDown(false);
		if (client.player != null && client.player.isUsingItem() && client.gameMode != null) {
			client.gameMode.releaseUsingItem(client.player);
		}
		state = State.IDLE;
	}

	private static void reset(Minecraft client) {
		if (state == State.EATING) {
			client.options.keyUse.setDown(false);
		}
		state = State.IDLE;
		targetName = null;
		previousSlot = -1;
		idleTicks = 0;
		ATTACKERS.clear();
	}
}
