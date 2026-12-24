package com.forsakenblank.omen.features.dash;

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

/** A burst of speed forward. Works like {@code DoubleJump}, with its own key. */
public final class Dash extends Trait {
	public final Setting<Integer> dashes = this.setting(Setting.of("dashes", new WholeType(1, 100), 1)
		.name("Dashes")
		.describe("How many times the player can dash before landing."));
	public final Setting<Double> power = this.setting(Setting.of("power", new DecimalType(0.1, 10), 1.0)
		.name("Dash power")
		.describe("How strong a dash is. 1 is about 6 blocks from the ground, and further in the air."));

	public Dash() {
		super(FeatureInfo.of("dash", "Dash", Items.SUGAR)
			.describe("Dash forward with a key, on the ground and in the air. The dashes come back on the ground.")
			.needsClient(), true);
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		MovementService movement = activation.omen().movement;
		movement.requireFree(activation.player());

		if (movement.dashes(activation.player()) >= activation.setting(this.dashes)) {
			throw new RefusedException(Text.tr("move.no_dashes", "You have no dashes left before you land."));
		}
	}

	@Override
	protected void triggered(Activation activation) {
		ServerPlayer player = activation.player();
		activation.omen().movement.dashed(player, MovePhysics.dash(player, activation.setting(this.power)));
		MovementService.puff(player, MoveEffects.DASH_SOUND, MoveEffects.DASH_PITCH);
	}
}
