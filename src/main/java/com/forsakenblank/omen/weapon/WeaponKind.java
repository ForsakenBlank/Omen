package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemStore;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.items.SavedKind;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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

	private final Setting<Long> cooldown;
	private final Setting<Long> delay;
	/** Null for a weapon that is not aimed. */
	private final @Nullable Setting<Integer> range;
	private final @Nullable Setting<Boolean> warning;
	/** Null for a weapon that does not explode. */
	private final @Nullable Setting<Boolean> breaksBlocks;
	private final @Nullable Setting<Boolean> drops;
	private final @Nullable Setting<Boolean> hurtsSelf;
	private final @Nullable Setting<Boolean> hurtsTeam;

	/**
	 * Which of the shared settings a kind has.
	 *
	 * @param aims     if it is aimed by looking. Otherwise it has no range, no circle and no warning
	 * @param explodes if it hurts and breaks something by itself
	 * @param delay    how long it takes at the start, in milliseconds
	 * @param waits    what happens after the delay
	 */
	protected record Shared(boolean aims, boolean explodes, long delay, String waits) {
		private static final Shared EXPLOSIVE = new Shared(true, true, TimeUnit.SECONDS.toMillis(2), "How long it takes until the first one starts to come down.");

		/** Kinds in other packages make one too. */
		public Shared {
		}
	}

	protected WeaponKind(String id, String name) {
		this(id, name, Items.FISHING_ROD, Shared.EXPLOSIVE);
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

		if (!shared.explodes) {
			this.breaksBlocks = null;
			this.drops = null;
			this.hurtsSelf = null;
			this.hurtsTeam = null;
			return;
		}

		SettingGroup hits = this.page.group("hits", "What it hits");
		this.breaksBlocks = hits.add(Setting.of("breaks_blocks", BooleanType.INSTANCE, true)
			.name("Breaks blocks")
			.describe("Off: only hurts players and mobs. Arenas where building is off are safe anyway."));
		this.drops = hits.add(Setting.of("drops", BooleanType.INSTANCE, false)
			.name("Broken blocks drop items")
			.describe("Off: nothing is left of the blocks, and what was in chests is gone too. On: all of it lies at the target when the shot is over, in at most 100 stacks."));
		this.hurtsSelf = hits.add(Setting.of("hurts_self", BooleanType.INSTANCE, true)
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
		if (!this.isAimed()) {
			return List.of(Component.empty().append(this.summary(weapon)).withStyle(ChatFormatting.BLUE));
		}

		return List.of(
			Component.empty().append(this.summary(weapon)).withStyle(ChatFormatting.BLUE),
			Component.empty().append(Text.tr("weapon.range", "Up to %s blocks away", this.range(weapon))).withStyle(ChatFormatting.BLUE));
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

		Aim aim = this.aim(player, weapon);
		use.omen().weapons.requireTarget(player, aim);
		Zone zone = Zone.at(player.getEyePosition(), aim.place(), this.size(weapon));
		Strike.Rules rules = new Strike.Rules(ticks(weapon.get(this.delay)), isOn(weapon, this.warning), isOn(weapon, this.breaksBlocks),
			isOn(weapon, this.drops), isOn(weapon, this.hurtsSelf), isOn(weapon, this.hurtsTeam));
		use.omen().weapons.fire(player, weapon, new Strike(use.omen(), player, aim, zone, rules, this.load(weapon, aim, zone, use)));
		this.playUse(weapon, player);
		return ItemUse.Outcome.USED;
	}
}
