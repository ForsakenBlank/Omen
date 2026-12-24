package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.setting.Setting;

import net.minecraft.server.level.ServerPlayer;

/** One use of a feature by one player. For abilities that stay on, it lasts until they stop. */
public final class Activation {
	/** The end of something without a time limit. */
	static final long NO_END = -1;

	private final OmenServer omen;
	private final Feature feature;
	private final int level;
	private final FeatureOptions options;
	/** Changes when the player gets a new body. */
	ServerPlayer player;
	long startedAt;
	long endsAt = NO_END;

	Activation(OmenServer omen, ServerPlayer player, Feature feature, int level, FeatureOptions options) {
		this.omen = omen;
		this.player = player;
		this.feature = feature;
		this.level = level;
		this.options = options;
	}

	public OmenServer omen() {
		return this.omen;
	}

	public ServerPlayer player() {
		return this.player;
	}

	public Feature feature() {
		return this.feature;
	}

	public int level() {
		return this.level;
	}

	public FeatureOptions options() {
		return this.options;
	}

	/** The value of a setting that counts for this player. */
	public <T> T setting(Setting<T> setting) {
		return this.omen.settings.get(setting, this.player.getUUID());
	}

	/** Ticks until the time limit, or -1 without one. */
	public long ticksLeft() {
		return this.endsAt == NO_END ? NO_END : Math.max(0, this.endsAt - this.omen.scheduler.now());
	}
}
