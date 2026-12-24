package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.identity.IdentityService;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.commands.ListPlayersCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** {@code /list} shows the same people as the player list. */
@Mixin(ListPlayersCommand.class)
abstract class ListPlayersCommandMixin {
	@Inject(method = "format", at = @At("HEAD"), cancellable = true)
	private static void omen$listKnown(CommandSourceStack source, Function<ServerPlayer, Component> name, CallbackInfoReturnable<Integer> callback) {
		IdentityService identity = IdentityService.get();
		Actor actor = Actor.of(source);

		if (identity == null || actor == null || actor.player() == null) {
			return;
		}

		PlayerList players = source.getServer().getPlayerList();
		List<Component> names = players.getPlayers().stream()
			.map(player -> identity.listName(actor.player(), player, name.apply(player)))
			.filter(Objects::nonNull)
			.toList();
		source.sendSuccess(() -> Component.translatable("commands.list.players", names.size(), players.getMaxPlayers(), ComponentUtils.formatList(names, shown -> shown)), false);
		callback.setReturnValue(names.size());
	}
}
