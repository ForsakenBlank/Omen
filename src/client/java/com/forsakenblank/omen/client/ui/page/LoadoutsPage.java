package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Levels;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** Every loadout, and the last times one was given. */
public final class LoadoutsPage extends ViewPage<View.Loadouts> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton create = new UiButton(Text.tr("ui.loadout.new", "New"), () ->
		UiScreen.show(TextPopup.name(Text.tr("ui.loadout.new_title", "New loadout"), "", name -> Console.run("/omen loadout create " + name))));
	private final UiButton save = new UiButton(Text.tr("ui.loadout.save", "Save from..."), this::openSave)
		.hint(Text.tr("ui.loadout.save.hint", "A loadout of what you, a player or a role has now"));

	public LoadoutsPage() {
		super(AdminTool.LOADOUTS.displayName(), AdminTool.LOADOUTS.icon(), View.Loadouts.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.LOADOUTS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.save, this.create);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.LOADOUTS, "", 1);
	}

	/** A menu of who something can be about: me, a player, or a role. */
	private void openTargets(UiButton under, Consumer<String> onPick) {
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.of(Text.tr("ui.loadout.me", "Me"), () -> onPick.accept("me")));
		items.add(MenuItem.of(Text.tr("ui.loadout.player", "A player..."), () ->
			UiScreen.show(new PlayerPopup(Text.tr("ui.loadout.pick_player", "Which player?"), player -> onPick.accept("player " + player)))));
		View.Loadouts shown = this.view();

		if (shown != null) {
			items.add(MenuItem.more(Text.tr("ui.settings.a_role", "A role"), shown.roles().stream()
				.map(role -> MenuItem.of(role.displayName(), () -> onPick.accept("role " + role.id())))
				.toList()));
		}

		Menu.openUnder(items, new Area(under.getX(), under.getY(), under.getWidth(), under.getHeight()));
	}

	private void openSave() {
		this.openTargets(this.save, target -> UiScreen.show(TextPopup.name(Text.tr("ui.loadout.new_title", "New loadout"), "",
			name -> Console.run("/omen loadout save " + target + " " + name))));
	}

	@Override
	protected void show(View.Loadouts view) {
		List<AbstractWidget> all = new ArrayList<>();

		if (view.loadouts().isEmpty()) {
			all.add(new Label(Text.tr("ui.loadout.none", "No loadouts yet. A loadout is a set of abilities and traits that you give at once.")).colour(Theme.textMuted()));
		}

		for (View.LoadoutInfo loadout : view.loadouts()) {
			String id = loadout.id();
			// The menu opens under the button, which needs the button before it exists.
			UiButton[] apply = new UiButton[1];
			apply[0] = new UiButton(Text.tr("ui.loadout.apply", "Give to..."), () ->
				this.openTargets(apply[0], target -> Console.run("/omen loadout apply " + id + " " + target)));
			all.add(new EntryRow(Items.ARMOR_STAND, Text.plain(loadout.name()), contents(loadout))
				.button(apply[0])
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new LoadoutPage(id))))
				.button(new UiButton(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(
					Text.tr("ui.delete", "Delete"),
					Text.tr("ui.loadout.ask_delete", "Delete the loadout %s? What was given with it stays.", loadout.name()),
					Text.tr("ui.delete", "Delete"),
					() -> Console.run("/omen loadout delete " + id))).look(UiButton.Look.DANGER)));
		}

		if (!view.history().isEmpty()) {
			all.add(new Heading(Text.tr("ui.loadout.history", "Given lately")));

			for (View.LoadoutGiven given : view.history()) {
				all.add(new EntryRow(Items.CLOCK, given.what(), Text.tr("ui.loadout.by", "By %s, %s", given.by(), Times.date(given.time())))
					.button(new UiButton(Text.tr("ui.loadout.undo", "Undo"), () -> Console.run("/omen loadout undo " + given.number()))));
			}
		}

		this.rows.setRows(all);
	}

	/** The abilities and traits in it, with their levels. */
	private static Component contents(View.LoadoutInfo loadout) {
		MutableComponent text = Component.empty();

		for (Feature feature : FeatureRegistry.all()) {
			Integer levels = loadout.levels().get(feature.id());

			if (levels != null) {
				text.append(text.getSiblings().isEmpty() ? "" : ", ").append(feature.levels() == 1
					? feature.name()
					: Text.tr("access.info_levels", "%s (%s)", feature.name(), Levels.format(levels)));
			}
		}

		return text.getSiblings().isEmpty() ? Text.tr("ui.loadout.empty", "Nothing in it yet") : text;
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
