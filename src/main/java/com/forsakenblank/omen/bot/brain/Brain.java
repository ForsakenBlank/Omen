package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.bot.Bot;

import java.util.Set;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

/**
 * Lets a bot walk and fight like a player. It knows nothing about who the bot is: what it fights for is its {@link Cause}, how
 * good it is its {@link Skill}, and what only some know are its {@link Trick}s.
 *
 * <p>Every part has its own class: {@link Senses}, {@link Focus} for the target, {@link Footwork} with {@link Navigator} for
 * moving, {@link Swordplay} for attacking, {@link Belt} with {@link Pearls} for items, and {@link Squad} for team play. Moving
 * and hitting happen in every tick. Everything that takes time only happens when it thinks, every few ticks.
 */
public final class Brain {
	private static final int DEEPEST_STEP = 3;
	private static final int DEEPEST_STEP_SOFT = 6;

	private final BrainService service;
	final Bot bot;
	final ServerPlayer body;
	final Cause cause;
	final Set<Trick> tricks;
	private Skill skill;
	private Squad squad;
	final Squad.Part part = new Squad.Part();

	final Senses senses;
	final Focus focus;
	final Navigator navigator;
	final Footwork footwork;
	final Swordplay swordplay;
	final Belt belt;
	final Pearls pearls;
	private long nextThought;

	Brain(BrainService service, Bot bot, Cause cause, Skill skill, Set<Trick> tricks, Squad squad) {
		this.service = service;
		this.bot = bot;
		this.body = bot.body();
		this.cause = cause;
		this.skill = skill;
		this.tricks = tricks;
		this.squad = squad;
		this.senses = new Senses(this);
		this.focus = new Focus(this);
		this.navigator = new Navigator(this);
		this.footwork = new Footwork(this);
		this.swordplay = new Swordplay(this);
		this.belt = new Belt(this);
		this.pearls = new Pearls(this);
		// Not all of them in the same tick.
		this.nextThought = service.now() + this.body.getRandom().nextInt(skill.thinkEvery() + 1);
	}

	// For whoever owns the bot

	/** Call this in every tick while it can do something. */
	public void tick() {
		boolean thinks = this.now() >= this.nextThought;

		if (thinks) {
			this.nextThought = this.now() + this.service.pause(this.skill.thinkEvery());
			this.focus.think();
		}

		this.senses.tick(this.focus.target());

		if (thinks) {
			this.senses.think();
			this.belt.think();
			this.footwork.think();
			this.pearls.think();
		}

		this.belt.tick();
		this.swordplay.prepare();
		this.footwork.tick();
		this.swordplay.strike();
		this.pearls.tick();
	}

	/** Call this instead while it must not do anything. */
	public void rest() {
		this.focus.drop();
		this.belt.rest();
		this.footwork.rest();
	}

	public void setSkill(Skill skill) {
		this.skill = skill;
	}

	/** How long its leader has been too far away to get there, in ticks. */
	public int lostFor() {
		return this.footwork.lostFor();
	}

	public boolean isFighting() {
		return this.focus.target() != null;
	}

	public boolean isHealing() {
		return this.belt.isHealing();
	}

	// For its parts

	long now() {
		return this.service.now();
	}

	Skill skill() {
		return this.skill;
	}

	boolean knows(Trick trick) {
		return this.tricks.contains(trick);
	}

	Squad squad() {
		return this.squad;
	}

	void setSquad(Squad squad) {
		this.squad = squad;
	}

	Paths paths() {
		return this.service.paths;
	}

	private boolean landsSoftly() {
		return this.body.getItemBySlot(EquipmentSlot.FEET).isEnchanted() || this.body.hasEffect(MobEffects.SLOW_FALLING);
	}

	/** How many blocks down it steps while it fights. */
	int deepestStep() {
		return DEEPEST_STEP;
	}

	/** How many blocks down it jumps when that is the way. With enchanted boots that hardly hurts. */
	int deepestJump() {
		return this.landsSoftly() && this.body.getHealth() > this.body.getMaxHealth() / 2 ? DEEPEST_STEP_SOFT : DEEPEST_STEP;
	}

	/** Puts it somewhere else at once, with a sound and particles on both ends. */
	void teleport(ServerLevel level, Vec3 place) {
		this.service.teleport(this.body, level, place);
		this.navigator.stop();
	}
}
