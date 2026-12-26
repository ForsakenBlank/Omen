package com.forsakenblank.omen.bot.brain;

import java.util.Comparator;
import java.util.function.Predicate;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.equipment.Equippable;

import org.jspecify.annotations.Nullable;

/**
 * What a bot carries, and when it uses it: weapons, golden apples, its shield and totems. The parts for {@link Craft} are used by those. Everything is used like a player does
 * it, so that cooldowns and the rules of the server count. {@link Pearls} decides about ender pearls.
 */
public final class Belt {
	/** Where everything is in the hotbar. Whoever makes the bot puts it there. More of the same can be anywhere behind it. */
	public static final int SWORD = 0;
	public static final int AXE = 1;
	public static final int APPLE = 2;
	public static final int GREAT_APPLE = 3;
	public static final int PEARL = 4;
	/** The mace of someone who dives, or the bow of someone who shoots. */
	public static final int SPECIAL = 5;
	/** Rockets, potions or carts. */
	public static final int TOOL = 6;
	/** The elytra of someone who dives, and its chestplate while it wears the elytra. */
	public static final int SPARE = 7;
	/** Everything from here on is only kept. */
	public static final int REST = 8;

	private static final int LONGEST_MEAL = 60;
	/** The effect of a golden apple is over after this. */
	private static final int BETWEEN_MEALS = 100;
	private static final int REFUSED = 40;
	private static final int UNTIL_TOLD = 1200;
	private static final double SAFE_DISTANCE = 7;
	/** After this it eats, also when someone is still behind it. */
	private static final int LONGEST_RUN = 50;
	/** The same for those who only take a few steps back. */
	private static final int SHORT_RUN = 30;
	/** Below this share of its health it eats when nobody is close, although it could go on. */
	private static final float TOPS_UP = 0.65F;
	private static final int LONGEST_RETREAT = 240;
	private static final float HEALED = 0.75F;
	/** Below this share of its health it holds a totem, and above the other one its shield again. */
	private static final float NEEDS_TOTEM = 0.55F;
	private static final float NEEDS_SHIELD = 0.75F;
	private static final float NEEDS_GREAT_APPLE = 0.35F;
	private static final double DEEP_FALL = 10;

	private final Brain brain;
	private final ServerPlayer body;
	private boolean eating;
	private long eatingSince;
	private long nextMeal;
	private long lowSince = -1;
	private boolean retreats;
	private long retreatsSince;
	/** If it gets out of reach before it eats, although it does not know how to retreat. */
	private boolean stepsBack;
	/** If it eats while it has the time for it, and if it had that the last time it looked. */
	private boolean topsUp;
	private boolean hadTime;
	private long blocksUntil;
	private long changedAt;
	/** Where the thing is that belongs in its other hand while it uses something else with it, or -1. */
	private int borrowed = -1;

	Belt(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	// What it has

	private int find(Item item) {
		return this.find(stack -> stack.is(item));
	}

	private int find(Predicate<ItemStack> wanted) {
		Inventory inventory = this.body.getInventory();

		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (fits(inventory.getItem(slot), wanted)) {
				return slot;
			}
		}

		return -1;
	}

	/** How many it has of something, with what it wears and what is in its other hand. */
	int count(Predicate<ItemStack> wanted) {
		Inventory inventory = this.body.getInventory();
		int count = 0;

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			count += fits(stack, wanted) ? stack.getCount() : 0;
		}

		return count;
	}

	boolean has(Item item) {
		return this.find(item) >= 0;
	}

	boolean hasAxe() {
		return this.body.getInventory().getItem(AXE).is(ItemTags.AXES);
	}

	boolean holdsAxe() {
		return this.body.getMainHandItem().is(ItemTags.AXES);
	}

	/**
	 * Takes the first thing in its hand that fits, wherever it is. Gives false when it has none.
	 *
	 * @param wanted what fits. An empty hand never does
	 */
	boolean hold(Predicate<ItemStack> wanted) {
		if (fits(this.body.getMainHandItem(), wanted)) {
			return true;
		}

		int found = this.find(wanted);

		if (found < 0 || this.eating) {
			return false;
		}

		if (found >= Inventory.getSelectionSize()) {
			if (this.body.getInventory().getSelectedSlot() == REST) {
				this.body.stopUsingItem();
				this.changedAt = this.brain.now();
			}

			this.swap(found, REST);
			found = REST;
		}

		this.hold(found);
		return true;
	}

	private static boolean fits(ItemStack stack, Predicate<ItemStack> wanted) {
		return !stack.isEmpty() && wanted.test(stack);
	}

	private void swap(int one, int other) {
		Inventory inventory = this.body.getInventory();
		ItemStack before = inventory.getItem(other);
		inventory.setItem(other, inventory.getItem(one));
		inventory.setItem(one, before);
	}

	/** Takes something in its hand, unless it is eating. */
	void hold(int slot) {
		if (!this.eating && this.body.getInventory().getSelectedSlot() != slot) {
			// Its shield, or a bow that it does not need anymore.
			this.body.stopUsingItem();
			this.body.getInventory().setSelectedSlot(slot);
			this.changedAt = this.brain.now();
		}
	}

	/** If it took something else in its hand just now. Minecraft needs a tick until that counts. */
	boolean justChanged() {
		return this.brain.now() - this.changedAt < 2;
	}

	/** Takes an item in its hand, and gets more of it from further behind first when the place in the hotbar is empty. */
	private boolean take(Item item, int slot) {
		Inventory inventory = this.body.getInventory();
		int found = this.find(item);

		if (found < 0) {
			return false;
		}

		if (found != slot && !inventory.getItem(slot).is(item)) {
			this.swap(found, slot);
		}

		this.hold(slot);
		return inventory.getSelectedSlot() == slot;
	}

	// Eating

	boolean isEating() {
		return this.eating;
	}

	/** If it tries to get away from everyone to heal. */
	boolean retreats() {
		return this.retreats;
	}

	/** If others should keep enemies away from it. */
	boolean isHealing() {
		return this.eating || this.retreats;
	}

	private boolean canEat() {
		return !this.eating && this.brain.now() >= this.nextMeal && (this.has(Items.GOLDEN_APPLE) || this.has(Items.ENCHANTED_GOLDEN_APPLE));
	}

	private void eat(float health) {
		boolean great = this.has(Items.ENCHANTED_GOLDEN_APPLE) && (health < NEEDS_GREAT_APPLE || !this.has(Items.GOLDEN_APPLE));

		if (!this.take(great ? Items.ENCHANTED_GOLDEN_APPLE : Items.GOLDEN_APPLE, great ? GREAT_APPLE : APPLE)) {
			return;
		}

		this.body.gameMode.useItem(this.body, this.body.level(), this.body.getMainHandItem(), InteractionHand.MAIN_HAND);

		if (this.body.isUsingItem()) {
			this.eating = true;
			this.eatingSince = this.brain.now();
		} else {
			this.nextMeal = this.brain.now() + REFUSED;
			this.hold(SWORD);
		}
	}

	// Its shield

	private boolean holdsShield() {
		return this.body.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
	}

	boolean isBlocking() {
		return this.body.isUsingItem() && this.body.getUsedItemHand() == InteractionHand.OFF_HAND;
	}

	/** If it could raise its shield now. Not for a while after an axe hit it. */
	boolean canBlock() {
		return !this.eating && !this.body.isUsingItem() && this.holdsShield() && !this.body.getCooldowns().isOnCooldown(this.body.getOffhandItem());
	}

	/** Raises its shield for a while, or keeps it up for longer. Does nothing when it cannot. */
	void block(int ticks) {
		if (this.isBlocking()) {
			this.blocksUntil = Math.max(this.blocksUntil, this.brain.now() + ticks);
			return;
		}

		if (!this.canBlock()) {
			return;
		}

		this.body.gameMode.useItem(this.body, this.body.level(), this.body.getOffhandItem(), InteractionHand.OFF_HAND);
		this.blocksUntil = this.brain.now() + ticks;
	}

	void lower() {
		if (this.isBlocking()) {
			this.body.stopUsingItem();
		}
	}

	// What only some have

	/** What is in the place for a mace or a bow. */
	ItemStack special() {
		return this.body.getInventory().getItem(SPECIAL);
	}

	/** If it has something to glide with, worn or not. */
	boolean hasWings() {
		return this.wearsWings() || this.findChest(true) >= 0;
	}

	/** Where its elytra or its chestplate is that it does not wear, or -1. */
	private int findChest(boolean wings) {
		return this.find(stack -> {
			Equippable worn = stack.get(DataComponents.EQUIPPABLE);
			return worn != null && worn.slot() == EquipmentSlot.CHEST && stack.has(DataComponents.GLIDER) == wings;
		});
	}

	boolean wearsWings() {
		return this.body.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER);
	}

	/** Puts on its elytra, or its chestplate again. */
	void wearWings(boolean wings) {
		if (wings == this.wearsWings()) {
			return;
		}

		Inventory inventory = this.body.getInventory();
		int other = this.findChest(wings);

		if (other < 0 && !wings && inventory.getItem(SPARE).isEmpty()) {
			// It has no chestplate, and only takes the elytra off.
			other = SPARE;
		}

		if (other < 0) {
			return;
		}

		ItemStack worn = this.body.getItemBySlot(EquipmentSlot.CHEST);
		// Makes the sound of putting it on by itself.
		this.body.setItemSlot(EquipmentSlot.CHEST, inventory.getItem(other));
		inventory.setItem(other, worn);
	}

	/** The rocket that pushes it, right after it used one. */
	@Nullable FireworkRocketEntity newestRocket() {
		return this.body.level().getEntitiesOfClass(FireworkRocketEntity.class, this.body.getBoundingBox().inflate(3), rocket -> rocket.getOwner() == this.body)
			.stream().max(Comparator.comparingInt(Entity::getId)).orElse(null);
	}

	/**
	 * Uses something like with a right click, where it looks now, whatever it is and wherever it has it. Something that takes
	 * time, such as a bow, goes on until somebody lets go of it. Gives false when it does not have it.
	 *
	 * @param other if it is used with the other hand. What it holds there comes back right after, unless it takes time
	 */
	boolean useAny(Predicate<ItemStack> wanted, boolean other) {
		if (this.eating) {
			return false;
		}

		InteractionHand hand = other ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;

		if (!other) {
			if (!this.hold(wanted)) {
				return false;
			}
		} else if (!fits(this.body.getOffhandItem(), wanted)) {
			int found = this.find(wanted);

			if (found < 0) {
				return false;
			}

			this.giveBackOther();
			this.borrowed = found;
			this.swapOther(found);
		}

		this.body.gameMode.useItem(this.body, this.body.level(), this.body.getItemInHand(hand), hand);

		if (!this.body.isUsingItem()) {
			this.body.swing(hand);
			this.giveBackOther();
		} else if (this.isBlocking()) {
			this.blocksUntil = this.brain.now() + UNTIL_TOLD;
		}

		return true;
	}

	private void swapOther(int slot) {
		ItemStack held = this.body.getOffhandItem();
		this.body.setItemInHand(InteractionHand.OFF_HAND, this.body.getInventory().getItem(slot));
		this.body.getInventory().setItem(slot, held);
	}

	/** Takes back in its other hand what it had there before it used something else with it. */
	void giveBackOther() {
		if (this.borrowed >= 0) {
			int slot = this.borrowed;
			this.borrowed = -1;
			this.swapOther(slot);
		}
	}

	/** Uses one of these like with a right click, where it looks now. Gives false when nothing came of it. */
	boolean use(Item item, int slot) {
		if (this.eating || !this.take(item, slot)) {
			return false;
		}

		ItemStack stack = this.body.getMainHandItem();
		int before = stack.getCount();
		this.body.gameMode.useItem(this.body, this.body.level(), stack, InteractionHand.MAIN_HAND);
		boolean used = stack.getCount() < before;

		if (used) {
			this.body.swing(InteractionHand.MAIN_HAND);
		}

		return used;
	}

	/** Takes one of these in its hand, and uses it up. */
	boolean spend(Item item, int slot) {
		if (this.eating || !this.take(item, slot)) {
			return false;
		}

		this.body.getMainHandItem().shrink(1);
		this.body.swing(InteractionHand.MAIN_HAND);
		return true;
	}

	/** If it has something to shoot with what it has for that. */
	boolean canShoot() {
		return this.special().getItem() instanceof ProjectileWeaponItem && !this.body.getProjectile(this.special()).isEmpty();
	}

	// Pearls

	/** Throws an ender pearl where it looks now. Gives false when it could not. */
	boolean throwPearl() {
		boolean thrown = this.use(Items.ENDER_PEARL, PEARL);
		this.hold(SWORD);
		return thrown;
	}

	// Ticking

	void tick() {
		if (this.eating && (!this.body.isUsingItem() || this.brain.now() - this.eatingSince > LONGEST_MEAL)) {
			boolean finished = !this.body.isUsingItem();
			this.body.stopUsingItem();
			this.eating = false;
			this.nextMeal = this.brain.now() + (finished ? BETWEEN_MEALS : REFUSED);
			this.hold(SWORD);
		}

		if (this.isBlocking() && this.brain.now() >= this.blocksUntil) {
			this.lower();
		}
	}

	void think() {
		float health = this.body.getHealth() / this.body.getMaxHealth();
		LivingEntity target = this.brain.focus.target();
		this.mindTotem();

		if (health >= this.brain.skill().healBelow()) {
			this.lowSince = -1;
		} else if (this.lowSince < 0) {
			this.lowSince = this.brain.now();
			this.stepsBack = !this.brain.knows(Trick.RETREAT) && this.brain.thinksOf();
		}

		boolean noticed = this.lowSince >= 0 && this.brain.now() - this.lowSince >= this.brain.skill().healDelay();
		boolean alone = target == null || !this.brain.senses.sees() || !this.body.closerThan(target, SAFE_DISTANCE);
		boolean hasTime = target != null && alone;

		if (hasTime && !this.hadTime) {
			this.topsUp = this.brain.thinksOf();
		}

		this.hadTime = hasTime;

		if (this.retreats) {
			long since = this.brain.now() - this.retreatsSince;

			if (this.canEat() && (alone || since > (this.stepsBack ? SHORT_RUN : LONGEST_RUN))) {
				this.eat(health);
			}

			if (this.stepsBack) {
				// Only a few steps. From here on it fights like before, as soon as it is done eating.
				this.retreats = !this.eating && target != null && since <= SHORT_RUN;
				return;
			}

			// Without anything left to eat, running away does not help.
			boolean hopeless = !this.eating && !this.has(Items.GOLDEN_APPLE) && !this.has(Items.ENCHANTED_GOLDEN_APPLE) && since > LONGEST_RUN;
			this.retreats = target != null && health < HEALED && since < LONGEST_RETREAT && !hopeless;
		} else if (noticed && this.canEat()) {
			if ((this.brain.knows(Trick.RETREAT) || this.stepsBack) && !alone) {
				this.retreats = true;
				this.retreatsSince = this.brain.now();
				this.lower();
			} else if (alone || this.body.getRandom().nextFloat() < this.brain.skill().items()) {
				this.lower();
				this.eat(health);
			}
		} else if (hasTime && this.topsUp && health < TOPS_UP && this.canEat()) {
			this.lower();
			this.eat(health);
		}
	}

	/** Takes care that it holds a totem when it could die, or its shield again. */
	void mindTotem() {
		if (this.borrowed < 0) {
			this.mindOffhand((this.body.getHealth() + this.body.getAbsorptionAmount()) / this.body.getMaxHealth());
		}
	}

	/** A totem only helps in a hand. So it takes the place of the shield when it gets dangerous. */
	private void mindOffhand(float health) {
		ItemStack held = this.body.getOffhandItem();
		boolean hasTotem = held.has(DataComponents.DEATH_PROTECTION);
		boolean wantsTotem = health < NEEDS_TOTEM || this.body.fallDistance > DEEP_FALL || hasTotem && health < NEEDS_SHIELD;

		if (wantsTotem == hasTotem || this.isBlocking() && !wantsTotem || this.body.getRandom().nextFloat() > this.brain.skill().items()) {
			return;
		}

		Inventory inventory = this.body.getInventory();

		for (int slot = REST; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack kept = inventory.getItem(slot);

			if (wantsTotem ? kept.has(DataComponents.DEATH_PROTECTION) : kept.has(DataComponents.BLOCKS_ATTACKS)) {
				this.lower();
				inventory.setItem(slot, held);
				this.body.setItemInHand(InteractionHand.OFF_HAND, kept);
				return;
			}
		}
	}

	/** Lets go of everything it is doing. */
	void rest() {
		this.body.stopUsingItem();
		this.giveBackOther();
		this.eating = false;
		this.retreats = false;
	}
}
