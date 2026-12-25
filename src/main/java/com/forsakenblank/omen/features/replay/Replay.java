package com.forsakenblank.omen.features.replay;

import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.level.Level;

/**
 * The last moments of someone before they died.
 *
 * @param time   when they died, in milliseconds
 * @param unseen if nobody could tell that it was them, because they were hidden, disguised or had another name
 * @param layers which layers of the skin are shown
 */
public record Replay(GameProfile profile, ResourceKey<Level> world, long time, boolean unseen, byte layers, HumanoidArm mainArm, List<Frame> frames) {
	public UUID player() {
		return this.profile.id();
	}

	public String name() {
		return this.profile.name();
	}
}
