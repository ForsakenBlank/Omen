package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.bot.motion.Act;
import com.forsakenblank.omen.bot.motion.Axis;
import com.forsakenblank.omen.bot.motion.Frame;
import com.forsakenblank.omen.bot.motion.Motion;
import com.forsakenblank.omen.bot.motion.Need;
import com.forsakenblank.omen.bot.motion.Routine;
import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.RuleSettings;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WindChargeItem;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * NUL-17: plays what the bot learned, see {@link Routine}. Its body is moved by the normal rules of the game, with the keys that
 * a player has. It follows the recorded way around its target of now: every tick it finds out which tick of the recording fits
 * best to where it is, goes to where it should be next, and does what happens at that moment. For a hit it waits a bit until it
 * is close enough. When it cannot work anymore it stops, and everything else goes on like always.
 *
 * <p>It does not have to start exactly like in the recording. The difference gets smaller on the way to the first hit.
 */
final class Performer extends Craft {
	/** After it decided not to play one, it does not think about it again for this long, in ticks. */
	private static final int DECIDES_EVERY = 40;
	private static final int BREATHER = 60;
	/** Bots that are bad with items think of it less often. */
	private static final float AT_LEAST = 0.3F;
	/** Below this part of the health at which it eats, it stops when it stands on the ground. */
	private static final float BADLY_HURT = 0.6F;

	/** How many ticks of the recording it can catch up in one. */
	private static final int CATCHES_UP = 3;
	private static final double STEP_COST = 0.25;
	private static final int HELD_AT_LEAST = 50;
	private static final int LATE = 100;
	/** How far away from its way it can be, on foot and in the air, and for how long. */
	private static final double LOST = 4.5;
	private static final double LOST_IN_AIR = 8;
	private static final double LOST_GLIDING = 12;
	private static final int LOST_FOR = 15;
	private static final int UNSAFE_FOR = 6;
	private static final int SETTLES_BY = 12;

	private static final int LEAD = 3;
	private static final double CORRECTS = 0.25;
	private static final double WALKS = 0.2;
	private static final double RUNS_FROM = 0.23;
	private static final double STANDS = 0.03;
	/** Looking this much away from the target still counts as looking at it. */
	private static final float WATCHES = 35;
	private static final float QUICK_TURN = 45;

	/** So many ticks before it is meant to, it can hit when it gets the chance. */
	private static final int EARLY = 8;
	private static final int DIVES_IN = 25;
	private static final float CHARGE_OFF = 0.12F;
	private static final double SMASHES_FROM = 1.6;
	private static final double SPEAR_MARGIN = 0.1;
	/** How often it misses on purpose is its aim error divided by this. */
	private static final float NEVER_HITS = 25;

	/** How it finds out where to look while it glides. */
	private static final int HORIZON = 12;
	private static final int LAST_HORIZON = 20;
	private static final int PLANS_EVERY = 2;
	private static final float[] PITCHES = {-36, -24, -12, 0, 12, 24, 36};
	private static final float[] TURNS = {0, 18, -18, 40, -40};
	private static final float[] FINE = {-6, 0, 6};
	private static final double TURN_COST = 0.004;
	private static final int MOST_EXTRA_ROCKETS = 3;
	private static final double BEHIND = 3;
	private static final double SLOW_FLIGHT = 0.9;

	private static final double CHECKS_EVERY = 1.6;
	/** Nobody gets this far in one tick by moving. */
	private static final double TELEPORTED = 5;
	private static final int MOST_CHECKS = 80;
	private static final int LONGEST_LANDING = 240;
	private static final double HIGH_UP = 5;
	private static final int DIRECTIONS = 16;

	/** How fast these are in Minecraft. */
	private static final double TRIDENT_SPEED = 2.5;
	private static final double THROWN_SPEED = 1.5;

	private enum Stage {
		IDLE,
		PLAYS,
		/** Glides down after a move that ended in the air. */
		LANDS
	}

	/** What came of one thing in the recording. */
	private enum Step {
		DONE,
		/** Not yet. The recording stands still until then. */
		WAITS
	}

	private Stage stage = Stage.IDLE;
	private long since;
	private @Nullable Routine routine;
	private @Nullable LivingEntity target;
	private Axis axis = new Axis(0, 1, 1);
	/** How far next to the start of the recording it started. */
	private Vec3 startsOff = Vec3.ZERO;
	/** By this tick of the recording it is on the recorded way. */
	private int settlesBy;
	/** The tick of the recording where it is. */
	private int cursor;
	private int nextAct;
	/** How long it waits for the next act, how often it stood still at all, and how long it has been lost, in ticks. */
	private int waits;
	private int held;
	private int lost;
	private int unsafe;
	/** How many ticks it is behind the recording. */
	private int late;
	/** The height of the ground below its target, so that a jump of that one does not count. */
	private double ground;
	private boolean misses;
	private boolean jumps;
	private int extraRockets;
	private @Nullable FireworkRocketEntity rocket;
	private float yaw;
	private float pitch;
	private long plannedAt;
	private @Nullable Outcome outcome;
	private long decidesAt;
	/** When it played each of them the last time. */
	private final Map<String, Long> playedAt = new HashMap<>();

	Performer(Brain brain) {
		super(brain);
	}

	@Override
	boolean isBusy() {
		return this.stage != Stage.IDLE;
	}

	@Nullable Outcome outcome() {
		return this.outcome;
	}

	private void go(Stage stage) {
		this.stage = stage;
		this.since = this.brain.now();
	}

	private int age() {
		return (int) (this.brain.now() - this.since);
	}

	// Deciding

	@Override
	void think() {
		if (this.stage == Stage.PLAYS) {
			this.brain.belt.mindTotem();

			if (!this.brain.senses.mayFight(this.target)) {
				this.stop(Outcome.TARGET_GONE);
			}

			return;
		}

		LivingEntity target = this.brain.focus.target();

		if (this.stage != Stage.IDLE || this.brain.now() < this.decidesAt || target == null || !this.brain.senses.sees() || this.brain.belt.isHealing() || this.brain.caution.refuge() != null) {
			return;
		}

		List<Routine> fitting = this.brain.cause.routines().stream()
			.filter(routine -> this.brain.now() - this.playedAt.getOrDefault(routine.id(), -(long) routine.pause()) >= routine.pause() && this.check(routine, target) == Outcome.PLAYS).toList();

		if (fitting.isEmpty()) {
			return;
		}

		this.decidesAt = this.brain.now() + DECIDES_EVERY;
		Routine picked = fitting.get(this.body.getRandom().nextInt(fitting.size()));

		if (this.body.getRandom().nextFloat() < picked.chance() * (AT_LEAST + (1 - AT_LEAST) * this.brain.skill().items())) {
			this.play(picked, target);
		}
	}

	/** If the situation is like at the start of it, apart from the room that it needs. */
	private Outcome check(Routine routine, LivingEntity target) {
		Motion motion = routine.motion();
		Frame start = motion.start();
		boolean glides = this.body.isFallFlying();

		if (this.brain.isBusy() && !(glides && start.has(Frame.GLIDES))) {
			return Outcome.BUSY;
		}

		if (start.has(Frame.GLIDES) != glides || start.has(Frame.WET) != this.body.isInWater() || start.has(Frame.GROUND) != this.body.onGround()) {
			return Outcome.WRONG_STATE;
		}

		Vec3 way = this.body.position().subtract(target.position());

		if (Math.abs(way.horizontalDistance() - motion.distance()) > routine.distanceOff()) {
			return Outcome.WRONG_DISTANCE;
		}

		if (Math.abs(way.y - motion.height()) > routine.heightOff()) {
			return Outcome.WRONG_HEIGHT;
		}

		if (this.body.getHealth() < this.body.getMaxHealth() * routine.healthFrom()) {
			return Outcome.TOO_WEAK;
		}

		return this.checkItems(routine);
	}

	private Outcome checkItems(Routine routine) {
		for (Map.Entry<Need, Integer> need : routine.needs().entrySet()) {
			if (this.brain.belt.count(need.getKey()) < need.getValue()) {
				return Outcome.MISSING_ITEM;
			}

			if (need.getKey().equals(Need.WINGS) && Mechanics.isOff(RuleSettings.ELYTRA) || need.getKey().is(Items.MACE) && Mechanics.isOff(RuleSettings.MACE_HITS)) {
				return Outcome.SWITCHED_OFF;
			}
		}

		return Outcome.PLAYS;
	}

	/** Starts one right now. Gives {@link Outcome#PLAYS}, or why it cannot. */
	Outcome play(Routine routine, LivingEntity target) {
		Outcome fits = this.check(routine, target);

		if (fits != Outcome.PLAYS) {
			return fits;
		}

		Motion motion = routine.motion();
		int settlesBy = settlesBy(motion);
		boolean mirrored = routine.mirrors() && this.body.getRandom().nextBoolean();
		Axis found = null;

		for (int tries = 0; tries < (routine.mirrors() ? 2 : 1) && found == null; tries++) {
			Axis axis = Axis.of(this.body.position(), target.position(), this.body.getYRot(), mirrored);
			found = hasRoom(this.body.level(), motion, axis, target.position(), this.body.position(), settlesBy) ? axis : null;
			mirrored = !mirrored;
		}

		if (found == null) {
			return Outcome.NO_ROOM;
		}

		this.brain.takeOver(this);
		this.brain.belt.lower();
		this.brain.navigator.stop();
		this.brain.focus.hold(target);
		this.routine = routine;
		this.target = target;
		this.axis = found;
		this.startsOff = this.body.position().subtract(target.position()).subtract(found.toWorld(motion.start().spot()));
		this.settlesBy = settlesBy;
		this.cursor = 0;
		this.nextAct = 0;
		this.waits = 0;
		this.held = 0;
		this.lost = 0;
		this.unsafe = 0;
		this.late = 0;
		this.ground = target.getY();
		this.misses = this.aimsBadly();
		this.extraRockets = 0;
		this.rocket = null;
		this.plannedAt = -PLANS_EVERY;
		this.outcome = Outcome.PLAYS;
		this.playedAt.put(routine.id(), this.brain.now());
		this.go(Stage.PLAYS);
		return Outcome.PLAYS;
	}

	/** On the way to the first hit it gets to exactly where it should be. */
	private static int settlesBy(Motion motion) {
		int first = motion.firstHit();
		return Math.max(SETTLES_BY, first >= 0 ? first : motion.length() / 2);
	}

	/** Looks for a place around someone from where there is room for a whole motion. Null when there is none. */
	static Brain.@Nullable Start findStart(Level level, Motion motion, Vec3 anchor) {
		Frame first = motion.start();
		double angle = level.getRandom().nextDouble() * Mth.TWO_PI;

		for (int i = 0; i < DIRECTIONS; i++) {
			Axis axis = new Axis(Math.cos(angle), Math.sin(angle), 1);
			Vec3 place = anchor.add(axis.toWorld(first.spot()));
			angle += Mth.TWO_PI / DIRECTIONS;

			if (!level.isLoaded(BlockPos.containing(place))) {
				continue;
			}

			boolean stands = first.has(Frame.GROUND) || first.has(Frame.WET);

			if (stands) {
				place = Ground.find(level, place.x, place.y, place.z, 2, 3, first.has(Frame.WET));
			}

			if (place != null && Ground.isRoomy(level, place) && hasRoom(level, motion, axis, anchor, place, settlesBy(motion))) {
				return new Brain.Start(place, stands ? Vec3.ZERO : axis.toWorld(motion.frame(1).spot()).subtract(axis.toWorld(first.spot())));
			}
		}

		return null;
	}

	/** Puts it in the air like at the start of a motion. */
	void launch(Motion motion, Vec3 speed) {
		if (motion.start().has(Frame.GLIDES)) {
			this.brain.belt.wearWings(true);
			this.body.tryToStartFallFlying();
		}

		this.body.setDeltaMovement(speed);
	}

	private boolean aimsBadly() {
		return this.body.getRandom().nextFloat() < this.brain.skill().aimError() / NEVER_HITS;
	}

	/**
	 * If somebody could follow the whole way of a motion. Only looks at places that are loaded.
	 *
	 * @param anchor    where the target is
	 * @param from      where they start
	 * @param settlesBy the tick from which on they are on the recorded way
	 */
	static boolean hasRoom(Level level, Motion motion, Axis axis, Vec3 anchor, Vec3 from, int settlesBy) {
		Vec3 startsOff = from.subtract(anchor).subtract(axis.toWorld(motion.start().spot()));
		Vec3 before = from;
		int checks = 0;

		for (int at = 1; at < motion.length() && checks < MOST_CHECKS; at++) {
			Frame frame = motion.frame(at);
			Vec3 place = anchor.add(axis.toWorld(frame.spot())).add(startsOff.scale(share(at, settlesBy)));

			if (at < motion.length() - 1 && place.distanceToSqr(before) < CHECKS_EVERY * CHECKS_EVERY) {
				continue;
			}

			checks++;

			if (!level.isLoaded(BlockPos.containing(place))) {
				return false;
			}

			if (frame.has(Frame.GROUND) || frame.has(Frame.WET)) {
				// The ground can be a bit higher or lower here.
				place = Ground.find(level, place.x, place.y, place.z, 2, 3, frame.has(Frame.WET));
			} else if (!Ground.isRoomy(level, place)) {
				place = place.add(0, 0.6, 0);
				place = Ground.isRoomy(level, place) ? place : null;
			}

			// What is in between only matters for someone who moves there.
			boolean teleports = frame.spot().distanceTo(motion.frame(at - 1).spot()) > TELEPORTED;

			if (place == null || !teleports && !Ground.isVisible(level, before.add(0, 1, 0), place.add(0, 1, 0))) {
				return false;
			}

			before = place;
		}

		return true;
	}

	/** How much of the difference at the start is left at a tick. */
	private static double share(int at, int settlesBy) {
		return Math.max(0, 1 - (double) at / settlesBy);
	}

	// Playing

	@Override
	boolean tick() {
		switch (this.stage) {
			case IDLE -> {
				return false;
			}
			case PLAYS -> this.play();
			case LANDS -> this.land();
		}

		return true;
	}

	private Motion motion() {
		return this.routine.motion();
	}

	/** Where it should be at a tick of the recording. */
	private Vec3 place(int at) {
		Vec3 seen = this.brain.senses.place();
		return new Vec3(seen.x, this.ground, seen.z).add(this.axis.toWorld(this.motion().frame(at).spot())).add(this.startsOff.scale(share(at + this.late, this.settlesBy)));
	}

	private void play() {
		LivingEntity target = this.target;

		if (!Senses.isThere(this.body, target) || this.brain.focus.target() != target) {
			this.stop(Outcome.TARGET_GONE);
			return;
		}

		if (this.age() > this.motion().length() * 2 + LATE) {
			this.stop(Outcome.TOO_SLOW);
			return;
		}

		if (target.onGround() || Math.abs(target.getY() - this.ground) > 1.6) {
			this.ground = this.brain.senses.place().y;
		}

		this.jumps = false;
		// Minecraft only knows it for players with a game, and spears and everything that is thrown ask for it.
		this.body.setKnownMovement(this.body.getDeltaMovement());
		this.follow(target);

		if (this.stage == Stage.PLAYS) {
			this.move(target);
		}
	}

	/** Finds out where it is in the recording, and does what happens there. */
	private void follow(LivingEntity target) {
		int next = this.divesIn(this.findCursor());
		List<Act> acts = this.motion().acts();

		if (this.stage != Stage.PLAYS) {
			return;
		}

		while (this.nextAct < acts.size()) {
			Act act = acts.get(this.nextAct);
			boolean early = act instanceof Act.Hit hit && act.at() > next && act.at() - next <= EARLY && this.canHit(hit, target);

			if (act.at() > next && !early) {
				break;
			}

			Step step = this.act(act, target);

			if (this.stage != Stage.PLAYS) {
				return;
			}

			if (step == Step.WAITS) {
				this.waits++;
				next = act.at();
				break;
			}

			this.nextAct++;
			this.waits = 0;
			next = Math.max(next, act.at());
		}

		this.late += next == this.cursor ? 1 : 0;
		this.cursor = next;

		if (this.nextAct >= acts.size() && this.cursor >= this.motion().length() - 1) {
			this.stop(Outcome.DONE);
		} else if (this.body.onGround() && this.body.getHealth() < this.body.getMaxHealth() * this.brain.skill().healBelow() * BADLY_HURT
			&& (this.brain.belt.has(Items.GOLDEN_APPLE) || this.brain.belt.has(Items.ENCHANTED_GOLDEN_APPLE)) && this.waits == 0) {
			this.stop(Outcome.HURT);
		} else {
			this.checkCourse();
		}
	}

	/** The tick of the recording that fits best to where it is, a bit further than the last one. Never past something that did not happen yet. */
	private int findCursor() {
		int limit = this.motion().length() - 1;

		if (this.nextAct < this.motion().acts().size()) {
			limit = Math.min(limit, Math.max(this.cursor, this.motion().acts().get(this.nextAct).at()));
		}

		int best = Math.min(this.cursor + 1, limit);
		double lowest = Double.MAX_VALUE;

		for (int at = this.cursor; at <= Math.min(this.cursor + CATCHES_UP, limit); at++) {
			double cost = this.place(at).distanceTo(this.body.position()) + Math.abs(at - this.cursor - 1) * STEP_COST;

			if (cost < lowest) {
				best = at;
				lowest = cost;
			}
		}

		if (best == this.cursor && best < limit && ++this.held > HELD_AT_LEAST + this.motion().length() / 2) {
			this.stop(Outcome.TOO_SLOW);
		}

		return best;
	}

	/** On the way down it is there sooner or later than in the recording. When it gets close, everything up to the hit happens now. */
	private int divesIn(int next) {
		if (!this.body.isFallFlying()) {
			return next;
		}

		List<Act> acts = this.motion().acts();

		for (int i = this.nextAct; i < acts.size(); i++) {
			Act act = acts.get(i);

			if (act instanceof Act.Hit hit) {
				Vec3 left = this.brain.senses.place().subtract(this.body.position());
				double speed = this.body.getDeltaMovement().length();
				double close = 3.2 + speed * 2;
				boolean near = left.lengthSqr() < close * close && -left.y < 4 - this.body.getDeltaMovement().y * 3;
				return near && hit.fall() > Motion.SMASHES_FROM && act.at() - next <= DIVES_IN ? Math.max(next, act.at() - 1) : next;
			}

			if (!(act instanceof Act.Hold || act instanceof Act.Wings)) {
				break;
			}
		}

		return next;
	}

	private void checkCourse() {
		boolean flies = !this.body.onGround();
		Vec3 off = this.place(this.cursor).subtract(this.body.position());
		// How high the ground is can be different here.
		double away = flies ? off.length() : off.horizontalDistance();
		this.lost = away > (this.body.isFallFlying() ? LOST_GLIDING : flies ? LOST_IN_AIR : LOST) ? this.lost + 1 : 0;

		if (this.lost > LOST_FOR) {
			this.stop(Outcome.OFF_COURSE);
		}
	}

	// What happens

	private Step act(Act act, LivingEntity target) {
		return switch (act) {
			case Act.Jump jump -> this.jump();
			case Act.Hold hold -> {
				this.brain.belt.hold(hold.item());
				yield Step.DONE;
			}
			case Act.Hit hit -> this.hit(hit, target);
			case Act.Use use -> this.use(use, target);
			case Act.Release release -> this.release(target);
			case Act.Glide glide -> this.glide();
			case Act.Wings wings -> this.wear(wings.on());
		};
	}

	private Step jump() {
		if (this.body.onGround() || this.body.isInWater()) {
			this.jumps = true;
			return Step.DONE;
		}

		// Right after another jump it has to land first.
		return this.waits < 8 ? Step.WAITS : Step.DONE;
	}

	private Step wear(boolean wings) {
		this.brain.belt.wearWings(wings);

		if (wings && !this.brain.belt.wearsWings()) {
			this.stop(Outcome.MISSING_ITEM);
		} else if (!wings) {
			this.body.stopFallFlying();
		}

		return Step.DONE;
	}

	private Step glide() {
		if (this.body.isFallFlying()) {
			return Step.DONE;
		}

		this.wear(true);

		if (this.body.onGround()) {
			this.jumps = true;
		} else if (this.body.tryToStartFallFlying()) {
			return Step.DONE;
		}

		if (this.waits > 20) {
			this.stop(Outcome.NEVER_FLEW);
		}

		return Step.WAITS;
	}

	private Step use(Act.Use use, LivingEntity target) {
		boolean rocket = use.item().is(Items.FIREWORK_ROCKET);

		if (rocket && !this.body.isFallFlying()) {
			// Without gliding it would do nothing.
			return this.waits < 8 ? Step.WAITS : Step.DONE;
		}

		if (this.body.isUsingItem()) {
			this.body.stopUsingItem();
		}

		if (this.brain.belt.count(use.item()) == 0) {
			this.stop(Outcome.MISSING_ITEM);
			return Step.DONE;
		}

		if (this.body.getCooldowns().isOnCooldown(new ItemStack(use.item().icon())) && this.waits < 30) {
			return Step.WAITS;
		}

		if (use.lands() != null && use.item().is(Items.ENDER_PEARL)) {
			Vec3 seen = this.brain.senses.place();
			Vec3 there = new Vec3(seen.x, this.ground, seen.z).add(this.axis.toWorld(use.lands()));
			// How it is aimed does not know about the speed of the bot.
			this.body.setKnownMovement(Vec3.ZERO);
			boolean thrown = this.brain.pearls.throwAt(there);
			this.body.setKnownMovement(this.body.getDeltaMovement());

			if (thrown) {
				return Step.DONE;
			}
		}

		this.lookFor(use, target);
		this.brain.belt.useAny(use.item(), use.other());

		if (use.item().icon() instanceof ProjectileWeaponItem) {
			Archery.keepArrows(this.body);
		}

		if (rocket) {
			this.rocket = this.brain.belt.newestRocket();
			this.plannedAt = -PLANS_EVERY;
		}

		return Step.DONE;
	}

	/** Looks where something has to go that it uses. */
	private void lookFor(Act.Use use, LivingEntity target) {
		if (!use.aimed()) {
			this.brain.footwork.lookAt(this.axis.toWorld(use.yaw()), use.pitch());
			return;
		}

		Ballistics.Look look = this.aim(use.item().icon(), target);

		if (look != null) {
			this.brain.footwork.lookAt(look.yaw(), look.pitch());
			return;
		}

		// As much next to the target as in the recording, because nothing is known about how this one flies.
		Vec3 centre = new Vec3(0, target.getBbHeight() / 2 - this.body.getEyeHeight(), 0);
		Vec3 then = centre.subtract(this.axis.toWorld(this.motion().frame(use.at()).spot()));
		Vec3 now = target.getBoundingBox().getCenter().subtract(this.body.getEyePosition());
		float off = Mth.wrapDegrees(this.axis.toWorld(use.yaw()) - Footwork.yawOf(then));
		this.brain.footwork.lookAt(Footwork.yawOf(now) + off, Mth.clamp(pitchOf(now) + use.pitch() - pitchOf(then), -90, 90));
	}

	/** Where to look so that what it shoots or throws hits its target. Null when that is not possible or not known. */
	private Ballistics.@Nullable Look aim(Item item, LivingEntity target) {
		double speed;
		double gravity;

		switch (item) {
			case BowItem bow -> {
				speed = Archery.BOW_SPEED * BowItem.getPowerForTime(this.body.isUsingItem() ? this.body.getTicksUsingItem() : 20);
				gravity = Ballistics.ARROW;
			}
			case CrossbowItem crossbow -> {
				speed = Archery.CROSSBOW_SPEED;
				gravity = Ballistics.ARROW;
			}
			case TridentItem trident -> {
				speed = TRIDENT_SPEED;
				gravity = Ballistics.ARROW;
			}
			case WindChargeItem charge -> {
				speed = THROWN_SPEED;
				gravity = 0;
			}
			case SnowballItem snowball -> {
				speed = THROWN_SPEED;
				gravity = Ballistics.THROWN;
			}
			case EggItem egg -> {
				speed = THROWN_SPEED;
				gravity = Ballistics.THROWN;
			}
			default -> {
				return null;
			}
		}

		if (speed < 0.1) {
			// A bow that is hardly drawn.
			return null;
		}

		Vec3 from = this.body.getEyePosition().subtract(0, 0.1, 0);
		Vec3 place = this.brain.senses.place().add(0, target.getBbHeight() * 0.6, 0);

		double flight = place.distanceTo(from) / speed;
		// What it throws has its own speed on top.
		Vec3 moves = this.brain.senses.speed().multiply(1, 0, 1).scale(this.brain.skill().foresight()).subtract(this.body.getKnownMovement().multiply(1, 0, 1));
		return Ballistics.aim(place.add(moves.scale(flight)).subtract(from), speed, gravity);
	}

	private Step release(LivingEntity target) {
		if (!this.body.isUsingItem()) {
			this.brain.belt.giveBackOther();
			return Step.DONE;
		}

		ItemStack used = this.body.getUseItem();

		if (used.has(DataComponents.CONSUMABLE) && this.waits < 45) {
			// Not before it is eaten.
			return Step.WAITS;
		}

		if (used.getItem() instanceof CrossbowItem && !CrossbowItem.isCharged(used) && this.waits < 30) {
			return Step.WAITS;
		}

		Ballistics.Look look = used.getItem() instanceof BowItem || used.getItem() instanceof TridentItem ? this.aim(used.getItem(), target) : null;

		if (look != null) {
			this.brain.footwork.lookAt(look.yaw(), look.pitch());
		}

		this.body.releaseUsingItem();
		Archery.keepArrows(this.body);
		this.brain.belt.giveBackOther();
		return Step.DONE;
	}

	// Hitting

	private static boolean isSmash(Act.Hit hit) {
		return hit.item().is(Items.MACE) && hit.fall() > Motion.SMASHES_FROM;
	}

	private boolean canHit(Act.Hit hit, LivingEntity target) {
		if (hit.fall() > 0 && (this.body.onGround() || this.body.isInWater() || this.body.fallDistance < (isSmash(hit) ? SMASHES_FROM : 0.01))) {
			return false;
		}

		// What a mace does from above does not depend on how far it is ready.
		boolean ready = isSmash(hit) || this.body.getAttackStrengthScale(0.5F) >= hit.charge() - CHARGE_OFF;
		return ready && !(isSmash(hit) && this.body.isFallFlying()) && !this.body.cannotAttackWithItem(this.body.getMainHandItem(), 5)
			&& this.isInReach(hit, target) && this.brain.senses.canSee(target);
	}

	private boolean isInReach(Act.Hit hit, LivingEntity target) {
		return hit.stabs()
			? this.body.isWithinAttackRange(target.getBoundingBox(), -SPEAR_MARGIN)
			: this.brain.senses.reachTo(target) <= this.body.entityInteractionRange() - this.brain.skill().reachMargin() / 2;
	}

	private Step hit(Act.Hit hit, LivingEntity target) {
		boolean falls = hit.fall() > 0 && !this.body.onGround();

		if (hit.stabs()) {
			// Its reach depends on what it holds.
			this.brain.belt.hold(hit.item());
		}

		if (this.canHit(hit, target)) {
			this.strike(hit, target);
			return Step.DONE;
		}

		if (hit.fall() > 0 && this.body.onGround() && this.waits > 3) {
			this.stop(Outcome.MISSED);
		} else if (this.waits > (falls ? 60 : 16)) {
			this.stop(Outcome.OUT_OF_REACH);
		}

		return Step.WAITS;
	}

	private void strike(Act.Hit hit, LivingEntity target) {
		boolean misses = this.misses;
		this.misses = this.aimsBadly();

		if (this.body.isUsingItem()) {
			this.body.stopUsingItem();
		}

		if (!this.brain.belt.hold(hit.item()) && !hit.item().isNothing()) {
			this.stop(Outcome.MISSING_ITEM);
			return;
		}

		this.lookAtTarget(target);

		if (misses) {
			this.body.swing(InteractionHand.MAIN_HAND);
			return;
		}

		PiercingWeapon stab = hit.stabs() ? this.body.getMainHandItem().get(DataComponents.PIERCING_WEAPON) : null;

		if (stab != null) {
			stab.attack(this.body, EquipmentSlot.MAINHAND);
			return;
		}

		if (AttackEntityCallback.EVENT.invoker().interact(this.body, this.body.level(), InteractionHand.MAIN_HAND, target, null) != InteractionResult.PASS) {
			this.stop(Outcome.TARGET_GONE);
			return;
		}

		if (this.body.isSprinting() != hit.sprints()) {
			this.body.setSprinting(hit.sprints());
		}

		this.body.attack(target);
		this.body.swing(InteractionHand.MAIN_HAND);
		this.plannedAt = -PLANS_EVERY;
	}

	private void lookAtTarget(LivingEntity target) {
		Vec3 way = target.getBoundingBox().getCenter().subtract(this.body.getEyePosition());
		this.brain.footwork.lookAt(Footwork.yawOf(way), pitchOf(way));
	}

	private static float pitchOf(Vec3 way) {
		return (float) Mth.clamp(-Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance())), -90, 90);
	}

	// Moving

	private void move(LivingEntity target) {
		Frame frame = this.motion().frame(this.cursor);

		if (this.body.isFallFlying() && !frame.has(Frame.GLIDES) && !frame.has(Frame.GROUND) && this.waits == 0 && !this.glidesSoon()) {
			// Whoever recorded it did not glide anymore here.
			this.body.stopFallFlying();
		}

		if (this.body.isFallFlying()) {
			this.steerGlide();
		} else if (!this.body.onGround() && this.fallsOnto()) {
			this.steerFall(target);
		} else {
			this.walk(frame, target);
		}
	}

	private boolean glidesSoon() {
		for (int at = this.cursor; at < this.cursor + LEAD; at++) {
			if (this.motion().frame(at).has(Frame.GLIDES)) {
				return true;
			}
		}

		return false;
	}

	/** If the next thing that happens is a hit from above. */
	private boolean fallsOnto() {
		for (int i = this.nextAct; i < this.motion().acts().size(); i++) {
			Act act = this.motion().acts().get(i);

			if (act instanceof Act.Hit hit) {
				return isSmash(hit) && act.at() - this.cursor < DIVES_IN;
			}

			if (!(act instanceof Act.Hold)) {
				return false;
			}
		}

		return false;
	}

	/** Falls to its target. There is not much that it can do in the air. */
	private void steerFall(LivingEntity target) {
		this.lookAtTarget(target);
		Vec3 ahead = this.brain.senses.place().add(this.brain.senses.speed().multiply(4, 0, 4)).subtract(this.body.position()).horizontal();
		this.brain.footwork.press(ahead.lengthSqr() < 0.3 ? Vec3.ZERO : ahead.normalize(), false, false, false);
	}

	/** On foot, in water, and in the air without gliding. */
	private void walk(Frame frame, LivingEntity target) {
		this.lookLike(frame, target);
		int ahead = Math.min(this.cursor + LEAD, this.motion().length() - 1);
		Vec3 here = this.place(this.cursor);
		Vec3 pace = ahead == this.cursor || this.waits > 0 ? Vec3.ZERO : this.place(ahead).subtract(here).scale(1.0 / (ahead - this.cursor));

		if (pace.length() > TELEPORTED / LEAD) {
			// An ender pearl lands there. Until its own one does, it only waits.
			pace = Vec3.ZERO;
		}

		Vec3 wanted = pace.add(this.brain.senses.speed()).add(here.subtract(this.body.position()).scale(CORRECTS)).horizontal();
		double speed = wanted.length();
		boolean blocked = this.body.horizontalCollision && this.body.onGround();
		boolean jumps = this.jumps || blocked && speed > STANDS || this.body.isInWater() && here.y > this.body.getY() - 0.2;

		if (speed < STANDS) {
			this.press(Vec3.ZERO, jumps, frame.has(Frame.SNEAKS), false);
			return;
		}

		Vec3 way = wanted.scale(1 / speed);

		if (!Ground.isSafe(this.body, way, this.brain.deepestJump())) {
			this.press(Vec3.ZERO, jumps, false, false);

			// A jump over a gap is fine.
			if (!this.jumps && ++this.unsafe > UNSAFE_FOR) {
				this.stop(Outcome.NO_WAY);
			}

			return;
		}

		this.unsafe = 0;
		this.press(way.scale(Math.min(1, speed / WALKS)), jumps, frame.has(Frame.SNEAKS), frame.has(Frame.SPRINTS) || speed > RUNS_FROM);
	}

	private void press(Vec3 way, boolean jumps, boolean sneaks, boolean runs) {
		if (!sneaks) {
			this.brain.footwork.press(way, jumps, false, runs);
			return;
		}

		float yaw = this.body.getYRot() * Mth.DEG_TO_RAD;
		double sin = Mth.sin(yaw);
		double cos = Mth.cos(yaw);
		this.brain.bot.steer((float) (way.z * cos - way.x * sin), (float) (way.x * cos + way.z * sin), true, false);
		this.body.setJumping(jumps);
	}

	/** Watches its target like in the recording, or looks somewhere else when that was so. */
	private void lookLike(Frame frame, LivingEntity target) {
		Vec3 back = this.axis.toWorld(frame.spot()).scale(-1);
		float off = Math.abs(Mth.degreesDifference(this.axis.toWorld(frame.yaw()), Footwork.yawOf(back)));

		if (off < WATCHES || back.horizontalDistance() < 1) {
			this.brain.footwork.watch(target);
		} else {
			this.brain.footwork.lookAt(Mth.approachDegrees(this.body.getYRot(), this.axis.toWorld(frame.yaw()), QUICK_TURN),
				Mth.approachDegrees(this.body.getXRot(), frame.pitch(), QUICK_TURN));
		}
	}

	// Gliding

	private boolean isBoosted() {
		return this.rocket != null && !this.rocket.isRemoved();
	}

	/** The last tick up to which it can plan its flight: when something changes, such as a hit, or when it is over. */
	private int endOfFlight() {
		for (int i = this.nextAct; i < this.motion().acts().size(); i++) {
			Act act = this.motion().acts().get(i);

			if (act instanceof Act.Hit || act instanceof Act.Wings wings && !wings.on()) {
				return Math.max(this.cursor, act.at());
			}
		}

		int end = this.cursor;

		while (end + 1 < this.motion().length() && this.motion().frame(end + 1).has(Frame.GLIDES)) {
			end++;
		}

		return end;
	}

	private void steerGlide() {
		int end = this.endOfFlight();
		Vec3 me = this.body.position();

		if (this.brain.now() - this.plannedAt >= PLANS_EVERY) {
			this.plannedAt = this.brain.now();
			this.plan(end, me);
		}

		this.brain.footwork.lookAt(Mth.approachDegrees(this.body.getYRot(), this.yaw, QUICK_TURN), Mth.approachDegrees(this.body.getXRot(), this.pitch, QUICK_TURN));
		this.brain.footwork.press(Vec3.ZERO, false, false, false);
		int ahead = Math.min(this.cursor + HORIZON, end);
		boolean climbs = this.place(ahead).y > this.place(this.cursor).y;

		// Its rockets can be weaker than those in the recording.
		if (climbs && !this.isBoosted() && me.y < this.place(this.cursor).y - BEHIND && this.body.getDeltaMovement().length() < SLOW_FLIGHT && this.extraRockets < MOST_EXTRA_ROCKETS
			&& this.brain.belt.has(Items.FIREWORK_ROCKET)) {
			this.extraRockets++;
			// With the other hand, so that its weapon stays ready.
			this.brain.belt.useAny(stack -> stack.is(Items.FIREWORK_ROCKET), true);
			this.rocket = this.brain.belt.newestRocket();
		}
	}

	/** Tries many ways to look, and takes the one that gets it closest to where it should be soon. */
	private void plan(int end, Vec3 me) {
		int left = end - this.cursor;
		boolean last = left < HORIZON / 2;
		int ticks = last ? LAST_HORIZON : Math.min(HORIZON, left);
		Vec3 moves = this.brain.senses.speed().scale(this.brain.skill().foresight());
		Vec3 half = this.place(Math.min(end, this.cursor + ticks / 2)).subtract(me).add(moves.scale(ticks / 2.0));
		Vec3 goal = this.place(Math.min(end, this.cursor + ticks)).subtract(me).add(moves.scale(ticks));
		Vec3 near = last ? this.place(end).subtract(me) : goal;
		Frame frame = this.motion().frame(this.cursor + Math.min(left, ticks / 2));
		Plan plan = new Plan(half, goal, near, moves, ticks, last);

		// Like in the recording, and straight to where it should be.
		plan.tryAround(this.axis.toWorld(frame.yaw()), frame.pitch(), PITCHES, TURNS);
		plan.tryAround(Footwork.yawOf(near), pitchOf(near), PITCHES, TURNS);
		plan.tryAround(plan.bestYaw, plan.bestPitch, FINE, FINE);
		this.yaw = plan.bestYaw;
		this.pitch = plan.bestPitch;
	}

	/** Looks for the best way to look while it glides. */
	private final class Plan {
		private final Vec3 half;
		private final Vec3 goal;
		private final Vec3 near;
		private final Vec3 moves;
		private final int ticks;
		private final boolean last;
		private double lowest = Double.MAX_VALUE;
		private float bestYaw;
		private float bestPitch;

		/** @param last if it only has to get there at some moment, and not at a certain one */
		private Plan(Vec3 half, Vec3 goal, Vec3 near, Vec3 moves, int ticks, boolean last) {
			this.half = half;
			this.goal = goal;
			this.near = near;
			this.moves = moves;
			this.ticks = ticks;
			this.last = last;
		}

		private void tryAround(float yaw, float pitch, float[] pitches, float[] turns) {
			for (float tilt : pitches) {
				for (float turn : turns) {
					float tried = Mth.clamp(pitch + tilt, -88, 88);
					double cost = this.cost(yaw + turn, tried);

					if (cost < this.lowest) {
						this.lowest = cost;
						this.bestYaw = yaw + turn;
						this.bestPitch = tried;
					}
				}
			}
		}

		private double cost(float yaw, float pitch) {
			Performer performer = Performer.this;
			Gliding gliding = new Gliding(performer.body.getDeltaMovement(), performer.body.fallDistance, yaw, pitch);
			boolean boosted = performer.isBoosted();
			double turns = Math.abs(Mth.degreesDifference(performer.body.getYRot(), yaw)) * TURN_COST;
			double closest = Double.MAX_VALUE;
			double halfway = 0;

			for (int tick = 1; tick <= this.ticks; tick++) {
				gliding.tick(boosted);

				if (this.last) {
					closest = Math.min(closest, gliding.distanceToSqr(this.near.add(this.moves.scale(tick))));
				} else if (tick == this.ticks / 2) {
					halfway = Math.sqrt(gliding.distanceToSqr(this.half));
				}
			}

			return turns + (this.last ? Math.sqrt(closest) : halfway * 0.4 + Math.sqrt(gliding.distanceToSqr(this.goal)));
		}
	}

	// The end

	private void stop(Outcome outcome) {
		this.outcome = outcome;
		this.playedAt.put(this.routine.id(), this.brain.now());
		this.decidesAt = this.brain.now() + BREATHER;
		this.letGo();

		if (!this.body.onGround() && !this.body.isInWater() && (this.body.isFallFlying() || this.brain.belt.hasWings() && Ground.depth(this.body.level(), this.body.position(), HIGH_UP) >= HIGH_UP)) {
			this.brain.belt.wearWings(true);
			this.body.tryToStartFallFlying();
			this.go(Stage.LANDS);
		} else {
			this.finish();
		}
	}

	private void letGo() {
		this.body.setKnownMovement(Vec3.ZERO);

		if (this.body.isUsingItem()) {
			this.body.stopUsingItem();
		}

		this.brain.belt.giveBackOther();
		this.brain.focus.hold(null);
		this.target = null;
		this.rocket = null;
	}

	/** Back to the normal way to fight. */
	private void finish() {
		this.brain.belt.wearWings(false);
		this.brain.belt.hold(Belt.SWORD);
		this.go(Stage.IDLE);
	}

	private void land() {
		if (this.body.onGround() || this.body.isInWater() || this.age() > LONGEST_LANDING) {
			this.body.stopFallFlying();
			this.finish();
			return;
		}

		if (!this.body.isFallFlying() && !this.body.tryToStartFallFlying()) {
			this.finish();
			return;
		}

		boolean free = Ground.isVisible(this.body.level(), this.body.getEyePosition(), this.body.getEyePosition().add(this.body.getDeltaMovement().scale(8)));
		// Around whatever is in front of it, and slower right above the ground.
		float yaw = free ? this.body.getYRot() : this.body.getYRot() + 25;
		float pitch = Ground.depth(this.body.level(), this.body.position(), HIGH_UP) < HIGH_UP ? -5 : 25;
		this.brain.footwork.lookAt(yaw, Mth.approachDegrees(this.body.getXRot(), pitch, QUICK_TURN));
		this.brain.footwork.press(Vec3.ZERO, false, false, false);
	}

	/** Something must stop it at once, such as when it is frozen. */
	@Override
	void rest() {
		if (this.isBusy()) {
			this.outcome = this.stage == Stage.PLAYS ? Outcome.STOPPED : this.outcome;
			this.letGo();
			this.body.stopFallFlying();
			this.finish();
		}
	}
}
