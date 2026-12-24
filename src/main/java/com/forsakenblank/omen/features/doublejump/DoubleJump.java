package com.forsakenblank.omen.features.doublejump;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.movement.MoveEffects;
import com.forsakenblank.omen.movement.MovePhysics;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Jumping again in the air. The jump itself happens on the player's own game, and this is the server's side of it. */
public final class DoubleJump extends Trait {
	public final Setting<Integer> jumps = this.setting(Setting.of("jumps", new WholeType(1, 100), 1)
		.name("Extra jumps")
		.describe("How many times the player can jump in the air before landing."));
	public final Setting<Double> power = this.setting(Setting.of("power", new DecimalType(0.1, 10), 1.0)
		.name("Jump power")
		.describe("How strong a jump in the air is. 1 is as strong as a normal jump."));

	public DoubleJump() {
		super(FeatureInfo.of("double_jump", "Double Jump", Items.RABBIT_FOOT)
			.describe("Jump again in the air. The jumps come back on the ground.")
			.needsClient(), true);
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		MovementService movement = activation.omen().movement;
		movement.requireFree(activation.player());

		if (movement.jumps(activation.player()) >= activation.setting(this.jumps)) {
			throw new RefusedException(Text.tr("move.no_jumps", "You have no jumps left before you land."));
		}
	}

	@Override
	protected void triggered(Activation activation) {
		ServerPlayer player = activation.player();
		activation.omen().movement.jumped(player, MovePhysics.jump(player, activation.setting(this.power)));
		MovementService.puff(player, MoveEffects.JUMP_SOUND, MoveEffects.JUMP_PITCH);
	}
}
