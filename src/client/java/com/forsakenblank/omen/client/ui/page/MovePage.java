package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.setting.SettingRow;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.moves.MoveSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** NUL-17: one move: what it needs, who uses it and when, and trying it out. */
final class MovePage extends ViewPage<View.Moves> {
	private final String id;
	private final RowList rows = this.add(new RowList(Text.tr("ui.move.gone", "This move was deleted.")));
	private final List<SettingRow<?>> settingRows = new ArrayList<>();
	private final UiButton tryOut;
	private final UiButton rename = new UiButton(Text.tr("ui.rename", "Rename"), () -> this.with(MovesPage::askRename));
	private final UiButton copy = new UiButton(Text.tr("ui.move.copy", "Copy"), () -> this.with(MovesPage::askCopy))
		.hint(Text.tr("ui.move.copy.hint", "Make another move of the same recording, with its own settings"));
	private View.@Nullable MoveInfo move;
	/** What is said about it above the settings. The rows of those stay when only something else changed. */
	private @Nullable Component said;

	MovePage(String id) {
		super(AdminTool.MOVES.displayName(), AdminTool.MOVES.icon(), View.Moves.class);
		this.id = id;
		this.tryOut = new UiButton(Text.tr("ui.move.try_now", "Try"), () -> MovesPage.tryOut(id))
			.look(UiButton.Look.PRIMARY)
			.hint(Text.tr("ui.move.try.hint", "A bot shows it on the closest test dummy, or on a new one, and says how it went"));
	}

	@FunctionalInterface
	private interface Ask {
		void about(View.MoveInfo move);
	}

	private void with(Ask ask) {
		if (this.move != null) {
			ask.about(this.move);
		}
	}

	@Override
	public Component name() {
		return this.move == null ? super.name() : Text.plain(this.move.name());
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.MOVES.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.rename, this.copy, this.tryOut);
	}

	@Override
	public void opened() {
		this.settingRows.clear();
		this.said = null;
		super.opened();
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.MOVES, "", 1);
	}

	@Override
	protected void show(View.Moves view) {
		this.move = view.moves().stream().filter(found -> found.id().equals(this.id)).findFirst().orElse(null);
		View.MoveInfo move = this.move;
		this.tryOut.active = move != null && view.available();
		this.rename.active = move != null;
		this.copy.active = move != null;

		if (move == null) {
			this.settingRows.clear();
			this.said = null;
			this.rows.setRows(List.of());
			return;
		}

		Component said = Component.empty().append(move.name()).append(move.about()).append(move.needs()).append(move.users());

		if (!said.equals(this.said)) {
			this.said = said;
			this.rebuild(move);
		}

		for (SettingRow<?> row : this.settingRows) {
			String key = row.setting().key();
			row.update(move.values().get(key), move.changed().contains(key), true);
		}
	}

	private void rebuild(View.MoveInfo move) {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new EntryRow(move.icon(), Text.plain(move.name()), move.about()));
		all.add(new Label(Text.tr("ui.move.needs", "Needs: %s.", move.needs())));
		all.add(new Label(move.users()).colour(Theme.textMuted()));

		// The same widgets again, so that nobody is interrupted while typing.
		if (this.settingRows.isEmpty()) {
			MoveSettings.PAGE.settings().forEach(setting -> this.settingRows.add(this.row(setting)));
		}

		for (SettingGroup group : MoveSettings.PAGE.groups()) {
			all.add(new Heading(group.name()));
			this.settingRows.stream().filter(row -> row.setting().group() == group).forEach(all::add);
		}

		this.rows.setRows(all);
	}

	private <T> SettingRow<T> row(Setting<T> setting) {
		String what = this.id + " " + setting.key();
		return new SettingRow<>(setting, value -> MovesPage.run(value.isBlank() ? "reset " + what : "set " + what + " " + value), () -> MovesPage.run("reset " + what));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
