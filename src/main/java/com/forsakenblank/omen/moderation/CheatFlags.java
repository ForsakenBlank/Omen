package com.forsakenblank.omen.moderation;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.log.FlagEntry;
import com.forsakenblank.omen.log.FlagLog;
import com.forsakenblank.omen.movement.MovePhysics;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Setting;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * MOD-04: tells admins about players who do what is not possible. It never does anything about it.
 *
 * <p>Everything that has a good reason is left out: what Omen did, being pushed or teleported, vehicles, elytra, and a
 * connection or server that stood still. So a flag is a hint to look at someone, and no flag does not mean that they are
 * honest.
 */
public final class CheatFlags {
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	/** Sprinting and jumping gets a player this many blocks per second for each bit of movement speed. */
	private static final double BLOCKS_PER_SPEED = 55;
	private static final double SPRINTING = 1.3;
	/** Ice makes everyone much faster, more so with a low ceiling. */
	private static final double ON_ICE = 2.5;
	private static final float SLIPPERY = 0.7F;
	/** How many seconds of moving someone can save up by standing still. */
	private static final double SAVED = 1.5;
	/** How long something that pushes a player still explains how they move. */
	private static final int PUSHED = 60;
	private static final int BOUNCED = 100;
	private static final int SLID = 40;
	/** Every game tells the server about each of its ticks. Without that for this long, the connection stands still. */
	private static final int SILENT = 4;
	private static final int AFTER_SILENCE = 60;
	/** A tick that takes this much longer than normal, and an average that is this much longer. */
	private static final double LATE = 2.5;
	private static final double SLOW = 1.2;
	private static final double SMOOTHING = 0.05;
	private static final int AFTER_LAG = 100;
	private static final int AFTER_START = 200;
	/** What a step, a slab or a little lag can add to a jump. */
	private static final double SPARE_HEIGHT = 1.2;
	private static final int RISING_TICKS = 4;
	/** Whoever is in the air falls more than this in one second, long before this many ticks. */
	private static final double LEAST_FALL = 4;
	private static final int HOVERING_TICKS = 40;
	private static final double LOWEST_GRAVITY = 0.06;
	/** This often in this time, because once can be lag. */
	private static final int REACHES = 3;
	private static final int REACH_WINDOW = 200;
	private static final double MOST_LAG_WAY = 3;
	private static final int MOST_PING_TICKS = 10;
	/** This much too far does not happen by accident, so once is enough. */
	private static final double CERTAIN_REACH = 3;

	public final FlagLog log;
	private final OmenServer omen;
	private final Map<UUID, Track> tracks = new HashMap<>();
	private long lastTick;
	private double average = 1;
	private long pausedUntil = AFTER_START;

	/** What is known about how one player moved. */
	private static final class Track {
		private final ServerPlayer body;
		private ServerLevel level;
		private Vec3 last;
		/** Blocks that they can still move without being too fast. */
		private double saved;
		private final Deque<Double> ways = new ArrayDeque<>();
		private final Deque<Double> heights = new ArrayDeque<>();
		private double ground;
		private int inAir;
		private int rising;
		private long excusedUntil;
		/** Hits do not count until their game knows where it is. */
		private long teleportedUntil;
		/** Everything that waited in the connection comes at once. */
		private long silentUntil;
		private long slidUntil;
		private long lastHeard;
		private final Deque<Long> attacks = new ArrayDeque<>();
		private final Deque<Long> reaches = new ArrayDeque<>();
		private final Map<FlagEntry.Kind, Told> told = new EnumMap<>(FlagEntry.Kind.class);

		private Track(ServerPlayer body, long now) {
			this.body = body;
			this.level = body.level();
			this.last = body.position();
			this.ground = body.getY();
			this.lastHeard = now;
			this.excusedUntil = now + PUSHED;
		}
	}

	/** When admins last heard of something, and how often it happened since then. */
	private static final class Told {
		private long time = Long.MIN_VALUE;
		private int since;
	}

	public CheatFlags(OmenServer omen) {
		this.omen = omen;
		this.log = new FlagLog(omen);
	}

	private long now() {
		return this.omen.scheduler.now();
	}

	private Track of(ServerPlayer player) {
		Track track = this.tracks.get(player.getUUID());

		if (track == null || track.body != player) {
			track = new Track(player, this.now());
			this.tracks.put(player.getUUID(), track);
		}

		return track;
	}

	public void left(UUID player) {
		this.tracks.remove(player);
	}

	/** If nobody is flagged right now, because the server is slow. */
	public boolean isPaused() {
		return this.now() < this.pausedUntil;
	}

	// Every tick

	public void tick() {
		this.watchServer();

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			this.tick(player, this.of(player));
		}
	}

	private void watchServer() {
		long time = System.nanoTime();
		double normal = this.omen.server.tickRateManager().nanosecondsPerTick();
		double took = this.lastTick == 0 ? 1 : (time - this.lastTick) / normal;
		this.lastTick = time;
		// One long break counts as one late tick, so that the average is normal again soon after it.
		this.average += (Math.min(took, LATE) - this.average) * SMOOTHING;

		if (took > LATE || this.average > SLOW || !this.omen.server.tickRateManager().runsNormally()) {
			this.pausedUntil = Math.max(this.pausedUntil, this.now() + AFTER_LAG);
		}
	}

	private void tick(ServerPlayer player, Track track) {
		long now = this.now();
		Vec3 place = player.position();
		Vec3 last = track.last;
		track.last = place;

		if (now - track.lastHeard > SILENT) {
			track.silentUntil = now + AFTER_SILENCE;
			track.excusedUntil = Math.max(track.excusedUntil, track.silentUntil);
		}

		if (track.level != player.level()) {
			track.level = player.level();
			track.excusedUntil = Math.max(track.excusedUntil, now + PUSHED);
		}

		if (this.movesFreely(player)) {
			// Whatever this was, it can carry them a bit further.
			track.excusedUntil = Math.max(track.excusedUntil, now + PUSHED);
		}

		if (this.isExcused(player, track)) {
			this.startOver(player, track);
			return;
		}

		this.speed(player, track, place.subtract(last).horizontalDistance());
		this.flight(player, track);
	}

	/** If a player moves in a way that has nothing to do with walking and jumping. */
	private boolean movesFreely(ServerPlayer player) {
		return !player.isAlive() || player.isSpectator() || player.getAbilities().mayfly || player.isPassenger() || player.isSleeping()
			|| player.isFallFlying() || player.isAutoSpinAttack() || player.hasEffect(MobEffects.LEVITATION)
			|| SpectateService.isWatching(player) || FreezeService.isFrozen(player) || this.omen.movement.cause(player) != null;
	}

	private boolean isExcused(ServerPlayer player, Track track) {
		return this.isPaused() || this.now() < track.excusedUntil || !player.connection.hasClientLoaded();
	}

	private void startOver(ServerPlayer player, Track track) {
		track.saved = this.speedLimit(player, track) * SAVED;
		track.ways.clear();
		track.heights.clear();
		track.ground = player.getY();
		track.inAir = 0;
		track.rising = 0;
		track.attacks.clear();
	}

	private boolean checks(ServerPlayer player, Setting<Boolean> setting) {
		return this.omen.settings.get(setting, player.getUUID());
	}

	// Speed

	/** In blocks per second. */
	private double speedLimit(ServerPlayer player, Track track) {
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED) * (player.isSprinting() ? 1 : SPRINTING);
		double limit = speed * BLOCKS_PER_SPEED * (1 + this.omen.settings.get(ModerationSettings.SPEED_SPARE) / 100.0);
		return this.now() < track.slidUntil ? limit * ON_ICE : limit;
	}

	private void speed(ServerPlayer player, Track track, double way) {
		if (player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction() > SLIPPERY) {
			track.slidUntil = this.now() + SLID;
		}

		track.ways.addLast(way);

		if (track.ways.size() > TICKS_PER_SECOND) {
			track.ways.removeFirst();
		}

		double limit = this.speedLimit(player, track);
		track.saved = Math.min(limit * SAVED, track.saved + limit / TICKS_PER_SECOND) - way;

		if (track.saved >= 0) {
			return;
		}

		track.saved = limit * SAVED;

		if (this.checks(player, ModerationSettings.FLAG_SPEED) && !player.hasEffect(MobEffects.DOLPHINS_GRACE)) {
			double most = track.ways.stream().mapToDouble(Double::doubleValue).sum() * TICKS_PER_SECOND / track.ways.size();
			this.flag(player, FlagEntry.Kind.SPEED, most, limit);
		}
	}

	// Flight

	private void flight(ServerPlayer player, Track track) {
		double y = player.getY();
		track.heights.addLast(y);

		if (track.heights.size() > TICKS_PER_SECOND) {
			track.heights.removeFirst();
		}

		if (this.isHeldUp(player)) {
			BlockState under = player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement());

			if (under.getBlock() instanceof SlimeBlock || under.getBlock() instanceof BedBlock || under.is(Blocks.MOVING_PISTON)) {
				track.excusedUntil = this.now() + BOUNCED;
			}

			track.ground = y;
			track.inAir = 0;
			track.rising = 0;
			return;
		}

		track.inAir++;
		MovePhysics.Rise jump = MovePhysics.rise(player, player.getAttributeValue(Attributes.JUMP_STRENGTH) + player.getJumpBoostPower(), 0);
		double height = y - track.ground;
		boolean tooHigh = height > jump.distance() + SPARE_HEIGHT;
		track.rising = tooHigh ? track.rising + 1 : 0;
		boolean hovers = track.inAir > HOVERING_TICKS + 2 * jump.ticks() && track.heights.getFirst() - y < LEAST_FALL && !player.hasEffect(MobEffects.SLOW_FALLING);

		if (track.rising < RISING_TICKS && !hovers || player.getGravity() < LOWEST_GRAVITY || !this.checks(player, ModerationSettings.FLAG_FLIGHT)) {
			return;
		}

		track.ground = y;
		track.inAir = 0;
		track.rising = 0;
		this.flag(player, FlagEntry.Kind.FLIGHT, height, tooHigh ? jump.distance() : 0);
	}

	/** If there is a reason to not fall: something to stand on, water, a ladder, a web and the like. */
	private boolean isHeldUp(ServerPlayer player) {
		AABB body = player.getBoundingBox();

		// Walls beside the player do not count, because they do not hold anyone.
		if (!player.level().noCollision(player, body.deflate(0.01, 0, 0.01).expandTowards(0, -1.1, 0))) {
			return true;
		}

		if (player.isInWater() || player.isInLava() || player.onClimbable()) {
			return true;
		}

		return player.level().getBlockStates(body.inflate(0.2)).anyMatch(state -> !state.getFluidState().isEmpty() || state.is(BlockTags.CLIMBABLE)
			|| state.is(Blocks.COBWEB) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.HONEY_BLOCK) || state.is(Blocks.SCAFFOLDING) || state.is(Blocks.MOVING_PISTON));
	}

	// What players send

	/** Their game is running. */
	public void heard(ServerPlayer player) {
		this.of(player).lastHeard = this.now();
	}

	/** Something is sent to a player. */
	public static void watch(ServerPlayer player, Packet<?> packet) {
		// Not on other threads, and not for nearly everything that is sent.
		if (packet instanceof ClientboundPlayerPositionPacket || packet instanceof ClientboundSetEntityMotionPacket || packet instanceof ClientboundExplodePacket) {
			OmenServer omen = OmenServer.ifOnThread();

			if (omen != null) {
				omen.flags.sent(player, packet);
			}
		}
	}

	/** Something is sent to a player that can make their game move them. */
	private void sent(ServerPlayer player, Packet<?> packet) {
		boolean pushes = packet instanceof ClientboundPlayerPositionPacket
			|| packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId() == player.getId()
			|| packet instanceof ClientboundExplodePacket explosion && explosion.playerKnockback().isPresent();

		if (pushes) {
			Track track = this.of(player);
			long until = this.now() + PUSHED + player.connection.latency() / MILLISECONDS_PER_TICK;
			track.excusedUntil = Math.max(track.excusedUntil, until);

			if (packet instanceof ClientboundPlayerPositionPacket) {
				track.teleportedUntil = until;
			}
		}
	}

	/** A player hits or uses an entity. Minecraft did not say yet if that is too far. */
	public void touched(ServerPlayer player, Entity target, ServerboundInteractPacket packet) {
		Track track = this.of(player);

		if (this.isPaused() || this.isElsewhere(player) || target instanceof ServerPlayer other && this.isElsewhere(other)) {
			return;
		}

		boolean[] hits = new boolean[1];
		// Using something is no hit, but both come here.
		packet.dispatch(new ServerboundInteractPacket.Handler() {
			@Override
			public void onInteraction(InteractionHand hand) {
			}

			@Override
			public void onInteraction(InteractionHand hand, Vec3 place) {
			}

			@Override
			public void onAttack() {
				hits[0] = true;
			}
		});

		// Spears reach further than a hand.
		AttackRange weapon = player.entityAttackRange();
		double most = hits[0] ? weapon.effectiveMaxRange(player) + weapon.hitboxMargin() : player.entityInteractionRange();
		this.reached(player, track, Math.sqrt(target.getBoundingBox().distanceToSqr(player.getEyePosition())), most, this.lagWay(player, target));

		if (hits[0]) {
			this.attacked(player, track);
		}
	}

	/** A player hits or uses a block. */
	public void touched(ServerPlayer player, BlockPos pos) {
		Track track = this.of(player);

		if (this.isPaused() || this.isElsewhere(player)) {
			return;
		}

		this.reached(player, track, Math.sqrt(new AABB(pos).distanceToSqr(player.getEyePosition())), player.blockInteractionRange(), this.lagWay(player, null));
	}

	/** If it is not certain where this player is. Being pushed does not count, because everyone who fights is. */
	private boolean isElsewhere(ServerPlayer player) {
		Track track = this.of(player);
		return this.now() < track.teleportedUntil || this.now() < track.silentUntil || this.omen.movement.cause(player) != null || FreezeService.isFrozen(player) || SpectateService.isWatching(player);
	}

	/** How far both can have moved until the server heard of it. */
	private double lagWay(ServerPlayer player, @Nullable Entity target) {
		int ticks = 2 + Math.min(MOST_PING_TICKS, player.connection.latency() / MILLISECONDS_PER_TICK);
		double speed = player.getKnownMovement().length() + (target == null ? 0 : target.getKnownMovement().length());
		return Math.min(MOST_LAG_WAY, speed * ticks);
	}

	/** @param lag how much further it can be because of the connection */
	private void reached(ServerPlayer player, Track track, double distance, double most, double lag) {
		double limit = most + lag + this.omen.settings.get(ModerationSettings.REACH_SPARE);

		if (distance <= limit || !this.checks(player, ModerationSettings.FLAG_REACH)) {
			return;
		}

		long now = this.now();
		track.reaches.addLast(now);

		while (now - track.reaches.getFirst() > REACH_WINDOW) {
			track.reaches.removeFirst();
		}

		if (distance > limit + CERTAIN_REACH || track.reaches.size() >= REACHES) {
			track.reaches.clear();
			this.flag(player, FlagEntry.Kind.REACH, distance, most);
		}
	}

	private void attacked(ServerPlayer player, Track track) {
		long now = this.now();

		track.attacks.addLast(now);

		while (now - track.attacks.getFirst() >= TICKS_PER_SECOND) {
			track.attacks.removeFirst();
		}

		int most = this.omen.settings.get(ModerationSettings.MOST_ATTACKS);

		if (track.attacks.size() > most && this.checks(player, ModerationSettings.FLAG_ATTACKS)) {
			int hits = track.attacks.size();
			track.attacks.clear();
			this.flag(player, FlagEntry.Kind.ATTACKS, hits, most);
		}
	}

	// Telling admins

	private void flag(ServerPlayer player, FlagEntry.Kind kind, double value, double most) {
		Told told = this.of(player).told.computeIfAbsent(kind, any -> new Told());
		long time = System.currentTimeMillis();
		told.since++;

		if (told.time != Long.MIN_VALUE && time - told.time < this.omen.settings.get(ModerationSettings.FLAG_PAUSE)) {
			return;
		}

		BlockPos pos = player.blockPosition();
		FlagEntry entry = new FlagEntry(Instant.now().truncatedTo(ChronoUnit.SECONDS), kind, this.omen.identity.person(player), value, most, told.since,
			pos.getX() + " " + pos.getY() + " " + pos.getZ() + ", " + player.level().dimension().identifier().getPath());
		told.time = time;
		told.since = 0;
		this.log.record(entry);
		Omen.LOGGER.info("Cheat flag: {}", describe(entry, true).getString());

		for (ServerPlayer admin : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
			Actor actor = Actor.of(admin);

			// Someone who is hidden from this admin is not given away.
			if (this.omen.permissions.allowed(actor, AdminTool.CHEAT_FLAGS.node()) && this.omen.identity.mayKnow(admin, player)) {
				boolean reveals = !entry.who().hidden() || this.omen.identity.seesThrough(admin) || this.omen.permissions.allowed(actor, AdminTool.REVEAL.node());
				admin.sendSystemMessage(Component.empty()
					.append(Text.tr("flag.prefix", "[Cheat flag]").withStyle(ChatFormatting.GOLD)).append(" ")
					.append(describe(entry, reveals)));
			}
		}
	}

	private static String number(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	/** One flag in words. */
	public static Component describe(FlagEntry entry, boolean reveals) {
		String who = reveals ? entry.who().name() : entry.who().shown();
		Component what = switch (entry.kind()) {
			case REACH -> Text.tr("flag.reach", "%s reached %s blocks far, and %s is normal", who, number(entry.value()), number(entry.most()));
			case SPEED -> Text.tr("flag.speed", "%s moved %s blocks per second, and up to %s is possible", who, number(entry.value()), number(entry.most()));
			case FLIGHT -> entry.most() > 0
				? Text.tr("flag.rise", "%s went up %s blocks in the air, and can jump %s", who, number(entry.value()), number(entry.most()))
				: Text.tr("flag.hover", "%s stayed in the air without falling", who);
			case ATTACKS -> Text.tr("flag.attacks", "%s hit %s times in one second, and %s is the limit", who, String.valueOf(Math.round(entry.value())), String.valueOf(Math.round(entry.most())));
		};
		return entry.times() <= 1 ? what : Component.empty().append(what).append(" ").append(Text.tr("flag.times", "(%s times)", entry.times()));
	}
}
