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

/** Who is locked down, and everyone online with a button to do it at once. */
public final class LockdownPage extends ViewPage<View.Players> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton other = new UiButton(Text.tr("ui.lockdown.other", "Someone else..."), () ->
		UiScreen.show(new PlayerPopup(Text.tr("ui.lockdown.pick", "Lock down who?"), player -> Console.run("/omen lockdown " + player))));

	public LockdownPage() {
		super(AdminTool.LOCKDOWN.displayName(), AdminTool.LOCKDOWN.icon(), View.Players.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.LOCKDOWN.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.other);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.LOCKDOWN, "", 1);
	}

	@Override
	protected void show(View.Players view) {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.lockdown.note", "A locked down player cannot use anything in Omen, and everything they have on is turned off. It stays until you remove it, also when they leave and come back."))
			.colour(Theme.textMuted()));
		all.add(new Heading(Text.tr("lockdown.list", "Locked down players")));
		List<View.PlayerInfo> locked = view.players().stream().filter(player -> player.lock().isPresent()).toList();

		if (locked.isEmpty()) {
			all.add(new Label(Text.tr("lockdown.nobody", "Nobody is locked down.")).colour(Theme.textMuted()));
		}

		locked.forEach(player -> all.add(new EntryRow(Picture.ofPlayer(player.id()), Text.plain(player.name()), PageTexts.describe(player.lock().orElseThrow()))
			.button(new UiButton(Text.tr("ui.lockdown.remove", "Set free"), () -> run(player, " off")))));
		all.add(new Heading(Text.tr("ui.lockdown.online", "Online players")));
		view.players().stream().filter(player -> player.online() && player.lock().isEmpty()).forEach(player -> {
			UiButton lock = new UiButton(Text.tr("ui.lockdown.lock", "Lock down"), () -> run(player, "")).look(UiButton.Look.DANGER);
			lock.active = !player.owner();
			all.add(new EntryRow(Picture.ofPlayer(player.id()), Text.plain(player.name()), PageTexts.describe(player, List.of())).button(lock));
		});
		this.rows.setRows(all);
	}

	private static void run(View.PlayerInfo player, String end) {
		Console.run("/omen lockdown " + PageTexts.argument(player.id(), player.name()) + end);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
