package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.identity.IdentityService;

import java.util.List;
import java.util.function.Predicate;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Commands only find players that whoever typed them may know about, by the name they know them by. */
@Mixin(EntitySelector.class)
abstract class EntitySelectorMixin {
	@Shadow
	@Final
	private @Nullable String playerName;

	@Unique
	private static @Nullable ServerPlayer omen$typedBy(CommandSourceStack source) {
		Actor actor = Actor.of(source);
		return actor == null ? null : actor.player();
	}

	@Unique
	private static boolean omen$mayKnow(CommandSourceStack source, Entity entity) {
		IdentityService identity = entity instanceof ServerPlayer ? IdentityService.get() : null;
		return identity == null || identity.mayKnow(omen$typedBy(source), (ServerPlayer) entity);
	}

	@WrapOperation(method = {"findEntities", "findPlayers"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;getPlayerByName(Ljava/lang/String;)Lnet/minecraft/server/level/ServerPlayer;"))
	private @Nullable ServerPlayer omen$byShownName(PlayerList players, String name, Operation<@Nullable ServerPlayer> original, @Local(argsOnly = true) CommandSourceStack source) {
		IdentityService identity = IdentityService.get();
		ServerPlayer real = original.call(players, name);
		ServerPlayer found = identity == null ? real : identity.byShownName(omen$typedBy(source), name, real);
		OmenServer omen = OmenServer.get();

		if (found != null || real != null || omen == null) {
			return found;
		}

		// Test dummies are there for trying things out, so commands find them too. So can null members be found.
		ServerPlayer dummy = omen.dummies.body(name);
		return dummy == null ? omen.army.body(name) : dummy;
	}

	@ModifyExpressionValue(method = {"findEntities", "findPlayers"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/arguments/selector/EntitySelector;getPredicate(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/flag/FeatureFlagSet;)Ljava/util/function/Predicate;"))
	private Predicate<Entity> omen$onlyKnown(Predicate<Entity> predicate, @Local(argsOnly = true) CommandSourceStack source) {
		return entity -> predicate.test(entity) && omen$mayKnow(source, entity);
	}

	/** Also covers players that were found by their ID. */
	@ModifyReturnValue(method = "findEntities", at = @At("RETURN"))
	private List<? extends Entity> omen$knownEntities(List<? extends Entity> found, @Local(argsOnly = true) CommandSourceStack source) {
		return found.stream().allMatch(entity -> omen$mayKnow(source, entity)) ? found : found.stream().filter(entity -> omen$mayKnow(source, entity)).toList();
	}

	/** Bots are only in here when they were asked for by name, and not as one of all players. */
	@ModifyReturnValue(method = "findPlayers", at = @At("RETURN"))
	private List<ServerPlayer> omen$knownPlayers(List<ServerPlayer> found, @Local(argsOnly = true) CommandSourceStack source) {
		Predicate<ServerPlayer> counts = player -> omen$mayKnow(source, player) && (this.playerName != null || !BotService.isBot(player));
		return found.stream().allMatch(counts) ? found : found.stream().filter(counts).toList();
	}
}
