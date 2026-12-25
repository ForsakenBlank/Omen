package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.replay.ReplayActionType;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

import net.minecraft.client.Minecraft;

/** The deaths that can be watched again: the player's own, and those of everyone for admins. */
public final class ReplaysPage extends ViewPage<View.Replays> {
	private final RowList rows = this.add(new RowList(Text.tr("replay.empty", "There are no deaths to watch yet.")));
	private final UiButton stop = new UiButton(Text.tr("ui.spectate.stop", "Stop"), () -> Actions.use(Features.DEATH_REPLAY, 0, ReplayActionType.STOP))
		.hint(Text.tr("ui.spectate.stop.hint", "Puts you back exactly as you were. Sneaking does the same."));

	private boolean wanted;

	public ReplaysPage() {
		super(Features.DEATH_REPLAY.name(), Features.DEATH_REPLAY.icon(), View.Replays.class);
	}

	@Override
	public boolean visible() {
		return ClientState.access(Features.DEATH_REPLAY.id()) != null || ClientState.has(AdminTool.REPLAY.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.stop);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.REPLAYS, "", 1);
	}

	@Override
	protected void show(View.Replays view) {
		this.rows.setRows(view.replays().stream()
			.map(replay -> new EntryRow(Picture.ofPlayer(replay.player()), Text.plain(replay.name()), Text.plain(Times.date(replay.time()) + ", " + replay.world()))
				.button(new UiButton(Text.tr("ui.spectate.watch", "Watch"), () -> {
					this.wanted = true;
					Actions.use(Features.DEATH_REPLAY, 0, ReplayActionType.watch(replay.name()));
				}).look(UiButton.Look.PRIMARY)))
			.toList());
		this.stop.active = view.watching();

		// Only once it works, so that a refusal can still be read.
		if (this.wanted && view.watching()) {
			Minecraft.getInstance().setScreen(null);
		}
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
