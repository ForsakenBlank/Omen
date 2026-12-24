package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

/** The settings every ability and trait has for how often it can be used and what it costs. Can differ per role and player. */
public final class FeatureLimits {
	private static final int MAX_DAYS = 30;
	private static final int MAX_COST_ITEMS = 9;

	/** One for every level, or a single one that counts for all of them. */
	private final List<Setting<Long>> cooldowns;
	/** Null when it does not stay on. */
	public final @Nullable Setting<Long> duration;
	public final Setting<Integer> charges;
	public final Setting<Long> chargeRefill;
	public final Setting<Integer> costLevels;
	public final Setting<List<ItemAmount>> costItems;
	public final Setting<Integer> costHunger;
	/** Null when it does not stay on. */
	public final @Nullable Setting<Boolean> restoreOnLogin;

	/** @param cooldowns the default cooldown of each level, or a single one for all of them */
	FeatureLimits(SettingPage page, boolean sustained, List<Long> cooldowns) {
		SettingGroup time = page.group("limits", "Time and charges");
		this.cooldowns = cooldowns.size() == 1
			? List.of(cooldown(time, "cooldown", "Cooldown", cooldowns.getFirst()))
			: IntStream.rangeClosed(1, cooldowns.size())
				.mapToObj(level -> cooldown(time, "cooldown_" + level, "Cooldown at level " + level, cooldowns.get(level - 1)))
				.toList();
		this.duration = sustained
			? time.add(Setting.of("duration", DurationType.upToDays(MAX_DAYS), 0L)
				.name("Time limit")
				.describe("Turns off by itself after this long. 0 is no limit."))
			: null;
		this.charges = time.add(Setting.of("charges", new WholeType(0, 1000), 0)
			.name("Charges")
			.describe("How many uses there are before they have to refill. 0 is no limit."));
		this.chargeRefill = time.add(Setting.of("charge_refill", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(MAX_DAYS)), TimeUnit.MINUTES.toMillis(1))
			.name("Charge refill time")
			.describe("How long it takes to get one charge back."));
		this.restoreOnLogin = sustained
			? time.add(Setting.of("restore_on_login", BooleanType.INSTANCE, false)
				.name("Turn on again at login")
				.describe("If it was on when the player left, it is on again when they come back."))
			: null;

		SettingGroup cost = page.group("cost", "Cost");
		this.costLevels = cost.add(Setting.of("cost_levels", new WholeType(0, 1000), 0)
			.name("XP level cost")
			.describe("XP levels taken for every use. Free in creative mode."));
		this.costItems = cost.add(Setting.of("cost_items", ListType.itemAmounts(MAX_COST_ITEMS), List.<ItemAmount>of())
			.name("Item cost")
			.describe("Items taken for every use. Free in creative mode."));
		this.costHunger = cost.add(Setting.of("cost_hunger", new WholeType(0, 20), 0)
			.name("Hunger cost")
			.describe("Hunger points taken for every use. The whole bar is 20. Free in creative mode."));
	}

	private static Setting<Long> cooldown(SettingGroup group, String key, String name, long time) {
		return group.add(Setting.of(key, DurationType.upToDays(MAX_DAYS), time)
			.name(name)
			.describe("How long to wait between uses. 0 is no cooldown."));
	}

	/** The cooldown that counts for a level. */
	public Setting<Long> cooldown(int level) {
		return this.cooldowns.size() == 1 ? this.cooldowns.getFirst() : this.cooldowns.get(level - 1);
	}
}
