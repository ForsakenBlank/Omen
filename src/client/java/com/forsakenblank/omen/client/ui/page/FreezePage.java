package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** Who is frozen, and everyone online and every test dummy with a button to freeze them. */
public final class FreezePage extends ViewPage<View.Players> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton other = new UiButton(Text.tr("ui.lockdown.other", "Someone else..."), () ->
		UiScreen.show(new PlayerPopup(Text.tr("ui.freeze.pick", "Freeze who?"), player -> Console.run("/omen freeze " + player))));

	public FreezePage() {
		super(AdminTool.FREEZE.displayName(), AdminTool.FREEZE.icon(), View.Players.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.FREEZE.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.other);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.FROZEN, "", 1);
	}

	@Override
	protected void show(View.Players view) {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.freeze.note", "A frozen player cannot move, break, place, use or hit anything, and cannot run commands. Nothing can hurt them. They can look around and use chat. It stays until you undo it, also when they leave and come back."))
			.colour(Theme.textMuted()));
		all.add(new Heading(Text.tr("freeze.list", "Frozen players")));
		List<View.PlayerInfo> frozen = view.players().stream().filter(player -> player.frozen().isPresent()).toList();

		if (frozen.isEmpty()) {
			all.add(new Label(Text.tr("freeze.nobody", "Nobody is frozen.")).colour(Theme.textMuted()));
		}

		frozen.forEach(player -> all.add(new EntryRow(Picture.ofPlayer(player.id()), Text.plain(player.name()), PageTexts.describeFrozen(player.frozen().orElseThrow()))
			.on(() -> true)
			.button(new UiButton(Text.tr("ui.freeze.off", "Let go"), () -> run(player, " off")))));
		all.add(new Heading(Text.tr("ui.lockdown.online", "Online players")));
		view.players().stream().filter(player -> player.online() && player.frozen().isEmpty()).forEach(player -> {
			UiButton freeze = new UiButton(Text.tr("ui.player.freeze", "Freeze"), () -> run(player, "")).look(UiButton.Look.DANGER);
			freeze.active = !player.owner();
			all.add(new EntryRow(Picture.ofPlayer(player.id()), Text.plain(player.name()), PageTexts.describe(player, List.of())).button(freeze));
		});
		this.rows.setRows(all);
	}

	private static void run(View.PlayerInfo player, String end) {
		Console.run("/omen freeze " + PageTexts.argument(player.id(), player.name()) + end);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
