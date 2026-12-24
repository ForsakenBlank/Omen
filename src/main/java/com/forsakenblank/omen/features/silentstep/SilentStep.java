package com.forsakenblank.omen.features.silentstep;

import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.OwnLook;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/**
 * Walking without being heard. Level 1 is footsteps, level 2 also landing and the particles of sprinting. At level 3 sculk
 * sensors and Wardens hear nothing of the player either, which is decided in {@code Quiet}.
 */
public final class SilentStep extends Ability {
	private static final int CLEAN = 2;

	public SilentStep() {
		super(FeatureInfo.of("silent_step", "Silent Step", Items.LEATHER_BOOTS)
			.describe("Move without a sound. 1: footsteps. 2: also landing and sprint particles. 3: sculk sensors and Wardens do not hear you either.")
			.levels(3, 3)
			.command("silentstep"), true);
	}

	@Override
	protected void start(Activation activation) {
		apply(activation, activation.level());
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		apply(activation, 0);
	}

	private static void apply(Activation activation, int level) {
		ServerPlayer player = activation.player();
		activation.omen().identity.setSilentStep(player.getUUID(), level);
		// Whether someone sprints is what makes the particles in other games.
		IdentityService.resendFlags(player);
	}

	public static boolean hidesSteps(Entity entity) {
		return level(entity) >= 1;
	}

	public static boolean hidesLanding(Entity entity) {
		return level(entity) >= CLEAN;
	}

	public static boolean hidesSprinting(Entity entity) {
		return level(entity) >= CLEAN || isOwn(entity) && OwnLook.cloak() >= IdentityService.VEILED;
	}

	private static int level(Entity entity) {
		return isOwn(entity) ? OwnLook.silentStep() : IdentityService.silentStep(entity);
	}

	/** If this is the player who sits at this computer, in their own game. */
	private static boolean isOwn(Entity entity) {
		return entity instanceof Player player && player.isLocalPlayer();
	}
}
