package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.null_army.NullLook;

import java.util.UUID;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;

import org.jspecify.annotations.Nullable;

/**
 * A name and skin that are shown instead of the real ones.
 *
 * @param id       made up, because the real one tells which account it is
 * @param skin     null for one of Minecraft's default skins
 * @param borrowed true when it is meant to pass for the player with that name, and not for the one behind it
 * @param black    true for the skin of null members, see {@link NullLook}
 */
public record Persona(UUID id, String name, @Nullable Property skin, boolean borrowed, boolean black) {
	/** Minecraft does not send longer names. */
	public static final int MAX_NAME_LENGTH = 16;
	static final String TEXTURES = "textures";

	public Persona(UUID id, String name, @Nullable Property skin, boolean borrowed) {
		this(id, name, skin, borrowed, false);
	}

	GameProfile profile() {
		if (this.black) {
			return NullLook.profile(this.id, this.name, this.skin);
		}

		return new GameProfile(this.id, this.name, this.skin == null ? PropertyMap.EMPTY : new PropertyMap(ImmutableMultimap.of(TEXTURES, this.skin)));
	}

	public Persona withSkin(@Nullable Property skin) {
		return new Persona(this.id, this.name, skin, this.borrowed, this.black);
	}
}
