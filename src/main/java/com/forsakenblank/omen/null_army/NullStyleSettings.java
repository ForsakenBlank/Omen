package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.Habits;
import com.forsakenblank.omen.bot.brain.SkillLevel;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.EffectAmount;
import com.forsakenblank.omen.setting.EffectAmountType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.WholeType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.Potion;

/** NUL-13: what belongs to one fighting style. Commanders and the boss use the same numbers when they have that style. */
public final class NullStyleSettings {
	private static final int MOST_POTIONS = 64;
	private static final int MOST_KINDS = 10;
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;

	public static final SettingPage PAGE = SettingPage.server("null_styles", "Null styles");
	private static final Map<NullKit, NullSettings.Pack> PACKS = new EnumMap<>(NullKit.class);

	private static final SettingGroup DIVERS = PAGE.group("null_divers", "Divers");
	private static final SettingGroup ARCHERS = PAGE.group("null_archers", "Archers");
	private static final SettingGroup HEALERS = PAGE.group("null_healers", "Healers");
	private static final SettingGroup CARTS = PAGE.group("null_carts", "Cart users");

	static {
		pack(NullKit.DIVER, DIVERS, SkillLevel.STRONG, 0, 3, 4, 1);
		pack(NullKit.ARCHER, ARCHERS, SkillLevel.NORMAL, 4, 0, 4, 0);
		pack(NullKit.HEALER, HEALERS, SkillLevel.NORMAL, 4, 0, 4, 1);
		pack(NullKit.CART, CARTS, SkillLevel.NORMAL, 4, 0, 4, 1);
	}

	public static final Setting<Integer> ROCKETS = NullSettings.count(DIVERS, NullKit.DIVER, "rockets", "Firework rockets", 256, 32);

	public static final Setting<Integer> DIVE_HEIGHT = DIVERS.add(
		Setting.of("diver_height", new WholeType(6, 60), 16)
			.name("Height of a dive")
			.describe("How many blocks above their target they dive from. The deeper they fall, the harder the mace hits. With less room above them they fight on the ground.")
			.gameWide());

	public static final Setting<Long> DIVE_PAUSE = DIVERS.add(
		Setting.of("diver_pause", new DurationType(0, TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(6))
			.name("Time between two dives")
			.describe("How long they fight on the ground until they take off again. When the mace throws them back up, they dive again right away.")
			.gameWide());

	public static final Setting<Integer> ARROWS = NullSettings.count(ARCHERS, NullKit.ARCHER, "arrows", "Arrows", 640, 192);

	public static final Setting<List<Potion>> ARROW_POTIONS = ARCHERS.add(
		Setting.of("archer_potions", new ListType<>("potion_list", RegistryType.POTION, MOST_KINDS, potion -> potion), List.<Potion>of())
			.name("Tipped arrows")
			.describe("Their arrows have these potions, as many of each. Without any they are normal arrows. Counts for new ones.")
			.gameWide());

	public static final Setting<Integer> BOW_DISTANCE = ARCHERS.add(
		Setting.of("archer_distance", new WholeType(6, 40), 16)
			.name("Distance")
			.describe("How many blocks away from their target they try to stay.")
			.gameWide());

	public static final Setting<Integer> POTIONS = NullSettings.count(HEALERS, NullKit.HEALER, "potions", "Splash potions", MOST_POTIONS, 16);

	public static final Setting<List<EffectAmount>> POTION_EFFECTS = HEALERS.add(
		Setting.of("healer_effects", EffectAmountType.list(MOST_KINDS), List.of(
				new EffectAmount(MobEffects.INSTANT_HEALTH, 2, TimeUnit.SECONDS.toMillis(1)),
				new EffectAmount(MobEffects.REGENERATION, 2, TimeUnit.SECONDS.toMillis(5))))
			.name("What is in the potions")
			.describe("Every potion has all of these. The time of Instant Health does not matter. They only work on the side of the healer. Counts for new ones.")
			.gameWide());

	public static final Setting<Integer> HEALS_BELOW = HEALERS.add(
		Setting.of("healer_below", new WholeType(5, 100), 70)
			.name("Heals below")
			.describe("They throw a potion at whoever of their side has less than this many percent of their health.")
			.gameWide());

	public static final Setting<Long> POTION_PAUSE = HEALERS.add(
		Setting.of("healer_pause", new DurationType(0, TimeUnit.MINUTES.toMillis(1)), TimeUnit.SECONDS.toMillis(2))
			.name("Time between two potions")
			.describe("How long one healer waits after a potion until it throws the next one.")
			.gameWide());

	public static final Setting<Integer> CART_COUNT = NullSettings.count(CARTS, NullKit.CART, "carts", "TNT minecarts", 64, 8);

	public static final Setting<Long> CART_PAUSE = CARTS.add(
		Setting.of("cart_pause", new DurationType(0, TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(5))
			.name("Time between two carts")
			.describe("How long one cart user waits after a cart until it puts down the next one. It fights with its sword in between.")
			.gameWide());

	public static final Setting<Long> CART_FUSE = CARTS.add(
		Setting.of("cart_fuse", new DurationType(0, TimeUnit.SECONDS.toMillis(10)), 800L)
			.name("Fuse")
			.describe("How long a cart burns until it goes off, so that people can run.")
			.gameWide());

	public static final Setting<Double> CART_POWER = CARTS.add(
		Setting.of("cart_power", new DecimalType(0.5, 20), 4.0)
			.name("Explosion power")
			.describe("How strong the explosion is. TNT in Minecraft has 4.")
			.gameWide());

	public static final Setting<Double> CART_DAMAGE = CARTS.add(
		Setting.of("cart_damage", new DecimalType(0, 20), 1.0)
			.name("Damage multiplier")
			.describe("What the damage of the explosion is multiplied with.")
			.gameWide());

	public static final Setting<Boolean> CART_BREAKS = CARTS.add(
		Setting.of("cart_breaks", BooleanType.INSTANCE, true)
			.name("Breaks blocks")
			.describe("Off: only hurts players and mobs. Arenas where building is off are safe anyway.")
			.gameWide());

	public static final Setting<Boolean> CART_FIRE = CARTS.add(
		Setting.of("cart_fire", BooleanType.INSTANCE, false)
			.name("Sets fire")
			.describe("If the explosion leaves fire behind.")
			.gameWide());

	private NullStyleSettings() {
	}

	private static void pack(NullKit kit, SettingGroup group, SkillLevel skill, int apples, int greatApples, int pearls, int totems) {
		PACKS.put(kit, new NullSettings.Pack(kit, group, skill, apples, greatApples, pearls, totems));
	}

	static NullSettings.Pack pack(NullKit kit) {
		return PACKS.get(kit);
	}

	/**
	 * One setting for each style that somebody has to ask for, with how many of them come.
	 *
	 * @param saved if they belong to one saved item, and not to the whole server
	 */
	static Map<NullStyle, Setting<Integer>> counts(SettingGroup group, String prefix, boolean saved) {
		Map<NullStyle, Setting<Integer>> all = new EnumMap<>(NullStyle.class);
		all.put(NullStyle.DIVER, count(group, saved, prefix + "divers", "Divers", "How many divers come on top of the basic soldiers. They attack from above with elytra and mace."));
		all.put(NullStyle.ARCHER, count(group, saved, prefix + "archers", "Archers", "How many archers come on top of the basic soldiers."));
		all.put(NullStyle.HEALER, count(group, saved, prefix + "healers", "Healers", "How many healers come on top of the basic soldiers. They throw healing potions at their own side."));
		all.put(NullStyle.CART, count(group, saved, prefix + "carts", "Cart users", "How many null members with TNT minecarts come on top of the basic soldiers."));
		return all;
	}

	private static Setting<Integer> count(SettingGroup group, boolean saved, String key, String name, String description) {
		Setting.Builder<Integer> setting = Setting.of(key, new WholeType(0, NullSettings.MOST), 0).name(name).describe(description);
		return group.add(saved ? setting : setting.gameWide());
	}

	/** The numbers for a brain. */
	static Habits habits(OmenServer omen) {
		return new Habits(omen.settings.get(DIVE_HEIGHT), ticks(omen.settings.get(DIVE_PAUSE)), omen.settings.get(BOW_DISTANCE), omen.settings.get(HEALS_BELOW) / 100F,
			ticks(omen.settings.get(POTION_PAUSE)), ticks(omen.settings.get(CART_PAUSE)), ticks(omen.settings.get(CART_FUSE)));
	}

	static int ticks(long milliseconds) {
		return (int) Math.min(Integer.MAX_VALUE / TICKS_PER_SECOND, milliseconds / MILLISECONDS_PER_TICK);
	}

	static void register() {
		SettingRegistry.register(PAGE);
	}
}
