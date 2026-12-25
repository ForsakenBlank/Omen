package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.ItemPopup;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.FieldRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.NumberField;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.features.dummy.DummyService;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.RegistryType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** One test dummy: its health, how it hits back, who it follows, and what it wears and holds. */
public final class DummyPage extends ViewPage<View.Dummies> {
	private static final int MAX_NUMBER_LENGTH = 8;

	private final String dummyName;
	private final RowList rows = this.add(new RowList(Text.tr("ui.dummy.gone", "This test dummy is gone.")));
	private final FieldRow hearts;
	private final FieldRow rate;
	private final UiButton remove;
	private View.@Nullable DummyInfo dummy;

	DummyPage(String dummyName) {
		super(AdminTool.BOTS.displayName(), AdminTool.BOTS.icon(), View.Dummies.class);
		this.dummyName = dummyName;
		Component heartsLabel = Text.tr("ui.dummy.hearts", "Hearts");
		Component rateLabel = Text.tr("ui.dummy.rate", "Hits back per second, 0 is never");
		// They stay the same while the health changes, so that nobody loses what they are typing.
		this.hearts = new FieldRow(heartsLabel, new NumberField(heartsLabel, DummyService.HEARTS, () -> this.dummy == null ? DummyService.HEARTS.min : this.dummy.hearts(),
			hearts -> this.run("health", String.valueOf(hearts))));
		this.rate = new FieldRow(rateLabel, new ValueField(rateLabel, MAX_NUMBER_LENGTH, () -> DummyService.HITS_PER_SECOND.format(this.dummy == null ? 0 : this.dummy.hitsPerSecond()),
			typed -> this.run("rate", DummyService.HITS_PER_SECOND.format(DummyService.HITS_PER_SECOND.parse(typed)))));
		this.remove = new UiButton(Text.tr("ui.remove", "Remove"), () -> {
			Console.run("/omen dummy remove " + dummyName);
			Actions.back();
		}).look(UiButton.Look.DANGER);
	}

	/** Everything that is different about it in one line. */
	static Component describe(View.DummyInfo dummy) {
		MutableComponent text = Text.tr("ui.dummy.health", "%s of %s hearts", DummyService.HITS_PER_SECOND.format(dummy.health() / 2.0), dummy.hearts());

		if (dummy.hitsPerSecond() > 0) {
			text.append(", ").append(Text.tr("ui.dummy.hits_back", "hits back"));
		}

		if (!dummy.follows().isEmpty()) {
			text.append(", ").append(Text.tr("ui.dummy.follows", "follows %s", dummy.follows()));
		}

		return text;
	}

	private void run(String action, String value) {
		Console.run("/omen dummy " + action + " " + this.dummyName + (value.isEmpty() ? "" : " " + value));
	}

	@Override
	public Component name() {
		return Text.plain(this.dummyName);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.BOTS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.remove);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.DUMMIES, "", 1);
	}

	@Override
	protected void show(View.Dummies view) {
		this.dummy = view.dummies().stream().filter(found -> found.name().equals(this.dummyName)).findFirst().orElse(null);
		this.remove.active = this.dummy != null;

		if (this.dummy == null) {
			this.rows.setRows(List.of());
			return;
		}

		List<AbstractWidget> all = new ArrayList<>();
		all.add(new EntryRow(Picture.ofPlayer(this.dummy.id()), Text.plain(this.dummyName), describe(this.dummy)));
		all.add(this.hearts);
		all.add(this.rate);

		boolean follows = !this.dummy.follows().isEmpty();
		EntryRow follow = new EntryRow(Items.LEAD, Text.tr("ui.dummy.follow", "Follow"), follows
			? Text.tr("ui.dummy.follow_now", "Walks behind %s.", this.dummy.follows())
			: Text.tr("ui.dummy.follow_nobody", "Stays where it is."))
			.on(() -> follows)
			.button(new UiButton(Text.tr("ui.dummy.pick", "Pick a player"), () -> UiScreen.show(new PlayerPopup(Text.tr("ui.dummy.follow_who", "Follow who?"), player -> this.run("follow", player)))));

		if (follows) {
			follow.button(new UiButton(Text.tr("ui.dummy.stop", "Stop"), () -> this.run("follow", "nobody")));
		}

		all.add(follow);
		all.add(new Heading(Text.tr("ui.dummy.gear", "Gear"), new UiButton(Text.tr("ui.dummy.copy", "Copy from a player"), () ->
			UiScreen.show(new PlayerPopup(Text.tr("ui.dummy.copy_who", "Copy whose gear?"), player -> this.run("copy", player))))));

		for (int i = 0; i < Dummy.SLOTS.size(); i++) {
			all.add(this.gearRow(Dummy.SLOTS.get(i), this.dummy.gear().get(i)));
		}

		this.rows.setRows(all);
	}

	private EntryRow gearRow(EquipmentSlot slot, Optional<Item> item) {
		Component place = switch (slot) {
			case HEAD -> Text.tr("ui.dummy.head", "Head");
			case CHEST -> Text.tr("ui.dummy.chest", "Chest");
			case LEGS -> Text.tr("ui.dummy.legs", "Legs");
			case FEET -> Text.tr("ui.dummy.feet", "Feet");
			case OFFHAND -> Text.tr("ui.dummy.offhand", "Other hand");
			default -> Text.tr("ui.dummy.hand", "Held item");
		};
		EntryRow row = new EntryRow(item.orElse(Items.BARRIER), place, item.<Component>map(found -> new ItemStack(found).getHoverName()).orElseGet(() -> Text.tr("dummy.nothing", "nothing")))
			.button(new UiButton(Text.tr("ui.dummy.change", "Change"), () -> UiScreen.show(new ItemPopup(place, picked -> this.equip(slot, RegistryType.ITEM.format(picked))))));

		if (item.isPresent()) {
			row.button(new UiButton(Text.tr("ui.dummy.empty", "Empty"), () -> this.equip(slot, "nothing")));
		}

		return row;
	}

	private void equip(EquipmentSlot slot, String item) {
		switch (slot) {
			case HEAD -> this.run("armour", "helmet " + item);
			case CHEST -> this.run("armour", "chestplate " + item);
			case LEGS -> this.run("armour", "leggings " + item);
			case FEET -> this.run("armour", "boots " + item);
			case OFFHAND -> this.run("offhand", item);
			default -> this.run("hold", item);
		}
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
