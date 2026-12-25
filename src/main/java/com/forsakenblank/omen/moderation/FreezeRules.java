package com.forsakenblank.omen.moderation;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Someone who is frozen touches nothing, and nothing touches them. Also see the mixins. */
public final class FreezeRules {
	private FreezeRules() {
	}

	/** Call this while the game starts. */
	public static void register() {
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> answer(player, world));
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> answer(player, world));
		UseItemCallback.EVENT.register((player, world, hand) -> answer(player, world));
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> answer(player, world));
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> answer(player, world));
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> !FreezeService.isFrozen(player));
		// They cannot get out of the void or out of lava, so nothing but /kill hurts.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> source.is(DamageTypes.GENERIC_KILL)
			|| !FreezeService.isFrozen(victim) && !FreezeService.isFrozen(source.getEntity()));
	}

	private static InteractionResult answer(Player player, Level world) {
		if (world.isClientSide() || !FreezeService.isFrozen(player)) {
			return InteractionResult.PASS;
		}

		// Their game may have used up an item already.
		player.containerMenu.sendAllDataToRemote();
		return InteractionResult.FAIL;
	}
}
