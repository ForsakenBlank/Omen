package com.forsakenblank.omen.mixin.storage;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.PlayerDataStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlayerList.class)
public interface PlayerListAccessor {
	@Invoker("save")
	void omen$save(ServerPlayer player);

	@Accessor("playerIo")
	PlayerDataStorage omen$getPlayerData();
}
