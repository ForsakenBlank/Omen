package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;

import java.util.List;

import com.google.gson.JsonObject;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;

import org.jspecify.annotations.Nullable;

/**
 * RUL-14: sleeping, the time and the weather. Uses the game rules of Minecraft without changing them, so that everything is as
 * before when a setting is reset.
 */
public final class WorldClock implements Savable {
	private static final int CHECK_INTERVAL = 20;
	private static final int DAY = 24000;
	private static final int DEFAULT_SLEEP = 100;
	/** Weather that was set does not end by itself while the game rule is off, so this only matters afterwards. */
	private static final int WEATHER_TIME = 6000;

	private final OmenServer omen;
	private final JsonFile file;
	/** The time of day when "As it is now" was picked, or -1. */
	private int stoppedAt = -1;
	private boolean changed = true;
	private boolean lockedTime;
	private boolean lockedWeather;
	private int sleep = DEFAULT_SLEEP;

	public WorldClock(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("clock.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.stoppedAt = json.get("stoppedAt").getAsInt();
			} catch (RuntimeException e) {
				this.file.keepBroken();
			}
		}

		this.readSettings();
		omen.scheduler.every(CHECK_INTERVAL, this::apply);
	}

	private void readSettings() {
		this.lockedTime = this.omen.settings.get(RuleSettings.LOCKED_TIME) != LockedTime.OFF;
		this.lockedWeather = this.omen.settings.get(RuleSettings.LOCKED_WEATHER) != LockedWeather.OFF;
		this.sleep = this.omen.settings.get(RuleSettings.SLEEP_PERCENTAGE);
	}

	public void changed() {
		this.readSettings();
		this.changed = true;
	}

	public void timePicked() {
		this.stoppedAt = this.omen.settings.get(RuleSettings.LOCKED_TIME) == LockedTime.NOW ? this.now() : -1;
		this.omen.saves.changed(this);
		this.changed();
	}

	private int now() {
		return (int) Math.floorMod(this.omen.server.overworld().getDayTime(), (long) DAY);
	}

	/**
	 * What a game rule is while Omen decides it, or null when it does not.
	 *
	 * <p>Asked for every use of a game rule, also from other threads.
	 */
	@SuppressWarnings("unchecked")
	public static <T> @Nullable T rule(GameRules rules, GameRule<T> rule) {
		if (rule != GameRules.ADVANCE_TIME && rule != GameRules.ADVANCE_WEATHER && rule != GameRules.PLAYERS_SLEEPING_PERCENTAGE) {
			return null;
		}

		OmenServer omen = OmenServer.get();

		// Creating another world also has game rules.
		if (omen == null || omen.server.getWorldData().getGameRules() != rules) {
			return null;
		}

		WorldClock clock = omen.clock;

		if (rule == GameRules.ADVANCE_TIME) {
			return clock.lockedTime ? (T) Boolean.FALSE : null;
		}

		if (rule == GameRules.ADVANCE_WEATHER) {
			return clock.lockedWeather ? (T) Boolean.FALSE : null;
		}

		return clock.sleep != DEFAULT_SLEEP ? (T) Integer.valueOf(clock.sleep) : null;
	}

	/** Right after a change, and every second in case a command changed it. */
	public void tick() {
		if (this.changed) {
			this.changed = false;
			this.apply();
			// Players' own games move the sun until they are told not to.
			this.omen.server.forceTimeSynchronization();
		}
	}

	private void apply() {
		ServerLevel level = this.omen.server.overworld();
		int target = this.target();

		if (target >= 0 && this.now() != target) {
			long time = level.getDayTime();
			// The same day, so that the moon and the days played stay.
			level.setDayTime(time - this.now() + target);
			this.omen.server.forceTimeSynchronization();
		}

		LevelData data = level.getLevelData();

		switch (this.omen.settings.get(RuleSettings.LOCKED_WEATHER)) {
			case OFF -> {
			}
			case CLEAR -> {
				if (data.isRaining() || data.isThundering()) {
					level.setWeatherParameters(WEATHER_TIME, 0, false, false);
				}
			}
			case RAIN -> {
				if (!data.isRaining() || data.isThundering()) {
					level.setWeatherParameters(0, WEATHER_TIME, true, false);
				}
			}
			case THUNDER -> {
				if (!data.isRaining() || !data.isThundering()) {
					level.setWeatherParameters(0, WEATHER_TIME, true, true);
				}
			}
		}
	}

	/** The time of day it has to be, or -1. */
	private int target() {
		LockedTime time = this.omen.settings.get(RuleSettings.LOCKED_TIME);
		return switch (time) {
			case NOW -> this.stoppedAt;
			case CUSTOM -> this.omen.settings.get(RuleSettings.CUSTOM_TIME);
			default -> time.ticks;
		};
	}

	@Override
	public void save() {
		JsonObject json = new JsonObject();
		json.addProperty("stoppedAt", this.stoppedAt);
		this.file.save(json);
	}
}
