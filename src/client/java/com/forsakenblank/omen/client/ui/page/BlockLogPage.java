package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.moderation.blocks.LogQuery;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

import net.minecraft.client.Minecraft;

/** What happened to blocks and chests around the player, and the switch for inspect mode. */
public final class BlockLogPage extends ViewPage<View.BlockLog> {
	private static final int GAP = 4;

	private final LogFilters filters = this.add(new LogFilters(true, () -> this.go(1)));
	private final Label note = this.add(new Label(Text.tr("ui.blocklog.note", "Everything within the radius around you, at any height. Switch on inspect mode and close this to look up single blocks with a click."))
		.colour(Theme.textMuted()));
	private final LogList list = this.add(new LogList(Text.tr("blocklog.nothing", "Nothing was logged here.")));
	private final UiButton inspect = new UiButton(Text.tr("ui.blocklog.inspect", "Inspect mode"), () -> Console.run("/omen inspect"))
		.selected(() -> this.view() != null && this.view().inspecting())
		.hint(Text.tr("ui.blocklog.inspect.hint", "Click on a block to see its history. Sneak and click for the free place in front of it."));
	private final UiButton reload = new UiButton(Text.tr("ui.audit.reload", "Reload"), () -> this.go(1));
	private final UiButton newer = new UiButton(Text.tr("ui.audit.newer", "Newer"), () -> this.go(this.page - 1));
	private final UiButton older = new UiButton(Text.tr("ui.audit.older", "Older"), () -> this.go(this.page + 1));
	private int page = 1;

	public BlockLogPage() {
		super(AdminTool.BLOCK_LOG.displayName(), AdminTool.BLOCK_LOG.icon(), View.BlockLog.class);
	}

	private void go(int page) {
		this.page = page;
		this.newer.active = false;
		this.older.active = false;
		this.watch();
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.BLOCK_LOG.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.inspect, this.reload, this.newer, this.older);
	}

	@Override
	protected void watch() {
		var player = Minecraft.getInstance().player;

		if (player != null) {
			Watching.watch(WatchPayload.Kind.BLOCK_LOG,
				new LogQuery(player.level().dimension(), player.blockPosition(), this.filters.radius(), this.filters.player(), this.filters.time()).write(), this.page);
		}
	}

	@Override
	protected void show(View.BlockLog view) {
		this.newer.active = this.page > 1;
		this.older.active = view.more();
		this.list.show(view.entries());
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.filters, area.x(), area.y(), area.width(), UiButton.HEIGHT);
		Area rest = area.cutTop(UiButton.HEIGHT + GAP);
		int height = this.note.heightFor(rest.width());
		put(this.note, rest.x(), rest.y(), rest.width(), height);
		put(this.list, rest.cutTop(height + GAP));
	}
}
