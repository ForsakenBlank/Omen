package com.forsakenblank.omen.bot.brain;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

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
	private static final double SAFE_DISTANCE = 7;
	/** After this it eats, also when someone is still behind it. */
	private static final int LONGEST_RUN = 50;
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
	private long blocksUntil;
	private long changedAt;

	Belt(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	// What it has

	private int find(Item item) {
		Inventory inventory = this.body.getInventory();

		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (inventory.getItem(slot).is(item)) {
				return slot;
			}
		}

		return -1;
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
			ItemStack before = inventory.getItem(slot);
			inventory.setItem(slot, inventory.getItem(found));
			inventory.setItem(found, before);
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

	/** Raises its shield for a while, if it can. */
	void block(int ticks) {
		if (this.eating || this.body.isUsingItem() || !this.holdsShield() || this.body.getCooldowns().isOnCooldown(this.body.getOffhandItem())) {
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
		return this.wearsWings() || this.body.getInventory().getItem(SPARE).has(DataComponents.GLIDER);
	}

	boolean wearsWings() {
		return this.body.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER);
	}

	/** Puts on its elytra, or its chestplate again. */
	void wearWings(boolean wings) {
		if (wings == this.wearsWings() || wings && !this.hasWings()) {
			return;
		}

		Inventory inventory = this.body.getInventory();
		ItemStack worn = this.body.getItemBySlot(EquipmentSlot.CHEST);
		// Makes the sound of putting it on by itself.
		this.body.setItemSlot(EquipmentSlot.CHEST, inventory.getItem(SPARE));
		inventory.setItem(SPARE, worn);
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
		this.mindOffhand(health + this.body.getAbsorptionAmount() / this.body.getMaxHealth());

		if (health >= this.brain.skill().healBelow()) {
			this.lowSince = -1;
		} else if (this.lowSince < 0) {
			this.lowSince = this.brain.now();
		}

		boolean noticed = this.lowSince >= 0 && this.brain.now() - this.lowSince >= this.brain.skill().healDelay();
		boolean alone = target == null || !this.brain.senses.sees() || !this.body.closerThan(target, SAFE_DISTANCE);

		if (this.retreats) {
			long since = this.brain.now() - this.retreatsSince;

			if (this.canEat() && (alone || since > LONGEST_RUN)) {
				this.eat(health);
			}

			// Without anything left to eat, running away does not help.
			boolean hopeless = !this.eating && !this.has(Items.GOLDEN_APPLE) && !this.has(Items.ENCHANTED_GOLDEN_APPLE) && since > LONGEST_RUN;
			this.retreats = target != null && health < HEALED && since < LONGEST_RETREAT && !hopeless;
		} else if (noticed && this.canEat()) {
			if (this.brain.knows(Trick.RETREAT) && !alone) {
				this.retreats = true;
				this.retreatsSince = this.brain.now();
				this.lower();
			} else if (alone || this.body.getRandom().nextFloat() < this.brain.skill().items()) {
				this.lower();
				this.eat(health);
			}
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
		this.eating = false;
		this.retreats = false;
	}
}
