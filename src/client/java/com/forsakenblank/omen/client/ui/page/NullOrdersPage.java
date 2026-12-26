package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.tab.ListTab;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.null_army.NullOrder;
import com.forsakenblank.omen.null_army.NullShape;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** NUL-07: orders for the null members who the player leads. */
public final class NullOrdersPage extends ViewPage<View.NullOrders> {
	private final RowList rows = this.add(new RowList(Component.empty()));

	public NullOrdersPage() {
		super(Features.NULL_ORDERS.name(), Features.NULL_ORDERS.icon(), View.NullOrders.class);
	}

	@Override
	public boolean visible() {
		return ClientState.access(Features.NULL_ORDERS.id()) != null;
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.NULL_ORDERS, "", 1);
	}

	@Override
	protected void show(View.NullOrders view) {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(view.count() == 0 ? Text.tr("null.leads_nobody", "You do not lead any null members.") : Text.tr("ui.null.leads", "You lead %s null members.", view.count())));

		if (view.totem()) {
			all.add(new Label(Text.tr("ui.null.has_totem", "You carry the Totem of Null, so all of them obey you, whoever called them.")).colour(Theme.textMuted()));
		}

		for (NullOrder order : NullOrder.values()) {
			if (order != NullOrder.EVERYONE || view.everyone()) {
				all.add(row(order, view));
			}
		}

		all.add(new Label(Text.tr("ui.null.orders_note", "With a Null horn or rod in the hand: sneak and use it for the next order, and sneak and hit the air to send them away.")).colour(Theme.textMuted()));
		this.rows.setRows(all);
	}

	private static EntryRow row(NullOrder order, View.NullOrders view) {
		boolean on = view.count() > 0 && view.order().equals(order.id());
		EntryRow row = new EntryRow(icon(order), order.displayName(), about(order)).on(() -> on);

		if (order == NullOrder.FORMATION) {
			for (NullShape shape : NullShape.values()) {
				row.button(button(shape.displayName(), order.id() + " " + shape.id(), view).selected(() -> on && view.shape().equals(shape.id())));
			}

			return row;
		}

		UiButton give = button(Text.tr("ui.null.give_order", "Give"), order.id(), view);
		return row.button(order == NullOrder.AWAY || order == NullOrder.LEAVE ? give.look(UiButton.Look.DANGER) : give.selected(() -> on)).button(ListTab.pinButton(target(order)));
	}

	private static PinTarget target(NullOrder order) {
		return new PinTarget.OfFeature(Features.NULL_ORDERS.id(), false, 0, order.id());
	}

	private static UiButton button(Component name, String typed, View.NullOrders view) {
		UiButton button = new UiButton(name, () -> Console.run("/omen use " + Features.NULL_ORDERS.id() + " " + typed));
		button.active = view.count() > 0;
		return button;
	}

	private static Item icon(NullOrder order) {
		return switch (order) {
			case FOLLOW -> Items.LEAD;
			case ATTACK -> Items.IRON_SWORD;
			case EVERYONE -> Items.NETHERITE_SWORD;
			case HOLD -> Items.SHIELD;
			case FORMATION -> Items.WHITE_BANNER;
			case STOP -> Items.WHITE_WOOL;
			case LEAVE -> Items.OBSIDIAN;
			case AWAY -> Items.BARRIER;
		};
	}

	private static Component about(NullOrder order) {
		return switch (order) {
			case FOLLOW -> Text.tr("ui.null.order.follow", "They stay near you, and fight whoever you attack or whoever attacks you");
			case ATTACK -> Text.tr("ui.null.order.attack", "Whoever you look at, up to 64 blocks away. When nobody is there now, look at someone afterwards");
			case EVERYONE -> Text.tr("ui.null.order.everyone", "Every player and hostile mob around you, apart from your own side");
			case HOLD -> Text.tr("ui.null.order.hold", "They stay here and only fight who comes close");
			case FORMATION -> Text.tr("ui.null.order.formation", "They stand around you in a shape that turns with you");
			case STOP -> Text.tr("ui.null.order.stop", "They follow you, but fight nobody and do not hit back");
			case LEAVE -> Text.tr("ui.null.order.leave", "They open portals near them, walk in, and leave the game. This cannot be taken back");
			case AWAY -> Text.tr("ui.null.order.away", "All of them leave the game");
		};
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
