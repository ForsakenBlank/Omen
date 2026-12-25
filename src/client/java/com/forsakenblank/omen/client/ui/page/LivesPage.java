package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;

/** The life and health log in pages. Click on an entry to undo it or to see who it really was. */
public final class LivesPage extends ViewPage<View.LifeLog> {
	private static final int GAP = 4;
	private static final int MAX_NAME_LENGTH = 40;

	private final ValueField filter;
	private final UiButton reload = new UiButton(Text.tr("ui.audit.reload", "Reload"), () -> this.go(1));
	private final UiButton newer = new UiButton(Text.tr("ui.audit.newer", "Newer"), () -> this.go(this.page - 1));
	private final UiButton older = new UiButton(Text.tr("ui.audit.older", "Older"), () -> this.go(this.page + 1));
	private final LifeList list = this.add(new LifeList());
	private String player = "";
	private int page = 1;

	public LivesPage() {
		super(AdminTool.LIVES.displayName(), AdminTool.LIVES.icon(), View.LifeLog.class);
		this.filter = this.add(new ValueField(Text.tr("ui.audit.player", "Player"), MAX_NAME_LENGTH, () -> this.player, typed -> {
			this.player = typed.trim();
			this.go(1);
		}));
		this.filter.placeholder(Text.tr("ui.audit.filter", "Type a name and press Enter to only see one player"));
	}

	private void go(int page) {
		this.page = page;
		this.newer.active = false;
		this.older.active = false;
		this.watch();
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.LIVES.node()) || ClientState.has(AdminTool.REVEAL.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.reload, this.newer, this.older);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.LIFE_LOG, this.player, this.page);
	}

	@Override
	protected void show(View.LifeLog view) {
		this.newer.active = this.page > 1;
		this.older.active = view.more();
		this.list.setEntries(view.entries());
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		if (this.view() != null && this.view().entries().isEmpty()) {
			Draw.text(graphics, Text.tr("lives.log_empty", "There is nothing in the life log."), this.list.getX() + 3, this.list.getY() + 4, this.list.getWidth(), Theme.textMuted());
		}
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.filter, area.x(), area.y(), area.width(), UiButton.HEIGHT);
		put(this.list, area.cutTop(UiButton.HEIGHT + GAP));
	}
}
