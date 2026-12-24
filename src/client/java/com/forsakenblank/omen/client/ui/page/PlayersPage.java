package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;

/** Everyone who is online or has something in Omen. */
public final class PlayersPage extends ViewPage<View.Players> {
	private static final int GAP = 4;
	private static final int MAX_NAME_LENGTH = 40;

	private final TextField search = this.add(new TextField(Text.tr("ui.search", "Search"), MAX_NAME_LENGTH)
		.placeholder(Text.tr("ui.player.search", "Search, or type any name")));
	private final UiButton open = this.add(new UiButton(Text.tr("ui.open", "Open"), this::openTyped)
		.hint(Text.tr("ui.player.open", "Open the player with this name, also when they never joined")));
	private final RowList rows = this.add(new RowList(Text.tr("ui.player.not_found", "Nobody in this list has that name. Open looks for everyone who has the game.")));
	private String searched = "";

	public PlayersPage() {
		super(AdminTool.PLAYERS.displayName(), AdminTool.PLAYERS.icon(), View.Players.class);
		this.search.onEdit(this::search);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.PLAYERS.node());
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.PLAYERS, "", 1);
	}

	@Override
	public List<GuiEventListener> startFocus() {
		return List.of(this, this.search);
	}

	private void search() {
		String text = this.search.getValue().trim().toLowerCase(Locale.ROOT);

		if (!text.equals(this.searched)) {
			this.searched = text;

			if (this.view() != null) {
				this.show(this.view());
			}
		}
	}

	private void openTyped() {
		String typed = this.search.getValue().trim();

		if (!typed.isEmpty()) {
			Actions.open(new PlayerPage(typed));
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation() && this.search.isFocused()) {
			this.openTyped();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	protected void show(View.Players view) {
		this.rows.setRows(view.players().stream()
			.filter(player -> player.name().toLowerCase(Locale.ROOT).contains(this.searched))
			.map(player -> new EntryRow(Picture.ofPlayer(player.id()), Text.plain(player.name()), PageTexts.describe(player, view.roles()))
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new PlayerPage(player.id().toString())))))
			.toList());
	}

	@Override
	protected void arrangeBody(Area area) {
		int width = this.open.preferredWidth();
		put(this.search, area.x(), area.y(), area.width() - width - GAP, UiButton.HEIGHT);
		put(this.open, area.right() - width, area.y(), width, UiButton.HEIGHT);
		put(this.rows, area.cutTop(UiButton.HEIGHT + GAP));
	}
}
