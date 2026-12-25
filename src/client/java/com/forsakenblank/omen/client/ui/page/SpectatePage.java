package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.spectate.SpectateActionType;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import org.jspecify.annotations.Nullable;

/** Everyone who can be watched, with buttons to go through them. */
final class SpectatePage extends ViewPage<View.Watchable> {
	private final RowList rows = this.add(new RowList(Text.tr("spectate.nobody_here", "There is nobody you can watch right now.")));
	private final UiButton previous = new UiButton(Text.tr("ui.spectate.previous", "Previous"), () -> run(SpectateActionType.PREVIOUS));
	private final UiButton next = new UiButton(Text.tr("ui.spectate.next", "Next"), () -> run(SpectateActionType.NEXT));
	private final UiButton stop = new UiButton(Text.tr("ui.spectate.stop", "Stop"), () -> run(SpectateActionType.STOP))
		.hint(Text.tr("ui.spectate.stop.hint", "Puts you back exactly as you were. Sneaking does the same."));

	/** Who the player wants to see. The screen closes once that works, so that a refusal can still be read. */
	private @Nullable String wanted;

	SpectatePage() {
		super(Features.SPECTATE.name(), Features.SPECTATE.icon(), View.Watchable.class);
	}

	private static void run(String action) {
		Actions.use(Features.SPECTATE, 0, action);
	}

	/** Goes on to watch this player right away. */
	static SpectatePage of(String name) {
		SpectatePage page = new SpectatePage();
		page.wanted = name;
		return page;
	}

	private void watch(String name) {
		this.wanted = name;
		run(SpectateActionType.watch(name));
	}

	@Override
	public void opened() {
		super.opened();

		if (this.wanted != null) {
			run(SpectateActionType.watch(this.wanted));
		}
	}

	@Override
	public boolean visible() {
		return ClientState.access(Features.SPECTATE.id()) != null;
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.previous, this.next, this.stop);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.WATCHABLE, "", 1);
	}

	@Override
	protected void show(View.Watchable view) {
		this.previous.active = !view.players().isEmpty();
		this.next.active = !view.players().isEmpty();
		this.stop.active = view.watching();
		this.rows.setRows(view.players().stream().map(this::row).toList());

		if (view.players().stream().anyMatch(player -> player.watched() && player.name().equals(this.wanted))) {
			Minecraft.getInstance().setScreen(null);
		}
	}

	private EntryRow row(View.WatchInfo player) {
		MutableComponent about = Component.literal(player.world());

		if (player.lives() >= 0) {
			about.append(", ").append(Text.tr("ui.player.lives", "Lives left: %s", player.lives()));
		}

		return new EntryRow(Picture.ofPlayer(player.look()), Text.plain(player.name()), about)
			.on(player::watched)
			.button(new UiButton(Text.tr("ui.spectate.watch", "Watch"), () -> this.watch(player.name())).look(UiButton.Look.PRIMARY));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
