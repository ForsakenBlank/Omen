package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.SkillLevel;
import com.forsakenblank.omen.features.hearts.MaxHearts;
import com.forsakenblank.omen.identity.PlayerNameType;
import com.forsakenblank.omen.setting.Choice;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.EffectAmount;
import com.forsakenblank.omen.setting.EffectAmountType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.TextType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;

/** NUL-15: everything about the commander boss fight apart from what the boss wears, which is in {@link NullGear}. */
public final class NullBossSettings {
	private static final int MOST_PHASES = 5;
	private static final int MOST_KINDS = 10;
	private static final int LONGEST_REF = 100;

	public static final SettingPage PAGE = SettingPage.server("null_boss", "Null boss");
	private static final SettingGroup FIGHT = PAGE.group("null_boss_fight", "The fight");
	private static final SettingGroup ITEMS = PAGE.group("null_boss_items", "How good it is and what it carries");
	private static final SettingGroup REWARD = PAGE.group("null_boss_reward", "Reward");

	/** Who gets the reward. */
	public enum Winner implements Choice {
		MOST_DAMAGE("most_damage", "Whoever did the most damage"),
		LAST_HIT("last_hit", "Whoever hit last"),
		EVERYONE("everyone", "Everyone who helped");

		private final String id;
		private final String label;

		Winner(String id, String label) {
			this.id = id;
			this.label = label;
		}

		@Override
		public String id() {
			return this.id;
		}

		@Override
		public String label() {
			return this.label;
		}
	}

	public static final Setting<String> NAME = FIGHT.add(
		Setting.of("name", PlayerNameType.INSTANCE, "____NULL____")
			.name("Name")
			.describe("Letters, numbers and _, 16 at most. When someone who has played here has this name, it gets one like other commanders. None: also one like other commanders.")
			.gameWide());

	/** The same style can be in there more than once. */
	public static final Setting<List<NullStyle>> PHASES = FIGHT.add(
		Setting.of("phases", new ListType<>("null_style_list", new ChoiceType<>(NullStyle.class), MOST_PHASES, style -> new Object()), List.of(NullStyle.BASIC, NullStyle.DIVER, NullStyle.CART))
			.name("Phases")
			.describe("How it fights in each phase, in this order. There are as many phases as there are entries, at most 5. When one is beaten, it vanishes and comes back stronger with all of its items.")
			.gameWide());

	public static final Setting<Integer> HEARTS = FIGHT.add(
		Setting.of("hearts", new WholeType(1, MaxHearts.MOST), 50)
			.name("Hearts in each phase")
			.describe("Every phase has this many hearts of its own. The most hearts that players can have does not count for it.")
			.gameWide());

	public static final Setting<Long> PAUSE = FIGHT.add(
		Setting.of("pause", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(5))
			.name("Time between phases")
			.describe("How long it is gone until the next phase starts.")
			.gameWide());

	public static final Setting<List<EffectAmount>> EFFECTS = FIGHT.add(
		Setting.of("effects", EffectAmountType.list(MOST_KINDS), List.of(new EffectAmount(MobEffects.SPEED, 1, 0), new EffectAmount(MobEffects.STRENGTH, 1, 0)))
			.name("Effects in the last phase")
			.describe("Potion effects that it has in its last phase, each with a strength and a time. A time of 0s lasts until it is beaten.")
			.gameWide());

	public static final Setting<Integer> RANGE = FIGHT.add(
		Setting.of("range", new WholeType(8, 64), 32)
			.name("Attacks within")
			.describe("Every player who is this close to it is attacked. In a raid it goes for the targets of the raid instead.")
			.gameWide());

	public static final Setting<Long> LEAVES = FIGHT.add(
		Setting.of("leaves", DurationType.upToDays(1), TimeUnit.MINUTES.toMillis(5))
			.name("Leaves when nobody is near")
			.describe("When no player was near for this long, it goes away with everyone it brought, and there is no reward. 0 is never. Does not count in a raid.")
			.gameWide());

	static final NullSettings.Pack PACK = new NullSettings.Pack(NullKit.BOSS, ITEMS, SkillLevel.EXTREME, 0, 6, 16, 0);

	public static final Setting<Winner> WINNER = REWARD.add(
		Setting.of("winner", new ChoiceType<>(Winner.class), Winner.MOST_DAMAGE)
			.name("Who gets it")
			.describe("What the null members, pets and wolves of a player do counts for that player.")
			.gameWide());

	public static final Setting<List<ItemAmount>> REWARD_ITEMS = REWARD.add(
		Setting.of("reward_items", ListType.itemAmounts(MOST_KINDS), List.of(new ItemAmount(Items.NETHER_STAR, 1), new ItemAmount(Items.NETHERITE_INGOT, 4), new ItemAmount(Items.ENCHANTED_GOLDEN_APPLE, 4)))
			.name("Items")
			.describe("Everyone who gets the reward gets all of these. It is given exactly once, when the last phase is beaten.")
			.gameWide());

	public static final Setting<Integer> REWARD_LEVELS = REWARD.add(
		Setting.of("reward_levels", new WholeType(0, 1000), 30)
			.name("Experience levels")
			.describe("How many levels come with it.")
			.gameWide());

	public static final Setting<String> REWARD_OMEN = REWARD.add(
		Setting.of("reward_omen_item", new TextType(LONGEST_REF), "")
			.name("Omen item")
			.describe("A saved Omen item that comes with it, such as nuke_shot for a super weapon. Empty is none. When there cannot be more of it because of its limit, it is left out.")
			.gameWide());

	private NullBossSettings() {
	}

	static void register() {
		SettingRegistry.register(PAGE);
	}
}
