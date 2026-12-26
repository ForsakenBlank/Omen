package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.LimitService;
import com.forsakenblank.omen.items.ItemStore;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.items.SavedKind;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/**
 * SWP-01: one kind of super weapon. A new one adds its own settings to {@link #what} in its constructor, and says how large its
 * area is and what it makes. Aiming, the warning, limits, rules, the log and the ceasefire come by themselves. Register it in
 * {@link com.forsakenblank.omen.items.ItemKinds}, and add the ready made ones to {@link Arsenal}.
 */
public abstract class WeaponKind extends SavedKind {
	protected static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	private static final int MOST_RANGE = 500;
	private static final int MOST_DAYS = 30;

	private static final int MOST_AMMO_KINDS = 5;
	private static final int HIGHEST_LIMIT = 10000;

	private final Setting<Long> cooldown;
	private final Setting<Long> delay;
	/** SWP-08. 0 is no limit. */
	final Setting<Integer> most;
	private final Setting<AmmoRule> needsAmmo;
	private final Setting<List<ItemAmount>> ammo;
	/** Null for a weapon that is not aimed. */
	private final @Nullable Setting<Integer> range;
	private final @Nullable Setting<Boolean> warning;
	/** Null for a weapon that breaks nothing by itself. */
	private final @Nullable Setting<Boolean> breaksBlocks;
	private final @Nullable Setting<Boolean> drops;
	/** Null for a weapon that never hurts whoever uses it. */
	private final @Nullable Setting<Boolean> hurtsSelf;
	/** Null for a weapon that hurts nobody by itself. */
	private final @Nullable Setting<Boolean> hurtsTeam;

	/**
	 * Which of the shared settings a kind has.
	 *
	 * @param aims   if it is aimed by looking. Otherwise it has no range, no circle and no warning
	 * @param hurts  if it hurts someone by itself
	 * @param breaks if it breaks blocks by itself. Only together with {@code hurts}
	 * @param self   if it could hurt whoever uses it. Only together with {@code hurts}
	 * @param delay  how long it takes at the start, in milliseconds
	 * @param waits  what happens after the delay
	 * @param ammo   what one shot costs at the start, when weapons need ammo
	 */
	protected record Shared(boolean aims, boolean hurts, boolean breaks, boolean self, long delay, String waits, List<ItemAmount> ammo) {

		/** Kinds in other packages make one too. */
		public Shared {
		}

		public Shared(boolean aims, boolean hurts, boolean breaks, long delay, String waits, List<ItemAmount> ammo) {
			this(aims, hurts, breaks, hurts, delay, waits, ammo);
		}
	}

	/** A fishing rod that is aimed by looking, and calls something from the sky. */
	protected WeaponKind(String id, String name, boolean breaks, ItemAmount ammo) {
		this(id, name, Items.FISHING_ROD, new Shared(true, true, breaks, TimeUnit.SECONDS.toMillis(2), "How long it takes until the first one starts to come down.", List.of(ammo)));
	}

	protected WeaponKind(String id, String name, Item item, Shared shared) {
		super(id, name, item);
		SettingGroup use = this.page.group("use", "Use");
		this.cooldown = use.add(Setting.of("cooldown", DurationType.upToDays(MOST_DAYS), TimeUnit.SECONDS.toMillis(10))
			.name("Cooldown")
			.describe("How long someone has to wait before they can use one of these again."));
		this.range = !shared.aims ? null : use.add(Setting.of("range", new WholeType(5, MOST_RANGE), 200)
			.name("Range")
			.describe("How many blocks away it can be aimed. It cannot be aimed at what the server has not loaded, so the view distance of the server counts too."));
		this.delay = use.add(Setting.of("delay", new DurationType(0, TimeUnit.MINUTES.toMillis(1)), shared.delay)
			.name("Delay")
			.describe(shared.waits));
		this.warning = !shared.aims ? null : use.add(Setting.of("warning", BooleanType.INSTANCE, true)
			.name("Warning")
			.describe("Red particles over the target and a sound that gets higher during the delay, so that people can run."));

		this.most = use.add(Setting.of("most", new WholeType(0, HIGHEST_LIMIT), 0)
			.name("Most that can exist")
			.describe("When there are this many of it, it cannot be given or crafted until one is used up or destroyed. Nothing is taken away from anyone. 0 is no limit. See Tracker on the page of all super weapons."));

		SettingGroup cost = this.page.group("ammo", "Ammo");
		this.needsAmmo = cost.add(Setting.of("needs_ammo", new ChoiceType<>(AmmoRule.class), AmmoRule.SERVER)
			.name("Needs ammo")
			.describe("If every shot costs something. Like the server: what is set under Settings, Super weapons."));
		this.ammo = cost.add(Setting.of("ammo", ListType.itemAmounts(MOST_AMMO_KINDS), shared.ammo)
			.name("Ammo for one shot")
			.describe("What one shot takes out of the inventory. All of it is needed. What is in shulker boxes and bundles does not count, and players in creative mode need nothing."));

		if (!shared.hurts) {
			this.breaksBlocks = null;
			this.drops = null;
			this.hurtsSelf = null;
			this.hurtsTeam = null;
			return;
		}

		SettingGroup hits = this.page.group("hits", "What it hits");
		this.breaksBlocks = !shared.breaks ? null : hits.add(Setting.of("breaks_blocks", BooleanType.INSTANCE, true)
			.name("Breaks blocks")
			.describe("Off: only hurts players and mobs. Arenas where building is off are safe anyway."));
		this.drops = !shared.breaks ? null : hits.add(Setting.of("drops", BooleanType.INSTANCE, false)
			.name("Broken blocks drop items")
			.describe("Off: nothing is left of the blocks, and what was in chests is gone too. On: all of it lies at the target when the shot is over, in at most 100 stacks."));
		this.hurtsSelf = !shared.self ? null : hits.add(Setting.of("hurts_self", BooleanType.INSTANCE, true)
			.name("Hurts whoever used it")
			.describe("If the one who fires it can be hurt by it."));
		this.hurtsTeam = hits.add(Setting.of("hurts_team", BooleanType.INSTANCE, false)
			.name("Hurts their team")
			.describe("If it hurts players on the team of whoever used it. Friendly fire of that team has to be on as well."));
	}

	/** If it is aimed by looking. */
	public final boolean isAimed() {
		return this.range != null;
	}

	private static boolean isOn(SavedItem weapon, @Nullable Setting<Boolean> setting) {
		return setting != null && weapon.get(setting);
	}

	@Override
	protected final boolean showsUses() {
		return true;
	}

	/** The target of one use. For most weapons that is what the player looks at. Refuses when there is none. */
	protected Aim aim(ServerPlayer player, SavedItem weapon) throws RefusedException {
		Aim aim = Aim.find(player, this.range(weapon));

		if (aim.kind() == Aim.Kind.NOTHING) {
			throw new RefusedException(Text.tr("weapon.nothing", "There is nothing to aim at within %s blocks.", this.range(weapon)));
		}

		if (aim.kind() == Aim.Kind.NOT_LOADED) {
			throw new RefusedException(Text.tr("weapon.not_loaded", "That is too far away. The server has not loaded this place."));
		}

		return aim;
	}

	/** How large the area is that one of these hits. */
	protected abstract Zone.Size size(SavedItem weapon);

	/** What one use of it puts in the world. */
	protected abstract Salvo load(SavedItem weapon, Aim aim, Zone zone, ItemUse use);

	/** The sound of using it. Runs while a click of this player is worked on, so nobody hears someone who is hidden. */
	protected void playUse(SavedItem weapon, ServerPlayer shooter) {
		shooter.level().playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.CROSSBOW_SHOOT, shooter.getSoundSource(), 1, 0.6F);
	}

	@Override
	public final ItemStore store(OmenServer omen) {
		return omen.weapons.saved;
	}

	@Override
	protected final long cooldown(SavedItem weapon) {
		return weapon.get(this.cooldown);
	}

	public final int range(SavedItem weapon) {
		return this.range == null ? 0 : weapon.get(this.range);
	}

	/** A time from a setting in ticks. */
	protected static int ticks(long milliseconds) {
		return (int) (milliseconds / MILLISECONDS_PER_TICK);
	}

	@Override
	public List<Component> describe(SavedItem weapon) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.empty().append(this.summary(weapon)).withStyle(ChatFormatting.BLUE));

		if (this.isAimed()) {
			lines.add(Component.empty().append(Text.tr("weapon.range", "Up to %s blocks away", this.range(weapon))).withStyle(ChatFormatting.BLUE));
		}

		List<ItemAmount> cost = this.cost(OmenServer.ifOnThread(), weapon);

		if (!cost.isEmpty()) {
			lines.add(Component.empty().append(Text.tr("weapon.needs", "Every shot needs %s", names(cost))).withStyle(ChatFormatting.BLUE));
		}

		return lines;
	}

	// Ammo

	/** SWP-07: what one shot costs right now, for someone who is not in creative mode. */
	private List<ItemAmount> cost(@Nullable OmenServer omen, SavedItem weapon) {
		boolean needs = switch (weapon.get(this.needsAmmo)) {
			case SERVER -> omen != null && omen.settings.get(WeaponSettings.AMMO);
			case ALWAYS -> true;
			case NEVER -> false;
		};
		return needs ? weapon.get(this.ammo) : List.of();
	}

	private static Component names(List<ItemAmount> items) {
		MutableComponent names = Component.empty();

		for (ItemAmount item : items) {
			names.append(names.getSiblings().isEmpty() ? "" : ", ").append(item.count() + " x ").append(item.item().getName());
		}

		return names;
	}

	private static void requireAmmo(ServerPlayer player, List<ItemAmount> cost) throws RefusedException {
		List<ItemAmount> missing = new ArrayList<>();

		for (ItemAmount item : cost) {
			int carried = LimitService.countItems(player, item.item());

			if (carried < item.count()) {
				missing.add(item.withCount(item.count() - carried));
			}
		}

		if (!missing.isEmpty()) {
			throw new RefusedException(Text.tr("weapon.no_ammo", "Not enough ammo. You still need %s.", names(missing)));
		}
	}

	@Override
	public boolean matters(SavedItem weapon, Setting<?> setting) {
		return setting != this.ammo || weapon.get(this.needsAmmo) != AmmoRule.NEVER;
	}

	/** If someone has the permission for this one, when it needs one. */
	final boolean isAllowed(OmenServer omen, ServerPlayer player, SavedItem weapon) {
		return !weapon.get(this.common.needsPermission) || omen.permissions.allowed(Actor.of(player), AdminTool.FIRE_WEAPONS.node());
	}

	@Override
	public ItemUse.Outcome use(ItemUse use) throws RefusedException {
		SavedItem weapon = (SavedItem) use.entry();
		ServerPlayer player = use.player();

		if (!this.isAllowed(use.omen(), player, weapon)) {
			throw new RefusedException(Text.tr("weapon.denied", "You do not have the permission to use this."));
		}

		List<ItemAmount> cost = player.hasInfiniteMaterials() ? List.of() : this.cost(use.omen(), weapon);
		requireAmmo(player, cost);
		Aim aim = this.aim(player, weapon);
		use.omen().weapons.requireTarget(player, aim);
		Zone zone = Zone.at(player.getEyePosition(), aim.place(), this.size(weapon));
		Strike.Rules rules = new Strike.Rules(ticks(weapon.get(this.delay)), isOn(weapon, this.warning), isOn(weapon, this.breaksBlocks),
			isOn(weapon, this.drops), isOn(weapon, this.hurtsSelf), isOn(weapon, this.hurtsTeam));
		use.omen().weapons.fire(player, weapon, new Strike(use.omen(), player, aim, zone, rules, this.load(weapon, aim, zone, use)));
		// Only now, because nothing can refuse the shot anymore.
		cost.forEach(item -> LimitService.takeItems(player, item.item(), item.count()));
		this.playUse(weapon, player);
		return ItemUse.Outcome.USED;
	}
}
