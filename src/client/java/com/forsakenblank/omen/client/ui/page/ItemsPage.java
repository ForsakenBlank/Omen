package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.Entries;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.AbilityType;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.network.chat.Component;

/** Every saved Omen item of one file. */
public class ItemsPage extends ViewPage<View.Items> {
	private static final WholeType COUNT = new WholeType(1, 36);
	private static final int MAX_DIGITS = 2;

	private final ItemShelf shelf;
	private final RowList rows;
	private final UiButton create = new UiButton(Text.tr("ui.loadout.new", "New"), this::askNew).look(UiButton.Look.PRIMARY);

	public ItemsPage() {
		this(ItemShelf.ITEMS, Text.tr("ui.items.none", "There are no Omen items yet. An Omen item is a vanilla item that uses an ability when someone clicks with it."));
	}

	/** @param none shown when there is nothing */
	ItemsPage(ItemShelf shelf, Component none) {
		super(shelf.tool.displayName(), shelf.tool.icon(), View.Items.class);
		this.shelf = shelf;
		this.rows = this.add(new RowList(none));
	}

	@Override
	public final boolean visible() {
		return this.shelf.visible();
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.create);
	}

	@Override
	protected final void watch() {
		this.shelf.watch();
	}

	/** Asks what the new one should be. */
	protected void askNew() {
		Entries.pick(AbilityType.INSTANCE, Text.tr("ui.items.pick_ability", "What should the item do?"), ability ->
			UiScreen.show(TextPopup.name(Text.tr("ui.items.new_title", "New item"), ability.name().getString(), name -> this.shelf.run("create " + ability.id() + " " + name))));
	}

	@Override
	protected final void show(View.Items view) {
		this.rows.setRows(view.items().stream().map(item -> new EntryRow(item.icon(), Text.plain(item.name()), item.about())
			.button(new UiButton(Text.tr("ui.items.give", "Give..."), () -> askGive(this.shelf, view, item)))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(FormationPage.isFor(item) ? new FormationPage(this.shelf, item.id()) : new ItemPage(this.shelf, item.id()))))
			.button(new UiButton(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(Text.tr("ui.delete", "Delete"),
				Text.tr("ui.items.ask_delete", "Delete %s? Items that were made from it stay, but do nothing anymore. That cannot be undone.", item.name()),
				Text.tr("ui.delete", "Delete"), () -> this.shelf.run("delete " + item.id()))).look(UiButton.Look.DANGER))).toList());
	}

	static void askGive(ItemShelf shelf, View.Items view, View.ItemInfo item) {
		FormPopup popup = new FormPopup(Text.tr("ui.items.give_title", "Give %s", item.name()), Text.tr("ui.items.give_now", "Give"));
		EventFields.Who who = new EventFields.Who(view.groups());
		popup.row(EventFields.Who.label(), who.field());
		TextField count = popup.text(Text.tr("ui.items.count", "How many for each"), MAX_DIGITS, "1");
		boolean[] once = new boolean[1];

		if (shelf == ItemShelf.WEAPONS) {
			Component label = Text.tr("ui.weapon.once", "One use");
			popup.row(label, new Toggle(label, () -> once[0], on -> once[0] = on).hint(Text.tr("ui.weapon.once.hint", "It has 1 durability and breaks when it is used, whatever is set for this weapon")));
		}

		popup.onSave(() -> shelf.run("give " + item.id() + " " + who.id() + " " + COUNT.parse(count.getValue()) + (once[0] ? " once" : "")));
		UiScreen.show(popup);
	}

	@Override
	protected final void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
