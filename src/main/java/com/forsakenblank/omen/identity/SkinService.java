package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/** Finds the skins of players by name. Who is not online is looked up at Mojang, which takes a moment. */
public final class SkinService {
	private static final long RETRY_AFTER = TimeUnit.MINUTES.toMillis(1);

	private final OmenServer omen;
	private final Map<String, Skin> known = new HashMap<>();
	private final Set<String> loading = new HashSet<>();
	private final Map<String, Long> failed = new HashMap<>();

	SkinService(OmenServer omen) {
		this.omen = omen;
	}

	/** @param name the way it is really written */
	public record Skin(String name, Property textures) {
	}

	/** Gives null while it is being looked up, and when there is none. Everyone is shown again once it is there. */
	public @Nullable Skin find(String name) {
		String key = name.toLowerCase(Locale.ROOT);
		ServerPlayer online = this.omen.server.getPlayerList().getPlayerByName(name);
		Property textures = online == null ? null : textures(online.getGameProfile());

		if (textures != null) {
			this.known.put(key, new Skin(online.getGameProfile().name(), textures));
		}

		Skin skin = this.known.get(key);

		if (skin == null && !this.isMissing(name) && this.loading.add(key)) {
			CompletableFuture
				.supplyAsync(() -> this.omen.server.services().profileResolver().fetchByName(name), Util.nonCriticalIoPool())
				.whenCompleteAsync((profile, error) -> this.loaded(key, error == null ? profile : Optional.empty(), error), this.omen.server);
		}

		return skin;
	}

	/** If it was looked up not long ago, and there is no such account or it could not be reached. */
	public boolean isMissing(String name) {
		Long since = this.failed.get(name.toLowerCase(Locale.ROOT));
		return since != null && Util.getMillis() - since < RETRY_AFTER;
	}

	private void loaded(String key, Optional<GameProfile> profile, @Nullable Throwable error) {
		this.loading.remove(key);
		Property textures = profile.map(SkinService::textures).orElse(null);

		if (error != null) {
			Omen.LOGGER.warn("Could not look up the skin of {}", key, error);
		}

		if (textures == null) {
			this.failed.put(key, Util.getMillis());
		} else {
			this.failed.remove(key);
			this.known.put(key, new Skin(profile.get().name(), textures));
		}

		this.omen.identity.changed();
	}

	static @Nullable Property textures(GameProfile profile) {
		return profile.properties().get(Persona.TEXTURES).stream().findFirst().orElse(null);
	}
}
