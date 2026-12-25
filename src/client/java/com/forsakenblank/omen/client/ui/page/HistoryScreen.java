package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Layer;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.moderation.blocks.LogQuery;
import com.forsakenblank.omen.net.InspectPayload;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** The history of one block, over the game. Opens after a click in inspect mode. */
public final class HistoryScreen extends UiScreen {
	private final History history;

	private HistoryScreen(Component title, LogQuery query) {
		super(title);
		this.history = new History(title, query);
	}

	public static void open(Minecraft minecraft, InspectPayload payload) {
		try {
			minecraft.setScreen(new HistoryScreen(payload.title(), LogQuery.read(payload.query())));
		} catch (RefusedException e) {
			// Only a server with another version sends something that cannot be read, and that one does not get here.
			minecraft.gui.getChat().addMessage(Text.bad(e.reason()));
		}
	}

	@Override
	protected Layer createBase() {
		return this.history;
	}

	@Override
	protected void fillConsole(String command) {
	}

	/** The game stays visible. */
	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void removed() {
		super.removed();
		Watching.stop();
	}

	private static final class History extends Popup {
		private static final int WIDTH = 340;
		private static final int HEIGHT = 220;
		private static final int GAP = 4;

		private final LogQuery query;
		private final LogFilters filters = this.add(new LogFilters(false, () -> this.go(1)));
		private final LogList list = this.add(new LogList(Text.tr("blocklog.nothing", "Nothing was logged here.")));
		private final Label message = this.add(new Label(Text.tr("ui.loading", "Asking the server...")).colour(Theme.textMuted()));
		private final UiButton newer;
		private final UiButton older;
		private int page = 1;
		private @Nullable View received;

		private History(Component title, LogQuery query) {
			super(title, WIDTH);
			this.query = query;
			this.list.visible = false;
			this.newer = this.button(new UiButton(Text.tr("ui.audit.newer", "Newer"), () -> this.go(this.page - 1)));
			this.older = this.button(new UiButton(Text.tr("ui.audit.older", "Older"), () -> this.go(this.page + 1)));
			this.button(new UiButton(Text.tr("ui.done", "Done"), () -> Minecraft.getInstance().setScreen(null)).look(UiButton.Look.PRIMARY));
		}

		private void go(int page) {
			this.page = page;
			this.newer.active = false;
			this.older.active = false;
			Watching.watch(WatchPayload.Kind.BLOCK_LOG, this.query.with(this.filters.player(), this.filters.time()).write(), page);
		}

		@Override
		protected void opened() {
			this.go(1);
		}

		@Override
		protected void tick() {
			super.tick();
			View now = Watching.view();

			if (now == null || now == this.received) {
				return;
			}

			this.received = now;

			if (now instanceof View.BlockLog log) {
				this.newer.active = this.page > 1;
				this.older.active = log.more();
				this.list.show(log.entries());
			} else if (now instanceof View.Refused refused) {
				this.message.setMessage(refused.reason());
			}

			this.list.visible = now instanceof View.BlockLog;
			this.message.visible = !this.list.visible;
		}

		@Override
		protected int contentHeight(int width) {
			return HEIGHT;
		}

		@Override
		protected void arrangeContent(Area area) {
			Group.put(this.filters, area.x(), area.y(), area.width(), UiButton.HEIGHT);
			Area rest = area.cutTop(UiButton.HEIGHT + GAP);
			Group.put(this.list, rest);
			Group.put(this.message, rest);
		}
	}
}
