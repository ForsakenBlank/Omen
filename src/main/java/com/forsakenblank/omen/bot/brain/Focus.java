package com.forsakenblank.omen.bot.brain;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import org.jspecify.annotations.Nullable;

/** Decides who a bot fights. In a group with a leader that knows how, that one decides, see {@link Squad}. */
final class Focus {
	/** Further away from its leader than this, it lets go of everyone and comes back. */
	static final double LEASH = 48;
	/** Someone who hits it from this close goes first... */
	private static final double IN_THE_FACE = 4;
	/** ...unless the one it should fight is about as close. */
	private static final double BUSY = 7;
	private static final int IGNORED_FOR = 200;

	private final Brain brain;
	private final ServerPlayer body;
	private @Nullable LivingEntity target;
	private @Nullable LivingEntity ignored;
	private long ignoredSince;
	/** Who it stays with until it is told otherwise, or null. */
	private @Nullable LivingEntity held;

	Focus(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	/** Who it fights now, or null. Never someone who is hidden, dead or in another world. */
	@Nullable LivingEntity target() {
		if (this.target != null && !Senses.isThere(this.body, this.target)) {
			this.target = null;
		}

		return this.target;
	}

	/** Stays with this one as long as it can be fought, such as in the middle of a move. Null to choose freely again. */
	void hold(@Nullable LivingEntity target) {
		this.held = target;

		if (target != null) {
			this.target = target;
		}
	}

	void think() {
		if (this.held != null && this.brain.senses.mayFight(this.held)) {
			this.target = this.held;
			return;
		}

		LivingEntity next = this.choose();

		// It lost them, and does not find them again before it sees them.
		if (next != null && next == this.target && this.brain.senses.unseenFor() > this.brain.skill().memory()) {
			this.ignored = next;
			this.ignoredSince = this.brain.now();
			next = this.choose();
		}

		this.target = next;
	}

	void drop() {
		this.target = null;
	}

	/** If this one can be fought now. */
	boolean isFair(@Nullable LivingEntity other) {
		return this.brain.senses.mayFight(other) && this.isInReach(other) && !this.isIgnored(other);
	}

	private boolean isIgnored(LivingEntity other) {
		if (other != this.ignored) {
			return false;
		}

		if (this.brain.now() - this.ignoredSince > IGNORED_FOR || this.brain.senses.canSee(other)) {
			this.ignored = null;
			return false;
		}

		return true;
	}

	/** It never follows someone far away from its leader. */
	private boolean isInReach(LivingEntity other) {
		LivingEntity leader = this.brain.cause.leader();
		return leader == null || leader.level() == this.body.level() && this.body.distanceToSqr(leader) < LEASH * LEASH && other.distanceToSqr(leader) < LEASH * LEASH;
	}

	private @Nullable LivingEntity choose() {
		LivingEntity shared = this.brain.part.focus;
		LivingEntity attacker = this.body.getLastHurtByMob();
		LivingEntity wanted = this.isFair(shared) ? shared : null;

		if (wanted == null) {
			for (LivingEntity enemy : this.brain.cause.enemies()) {
				if (this.isFair(enemy)) {
					wanted = enemy;
					break;
				}
			}
		}

		if (attacker != null && attacker != wanted && this.isFair(attacker)
			&& (wanted == null || this.body.closerThan(attacker, IN_THE_FACE) && !this.body.closerThan(wanted, BUSY))) {
			return attacker;
		}

		return wanted == null ? this.brain.squad().attackerOf(this.brain) : wanted;
	}
}
