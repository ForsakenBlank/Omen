package com.forsakenblank.omen.moderation;

import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;

/** MOD-02 to MOD-04, on the page "Moderation". Everything else about moderation has nothing to set. */
public final class ModerationSettings {
	/** Blocks in each direction. More than this takes too long to search. */
	public static final int WIDEST = 500;

	public static final SettingPage PAGE = SettingPage.server("moderation", "Moderation");
	private static final SettingGroup LOGS = PAGE.group("block_logs", "Block and chest logs");
	private static final SettingGroup ROLLBACK = PAGE.group("rollback", "Rollback");
	private static final SettingGroup FLAGS = PAGE.group("cheat_flags", "Cheat flags");

	public static final Setting<Boolean> LOG_BLOCKS = LOGS.add(
		Setting.of("log_blocks", BooleanType.INSTANCE, true)
			.name("Log blocks")
			.describe("Remembers who placed and broke blocks. What was not logged cannot be looked up or rolled back later.")
			.gameWide());

	public static final Setting<Boolean> LOG_CONTAINERS = LOGS.add(
		Setting.of("log_containers", BooleanType.INSTANCE, true)
			.name("Log chests")
			.describe("Remembers who put items in and took items out of chests, barrels, furnaces and every other block that holds items.")
			.gameWide());

	public static final Setting<Integer> LOG_DAYS = LOGS.add(
		Setting.of("log_days", new WholeType(1, 365), 30)
			.name("Days to keep")
			.describe("Older entries of the block and chest logs are deleted for good, also when this gets lower.")
			.gameWide()
			.onChange(omen -> omen.blockLog.clean()));

	public static final Setting<Integer> ROLLBACK_SPEED = ROLLBACK.add(
		Setting.of("rollback_speed", new WholeType(1, 5000), 200)
			.name("Changes per tick")
			.describe("How many blocks and items a rollback changes in one tick. It also stops for the tick when that takes too long, so a high number cannot freeze the server.")
			.gameWide());

	public static final Setting<Boolean> FLAG_REACH = flag("flag_reach", "Reach", "Tells admins about players who hit or use things that are too far away.");
	public static final Setting<Boolean> FLAG_SPEED = flag("flag_speed", "Speed", "Tells admins about players who move faster than they can.");
	public static final Setting<Boolean> FLAG_FLIGHT = flag("flag_flight", "Flight", "Tells admins about players who stay in the air or go up without a reason.");
	public static final Setting<Boolean> FLAG_ATTACKS = flag("flag_attacks", "Attack rate", "Tells admins about players who hit more often than a person can.");

	public static final Setting<Double> REACH_SPARE = FLAGS.add(
		Setting.of("reach_spare", new DecimalType(0, 3), 0.5)
			.name("Spare reach in blocks")
			.describe("How much further than normal still is fine. The ping and speed of both players are added by themselves.")
			.gameWide());

	public static final Setting<Integer> SPEED_SPARE = FLAGS.add(
		Setting.of("speed_spare", new WholeType(0, 300), 40)
			.name("Spare speed in percent")
			.describe("How much faster than sprinting and jumping still is fine. Speed effects and ice are added by themselves.")
			.gameWide());

	public static final Setting<Integer> MOST_ATTACKS = FLAGS.add(
		Setting.of("most_attacks", new WholeType(5, 100), 20)
			.name("Hits per second")
			.describe("More hits than this in one second are flagged.")
			.gameWide());

	public static final Setting<Long> FLAG_PAUSE = FLAGS.add(
		Setting.of("flag_pause", new DurationType(0, TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(30))
			.name("Time between messages")
			.describe("The same thing about the same player is only told once in this time. The next message says how often it happened.")
			.gameWide());

	private ModerationSettings() {
	}

	/** Can differ per role and player. */
	private static Setting<Boolean> flag(String key, String name, String description) {
		return FLAGS.add(Setting.of(key, BooleanType.INSTANCE, true).name(name).describe(description));
	}

	public static void register() {
		SettingRegistry.register(PAGE);
	}
}
