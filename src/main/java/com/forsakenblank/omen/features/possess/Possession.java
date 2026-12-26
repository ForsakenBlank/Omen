package com.forsakenblank.omen.features.possess;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.possess.power.Power;
import com.forsakenblank.omen.features.possess.power.PowerKind;
import com.forsakenblank.omen.features.spectate.Away;
import com.forsakenblank.omen.features.spectate.Scene;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.mixin.identity.EntityAccessor;
import com.forsakenblank.omen.mixin.possess.FoxInvoker;
import com.forsakenblank.omen.mixin.possess.SlimeInvoker;
import com.forsakenblank.omen.net.PossessActPayload;
import com.forsakenblank.omen.net.PossessMovePayload;
import com.forsakenblank.omen.net.PossessPayload;
import com.forsakenblank.omen.net.PossessPlacePayload;
import com.forsakenblank.omen.net.PossessPushPayload;
import com.forsakenblank.omen.net.PossessWaitPayload;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * One player inside of one mob. The player is a spectator who looks through its eyes, and {@code SpectateService} puts them back.
 *
 * <p>The player's own game moves the mob, see {@link MobDrive}, and tells where it is. {@link #moved} checks every step like
 * Minecraft does for a horse, and closer. Everything else that the mob does happens only here. While someone is inside, the AI
 * of the mob stands still, because for Minecraft it is steered by a player. Nothing of this is saved with the mob.
 */
public final class Possession implements Scene {
	/** How long sneaking takes to get out. */
	private static final int SNEAK_TICKS = 20;
	/** Mobs hit once per second by themselves too. */
	private static final int ATTACK_WAIT = 20;
	/** Ticks of moving that can arrive at once, when the connection stood still for a moment. */
	private static final int CATCH_UP = 60;
	private static final int FIRST_TICKS = 20;
	private static final long NANOSECONDS_PER_TICK = 50_000_000;
	/** What is always too far for one step. */
	private static final double TOO_FAR = 10;
	/** How far apart both sides can be after a step before the mob is put back. */
	private static final double TOLERANCE = 0.25;
	private static final double HEIGHT_TOLERANCE = 0.5;
	/** Jumping and stepping up costs nothing sideways, so there is more for it. */
	private static final double UPWARDS = 0.3;
	/** A push carries a mob this many times as far as its speed. */
	private static final double PUSH_CARRIES = 12;
	private static final double LEAST_PUSH = 0.01;
	/** Everything that moves the mob further than this without the player is somebody putting it somewhere else. */
	private static final double MOVED_BY_OTHERS = 1;
	/** How long a mob that does not fly can stay up. */
	private static final int FLOAT_TICKS = 40;
	private static final double FALLS = -0.03;
	private static final double GROUND_DISTANCE = 0.06;
	/** The target can have moved since the player clicked. */
	private static final double LATE = 1.5;
	private static final int NAMES_EVERY = 5;
	private static final int SQUID_TURNS_EVERY = 3;
	/** Tells games that a rabbit jumps. */
	private static final byte RABBIT_JUMPS = 1;
	private static final int TRADER_STAYS = 200;

	private final OmenServer omen;
	private final Activation activation;
	private final ServerPlayer user;
	private final Mob mob;
	private final ServerLevel level;
	private final @Nullable PowerKind kind;
	private final @Nullable Power power;

	private int number = 1;
	/** Where the mob was after its last step. */
	private Vec3 place;
	private float yaw;
	private float pitch;
	/** Blocks that the mob can still move. */
	private double allowance;
	private long refilled = System.nanoTime();
	private int floating;
	private Vec3 pushes = Vec3.ZERO;
	private Vec3 lastStep = Vec3.ZERO;

	/** Sneaking only counts after the key was up once. */
	private boolean canSneakOut;
	private int sneaked;
	private long attackReady;
	private long powerReady;
	private PossessWaitPayload waits = new PossessWaitPayload(0, 0);
	private int target = PossessActPayload.NOBODY;

	/** Admins whose game shows who is inside. */
	private final Set<UUID> told = new HashSet<>();
	private boolean started;
	private boolean died;
	private boolean released;

	Possession(Activation activation, Mob mob) {
		this.omen = activation.omen();
		this.activation = activation;
		this.user = activation.player();
		this.mob = mob;
		this.level = (ServerLevel) mob.level();
		this.kind = PowerKind.of(mob);
		this.power = this.kind == null ? null : this.kind.create();
		this.place = mob.position();
		this.yaw = this.user.getYRot();
		this.pitch = this.user.getXRot();
		this.allowance = this.perTick() * FIRST_TICKS;
	}

	/** If the player really got in, and is not out again. */
	boolean isInside() {
		return this.started && !this.released;
	}

	// For powers

	public Mob mob() {
		return this.mob;
	}

	public ServerLevel level() {
		return this.level;
	}

	public ServerPlayer user() {
		return this.user;
	}

	/** The direction that the player looks in. The head of the mob can be turned less. */
	public Vec3 look() {
		return MobSight.look(this.yaw, this.pitch);
	}

	/** The place that the player looks at. */
	public Vec3 aim(double range) {
		return MobSight.place(this.mob, this.look(), range);
	}

	/** Who the player clicked on, or null when that was nobody who can be meant. */
	public @Nullable LivingEntity target() {
		return this.level.getEntity(this.target) instanceof LivingEntity living && this.canStillHit(living, MobSight.AIM_RANGE) ? living : null;
	}

	/** If the mob can get at someone from where it is, with nothing in between. */
	public boolean canStillHit(LivingEntity other, double range) {
		return other != this.mob && other != this.user && other.isAlive() && !other.isRemoved() && !other.isSpectator() && other.level() == this.level
			&& !IdentityService.isHidden(other) && !this.omen.smoke.isBetween(this.user, other)
			&& Math.sqrt(other.getBoundingBox().distanceToSqr(this.mob.getEyePosition())) <= range + LATE && this.mob.hasLineOfSight(other);
	}

	/** Refuses a way that goes over the edge of an arena where that is not allowed, or into one where this does not work. */
	public void requireMove(Vec3 to) throws RefusedException {
		this.omen.arenas.requireMove(this.user, this.mob.position(), to);
		this.omen.arenas.requireWorksAt(this.user, to, Features.POSSESS);
	}

	/** The server moved the mob, and the player's game has to follow. */
	public void putHere() {
		this.number++;
		this.place = this.mob.position();
		this.pushes = Vec3.ZERO;
		this.mob.setDeltaMovement(Vec3.ZERO);
		this.send(new PossessPlacePayload(this.number, this.place));
	}

	private void send(CustomPacketPayload payload) {
		if (!this.user.hasDisconnected()) {
			ServerPlayNetworking.send(this.user, payload);
		}
	}

	private long now() {
		return this.omen.scheduler.now();
	}

	// Going in

	@Override
	public boolean isOnlyWatched() {
		return false;
	}

	@Override
	public void begin(ServerPlayer viewer) {
		this.started = true;
		this.wake();
		this.look(this.yaw, this.pitch);
		// Also takes the player there.
		viewer.setCamera(this.mob);
		this.send(new PossessPayload(Optional.of(new PossessPayload.Inside(this.mob.getId(), this.number, this.place))));
		this.whoosh(viewer, 0.6F);
	}

	/** Only the player hears it. For everyone else nothing happened. */
	private void whoosh(ServerPlayer viewer, float pitch) {
		viewer.connection.send(new ClientboundSoundPacket(SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, viewer.getX(), viewer.getY(), viewer.getZ(), 1, pitch, viewer.getRandom().nextLong()));
	}

	/** What the mob is called, never by a name that someone gave it. */
	Component mobName() {
		return this.mob.getType().getDescription();
	}

	/** Ends what the mob was doing by itself. */
	private void wake() {
		this.mob.stopRiding();

		if (this.mob.isSleeping()) {
			this.mob.stopSleeping();
		}

		this.rest();
		this.mob.setTarget(null);
		this.mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);

		switch (this.mob) {
			case Camel camel -> camel.standUpInstantly();
			case AbstractHorse horse -> horse.setEating(false);
			// One that was told to sit does that again afterwards.
			case TamableAnimal pet -> pet.setInSittingPose(false);
			case Fox fox -> {
				fox.setSitting(false);
				((FoxInvoker) fox).omen$setSleeping(false);
			}
			case Bat bat -> bat.setResting(false);
			default -> {
			}
		}
	}

	/** Nothing is left of where the AI or the player wanted to go. */
	private void rest() {
		this.mob.getNavigation().stop();
		this.mob.setJumping(false);
		this.mob.setSpeed(0);
		this.mob.setXxa(0);
		this.mob.setYya(0);
		this.mob.setDeltaMovement(Vec3.ZERO);
	}

	// Every tick

	@Override
	public @Nullable Component tick(ServerPlayer viewer) {
		if (this.mob.isRemoved() || !this.mob.isAlive()) {
			// A creeper that explodes is gone with health left. That is what it was for, so it costs nothing.
			return this.mob.isDeadOrDying() ? Text.tr("possess.died", "The mob you were in died: %s.", this.mobName()) : Text.tr("possess.gone", "The mob you were in is gone.");
		}

		if (this.mob.hasCustomName()) {
			return Text.tr("possess.named", "The mob got a name, so you had to leave it.");
		}

		if (this.omen.arenas.blocksAt(viewer, this.level, this.mob.position(), Features.POSSESS)) {
			return Text.tr("feature.arena", "%s does not work in here, so it is off.", Features.POSSESS.name());
		}

		if (!viewer.isShiftKeyDown()) {
			this.canSneakOut = true;
			this.sneaked = 0;
		} else if (this.canSneakOut && ++this.sneaked >= SNEAK_TICKS) {
			return Text.tr("possess.left", "You left the mob.");
		}

		if (viewer.getCamera() != this.mob) {
			viewer.setCamera(this.mob);
		}

		this.refill();
		this.follow();

		if (this.power != null) {
			Quiet.asNobody(() -> this.power.tick(this));
		}

		switch (this.mob) {
			case AbstractHorse horse when horse.isEating() -> horse.setEating(false);
			case WanderingTrader trader when trader.getDespawnDelay() > 0 && trader.getDespawnDelay() < TRADER_STAYS -> trader.setDespawnDelay(TRADER_STAYS);
			// Games turn it to where it swims, and work that out from its speed.
			case Squid squid when this.now() % SQUID_TURNS_EVERY == 0 -> this.level.getChunkSource().sendToTrackingPlayers(squid, new ClientboundSetEntityMotionPacket(squid.getId(), this.lastStep));
			default -> {
			}
		}

		this.tellWaits();

		if (this.now() % NAMES_EVERY == 0) {
			this.showWho();
		}

		return null;
	}

	/** By time and not by ticks, because the player's game does not get slower when the server does. */
	private void refill() {
		long now = System.nanoTime();
		double ticks = Math.max(1, (double) (now - this.refilled) / NANOSECONDS_PER_TICK);
		this.refilled = now;
		this.allowance = Math.min(this.allowance + this.perTick() * ticks, this.perTick() * CATCH_UP);
	}

	private double perTick() {
		return MobDrive.fastest(this.mob) + (MobDrive.flies(this.mob) ? 0 : UPWARDS);
	}

	/** Before the mob ticks. What pushed it since the last time came from outside. */
	void beforeTick() {
		this.collectPushes();
	}

	/** The mob ticked. What it did to its own speed, such as swimming with the water, happens in the player's game too. */
	void afterTick() {
		this.mob.setDeltaMovement(Vec3.ZERO);
	}

	private void collectPushes() {
		this.pushes = this.pushes.add(this.mob.getDeltaMovement());
		this.mob.setDeltaMovement(Vec3.ZERO);
	}

	/** Tells the player's game what happened to the mob on the server. */
	private void follow() {
		this.collectPushes();

		if (!this.mob.position().closerThan(this.place, MOVED_BY_OTHERS)) {
			this.putHere();
			return;
		}

		this.place = this.mob.position();

		if (this.pushes.length() >= LEAST_PUSH) {
			this.allowance += this.pushes.length() * PUSH_CARRIES;
			this.send(new PossessPushPayload(this.pushes));
		}

		this.pushes = Vec3.ZERO;
	}

	private void tellWaits() {
		int attack = (int) Math.max(0, this.attackReady - this.now());
		int power = (int) Math.max(0, this.powerReady - this.now());

		// The player's game counts down by itself, so only new ones are told.
		if (attack > this.waits.attack() || power > this.waits.power()) {
			this.send(new PossessWaitPayload(attack, power));
		}

		this.waits = new PossessWaitPayload(attack, power);
	}

	// Moving

	private void look(float yaw, float pitch) {
		this.yaw = Mth.wrapDegrees(yaw);
		this.pitch = Mth.clamp(pitch, -90, 90);
		this.mob.setYRot(this.yaw);
		this.mob.setYHeadRot(this.yaw);
		this.mob.setXRot(MobDrive.headPitch(this.mob, this.pitch));
	}

	/** The player's game moved the mob. Goes there when that is possible, and otherwise puts it back in their game. */
	void moved(PossessMovePayload move) {
		if (this.released || !this.mob.isAlive() || this.mob.isRemoved()) {
			return;
		}

		this.look(move.yaw(), move.pitch());

		// It was sent before the player's game heard that the mob is somewhere else now.
		if (move.number() != this.number) {
			return;
		}

		Vec3 from = this.mob.position();
		Vec3 to = move.place();
		Vec3 way = to.subtract(from);
		double effort = Math.sqrt(way.horizontalDistanceSqr() + Math.pow(Math.max(0, way.y), 2));

		if (effort > this.allowance || way.lengthSqr() > TOO_FAR * TOO_FAR) {
			this.putHere();
			return;
		}

		try {
			this.omen.arenas.requireMove(this.user, from, to);
		} catch (RefusedException e) {
			this.user.displayClientMessage(Text.bad(e.reason()), true);
			this.putHere();
			return;
		}

		if (!this.step(from, to, way)) {
			this.putHere();
			return;
		}

		this.allowance -= effort;
		this.place = this.mob.position();
		this.lastStep = this.place.subtract(from);
		this.touch(move.touch(), this.lastStep);
	}

	/** Moves the mob with everything that is in the way. Gives false when it cannot get there, and then it is where it was. */
	private boolean step(Vec3 from, Vec3 to, Vec3 way) {
		AABB before = this.mob.getBoundingBox();
		boolean passes = MobDrive.passesWalls(this.mob);
		boolean noPhysics = this.mob.noPhysics;
		this.mob.noPhysics = noPhysics || passes;

		try {
			this.mob.move(MoverType.PLAYER, way);
		} finally {
			this.mob.noPhysics = noPhysics;
		}

		// Something that it stepped on can have ended it.
		if (this.mob.isRemoved()) {
			return true;
		}

		Vec3 missing = to.subtract(this.mob.position());
		boolean wrong = missing.horizontalDistance() > TOLERANCE || Math.abs(missing.y) > HEIGHT_TOLERANCE;
		boolean wasFree = this.isFree(before);

		// One that is stuck in something already may always try to get out.
		if (!passes && wasFree && (wrong || !this.isFree(before.move(way)))) {
			this.mob.setPos(from);
			this.mob.removeLatestMovementRecording();
			return false;
		}

		this.mob.absSnapTo(to.x, to.y, to.z);
		return true;
	}

	private boolean isFree(AABB box) {
		return this.level.noCollision(this.mob, box.deflate(1.0E-5));
	}

	/** What the ground and walls do to it. The player's game is only believed when there really is something. */
	private void touch(PossessMovePayload.Touch touch, Vec3 step) {
		if (this.mob.isRemoved()) {
			return;
		}

		boolean passes = MobDrive.passesWalls(this.mob);
		boolean beside = (touch.wall() || touch.climbs()) && !passes && MobDrive.isBesideWall(this.mob);
		boolean climbs = beside && touch.climbs() && MobDrive.canClimb(this.mob);
		boolean ground = !passes && (touch.ground() || step.y <= 0)
			&& !this.level.noCollision(this.mob, this.mob.getBoundingBox().deflate(0.001, 0, 0.001).expandTowards(0, -GROUND_DISTANCE, 0));

		if (climbs || this.mob.onClimbable() || MobDrive.flies(this.mob)) {
			this.mob.resetFallDistance();
		}

		this.mob.setOnGroundWithMovement(ground, beside, step);
		// Falling hurts the mob, and never the player.
		this.mob.doCheckFallDamage(step.x, step.y, step.z, ground);

		if (touch.hopped() && step.y > 0) {
			this.showHop();
		}

		this.checkFloating(ground || climbs, step);
	}

	/** Others see and hear these jump. For all other mobs that is only a movement. */
	private void showHop() {
		Quiet.asNobody(() -> {
			if (this.mob instanceof Rabbit) {
				this.level.broadcastEntityEvent(this.mob, RABBIT_JUMPS);
				this.mob.playSound(SoundEvents.RABBIT_JUMP, 1, 1);
			} else if (this.mob instanceof Slime slime) {
				slime.playSound(((SlimeInvoker) slime).omen$getJumpSound(), 0.4F * slime.getSize(), 1);
			}
		});
	}

	/** Only mobs that fly can stay in the air. Everything else that tries goes down a bit. */
	private void checkFloating(boolean held, Vec3 step) {
		boolean floats = !held && !MobDrive.flies(this.mob) && !MobDrive.passesWalls(this.mob) && step.y > FALLS && !this.mob.isInWater() && !this.mob.isInLava()
			&& !this.mob.onClimbable() && !this.mob.isNoGravity() && !this.mob.hasEffect(MobEffects.LEVITATION) && !this.mob.hasEffect(MobEffects.SLOW_FALLING)
			&& this.level.getBlockStates(this.mob.getBoundingBox().inflate(0.0625).expandTowards(0, -0.55, 0)).allMatch(BlockBehaviour.BlockStateBase::isAir);

		if (!floats) {
			this.floating = 0;
		} else if (++this.floating > FLOAT_TICKS) {
			this.mob.move(MoverType.PLAYER, new Vec3(0, -HEIGHT_TOLERANCE, 0));
			this.putHere();
		}
	}

	// Clicking

	void clicked(PossessActPayload click) {
		if (this.released || !this.mob.isAlive() || this.mob.isRemoved()) {
			return;
		}

		this.look(click.yaw(), click.pitch());
		this.target = click.target();

		// The mob does it, so everyone hears it, also when the player inside has a cloak on.
		Quiet.asNobody(() -> {
			try {
				if (click.power() || this.kind != null && this.kind.isAttack()) {
					this.usePower();
				} else {
					this.hit();
				}
			} catch (RefusedException e) {
				this.user.displayClientMessage(Text.bad(e.reason()), true);
			}
		});
	}

	private void usePower() throws RefusedException {
		if (this.power != null && this.now() >= this.powerReady) {
			this.power.use(this);
			this.powerReady = this.now() + this.kind.waitTicks();
		}
	}

	private void hit() {
		if (this.now() < this.attackReady || !PowerKind.canHit(this.mob)) {
			return;
		}

		this.attackReady = this.now() + ATTACK_WAIT;
		this.mob.swing(InteractionHand.MAIN_HAND);

		if (this.level.getEntity(this.target) instanceof LivingEntity victim && this.canStillHit(victim, MobSight.reach(this.mob))) {
			this.mob.doHurtTarget(this.level, victim);
		}
	}

	// Who is inside

	/** Admins who see hidden players see it above the mob. */
	private void showWho() {
		for (ServerPlayer viewer : this.level.players()) {
			boolean sees = viewer != this.user && this.omen.identity.seesThrough(viewer) && this.omen.identity.isShown(viewer, this.mob);

			if (sees ? this.told.add(viewer.getUUID()) : this.told.remove(viewer.getUUID())) {
				this.showName(viewer, sees);
			}
		}
	}

	private void showName(ServerPlayer viewer, boolean who) {
		Optional<Component> name = who ? Optional.of(Text.tr("possess.tag", "%s is inside", this.user.getGameProfile().name())) : Optional.ofNullable(this.mob.getCustomName());
		viewer.connection.send(new ClientboundSetEntityDataPacket(this.mob.getId(), List.of(
			SynchedEntityData.DataValue.create(EntityAccessor.omen$customName(), name),
			SynchedEntityData.DataValue.create(EntityAccessor.omen$customNameVisible(), who || this.mob.isCustomNameVisible()))));
	}

	/** A game got the mob for the first time or again, without what was told about it before. */
	void shownTo(ServerPlayer viewer) {
		this.told.remove(viewer.getUUID());
	}

	// Going out

	/** The mob goes on by itself. */
	@Override
	public void end(ServerPlayer viewer) {
		if (this.released) {
			return;
		}

		this.released = true;
		this.died = this.mob.isDeadOrDying();
		this.omen.possess.forget(this);

		if (this.power != null) {
			this.power.stop(this);
		}

		if (!this.mob.isRemoved()) {
			this.rest();
			this.mob.setAggressive(false);

			for (ServerPlayer admin : this.level.players()) {
				if (this.told.contains(admin.getUUID())) {
					this.showName(admin, false);
				}
			}
		}

		this.send(PossessPayload.NOTHING);
	}

	/** Where the mob is or was, on the ground. When there is no room at all, back where they went in. */
	@Override
	public Away wayBack(ServerPlayer viewer, Away before) {
		// A mob that is gone may be in another world by now.
		Vec3 found = Landing.find(this.level, this.mob.isRemoved() ? this.place : this.mob.position(), viewer.getDimensions(Pose.STANDING));
		return found == null ? before
			: new Away(this.level.dimension(), found, this.yaw, this.pitch, Vec3.ZERO, 0, before.mode(), before.flying(), false, before.air(), before.fire(), before.frost());
	}

	@Override
	public void over(ServerPlayer viewer) {
		this.whoosh(viewer, 1);

		if (this.died) {
			this.hurt(viewer);
		}

		// Not when the ability itself ended it.
		if (this.omen.features.active(viewer.getUUID(), Features.POSSESS) == this.activation) {
			this.omen.features.stop(this.activation, StopReason.BROKEN);
		}
	}

	/** Costs hearts, but never the last half of one. */
	private void hurt(ServerPlayer viewer) {
		float loss = (float) (this.activation.setting(Features.POSSESS.heartsLost) * 2);

		if (loss <= 0 || viewer.getAbilities().invulnerable) {
			return;
		}

		viewer.setHealth(Math.max(Math.min(1, viewer.getHealth()), viewer.getHealth() - loss));
		viewer.level().broadcastDamageEvent(viewer, viewer.damageSources().magic());
	}
}
