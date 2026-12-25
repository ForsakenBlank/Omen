package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** What admins said to each other, with the newest at the top, and a field to answer. */
public final class AdminChatPage extends ViewPage<View.AdminChat> {
	private static final int GAP = 4;
	/** What fits in a command together with the command itself. */
	private static final int MAX_LENGTH = 220;

	private final TextField field = this.add(new TextField(Text.tr("ui.adminchat.message", "Message"), MAX_LENGTH)
		.placeholder(Text.tr("ui.adminchat.type", "Type a message and press Enter")));
	private final RowList rows = this.add(new RowList(Text.tr("ui.adminchat.empty", "Nobody said anything since the server started.")));
	private final UiButton talking = new UiButton(Text.tr("ui.adminchat.talking", "My chat goes here"), () -> Console.run("/omen adminchat"))
		.selected(() -> this.view() != null && this.view().talking())
		.hint(Text.tr("ui.adminchat.talking.hint", "While this is on, everything you write in the normal chat goes to the admin chat."));

	public AdminChatPage() {
		super(AdminTool.ADMIN_CHAT.displayName(), AdminTool.ADMIN_CHAT.icon(), View.AdminChat.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ADMIN_CHAT.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.talking);
	}

	@Override
	public List<GuiEventListener> startFocus() {
		return List.of(this, this.field);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ADMIN_CHAT, "", 1);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation() && this.field.isFocused()) {
			String typed = this.field.getValue().trim();

			if (!typed.isEmpty()) {
				Console.run("/omen adminchat " + typed);
				this.field.setQuietly("");
			}

			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	protected void show(View.AdminChat view) {
		this.rows.setRows(view.lines().stream().map(line -> new Label(Component.empty()
			.append(Text.muted(Text.plain(Times.date(line.time()).substring(11) + " ")))
			.append(Text.plain(line.name()).withColor(Theme.accent()))
			.append(": " + line.text()))).toList());
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.field, area.x(), area.y(), area.width(), UiButton.HEIGHT);
		put(this.rows, area.cutTop(UiButton.HEIGHT + GAP));
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		if (this.view() != null) {
			graphics.fill(this.rows.getX(), this.rows.getY() - 2, this.rows.getRight(), this.rows.getY() - 1, Theme.line());
		}
	}
}
