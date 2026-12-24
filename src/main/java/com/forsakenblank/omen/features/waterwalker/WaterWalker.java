package com.forsakenblank.omen.features.waterwalker;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.features.Features;

import java.util.function.IntSupplier;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FluidState;

/** Walking on water, and on lava at level 3. One use is from the first step on it until the player is on land or sinks. */
public final class WaterWalker extends Trait {
	/** From this level it also works without sprinting. */
	private static final int ALWAYS = 2;
	private static final int LAVA = 3;

	private static IntSupplier own = () -> 0;

	public WaterWalker() {
		super(FeatureInfo.of("water_walker", "Water Walker", Items.LILY_PAD)
			.describe("Walk on water. 1: while sprinting. 2: always. 3: also on lava. Crouch to sink.")
			.levels(3, 3)
			.needsClient(), true);
	}

	/** Called while the game starts, on clients only. Gives the level that the player at this computer can use now. */
	public static void setClient(IntSupplier level) {
		own = level;
	}

	/** The level that holds a player up now, or 0. Works on both sides. */
	public static int level(Player player) {
		if (player.isLocalPlayer()) {
			return own.getAsInt();
		}

		OmenServer omen = player instanceof ServerPlayer ? OmenServer.get() : null;
		return omen != null && omen.features.isInUse((ServerPlayer) player, Features.WATER_WALKER)
			? omen.features.traitLevel((ServerPlayer) player, Features.WATER_WALKER)
			: 0;
	}

	/** If a player with this level stands on a fluid instead of sinking into it. */
	public static boolean holds(Player player, int level, FluidState fluid) {
		return level > 0 && !player.isShiftKeyDown() && !player.getAbilities().flying
			&& (level >= ALWAYS || player.isSprinting())
			&& (fluid.is(FluidTags.WATER) || level >= LAVA && fluid.is(FluidTags.LAVA));
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		activation.omen().movement.requireOnFoot(activation.player());
	}

	@Override
	protected boolean busy(ServerPlayer player) {
		OmenServer omen = OmenServer.get();
		return omen != null && omen.movement.isOnFluid(player);
	}

	@Override
	protected void interrupted(ServerPlayer player) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.movement.letGo(player);
		}
	}
}
