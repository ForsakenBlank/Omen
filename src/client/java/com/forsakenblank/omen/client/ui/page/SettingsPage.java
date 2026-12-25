package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.setting.SettingRow;
import com.forsakenblank.omen.client.ui.tab.ListTab;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.net.PreviewPayload;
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
	private final UiButton scopeButton = new UiButton(Component.empty(), this::openScopes)
		.hint(Text.tr("ui.settings.scope", "Whose values you see and change here. Click to choose."));
	private final UiButton resetButton = new UiButton(Text.tr("ui.settings.reset_page", "Reset page"), this::resetPage);
	private final UiButton pinButton;
	/** Whose values this is about, or null when it is about the server or about the player who looks at it. */
	private @Nullable String player;
	private @Nullable String role;
	/** The name of that player or role. */
	private Component whose = Component.empty();
	/** Shows the values of the player who looks at it instead of those of the server. */
	private boolean own;
	/** What to scroll to, or null. */
	private @Nullable Setting<?> wanted;

	public SettingsPage(SettingPage page) {
		super(page.name(), PinTarget.OfPage.iconOf(page), View.Settings.class);
		this.page = page;
		this.pinButton = ListTab.pinButton(new PinTarget.OfPage(page.id()));
		this.own = !this.isAdmin();
	}

	/** @param player their name or UUID */
	public static SettingsPage ofPlayer(SettingPage page, String player, Component name) {
		SettingsPage found = new SettingsPage(page);
		found.player = player;
		found.own = false;
		found.whose = name;
		return found;
	}

	public static SettingsPage ofRole(SettingPage page, String role, Component name) {
		SettingsPage found = new SettingsPage(page);
		found.role = role;
		found.own = false;
		found.whose = name;
		return found;
	}

	private boolean isAdmin() {
		return ClientState.has(Nodes.settings(this.page));
	}

	private boolean canHaveOwn() {
		return this.page.ofFeature() && ClientState.access(this.page.id()) != null;
	}

	private boolean isAboutOthers() {
		return this.player != null || this.role != null;
	}

	@Override
	public Component name() {
		return this.isAboutOthers() ? Text.tr("ui.settings.of_player", "%s: %s", this.whose, this.page.name()) : super.name();
	}

	@Override
	public boolean visible() {
		return PinTarget.OfPage.canOpen(this.page);
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.scopeButton, this.resetButton, this.pinButton);
	}

	@Override
	public void refresh() {
		boolean admin = this.isAdmin();

		// Losing access leaves only what can still be used.
		if (this.isAboutOthers() && !admin) {
			this.choose(null, null, this.canHaveOwn(), Component.empty());
		} else if (!this.isAboutOthers() && (this.own ? !this.canHaveOwn() && admin : !admin)) {
			this.choose(null, null, !this.own, Component.empty());
		}

		this.scopeButton.visible = !ClientState.previewing() && admin && this.page.settings().stream().anyMatch(setting -> !setting.gameWide());
		this.pinButton.visible = !this.isAboutOthers();
		this.resetButton.visible = !ClientState.previewing();
		this.scopeButton.setMessage(this.role != null ? Text.tr("ui.settings.for_role", "Role: %s", this.whose)
			: this.player != null ? Text.tr("ui.settings.for_one", "Player: %s", this.whose)
			: this.own ? Text.tr("ui.settings.own", "Only for me")
			: Text.tr("ui.settings.everyone", "For everyone"));
	}

	private void openScopes() {
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.choice(Text.tr("ui.settings.everyone", "For everyone"), !this.own && !this.isAboutOthers(), () -> this.choose(null, null, false, Component.empty())));

		if (this.canHaveOwn()) {
			items.add(MenuItem.choice(Text.tr("ui.settings.own", "Only for me"), this.own, () -> this.choose(null, null, true, Component.empty())));
		}

		View.Settings shown = this.view();

		if (shown != null && !shown.roles().isEmpty()) {
			items.add(MenuItem.more(Text.tr("ui.settings.a_role", "A role"), shown.roles().stream()
				.map(tag -> MenuItem.choice(tag.displayName(), tag.id().equals(this.role), () -> this.choose(null, tag.id(), false, tag.displayName())))
				.toList()));
		}

		items.add(MenuItem.of(Text.tr("ui.settings.a_player", "A player..."), () ->
			UiScreen.show(new PlayerPopup(Text.tr("ui.settings.pick_player", "Whose values?"), name -> this.choose(name, null, false, Text.plain(name))))));
		Menu.openUnder(items, new Area(this.scopeButton.getX(), this.scopeButton.getY(), this.scopeButton.getWidth(), this.scopeButton.getHeight()));
	}

	private void choose(@Nullable String player, @Nullable String role, boolean own, Component whose) {
		this.player = player;
		this.role = role;
		this.own = own;
		this.whose = whose;
		this.opened();
		this.refresh();
		Actions.rearrange();
	}

	@Override
	public void opened() {
		super.opened();
		this.rebuild();

		// The rows are new, so what the preview shows has to go in them again.
		View.Settings shown = ClientState.previewing() ? this.view() : null;

		if (shown != null) {
			this.show(shown);
		}
	}

	@Override
	protected View.@Nullable Settings previewView() {
		AccessPayload.FeatureAccess access = this.page.ofFeature() ? ClientState.access(this.page.id()) : null;
		PreviewPayload preview = ClientState.preview();
		Map<String, String> values = access != null ? access.settings() : preview == null ? null : preview.pages().get(this.page.id());
		return values == null ? null : new View.Settings(false, values, List.of(), List.of());
	}

	@Override
	protected void watch() {
		if (this.role != null) {
			Watching.watch(WatchPayload.Kind.ROLE_SETTINGS, this.page.id() + ":" + this.role, 1);
		} else if (this.player != null) {
			Watching.watch(WatchPayload.Kind.PLAYER_SETTINGS, this.page.id() + ":" + this.player, 1);
		} else {
			Watching.watch(this.own ? WatchPayload.Kind.OWN_SETTINGS : WatchPayload.Kind.SETTINGS, this.page.id(), 1);
		}
	}

	/** Goes at the end of what a command is about, when it is not about the server. */
	private String scope() {
		return this.role != null ? " role " + this.role : this.player != null ? " player " + this.player : this.own ? " me" : "";
	}

	private void rebuild() {
		List<AbstractWidget> all = new ArrayList<>();
		this.settingRows.clear();
		this.groupButtons.clear();
		all.add(this.note);

		for (SettingGroup group : this.page.groups()) {
			// What is the same for everyone cannot be changed for one player or role.
			List<Setting<?>> settings = group.settings().stream().filter(setting -> !this.own && !this.isAboutOthers() || !setting.gameWide()).toList();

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

	/** Scrolls to a setting and marks it for a moment, as soon as the server has sent the values. */
	public void reveal(Setting<?> setting) {
		this.wanted = setting;
		this.arrange();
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
		if (ClientState.previewing()) {
			return Text.tr("ui.settings.note_preview", "The values that count for them.");
		}

		if (!view.canEdit()) {
			return Text.tr("ui.settings.only_use", "You can use this, but not change its settings.");
		}

		if (this.page.settings().stream().allMatch(Setting::gameWide)) {
			return Text.tr("setting.info_game_wide", "Changes the game for everyone.");
		}

		if (this.role != null) {
			return Text.tr("ui.settings.note_role", "These values count for everyone with this role, unless a higher role or their own value says otherwise.");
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

		// The values can make rows higher, so not before they are there.
		if (this.wanted == null || this.view() == null) {
			return;
		}

		for (SettingRow<?> row : this.settingRows) {
			if (row.setting() == this.wanted) {
				row.mark();
				this.rows.reveal(row);
			}
		}

		this.wanted = null;
	}
}
