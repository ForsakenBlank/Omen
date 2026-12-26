package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.bot.motion.Act;
import com.forsakenblank.omen.bot.motion.Axis;
import com.forsakenblank.omen.bot.motion.Frame;
import com.forsakenblank.omen.bot.motion.Motion;
import com.forsakenblank.omen.bot.motion.Need;
import com.forsakenblank.omen.rules.tracking.Maces;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Predicate;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * NUL-17: writes down what one player does against somebody, tick by tick. It only looks at what the server knows anyway, so it
 * works for players without Omen too. Where they are and look is measured once in every tick, and everything else is noted when
 * it happens.
 */
final class MoveRecorder {
	/** Moving less than this is standing still. */
	private static final double MOVED = 0.05;
	private static final float LOOKED = 3;
	private static final int SHORTEST = 5;
	private static final int MOST_NOTES = 1000;
	/** What stays after the last thing that happened, when they only walk around from then on. */
	private static final int AFTERWARDS = 20;
	private static final int BREATH = 3;
	private static final double JUMPS = 0.2;
	/** So many degrees off, something still counts as aimed at the target. What flies in a bow is aimed higher. */
	private static final float AIMS = 14;
	private static final float AIMS_HIGHER = 35;

	enum State {
		GOES_ON,
		/** The target died or is gone, or it is long enough. What there is until now is the move. */
		OVER,
		/** Flying in creative mode, which no bot can do. The same as over. */
		FLIES,
		/** They died or went to another world, so there is no use in it. */
		LOST
	}

	/** One tick, still with places in the world. */
	private record Sample(Vec3 place, Vec3 target, float yaw, float pitch, int flags) {
		private boolean isSame(Sample other) {
			return this.place.closerThan(other.place, MOVED) && Math.abs(Mth.degreesDifference(this.yaw, other.yaw)) < LOOKED && Math.abs(this.pitch - other.pitch) < LOOKED;
		}
	}

	/** Something that happened. What it looks like from the target is only known when the direction of the move is. */
	@FunctionalInterface
	private interface Later {
		Act make(Axis axis);
	}

	private record Note(int at, Later act, Weight weight) {
	}

	/** What something that happened means for where a move begins and ends. */
	private enum Weight {
		/** Such as taking something in the hand. */
		NOTHING,
		/** A move can begin with it. After the last hit, people still jump while they walk away. */
		BEGINS,
		/** It also is a reason not to end before it. */
		COUNTS
	}

	/** An ender pearl on its way. */
	private static final class Thrown {
		/** Where the target was when it was thrown. */
		private final Vec3 target;
		private @Nullable ThrownEnderpearl pearl;
		private @Nullable Vec3 last;
		private @Nullable Vec3 landed;

		private Thrown(Vec3 target) {
			this.target = target;
		}
	}

	final ServerPlayer player;
	final LivingEntity target;
	private final ServerLevel level;
	private final int longest;
	private final List<Sample> samples = new ArrayList<>();
	private final List<Note> notes = new ArrayList<>();
	private final List<Thrown> pearls = new ArrayList<>();
	private final List<ItemStack> items = new ArrayList<>();
	private boolean begun;
	private Need held;
	private boolean wings;
	private boolean glides;
	private boolean uses;
	private int hits;
	private float damage;

	/** @param longest in ticks */
	MoveRecorder(ServerPlayer player, LivingEntity target, int longest) {
		this.player = player;
		this.target = target;
		this.level = player.level();
		this.longest = Math.min(longest, Motion.LONGEST);
		this.held = Need.of(player.getMainHandItem());
		this.wings = this.wearsWings();
		this.glides = player.isFallFlying();
	}

	int hits() {
		return this.hits;
	}

	boolean hasBegun() {
		return this.begun;
	}

	/** In ticks. */
	int length() {
		return this.begun ? this.samples.size() : 0;
	}

	/** In half hearts. */
	int damage() {
		return Math.round(this.damage);
	}

	List<ItemStack> items() {
		return this.items;
	}

	private boolean wearsWings() {
		return this.player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER);
	}

	// Noting

	private void note(Weight weight, IntFunction<Later> act) {
		if (weight != Weight.NOTHING && !this.begun) {
			this.begin();
		}

		if (this.begun && this.notes.size() < MOST_NOTES) {
			// It belongs to the tick that is measured next.
			int at = this.samples.size();
			this.notes.add(new Note(at, act.apply(at), weight));
		}
	}

	private void begin() {
		this.begun = true;
		Need first = this.held;

		if (this.samples.isEmpty()) {
			this.samples.add(this.look());
		}

		if (!first.isNothing()) {
			this.notes.add(new Note(0, axis -> new Act.Hold(0, first), Weight.NOTHING));
		}
	}

	/** Keeps one of what was used, so that bots can get the same. */
	private void keep(ItemStack used) {
		if (!used.isEmpty() && this.items.stream().noneMatch(stack -> ItemStack.isSameItemSameComponents(stack, used)) && this.items.stream().noneMatch((Predicate<ItemStack>) Need.of(used))) {
			ItemStack one = used.copyWithCount(1);
			Maces.takeId(one);
			this.items.add(one);
		}
	}

	/** What changed since the last time, in the order in which it can happen. Comes before everything else that is noted. */
	private void noteChanges() {
		Need held = Need.of(this.player.getMainHandItem());

		if (!held.equals(this.held)) {
			this.held = held;

			if (!held.isNothing()) {
				this.note(Weight.NOTHING, at -> axis -> new Act.Hold(at, held));
			}
		}

		boolean wings = this.wearsWings();

		if (wings != this.wings) {
			this.wings = wings;
			this.note(Weight.COUNTS, at -> axis -> new Act.Wings(at, wings));
		}

		if (wings) {
			this.keep(this.player.getItemBySlot(EquipmentSlot.CHEST));
		}

		boolean glides = this.player.isFallFlying();

		if (glides && !this.glides) {
			this.note(Weight.COUNTS, at -> axis -> new Act.Glide(at));
		}

		this.glides = glides;
	}

	/** They hit someone. @param stabs with the attack of a spear, which hits whoever is in front of it */
	void attacked(@Nullable Entity entity, boolean stabs) {
		if (!stabs && entity != this.target) {
			return;
		}

		this.noteChanges();
		ItemStack weapon = this.player.getMainHandItem();
		Need item = Need.of(weapon);
		boolean falls = !this.player.onGround() && !this.player.isInWater() && !this.player.isFallFlying() && this.player.fallDistance > 0;
		boolean sprints = this.player.isSprinting() && !falls;
		float charge = this.player.getAttackStrengthScale(0.5F);
		float fall = falls ? (float) this.player.fallDistance : 0;
		this.hits++;

		if (!item.isNothing()) {
			this.keep(weapon);
		}

		this.note(Weight.COUNTS, at -> axis -> new Act.Hit(at, item, stabs, sprints, charge, fall));
	}

	/** They click with the right mouse button. */
	void used(InteractionHand hand) {
		ItemStack stack = this.player.getItemInHand(hand);
		Need item = Need.of(stack);

		if (item.isNothing() || this.player.isUsingItem() || !Need.isUsable(stack, this.player.isFallFlying()) || this.player.getCooldowns().isOnCooldown(stack)) {
			return;
		}

		this.noteChanges();
		this.keep(stack);

		if (item.is(Items.BOW) || item.is(Items.CROSSBOW)) {
			this.keep(this.player.getProjectile(stack));
		}

		float yaw = this.player.getYRot();
		float pitch = this.player.getXRot();
		Vec3 way = this.target.getBoundingBox().getCenter().subtract(this.player.getEyePosition());
		float direct = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
		float straight = (float) -Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance()));
		// A rocket pushes where they look, whoever is there.
		boolean aimed = !item.is(Items.FIREWORK_ROCKET) && Math.abs(Mth.degreesDifference(yaw, direct)) < AIMS && pitch - straight < AIMS && straight - pitch < AIMS_HIGHER;
		boolean other = hand == InteractionHand.OFF_HAND;
		Thrown thrown = item.is(Items.ENDER_PEARL) ? new Thrown(this.target.position()) : null;

		if (thrown != null) {
			this.pearls.add(thrown);
		}

		this.note(Weight.COUNTS, at -> axis -> new Act.Use(at, item, other, aimed && thrown == null, axis.toYaw(yaw), pitch,
			thrown == null || thrown.landed == null ? null : axis.toSpot(thrown.landed.subtract(thrown.target))));
	}

	void dealt(float damage) {
		this.damage += damage;
	}

	// Every tick

	private Sample look() {
		int flags = (this.player.onGround() ? Frame.GROUND : 0) | (this.player.isFallFlying() ? Frame.GLIDES : 0) | (this.player.isInWater() ? Frame.WET : 0)
			| (this.player.isSprinting() ? Frame.SPRINTS : 0) | (this.player.isShiftKeyDown() ? Frame.SNEAKS : 0);
		return new Sample(this.player.position(), this.target.position(), Mth.wrapDegrees(this.player.getYRot()), Mth.clamp(this.player.getXRot(), -90, 90), flags);
	}

	State tick() {
		if (!this.player.isAlive() || this.player.isRemoved() || this.player.level() != this.level || this.player.isSpectator()) {
			return State.LOST;
		}

		if (!this.target.isAlive() || this.target.isRemoved() || this.target.level() != this.level) {
			return State.OVER;
		}

		if (this.player.getAbilities().flying) {
			return State.FLIES;
		}

		this.noteChanges();
		this.followPearls();
		Sample now = this.look();

		if (!this.begun) {
			if (this.samples.isEmpty() || now.isSame(this.samples.getFirst())) {
				this.samples.clear();
				this.samples.add(now);
				return State.GOES_ON;
			}

			this.begin();
		}

		Sample before = this.samples.getLast();

		if ((before.flags & Frame.GROUND) != 0 && (now.flags & Frame.GROUND) == 0 && now.place.y - before.place.y > JUMPS) {
			this.note(Weight.BEGINS, at -> axis -> new Act.Jump(at));
		}

		boolean uses = this.player.isUsingItem();

		if (this.uses && !uses) {
			this.note(Weight.COUNTS, at -> axis -> new Act.Release(at));
		}

		this.uses = uses;
		this.samples.add(now);
		return this.samples.size() >= this.longest ? State.OVER : State.GOES_ON;
	}

	private void followPearls() {
		for (Thrown thrown : this.pearls) {
			if (thrown.landed != null) {
				continue;
			}

			if (thrown.pearl == null) {
				// The newest one that no other throw belongs to. Older ones can wait somewhere in a bubble column.
				thrown.pearl = this.player.getEnderPearls().stream().filter(pearl -> this.pearls.stream().noneMatch(other -> other.pearl == pearl))
					.min(Comparator.comparingInt(pearl -> pearl.tickCount)).orElse(null);
			}

			if (thrown.pearl != null) {
				if (thrown.pearl.isRemoved()) {
					// They stand where it landed now.
					thrown.landed = thrown.last != null && this.player.position().closerThan(thrown.last, 6) ? this.player.position() : thrown.last;
				} else {
					thrown.last = thrown.pearl.position();
				}
			}
		}
	}

	// The end

	/** What they did, without the time before and after it. Null when that was next to nothing. */
	@Nullable Motion finish() {
		int end = Math.min(this.samples.size(), this.lastTick() + 1);

		if (!this.begun || end < SHORTEST) {
			return null;
		}

		Sample first = this.samples.getFirst();
		Axis axis = Axis.of(first.place, first.target, first.yaw, false);
		List<Frame> frames = this.samples.subList(0, end).stream()
			.map(sample -> new Frame(axis.toSpot(sample.place.subtract(sample.target)), axis.toYaw(sample.yaw), sample.pitch, sample.flags)).toList();
		List<Act> acts = this.notes.stream().filter(note -> note.at < end).map(note -> note.act.make(axis)).toList();
		return new Motion(frames, acts);
	}

	/** The last tick that belongs to it. */
	private int lastTick() {
		int last = 0;

		for (int at = 1; at < this.samples.size(); at++) {
			Sample now = this.samples.get(at);

			if (!now.isSame(this.samples.get(at - 1)) || (now.flags & Frame.GROUND) == 0) {
				last = at;
			}
		}

		int done = this.notes.stream().filter(note -> note.weight == Weight.COUNTS).mapToInt(Note::at).max().orElse(-1);
		last = Math.max(last, done) + BREATH;

		if (done < 0) {
			return last;
		}

		// After the last hit they only walk to wherever they can stop it. Before that, they have to come down again.
		int landed = done;

		while (landed < this.samples.size() - 1 && (this.samples.get(landed).flags & Frame.GROUND) == 0) {
			landed++;
		}

		return Math.min(last, landed + AFTERWARDS);
	}
}
