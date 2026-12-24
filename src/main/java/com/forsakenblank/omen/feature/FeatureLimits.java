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

import org.jspecify.annotations.Nullable;

/** The settings every ability and trait has for how often it can be used and what it costs. Can differ per role and player. */
public final class FeatureLimits {
	private static final int MAX_DAYS = 30;
	private static final int MAX_COST_ITEMS = 9;

	public final Setting<Long> cooldown;
	/** Null when it does not stay on. */
	public final @Nullable Setting<Long> duration;
	public final Setting<Integer> charges;
	public final Setting<Long> chargeRefill;
	public final Setting<Integer> costLevels;
	public final Setting<List<ItemAmount>> costItems;
	public final Setting<Integer> costHunger;
	/** Null when it does not stay on. */
	public final @Nullable Setting<Boolean> restoreOnLogin;

	FeatureLimits(SettingPage page, boolean sustained) {
		SettingGroup time = page.group("limits", "Time and charges");
		this.cooldown = time.add(Setting.of("cooldown", DurationType.upToDays(MAX_DAYS), 0L)
			.name("Cooldown")
			.describe("How long to wait between uses. 0 is no cooldown."));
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
}
