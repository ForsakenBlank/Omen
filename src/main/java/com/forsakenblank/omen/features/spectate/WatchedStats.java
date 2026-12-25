package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.SpectatePayload;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;

/** What the overlay shows about a watched player. Leaves out what the viewer may not know. */
final class WatchedStats {
	/** Having one of these on would tell that someone is not who they seem to be. */
	private static final Set<String> SECRET = Set.of(Features.CLOAK.id(), Features.DISGUISE.id());

	private WatchedStats() {
	}

	static SpectatePayload.Stats of(OmenServer omen, ServerPlayer viewer, ServerPlayer target) {
		Inventory inventory = target.getInventory();
		boolean isThemselves = omen.identity.look(viewer, target).equals(target.getUUID());
		boolean hasLives = omen.lives.enabled() && isThemselves && !BotService.isBot(target);
		return new SpectatePayload.Stats(
			new SpectatePayload.Health(target.getHealth(), target.getMaxHealth(), target.getAbsorptionAmount(), hearts(target)),
			new SpectatePayload.Food(target.getFoodData().getFoodLevel(), target.hasEffect(MobEffects.HUNGER)),
			target.getArmorValue(),
			// Copies, because the real ones change before they are compared.
			new SpectatePayload.Hotbar(inventory.getSelectedSlot(),
				IntStream.range(0, Inventory.getSelectionSize()).mapToObj(slot -> inventory.getItem(slot).copy()).toList(),
				target.getOffhandItem().copy(), target.getMainArm() == HumanoidArm.RIGHT),
			hasLives ? omen.lives.lives(target.getUUID()) : SpectatePayload.NO_LIVES);
	}

	private static SpectatePayload.Hearts hearts(ServerPlayer player) {
		return player.hasEffect(MobEffects.POISON) ? SpectatePayload.Hearts.POISONED
			: player.hasEffect(MobEffects.WITHER) ? SpectatePayload.Hearts.WITHERED
			: player.isFullyFrozen() ? SpectatePayload.Hearts.FROZEN
			: SpectatePayload.Hearts.NORMAL;
	}

	static ActivityPayload activity(OmenServer omen, ServerPlayer viewer, ServerPlayer target) {
		if (BotService.isBot(target)) {
			return SpectatePayload.NO_ACTIVITY;
		}

		ActivityPayload all = omen.sync.activityOf(target);
		boolean seesAll = omen.identity.seesThrough(viewer);
		List<ActivityPayload.Active> active = all.active().stream().filter(entry -> seesAll || !SECRET.contains(entry.feature())).toList();
		List<ActivityPayload.Limit> limits = all.limits().stream().filter(entry -> seesAll || !SECRET.contains(entry.feature())).toList();
		return new ActivityPayload(false, active, Map.of(), limits, 0);
	}
}
