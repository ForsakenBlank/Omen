package com.forsakenblank.omen.features.traprune;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.setting.Setting;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** One rune on a block. A secret: until it sets off, only the games of those who may see it are ever told about it. */
final class Rune extends Area {
	/** Around the middle of the top of the block. */
	private static final double SIZE = 1;
	private static final int CHECK_EVERY = 5;
	private static final int SHOW_EVERY = 10;
	private static final double SEEN_FROM = 24;
	private static final int POINTS = 10;
	private static final double RING = 0.35;
	private static final double ABOVE = 0.06;
	/** How far above the block feet can be and still stand on it. */
	private static final double STEP = 0.1;
	/** Only touching the edge of the block with the side of a foot does not count. */
	private static final double EDGE = 0.1;
	private static final int BELLS = 4;
	private static final int BELL_EVERY = 8;
	/** How far a sound with the volume 1 can be heard. */
	private static final float NORMAL_RANGE = 16;

	private final BlockPos pos;
	private final Block block;
	private final AABB ground;
	private final RuneEffect effect;

	Rune(Activation activation, ServerLevel level, BlockPos pos, Vec3 top, RuneEffect effect, long time) {
		super(activation, level, top, SIZE, time);
		this.pos = pos.immutable();
		this.block = level.getBlockState(pos).getBlock();
		this.effect = effect;
		this.ground = new AABB(pos.getX() + EDGE, top.y - STEP, pos.getZ() + EDGE, pos.getX() + 1 - EDGE, top.y + STEP, pos.getZ() + 1 - EDGE);
	}

	boolean isOn(Level level, BlockPos pos) {
		return this.level() == level && this.pos.equals(pos);
	}

	private <T> T setting(Setting<T> setting) {
		return this.activation().setting(setting);
	}

	@Override
	protected void tick(long age) {
		if (!this.level().isLoaded(this.pos)) {
			return;
		}

		if (age % CHECK_EVERY == 0 && !this.level().getBlockState(this.pos).is(this.block)) {
			this.omen.areas.end(this, End.BROKEN);
			return;
		}

		if (age % SHOW_EVERY == 0) {
			this.reveal();
		}

		LivingEntity victim = this.whoSteps();

		if (victim != null) {
			this.setOff(victim);
		}
	}

	// Who sees it

	/** A small ring, only for the games of those who may know about it. */
	void reveal() {
		ServerPlayer owner = this.owner();

		if (owner != null) {
			this.reveal(owner);
		}

		if (this.setting(Features.TRAP_RUNE.seenBy) == RuneSight.TEAM) {
			this.omen.server.getPlayerList().getPlayers().stream().filter(player -> player != owner && this.isOwn(player.getUUID())).forEach(this::reveal);
		}
	}

	private void reveal(ServerPlayer player) {
		if (player.level() != this.level() || !player.position().closerThan(this.centre(), SEEN_FROM)) {
			return;
		}

		DustParticleOptions dust = new DustParticleOptions(this.effect.colour(), 0.6F);
		List<Packet<? super ClientGamePacketListener>> ring = new ArrayList<>();

		for (int i = 0; i < POINTS; i++) {
			double angle = Mth.TWO_PI * i / POINTS;
			ring.add(new ClientboundLevelParticlesPacket(dust, false, false, this.centre().x + Math.cos(angle) * RING, this.centre().y + ABOVE, this.centre().z + Math.sin(angle) * RING, 0, 0, 0, 0, 1));
		}

		show(player, ring);
	}

	// Setting off

	/** Whoever stands on it now and is not on the side of its owner, or null. */
	private @Nullable LivingEntity whoSteps() {
		for (ServerPlayer player : this.level().players()) {
			// Whoever rides steps with the feet of what they ride.
			if (this.touches(player.getRootVehicle()) && this.catches(player)) {
				return player;
			}
		}

		if (this.setting(Features.TRAP_RUNE.mobs)) {
			for (Mob mob : this.level().getEntitiesOfClass(Mob.class, this.ground)) {
				if (this.touches(mob) && mob.isAlive() && !this.isFriend(mob) && this.mayHurt(mob)) {
					return mob;
				}
			}
		}

		return null;
	}

	private boolean touches(Entity walker) {
		AABB box = walker.getBoundingBox();
		return box.minY >= this.ground.minY && box.minY <= this.ground.maxY && box.maxX > this.ground.minX && box.minX < this.ground.maxX
			&& box.maxZ > this.ground.minZ && box.minZ < this.ground.maxZ;
	}

	/** Under Cloak 3 nothing notices steps, like pressure plates. Where players cannot be hurt, runes wait too. */
	private boolean catches(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && !player.isIgnoringBlockTriggers() && !player.getAbilities().flying
			&& !LivesService.isGhost(player) && !FreezeService.isFrozen(player) && !this.isFriend(player) && this.mayHurt(player);
	}

	private void setOff(LivingEntity victim) {
		this.omen.areas.end(this, End.USED_UP);
		Vec3 place = this.centre();
		// From now on it is no secret anymore.
		this.level().sendParticles(new DustParticleOptions(this.effect.colour(), 1.2F), place.x, place.y + 0.4, place.z, 30, 0.35, 0.4, 0.35, 0);
		this.level().playSound(null, place.x, place.y, place.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.8F, 1.6F);

		switch (this.effect) {
			case SLOW -> this.give(victim, MobEffects.SLOWNESS, Features.TRAP_RUNE.slowTime, this.setting(Features.TRAP_RUNE.slowStrength));
			case GLOW -> this.give(victim, MobEffects.GLOWING, Features.TRAP_RUNE.glowTime, 1);
			case POISON -> this.give(victim, MobEffects.POISON, Features.TRAP_RUNE.poisonTime, this.setting(Features.TRAP_RUNE.poisonStrength));
			case ALARM -> this.ring();
			case LAUNCH -> {
				Entity body = victim.getRootVehicle();
				Vec3 speed = body.getDeltaMovement();
				body.setDeltaMovement(speed.x, this.setting(Features.TRAP_RUNE.launchPower), speed.z);
				// Tells the player's own game, which moves them.
				body.hurtMarked = true;
				this.level().playSound(null, place.x, place.y, place.z, SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 1, 1);
			}
			case EXPLOSION -> this.explode();
		}
	}

	private void give(LivingEntity victim, Holder<MobEffect> effect, Setting<Long> time, int strength) {
		victim.addEffect(new MobEffectInstance(effect, MovementService.ticks(this.setting(time)), strength - 1), this.owner());
	}

	private void ring() {
		Vec3 place = this.centre();
		ServerLevel level = this.level();
		float volume = this.setting(Features.TRAP_RUNE.alarmRange) / NORMAL_RANGE;

		for (int i = 0; i < BELLS; i++) {
			this.omen.scheduler.after(1 + i * BELL_EVERY, () -> level.playSound(null, place.x, place.y, place.z, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, volume, 1));
		}

		// Where, and not who.
		this.tellOwner(Text.tr("rune.alarm", "Your alarm rune at %s was set off.", this.where()));
	}

	private Component where() {
		return Text.value(this.pos.getX() + " " + this.pos.getY() + " " + this.pos.getZ() + ", " + this.level().dimension().identifier().toShortString());
	}

	/** Hurts everyone near except for its own side, and breaks nothing. */
	private void explode() {
		Vec3 place = this.centre().add(0, 0.2, 0);
		DamageSource source = this.level().damageSources().explosion(null, this.owner());
		this.level().explode(null, source, new ExplosionDamageCalculator() {
			@Override
			public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
				return Rune.this.canHurt(entity);
			}

			@Override
			public float getKnockbackMultiplier(Entity entity) {
				return Rune.this.canHurt(entity) ? 1 : 0;
			}
		}, place.x, place.y, place.z, this.setting(Features.TRAP_RUNE.explosionPower).floatValue(), false, Level.ExplosionInteraction.NONE);
	}

	private boolean canHurt(Entity entity) {
		return entity instanceof LivingEntity living && !(entity instanceof ArmorStand) && !this.isFriend(living) && this.mayHurt(living);
	}

	// The end

	private void tellOwner(Component message) {
		ServerPlayer owner = this.owner();

		if (owner != null) {
			owner.sendSystemMessage(message);
		}
	}

	@Override
	protected void ended(End reason) {
		switch (reason) {
			case BROKEN -> this.tellOwner(Text.muted(Text.tr("rune.broken", "The block with your rune at %s is gone, and the rune with it.", this.where())));
			case TIME -> this.tellOwner(Text.muted(Text.tr("rune.ran_out", "Your rune at %s ran out.", this.where())));
			case REPLACED -> this.tellOwner(Text.muted(Text.tr("rune.replaced", "Your rune at %s made room for the new one.", this.where())));
			case TAKEN, LOST, USED_UP -> {
			}
		}
	}
}
