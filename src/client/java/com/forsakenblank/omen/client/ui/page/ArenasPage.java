package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Selecting an area, and every arena. */
public final class ArenasPage extends ViewPage<View.Arenas> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(EventSettings.PAGE));

	public ArenasPage() {
		super(AdminTool.ARENAS.displayName(), AdminTool.ARENAS.icon(), View.Arenas.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ARENAS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(EventSettings.PAGE));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ARENAS, "", 1);
	}

	@Override
	protected void show(View.Arenas view) {
		boolean selected = !view.first().isEmpty() && !view.second().isEmpty();
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Heading(Text.tr("ui.arena.area", "Select an area")));
		all.add(new EntryRow(Items.WOODEN_AXE, Text.tr("ui.arena.clicks", "Select with clicks"), Text.tr("ui.arena.clicks.description", "Left click is the first corner and right click the second one."))
			.on(view::selecting)
			.button(new Toggle(Text.tr("ui.arena.clicks", "Select with clicks"), view::selecting, on -> Console.run("/omen arena select " + (on ? "on" : "off"))), Toggle.WIDTH));
		all.add(corner(Text.tr("ui.arena.first", "First corner"), view.first(), 1));
		all.add(corner(Text.tr("ui.arena.second", "Second corner"), view.second(), 2));
		UiButton create = new UiButton(Text.tr("ui.arena.create", "New arena..."), () ->
			UiScreen.show(TextPopup.name(Text.tr("ui.arena.new_title", "New arena"), "", name -> Console.run("/omen arena create " + name)))).look(UiButton.Look.PRIMARY);
		create.active = selected;
		all.add(new Heading(AdminTool.ARENAS.displayName(), create));

		if (view.arenas().isEmpty()) {
			all.add(new Label(Text.tr("ui.arena.none", "There are no arenas yet. Select two corners first.")).colour(Theme.textMuted()));
		}

		for (View.ArenaInfo arena : view.arenas()) {
			boolean working = arena.id().equals(view.working());
			UiButton reset = new UiButton(Text.tr("ui.arena.reset", "Reset"), () -> askReset(arena));
			reset.active = arena.savedAt() > 0 && view.working().isEmpty();
			all.add(new EntryRow(AdminTool.ARENAS.icon(), Component.literal(arena.name()).withStyle(EventFields.colour(arena.colour()).formatting()),
				working ? working(view) : Text.plain(arena.area()))
				.on(() -> working)
				.button(reset)
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new ArenaPage(arena.id())))));
		}

		this.rows.setRows(all);
	}

	private static EntryRow corner(Component name, String place, int number) {
		return new EntryRow(Items.COMPASS, name, place.isEmpty() ? Text.tr("ui.arena.no_corner", "Not selected") : Text.plain(place))
			.button(new UiButton(Text.tr("ui.border.here", "Here"), () -> Console.run("/omen arena corner " + number)).hint(Text.tr("ui.arena.here.hint", "The block that your feet are in")));
	}

	static Component working(View.Arenas view) {
		return Text.tr("ui.arena.working", "Working on it, %s%%", view.progress());
	}

	static void askReset(View.ArenaInfo arena) {
		Actions.confirm(Text.tr("ui.arena.reset", "Reset"),
			Text.tr("ui.arena.ask_reset", "Put every block and chest of %s back to how it was saved? Items on the ground and leftover mobs in it go away.", arena.name()),
			Text.tr("ui.arena.reset", "Reset"), () -> Console.run("/omen arena reset " + arena.id()));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
