package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.OmenServer;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hears every click before Minecraft uses the item. Clicks on blocks come through {@code ServerPlayerGameModeMixin}, because
 * chests and doors go first, and left clicks in the air through {@code ServerGamePacketListenerImplMixin}.
 */
public final class ItemClicks {
	private ItemClicks() {
	}

	/** Call this while the game starts, after everything that stops all clicks of a player. */
	public static void register() {
		// Makes sure that all kinds are there before a world is opened.
		ItemKinds.all();
		UseItemCallback.EVENT.register((player, level, hand) -> rightClick(player, hand));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> rightClick(player, hand));
		UseBlockCallback.EVENT.register((player, level, hand, hit) ->
			// The player's own game only tells the server, so that it does not place or change anything that is not true.
			level.isClientSide() && ItemRules.isOmenItem(player.getItemInHand(hand)) ? InteractionResult.SUCCESS : InteractionResult.PASS);
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> leftClick(player));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> leftClick(player));
	}

	private static InteractionResult rightClick(Player player, InteractionHand hand) {
		if (player.level().isClientSide()) {
			// Only this one makes the game tell the server.
			return ItemRules.isOmenItem(player.getItemInHand(hand)) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}

		return player instanceof ServerPlayer user && used(user, hand) ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/** If a block must not get to see the item. A campfire may, when an own recipe asks for this very item. */
	public static boolean keepsFromBlock(ServerPlayer player, BlockState state, ItemStack stack) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null) {
			return false;
		}

		omen.items.clickedBlock(player);
		return ItemRules.isOmenItem(stack) && !(state.getBlock() instanceof CampfireBlock
			&& player.level().recipeAccess().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), player.level()).isPresent());
	}

	/** Gives true when Minecraft must not use what is in this hand. */
	public static boolean used(ServerPlayer player, InteractionHand hand) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null || !omen.items.rightClick(player, hand)) {
			return false;
		}

		OmenItems.undo(player);
		return true;
	}

	private static InteractionResult leftClick(Player player) {
		OmenServer omen = player instanceof ServerPlayer ? OmenServer.ifOnThread() : null;
		return omen != null && omen.items.leftClick((ServerPlayer) player, false) ? InteractionResult.FAIL : InteractionResult.PASS;
	}
}
