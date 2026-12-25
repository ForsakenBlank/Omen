package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.TickBox;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.rules.RuleSettings;

import java.util.List;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Every recipe of the server with a switch, and a search field. The game of a player does not know the recipes itself. */
public final class RecipesPage extends ViewPage<View.Recipes> {
	private static final int GAP = 4;
	private static final int MAX_SEARCH_LENGTH = 60;
	/** Ticks without typing before the server is asked. */
	private static final int SEARCH_AFTER = 6;

	private final TextField search = this.add(new TextField(Text.tr("ui.search", "Search"), MAX_SEARCH_LENGTH)
		.placeholder(Text.tr("ui.recipe.search", "Search by item, or by block such as furnace")));
	private final TickBox onlyOff = this.add(new TickBox(Text.tr("ui.recipe.only_off", "Only switched off"), () -> this.showsOff, on -> {
		this.showsOff = on;
		this.go(1);
	}));
	private final UiButton previous = new UiButton(Text.tr("ui.previous", "Previous"), () -> this.go(this.page - 1));
	private final UiButton next = new UiButton(Text.tr("ui.next", "Next"), () -> this.go(this.page + 1));
	private final RowList rows = this.add(new RowList(Text.tr("ui.recipe.none", "There is no recipe like this.")));
	private boolean showsOff;
	private String searched = "";
	private int searchIn;
	private int page = 1;

	public RecipesPage() {
		super(RuleSettings.RECIPES_OFF.name(), Items.CRAFTING_TABLE, View.Recipes.class);
		this.search.onEdit(() -> {
			if (!this.search.getValue().trim().equals(this.searched)) {
				this.searchIn = SEARCH_AFTER;
			}
		});
	}

	private void go(int page) {
		this.page = page;
		this.previous.active = false;
		this.next.active = false;
		this.watch();
	}

	@Override
	public void tick() {
		super.tick();

		if (this.searchIn > 0 && --this.searchIn == 0) {
			this.searched = this.search.getValue().trim();
			this.go(1);
		}
	}

	@Override
	public Component name() {
		return this.view() == null ? super.name() : Text.tr("ui.recipe.title", "Recipes, %s switched off", this.view().off());
	}

	@Override
	public boolean visible() {
		return ClientState.has(Nodes.settings(RuleSettings.ITEMS));
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.previous, this.next);
	}

	@Override
	public List<GuiEventListener> startFocus() {
		return List.of(this, this.search);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.RECIPES, (this.showsOff ? WatchPayload.Kind.ONLY_OFF : "") + this.searched, this.page);
	}

	@Override
	protected void show(View.Recipes view) {
		this.previous.active = this.page > 1;
		this.next.active = view.more();
		String setting = "/omen settings " + RuleSettings.ITEMS.id() + " " + RuleSettings.RECIPES_OFF.key();
		this.rows.setRows(view.recipes().stream().map(recipe -> new EntryRow(recipe.result(), recipe.name(),
			Component.empty().append(new ItemStack(recipe.station()).getHoverName()).append(", " + recipe.id()))
			.on(() -> !recipe.off())
			.button(new Toggle(recipe.name(), () -> !recipe.off(), on -> Console.run(setting + (on ? " remove " : " add ") + recipe.id())), Toggle.WIDTH))
			.toList());
	}

	@Override
	protected void arrangeBody(Area area) {
		int width = this.onlyOff.getWidth();
		put(this.search, area.x(), area.y(), area.width() - width - GAP, UiButton.HEIGHT);
		put(this.onlyOff, area.right() - width, area.y(), width, UiButton.HEIGHT);
		put(this.rows, area.cutTop(UiButton.HEIGHT + GAP));
	}
}
