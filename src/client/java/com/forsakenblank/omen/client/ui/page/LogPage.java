package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

import net.minecraft.network.chat.Component;

/** A log in pages, which can show everyone or one player. */
abstract class LogPage<V extends View> extends ViewPage<V> {
	protected static final int GAP = 4;
	private static final int MAX_NAME_LENGTH = 40;

	private final AdminTool tool;
	private final WatchPayload.Kind kind;
	private final ValueField filter;
	private final UiButton newer = new UiButton(Text.tr("ui.audit.newer", "Newer"), () -> this.go(this.page - 1));
	private final UiButton older = new UiButton(Text.tr("ui.audit.older", "Older"), () -> this.go(this.page + 1));
	private final LogList list;
	/** A name or UUID, or empty for everyone. */
	private String player;
	private int page = 1;

	protected LogPage(AdminTool tool, Class<V> type, WatchPayload.Kind kind, String player, Component emptyText) {
		super(tool.displayName(), tool.icon(), type);
		this.tool = tool;
		this.kind = kind;
		this.player = player;
		this.list = this.add(new LogList(emptyText));
		this.filter = this.add(new ValueField(Text.tr("ui.audit.player", "Player"), MAX_NAME_LENGTH, () -> this.player, typed -> {
			this.player = typed.trim();
			this.go(1);
		}));
		this.filter.placeholder(Text.tr("ui.audit.filter", "Type a name and press Enter to only see one player"));
	}

	protected abstract List<View.LogLine> entries(V view);

	protected abstract boolean more(V view);

	/** How much room there is between the filter and the list. */
	protected int headerHeight(int width) {
		return 0;
	}

	protected void arrangeHeader(Area area) {
	}

	protected final String player() {
		return this.player;
	}

	private void go(int page) {
		this.page = page;
		this.newer.active = false;
		this.older.active = false;
		this.watch();
	}

	@Override
	public final boolean visible() {
		return ClientState.has(this.tool.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.newer, this.older);
	}

	@Override
	protected final void watch() {
		Watching.watch(this.kind, this.player, this.page);
	}

	@Override
	protected void show(V view) {
		this.newer.active = this.page > 1;
		this.older.active = this.more(view);
		this.list.show(this.entries(view));
	}

	@Override
	protected final void arrangeBody(Area area) {
		put(this.filter, area.x(), area.y(), area.width(), UiButton.HEIGHT);
		Area rest = area.cutTop(UiButton.HEIGHT + GAP);
		int header = this.headerHeight(rest.width());
		this.arrangeHeader(new Area(rest.x(), rest.y(), rest.width(), header));
		put(this.list, header == 0 ? rest : rest.cutTop(header + GAP));
	}
}
