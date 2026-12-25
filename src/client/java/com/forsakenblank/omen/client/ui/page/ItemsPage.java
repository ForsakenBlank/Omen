package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.Entries;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.AbilityType;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

/** Every saved Omen item. */
public final class ItemsPage extends ViewPage<View.Items> {
	private static final WholeType COUNT = new WholeType(1, 36);
	private static final int MAX_DIGITS = 2;

	private final RowList rows = this.add(new RowList(Text.tr("ui.items.none", "There are no Omen items yet. An Omen item is a vanilla item that uses an ability when someone clicks with it.")));
	private final UiButton create = new UiButton(Text.tr("ui.loadout.new", "New"), ItemsPage::askNew).look(UiButton.Look.PRIMARY);

	public ItemsPage() {
		super(AdminTool.ITEMS.displayName(), AdminTool.ITEMS.icon(), View.Items.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ITEMS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.create);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ITEMS, "", 1);
	}

	private static void askNew() {
		Entries.pick(AbilityType.INSTANCE, Text.tr("ui.items.pick_ability", "What should the item do?"), ability ->
			UiScreen.show(TextPopup.name(Text.tr("ui.items.new_title", "New item"), ability.name().getString(), name -> Console.run("/omen item create " + ability.id() + " " + name))));
	}

	@Override
	protected void show(View.Items view) {
		this.rows.setRows(view.items().stream().map(item -> new EntryRow(item.icon(), Text.plain(item.name()), item.about())
			.button(new UiButton(Text.tr("ui.items.give", "Give..."), () -> askGive(view, item)))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new ItemPage(item.id()))))
			.button(new UiButton(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(Text.tr("ui.delete", "Delete"),
				Text.tr("ui.items.ask_delete", "Delete %s? Items that were made from it stay, but do nothing anymore. That cannot be undone.", item.name()),
				Text.tr("ui.delete", "Delete"), () -> Console.run("/omen item delete " + item.id()))).look(UiButton.Look.DANGER))).toList());
	}

	static void askGive(View.Items view, View.ItemInfo item) {
		FormPopup popup = new FormPopup(Text.tr("ui.items.give_title", "Give %s", item.name()), Text.tr("ui.items.give_now", "Give"));
		EventFields.Who who = new EventFields.Who(view.groups());
		popup.row(EventFields.Who.label(), who.field());
		TextField count = popup.text(Text.tr("ui.items.count", "How many for each"), MAX_DIGITS, "1");
		popup.onSave(() -> Console.run("/omen item give " + item.id() + " " + who.id() + " " + COUNT.parse(count.getValue())));
		UiScreen.show(popup);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
