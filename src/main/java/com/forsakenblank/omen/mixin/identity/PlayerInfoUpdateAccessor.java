package com.forsakenblank.omen.mixin.identity;

import java.util.List;

import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Minecraft can only make this packet about players the way they really are. */
@Mixin(ClientboundPlayerInfoUpdatePacket.class)
public interface PlayerInfoUpdateAccessor {
	@Mutable
	@Accessor("entries")
	void omen$setEntries(List<ClientboundPlayerInfoUpdatePacket.Entry> entries);
}
