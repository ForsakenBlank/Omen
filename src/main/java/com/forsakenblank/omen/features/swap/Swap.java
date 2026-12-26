package com.forsakenblank.omen.features.swap;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.identity.Face;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.movement.TeleportEffects;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Switches places with the player someone looks at. */
public final class Swap extends Ability {
	/** How far next to someone still counts as looking at them. */
	private static final float AIM = 0.3F;
	private static final int FURTHEST = 128;

	private final List<Setting<Integer>> ranges = List.of(this.range(1, 10), this.range(2, 25), this.range(3, 50));
	private final Setting<Boolean> warning = this.setting(Setting.of("warning", BooleanType.INSTANCE, false)
		.name("Warning sound")
		.describe("The other player hears a short sound before they are swapped."));
	private final Setting<Long> warningTime = this.setting(Setting.of("warning_time", new DurationType(0, TimeUnit.SECONDS.toMillis(10)), 500L)
		.name("Warning time")
		.describe("How long after the warning sound the swap happens. Only counts when the warning sound is on."));

	public Swap() {
		super(FeatureInfo.of("swap", "Swap", Items.CHORUS_FRUIT)
			.describe("Switch places with the player you look at. Higher levels reach further.")
			.levels(3, 3)
			.command("swap"), false);
	}

	private Setting<Integer> range(int level, int blocks) {
		return this.setting(Setting.of("range_" + level, new WholeType(1, FURTHEST), blocks)
			.name("Range at level " + level)
			.describe("How many blocks away the other player can be."));
	}

	private int range(Activation activation) {
		return activation.setting(this.ranges.get(activation.level() - 1));
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		ServerPlayer target = this.target(activation);

		if (target == null) {
			throw new RefusedException(Text.tr("swap.nobody", "You are not looking at a player within %s blocks.", this.range(activation)));
		}

		if (!mayPass(activation.omen(), player, target)) {
			throw new RefusedException(Text.tr("swap.arena", "You cannot swap over the edge of an arena here."));
		}
	}

	/** If the arenas between them let both of them through. */
	private static boolean mayPass(OmenServer omen, ServerPlayer player, ServerPlayer target) {
		try {
			omen.arenas.requireMove(player, target.level(), target.position());
			omen.arenas.requireMove(target, player.level(), player.position());
			return true;
		} catch (RefusedException e) {
			return false;
		}
	}

	/** The player that someone looks at, with nothing in between. */
	private @Nullable ServerPlayer target(Activation activation) {
		ServerPlayer player = activation.player();
		Vec3 from = player.getEyePosition();
		Vec3 way = player.getLookAngle().scale(this.range(activation));
		HitResult wall = player.level().clip(new ClipContext(from, from.add(way), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, from, wall.getLocation(),
			player.getBoundingBox().expandTowards(way).inflate(1), entity -> isPossible(activation.omen(), player, entity), AIM);
		return hit != null && hit.getEntity() instanceof ServerPlayer target ? target : null;
	}

	/** Someone hidden, inside of smoke or disguised as a mob is not a player as far as others know, so they must not be found this way either. */
	private static boolean isPossible(OmenServer omen, ServerPlayer player, Entity entity) {
		// Someone who is frozen stays where they are.
		if (!(entity instanceof ServerPlayer target) || !target.isAlive() || target.isSpectator() || FreezeService.isFrozen(target)) {
			return false;
		}

		Face face = omen.identity.face(player, target);
		return !face.hidden() && face.mob() == null && !omen.smoke.isBetween(player, target);
	}

	@Override
	protected void start(Activation activation) {
		ServerPlayer player = activation.player();
		ServerPlayer target = this.target(activation);

		if (target == null) {
			return;
		}

		if (!activation.setting(this.warning)) {
			swap(activation.omen(), player, target);
			return;
		}

		target.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_BELL, SoundSource.PLAYERS,
			target.getX(), target.getY(), target.getZ(), 1, 0.7F, target.getRandom().nextLong()));
		long time = activation.setting(this.warningTime);

		if (time == 0) {
			swap(activation.omen(), player, target);
		} else {
			activation.omen().scheduler.after(MovementService.ticks(time), () -> this.swapLater(activation, target.getUUID()));
		}
	}

	/** Both can have died, left or gone far away since the warning. */
	private void swapLater(Activation activation, UUID targetId) {
		OmenServer omen = activation.omen();
		ServerPlayer player = omen.server.getPlayerList().getPlayer(activation.player().getUUID());
		ServerPlayer online = omen.server.getPlayerList().getPlayer(targetId);
		ServerPlayer target = online == null ? omen.bots.body(targetId) : online;

		if (player == null || player != activation.player() || !player.isAlive() || player.isSpectator()) {
			return;
		}

		// They could walk a bit further since then.
		double range = this.range(activation) * 2.0;

		if (target == null || target.level() != player.level() || !isPossible(omen, player, target)
			|| !target.closerThan(player, range) || !omen.features.isStillAllowed(activation) || !mayPass(omen, player, target)) {
			player.displayClientMessage(Text.bad(Text.tr("swap.too_late", "The swap did not work, because the other player is gone.")), true);
			return;
		}

		ServerPlayer before = Quiet.enter(player);

		try {
			swap(omen, player, target);
		} finally {
			Quiet.leave(before);
		}
	}

	private static void swap(OmenServer omen, ServerPlayer player, ServerPlayer target) {
		Vec3 here = player.position();
		Vec3 there = target.position();
		omen.movement.teleport(player, there, false);
		omen.movement.teleport(target, here, false);
		TeleportEffects.show(player, there);
		TeleportEffects.show(player, here);
	}
}
