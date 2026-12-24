package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.ItemPopup;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** The pages of the player's own Void chest, with a search field that looks through all of them. */
final class VoidChestPage extends ViewPage<View.VoidChest> {
	private static final int GAP = 4;
	private static final int MAX_SEARCH_LENGTH = 60;

	private final TextField search = this.add(new TextField(Text.tr("ui.search", "Search"), MAX_SEARCH_LENGTH)
		.placeholder(Text.tr("ui.void.search", "Search every page for an item")));
	private final UiButton find = this.add(new UiButton(Text.tr("ui.search", "Search"), this::find));
	private final RowList rows = this.add(new RowList(Text.tr("ui.void.found_nothing", "No page has this. Clear the search to see all pages.")));
	private final UiButton deposit = new UiButton(Text.tr("ui.void.deposit", "Quick deposit"), () -> run("deposit"))
		.hint(Text.tr("ui.void.deposit.hint", "Put away everything you carry that matches what is already stored"));
	/** What the server was asked for last. */
	private String searched = "";

	VoidChestPage() {
		super(Features.VOID_CHEST.name(), Features.VOID_CHEST.icon(), View.VoidChest.class);
		// Clearing the field shows all pages again. Anything else waits for Enter, because the server has to read every page.
		this.search.onEdit(() -> {
			if (this.search.getValue().isBlank() && !this.searched.isEmpty()) {
				this.find();
			}
		});
	}

	private static void run(String action) {
		Actions.use(Features.VOID_CHEST, 0, action);
	}

	@Override
	public boolean visible() {
		return ClientState.access(Features.VOID_CHEST.id()) != null;
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.deposit);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.VOID_CHEST, this.searched, 1);
	}

	private void find() {
		this.searched = this.search.getValue().trim();
		this.watch();
	}

	@Override
	public List<GuiEventListener> startFocus() {
		return List.of(this, this.search);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation() && this.search.isFocused()) {
			this.find();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	protected void show(View.VoidChest view) {
		Map<Integer, View.PageInfo> labels = new HashMap<>();
		view.labels().forEach(label -> labels.put(label.number(), label));
		List<EntryRow> all = new ArrayList<>();

		if (view.searched().isEmpty()) {
			for (int number = 1; number <= view.pages(); number++) {
				all.add(this.row(labels.getOrDefault(number, new View.PageInfo(number, "", Optional.empty()))));
			}
		} else {
			view.found().forEach(item -> all.add(found(item, labels.get(item.page()))));
		}

		this.rows.setRows(all);
	}

	private static Component name(int number, String name) {
		return name.isEmpty() ? Text.tr("void.page", "Page %s", number) : Text.plain(name);
	}

	private static UiButton openButton(int number) {
		return new UiButton(Text.tr("ui.open", "Open"), () -> run(String.valueOf(number)));
	}

	private EntryRow row(View.PageInfo page) {
		// The menu opens under the button, which only has a place later.
		UiButton[] more = new UiButton[1];
		more[0] = new UiButton(Text.tr("ui.preset.more", "More"), () -> Menu.openUnder(menu(page),
			new Area(more[0].getX(), more[0].getY(), more[0].getWidth(), more[0].getHeight())));
		return new EntryRow(page.icon().orElse(Items.CHEST), name(page.number(), page.name()),
			page.name().isEmpty() ? Text.tr("ui.void.no_name", "No name") : Text.tr("void.page", "Page %s", page.number()))
			.button(openButton(page.number()))
			.button(more[0]);
	}

	private static List<MenuItem> menu(View.PageInfo page) {
		int number = page.number();
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.of(Text.tr("ui.rename", "Rename"), () -> UiScreen.show(new TextPopup(Text.tr("ui.rename", "Rename"), Text.tr("ui.name", "Name"), page.name(), Names.MAX_LENGTH,
			// Empty takes the name away.
			typed -> run("rename " + number + (typed.isBlank() ? "" : " " + Names.check(typed)))))));
		items.add(MenuItem.of(Text.tr("ui.void.icon", "Change icon"), () -> UiScreen.show(new ItemPopup(Text.tr("ui.void.icon", "Change icon"),
			item -> run("icon " + number + " " + BuiltInRegistries.ITEM.getKey(item))))));

		if (page.icon().isPresent()) {
			items.add(MenuItem.of(Text.tr("ui.void.no_icon", "Normal icon"), () -> run("icon " + number)));
		}

		return items;
	}

	private static EntryRow found(View.FoundItem item, View.PageInfo page) {
		MutableComponent where = Component.empty().append(Text.tr("void.page", "Page %s", item.page()));

		if (page != null && !page.name().isEmpty()) {
			where.append(", " + page.name());
		}

		item.inside().ifPresent(inside -> where.append(", ").append(Text.tr("void.inside", "in %s", inside)));
		return new EntryRow(item.item(), Component.literal(item.count() + " x ").append(item.name()), where).button(openButton(item.page()));
	}

	@Override
	protected void arrangeBody(Area area) {
		int width = this.find.preferredWidth();
		put(this.search, area.x(), area.y(), area.width() - width - GAP, UiButton.HEIGHT);
		put(this.find, area.right() - width, area.y(), width, UiButton.HEIGHT);
		put(this.rows, area.cutTop(UiButton.HEIGHT + GAP));
	}
}
