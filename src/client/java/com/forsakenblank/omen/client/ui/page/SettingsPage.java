package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.setting.SettingRow;
import com.forsakenblank.omen.client.ui.tab.ListTab;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** The settings of the server or of a feature. Made completely from the definitions of the settings. */
public final class SettingsPage extends ViewPage<View.Settings> {
	private final SettingPage page;
	private final RowList rows = this.add(new RowList(Text.tr("ui.settings.nothing", "There are no settings here.")));
	private final List<SettingRow<?>> settingRows = new ArrayList<>();
	private final Map<SettingGroup, UiButton> groupButtons = new HashMap<>();
	private final Label note = new Label(Component.empty()).colour(Theme.textMuted());
	private final UiButton scopeButton = new UiButton(Component.empty(), this::switchScope)
		.hint(Text.tr("ui.settings.scope", "Whose values you see and change here. Click to switch."));
	private final UiButton resetButton = new UiButton(Text.tr("ui.settings.reset_page", "Reset page"), this::resetPage);
	private final UiButton pinButton;
	/** Whose values this is about, or null for the server and the player who looks at it. */
	private final @Nullable UUID player;
	/** Shows the values of the player instead of those of the server. */
	private boolean own;

	public SettingsPage(SettingPage page) {
		this(page, page.name(), null);
	}

	private SettingsPage(SettingPage page, Component name, @Nullable UUID player) {
		super(name, PinTarget.OfPage.iconOf(page), View.Settings.class);
		this.page = page;
		this.player = player;
		this.pinButton = ListTab.pinButton(new PinTarget.OfPage(page.id()));
		this.own = player == null && !this.isAdmin();
	}

	/** The values that count for someone else. */
	public static SettingsPage ofPlayer(SettingPage page, UUID player, String name) {
		return new SettingsPage(page, Text.tr("ui.settings.of_player", "%s: %s", name, page.name()), player);
	}

	private boolean isAdmin() {
		return ClientState.has(Nodes.settings(this.page));
	}

	private boolean canHaveOwn() {
		return this.page.ofFeature() && ClientState.access(this.page.id()) != null;
	}

	@Override
	public boolean visible() {
		return PinTarget.OfPage.canOpen(this.page);
	}

	@Override
	public List<UiButton> buttons() {
		return this.player == null ? List.of(this.scopeButton, this.resetButton, this.pinButton) : List.of(this.resetButton);
	}

	@Override
	public void refresh() {
		if (this.player != null) {
			return;
		}

		// Losing access to one of the two leaves only the other.
		if (this.own ? !this.canHaveOwn() : !this.isAdmin()) {
			this.switchScope();
		}

		this.scopeButton.visible = this.isAdmin() && this.canHaveOwn();
		this.scopeButton.setMessage(this.own ? Text.tr("ui.settings.own", "Only for me") : Text.tr("ui.settings.everyone", "For everyone"));
	}

	private void switchScope() {
		this.own = !this.own;
		this.opened();
		this.refresh();
		Actions.rearrange();
	}

	@Override
	public void opened() {
		super.opened();
		this.rebuild();
	}

	@Override
	protected void watch() {
		if (this.player != null) {
			Watching.watch(WatchPayload.Kind.PLAYER_SETTINGS, this.page.id() + ":" + this.player, 1);
			return;
		}

		Watching.watch(this.own ? WatchPayload.Kind.OWN_SETTINGS : WatchPayload.Kind.SETTINGS, this.page.id(), 1);
	}

	/** Goes at the end of what a command is about, when it is about the values of one player. */
	private String scope() {
		return this.player != null ? " player " + this.player : this.own ? " me" : "";
	}

	private void rebuild() {
		List<AbstractWidget> all = new ArrayList<>();
		this.settingRows.clear();
		this.groupButtons.clear();
		all.add(this.note);

		for (SettingGroup group : this.page.groups()) {
			// What is the same for everyone cannot be changed for one player.
			List<Setting<?>> settings = group.settings().stream().filter(setting -> !this.own && this.player == null || !setting.gameWide()).toList();

			if (settings.isEmpty()) {
				continue;
			}

			UiButton reset = new UiButton(Text.tr("ui.settings.reset_group", "Reset group"), () -> Actions.confirm(
				Text.tr("ui.settings.reset_group", "Reset group"),
				Text.tr("ui.settings.ask_group", "Put everything under %s back to the defaults?", group.name()),
				Text.tr("ui.reset", "Reset"),
				() -> Console.run("/omen reset group " + group.id() + this.scope() + " confirm")));
			this.groupButtons.put(group, reset);
			all.add(new Heading(group.name(), reset));
			settings.forEach(setting -> all.add(this.row(setting)));
		}

		this.rows.setRows(all);
	}

	private <T> SettingRow<T> row(Setting<T> setting) {
		String command = "/omen settings " + this.page.id() + " " + setting.key() + this.scope();
		SettingRow<T> row = new SettingRow<>(setting, value -> Console.run(command + " set " + value), () -> Console.run(command + " reset"));
		this.settingRows.add(row);
		return row;
	}

	private void resetPage() {
		Actions.confirm(this.resetButton.getMessage(),
			Text.tr("ui.settings.ask_page", "Put every setting of %s back to its default?", this.page.name()),
			Text.tr("ui.reset", "Reset"),
			() -> Console.run("/omen reset page " + this.page.id() + this.scope() + " confirm"));
	}

	@Override
	protected void show(View.Settings view) {
		for (SettingRow<?> row : this.settingRows) {
			String key = row.setting().key();
			row.update(view.values().get(key), view.changed().contains(key), view.canEdit());
		}

		this.resetButton.active = view.canEdit() && !view.changed().isEmpty();
		this.groupButtons.forEach((group, button) ->
			button.active = view.canEdit() && group.settings().stream().anyMatch(setting -> view.changed().contains(setting.key())));
		this.note.setMessage(this.note(view));
	}

	private Component note(View.Settings view) {
		if (!view.canEdit()) {
			return Text.tr("ui.settings.only_use", "You can use this, but not change its settings.");
		}

		if (this.page.settings().stream().allMatch(Setting::gameWide)) {
			return Text.tr("setting.info_game_wide", "Changes the game for everyone.");
		}

		if (this.player != null) {
			return Text.tr("ui.settings.note_player", "These values only count for this player. A reset goes back to what their roles or the server say.");
		}

		return this.own
			? Text.tr("ui.settings.note_own", "These values only count for you. A reset goes back to what your roles or the server say.")
			: Text.tr("ui.settings.note_server", "These values count for everyone who has no value of their own.");
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
