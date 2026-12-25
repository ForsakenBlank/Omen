package com.forsakenblank.omen.mixin.moderation;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.moderation.blocks.BlockWatcher;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.crafting.RecipeHolder;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What the cheat flags look at, and the recipe book, which moves items without a click. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@ModifyExpressionValue(method = "handleInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ServerboundInteractPacket;isWithinRange(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/phys/AABB;D)Z"))
	private boolean omen$watchHits(boolean allowed, @Local(argsOnly = true) ServerboundInteractPacket packet, @Local Entity target) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.flags.touched(this.player, target, packet);
		}

		return allowed;
	}

	@ModifyExpressionValue(method = "handleUseItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isWithinBlockInteractionRange(Lnet/minecraft/core/BlockPos;D)Z"))
	private boolean omen$watchReach(boolean allowed, @Local BlockPos pos) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.flags.touched(this.player, pos);
		}

		return allowed;
	}

	/** Only gets here on the server thread, because Minecraft leaves with an exception on the other one. */
	@Inject(method = "handleClientTickEnd", at = @At("RETURN"))
	private void omen$gameIsRunning(ServerboundClientTickEndPacket packet, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.flags.heard(this.player);
		}
	}

	@WrapOperation(method = "handlePlaceRecipe", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/RecipeBookMenu;handlePlacement(ZZLnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/player/Inventory;)Lnet/minecraft/world/inventory/RecipeBookMenu$PostPlaceAction;"))
	private RecipeBookMenu.PostPlaceAction omen$logRecipe(RecipeBookMenu menu, boolean all, boolean creative, RecipeHolder<?> recipe, ServerLevel level, Inventory inventory, Operation<RecipeBookMenu.PostPlaceAction> original) {
		RecipeBookMenu.PostPlaceAction[] result = new RecipeBookMenu.PostPlaceAction[1];
		BlockWatcher.click(menu, this.player, () -> result[0] = original.call(menu, all, creative, recipe, level, inventory));
		return result[0];
	}
}
