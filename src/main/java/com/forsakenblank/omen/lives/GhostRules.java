package com.forsakenblank.omen.lives;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A ghost can walk around and be heard, but touches nothing. Also see the mixins. */
public final class GhostRules {
	private GhostRules() {
	}

	/** Call this while the game starts. */
	public static void register() {
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> answer(player, world));
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> answer(player, world));
		UseItemCallback.EVENT.register((player, world, hand) -> answer(player, world));
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> answer(player, world));
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> answer(player, world));
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> !LivesService.isGhost(player));
		// The void and /kill still work, or a ghost could fall forever.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
			|| !LivesService.isGhost(victim) && !LivesService.isGhost(source.getEntity()));
	}

	private static InteractionResult answer(Player player, Level world) {
		return !world.isClientSide() && LivesService.isGhost(player) ? InteractionResult.FAIL : InteractionResult.PASS;
	}
}
