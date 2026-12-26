package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.bot.Bot;
import com.forsakenblank.omen.bot.brain.Brain;
import com.forsakenblank.omen.bot.brain.Cause;
import com.forsakenblank.omen.bot.brain.Outcome;
import com.forsakenblank.omen.bot.brain.SkillLevel;
import com.forsakenblank.omen.bot.motion.Frame;
import com.forsakenblank.omen.bot.motion.Motion;
import com.forsakenblank.omen.bot.motion.Routine;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.null_army.NullRank;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** NUL-17: a bot that plays one move on a test dummy, tells how it went, and leaves. It has everything that the move needs. */
final class MoveTrial implements Bot.Life, Cause {
	private static final int FULL_FOOD = 20;
	/** It stands there for a moment, so that whoever watches sees where it starts. */
	private static final int GETS_READY = 15;
	private static final int STAYS = 30;
	/** When it still did not start after this, it never will. */
	private static final int GIVES_UP = 60;
	private static final int HEALTH_PER_HEART = 2;

	private final OmenServer omen;
	/** Who wants to know, or null for the console. */
	private final @Nullable UUID asked;
	private final String name;
	private final Routine routine;
	private final Dummy dummy;
	private final Brain.Start start;
	private Bot bot;
	private Brain brain;
	private int age;
	private boolean started;
	/** When it leaves, or -1. */
	private int leavesAt = -1;
	private int hits;
	private float damage;

	private MoveTrial(OmenServer omen, @Nullable UUID asked, Move move, Dummy dummy, Brain.Start start) {
		this.omen = omen;
		this.asked = asked;
		this.name = move.name();
		// Without anything that is left to chance.
		Routine normal = move.routine();
		this.routine = new Routine(normal.id(), normal.motion(), normal.needs(), 1, 0, Double.MAX_VALUE, Double.MAX_VALUE, 0, normal.mirrors());
		this.dummy = dummy;
		this.start = start;
	}

	/** Lets one appear where the move starts, seen from the dummy. */
	static MoveTrial start(OmenServer omen, @Nullable UUID asked, Move move, Dummy dummy) throws RefusedException {
		ServerPlayer target = dummy.body();
		ServerLevel level = target.level();
		Motion motion = move.routine().motion();
		Brain.Start start = Brain.findStart(level, motion, target.position());

		if (start == null) {
			throw new RefusedException(Text.tr("move.no_room", "There is not enough room for %s around %s. Try it with a test dummy in an open place.", move.name(), dummy.name()));
		}

		MoveTrial trial = new MoveTrial(omen, asked, move, dummy, start);
		Vec3 way = target.position().subtract(start.place());
		float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		trial.bot = omen.bots.spawn(omen.army.look(omen.army.newName(NullRank.SOLDIER)), ClientInformation.createDefault(), level, start.place(), yaw, trial);
		ServerPlayer body = trial.bot.body();
		omen.army.dress(body);
		Moves.equip(body, move, 1, true);
		trial.brain = omen.brains.add(trial.bot, trial, SkillLevel.EXTREME.skill(), Set.of());
		smoke(body);
		return trial;
	}

	private static void smoke(ServerPlayer body) {
		body.level().sendParticles(ParticleTypes.LARGE_SMOKE, body.getX(), body.getY() + 1, body.getZ(), 30, 0.3, 0.6, 0.3, 0.02);
	}

	boolean isOn(Dummy other) {
		return this.dummy == other;
	}

	ServerPlayer body() {
		return this.bot.body();
	}

	void hit(float damage) {
		this.hits++;
		this.damage += damage;
	}

	// Playing

	@Override
	public void tick(Bot bot) {
		ServerPlayer body = bot.body();
		body.getFoodData().setFoodLevel(FULL_FOOD);
		this.age++;

		if (this.leavesAt >= 0) {
			this.brain.tick();

			if (this.age >= this.leavesAt) {
				this.omen.moves.over(this);
			}

			return;
		}

		if (this.dummy.body().isRemoved()) {
			this.end(Outcome.TARGET_GONE);
			return;
		}

		Frame first = this.routine.motion().start();

		if (!this.started) {
			boolean inAir = !first.has(Frame.GROUND) && !first.has(Frame.WET);

			if (inAir) {
				// Nothing can wait in the air.
				this.brain.launch(this.routine.motion(), this.start);
			}

			if (inAir || this.age >= GETS_READY) {
				this.started = true;
				Outcome outcome = this.brain.perform(this.routine, this.dummy.body());

				if (outcome != Outcome.PLAYS) {
					this.started = this.age >= GIVES_UP || inAir;

					if (this.started) {
						this.end(outcome);
						return;
					}
				}
			}
		}

		this.brain.tick();

		if (this.started && this.brain.outcome() != null && this.brain.outcome() != Outcome.PLAYS) {
			this.end(this.brain.outcome());
		}
	}

	private void end(Outcome outcome) {
		if (this.leavesAt >= 0) {
			return;
		}

		this.leavesAt = this.age + STAYS;
		Component hits = Text.tr("move.trial_hits", "Hits: %s of %s, with %s hearts of damage.", this.hits, this.routine.motion().hits(), Move.number(this.damage / (double) HEALTH_PER_HEART));
		this.tell(outcome == Outcome.DONE
			? Text.tr("move.trial_done", "%s was played to the end. %s", Text.value(this.name), hits)
			: Text.tr("move.trial_stopped", "%s stopped after %s seconds: %s. %s", Text.value(this.name), Move.number(this.played() / (double) Motion.TICKS_PER_SECOND), outcome.describe(), hits));
	}

	private int played() {
		return Math.max(0, this.age - GETS_READY);
	}

	private void tell(Component text) {
		ServerPlayer player = this.asked == null ? null : this.omen.server.getPlayerList().getPlayer(this.asked);

		if (player != null) {
			player.sendSystemMessage(text);
		} else if (this.asked == null) {
			this.omen.server.sendSystemMessage(text);
		}
	}

	void remove() {
		if (!this.body().isRemoved()) {
			smoke(this.body());
		}

		this.omen.brains.remove(this.brain);
		this.omen.bots.remove(this.bot);
		this.omen.freeze.botGone(this.body().getUUID());
	}

	@Override
	public void outOfHealth(Bot bot, DamageSource source) {
		// Such as from falling down after a hit that missed.
		bot.body().setHealth(bot.body().getMaxHealth());
	}

	@Override
	public void gone(Bot bot) {
		this.end(Outcome.STOPPED);
		this.omen.moves.over(this);
	}

	// What it fights for

	@Override
	public @Nullable LivingEntity leader() {
		return null;
	}

	@Override
	public Vec3 post() {
		return this.bot.body().onGround() ? this.bot.body().position() : this.start.place();
	}

	/** Only for the move. Before and after it, it leaves the dummy alone. */
	@Override
	public List<LivingEntity> enemies() {
		return this.started && this.leavesAt < 0 ? List.of(this.dummy.body()) : List.of();
	}

	@Override
	public boolean spares(LivingEntity other) {
		return other != this.dummy.body() || !this.started || this.leavesAt >= 0;
	}

	@Override
	public Object side() {
		return this;
	}
}
