package com.forsakenblank.omen.null_army;

import java.util.UUID;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;

import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/**
 * The black skin. Games with Omen have it already, and only have to know who gets it. That is a mark on the profile, which other
 * games ignore. Those get the skin of a real account next to it, because they accept nothing else.
 */
public final class NullLook {
	private static final String MARK = "omen_null";
	private static final String TEXTURES = "textures";

	private NullLook() {
	}

	/** For a null member. Bots get an ID of their own later. */
	static GameProfile profile(String name, @Nullable Property textures) {
		return profile(Util.NIL_UUID, name, textures);
	}

	/** @param textures the skin for games without Omen, or null for a normal one */
	public static GameProfile profile(UUID id, String name, @Nullable Property textures) {
		ImmutableMultimap.Builder<String, Property> properties = ImmutableMultimap.builder();
		properties.put(MARK, new Property(MARK, "1"));

		if (textures != null) {
			properties.put(TEXTURES, textures);
		}

		return new GameProfile(id, name, new PropertyMap(properties.build()));
	}

	/** If someone with this profile is completely black. */
	public static boolean isBlack(GameProfile profile) {
		return profile.properties().containsKey(MARK);
	}
}
