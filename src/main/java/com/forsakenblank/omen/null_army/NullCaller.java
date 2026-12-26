package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemClick;
import com.forsakenblank.omen.items.ItemEntry;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingLayer;
import com.forsakenblank.omen.setting.WholeType;
import com.forsakenblank.omen.weapon.Aim;
import com.forsakenblank.omen.weapon.WeaponKind;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/**
 * What the horn (NUL-05) and the rod (NUL-06) have in common: who comes and for how long, who they fight, and giving orders with
 * the item (NUL-07). An item without uses left stays until everyone it called is gone, so that it can still give orders.
 */
abstract class NullCaller extends WeaponKind {
	private static final int LONGEST_STAY = 7;

	private final Setting<Integer> soldiers;
	private final Setting<Integer> commanders;
	/** How many have each of the other styles. */
	private final Map<NullStyle, Setting<Integer>> styles;
	private final Setting<Long> stay;
	private final Setting<Boolean> players;
	private final Setting<Boolean> mobs;
	private final Setting<Boolean> team;

	NullCaller(String id, String name, Item item, Shared shared) {
		super(id, name, item, shared);
		this.soldiers = this.what.add(Setting.of("soldiers", new WholeType(0, NullSettings.MOST), 10)
			.name("Soldiers")
			.describe("How many basic soldiers come. Fewer come when there is not enough room under the most null members at once."));
		this.styles = NullStyleSettings.counts(this.what, "", true);
		this.commanders = this.what.add(Setting.of("commanders", new WholeType(0, NullSettings.MOST), 1)
			.name("Commanders")
			.describe("How many commanders come with them. They come first when there is not enough room for all."));
		this.stay = this.what.add(Setting.of("stay", DurationType.upToDays(LONGEST_STAY), TimeUnit.MINUTES.toMillis(5))
			.name("How long they stay")
			.describe("After this they leave by themselves. 0 is until they are sent away."));

		SettingGroup fights = this.page.group("fights", "Who they fight");
		this.players = fights.add(Setting.of("fights_players", BooleanType.INSTANCE, true)
			.name("Players")
			.describe("If they fight players who their leader attacks, or who attack their leader."));
		this.mobs = fights.add(Setting.of("fights_mobs", BooleanType.INSTANCE, true)
			.name("Mobs")
			.describe("If they fight mobs that their leader attacks, or that attack their leader."));
		this.team = fights.add(Setting.of("fights_team", BooleanType.INSTANCE, false)
			.name("People on the leader's team")
			.describe("Off: they never fight the team of their leader, whatever happens. On: they do. Friendly fire of that team has to be on as well."));
	}

	/** Who comes. */
	final NullForce force(SavedItem item) {
		Map<NullStyle, Integer> all = new EnumMap<>(NullStyle.class);
		this.styles.forEach((style, setting) -> all.put(style, item.get(setting)));
		return new NullForce(item.get(this.soldiers), item.get(this.commanders), all);
	}

	/** For the one that calls some of each. */
	public final void fill(SettingLayer values, NullForce force) {
		values.put(this.soldiers, force.soldiers());
		values.put(this.commanders, force.commanders());
		this.styles.forEach((style, setting) -> values.put(setting, force.of(style)));
	}

	final NullCall call(SavedItem item, ItemUse use) {
		return new NullCall(use.player().getUUID(), use.tag().id(), ticks(item.get(this.stay)), item.get(this.players), item.get(this.mobs), item.get(this.team), null, null);
	}

	@Override
	protected Aim aim(ServerPlayer player, SavedItem item) throws RefusedException {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.army.requireCanCall(player, this.force(item).size());
		}

		return this.isAimed() ? super.aim(player, item) : new Aim(Aim.Kind.HIT, player.position(), player.blockPosition());
	}

	@Override
	public List<Component> describe(SavedItem item) {
		List<Component> lines = new ArrayList<>(super.describe(item));
		lines.add(Component.empty().append(Text.tr("null.item.orders", "Sneak and use it: next order")).withStyle(ChatFormatting.DARK_GRAY));
		lines.add(Component.empty().append(Text.tr("null.item.away", "Sneak and hit the air: send all of them away")).withStyle(ChatFormatting.DARK_GRAY));
		return lines;
	}

	// Orders

	@Override
	public boolean takesLeft(ServerPlayer player, ItemEntry entry, boolean air) {
		return air && player.isShiftKeyDown();
	}

	/** Orders have no cooldown and take no use. */
	@Override
	public boolean ends(ItemUse use) {
		return use.click() == ItemClick.LEFT || use.player().isShiftKeyDown();
	}

	@Override
	public final ItemUse.Outcome use(ItemUse use) throws RefusedException {
		if (!this.ends(use)) {
			super.use(use);
			// One that is made for one use breaks right away. Then the army only listens to /null and the page in the UI.
			return use.tag().once() ? ItemUse.Outcome.USED : ItemUse.Outcome.STARTED;
		}

		use.omen().features.requireNotStopped(use.player());
		Component answer = use.click() == ItemClick.LEFT ? use.omen().army.orders.give(use.player(), NullOrder.AWAY, null) : use.omen().army.orders.next(use.player());
		use.player().displayClientMessage(answer, true);
		return ItemUse.Outcome.FREE;
	}

	@Override
	protected boolean isWaiting(OmenServer omen, ServerPlayer player, UUID item) {
		return omen.army.isCalledBy(item);
	}

	@Override
	protected Component waitingReason() {
		return Text.tr("null.item.last_use", "Used up. It still gives orders until they are gone");
	}
}
