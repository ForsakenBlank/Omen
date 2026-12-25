package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Every snapshot of what players had, and giving it back. */
public final class SnapshotsPage extends ViewPage<View.Snapshots> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton take = new UiButton(Text.tr("ui.snapshot.take", "Save players..."), this::askTake).look(UiButton.Look.PRIMARY);

	public SnapshotsPage() {
		super(AdminTool.SNAPSHOTS.displayName(), AdminTool.SNAPSHOTS.icon(), View.Snapshots.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.SNAPSHOTS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.take);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.SNAPSHOTS, "", 1);
	}

	private void askTake() {
		View.Snapshots view = this.view();

		if (view == null) {
			return;
		}

		FormPopup popup = new FormPopup(Text.tr("ui.snapshot.new", "New snapshot"), Text.tr("ui.save", "Save"));
		EventFields.Who who = new EventFields.Who(view.groups());
		TextField name = popup.text(Text.tr("ui.name", "Name"), Names.MAX_LENGTH, "");
		popup.row(EventFields.Who.label(), who.field());
		popup.note(Text.tr("ui.snapshot.note", "Saves inventory, health, hunger, XP, effects and place. Nobody loses anything by this."));
		popup.onSave(() -> Console.run(("/omen snapshot save " + who.id() + " " + (name.getValue().isBlank() ? "" : Names.check(name.getValue()))).trim()));
		UiScreen.show(popup);
	}

	@Override
	protected void show(View.Snapshots view) {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.snapshot.about", "Giving back replaces everything a player carries then. It works once for each player. Who is not here gets it when they join.")).colour(Theme.textMuted()));

		if (view.snapshots().isEmpty()) {
			all.add(new Label(Text.tr("ui.snapshot.none", "There are no snapshots yet.")).colour(Theme.textMuted()));
		}

		for (View.SnapshotInfo snapshot : view.snapshots()) {
			boolean open = snapshot.given() < snapshot.players();
			MutableComponent about = Text.tr("ui.snapshot.entry", "%s of %s have their things back. By %s, %s", snapshot.given(), snapshot.players(), snapshot.by(), Times.date(snapshot.time()));

			if (snapshot.waiting() > 0) {
				about = Component.empty().append(Text.tr("ui.snapshot.waiting", "%s still have to join. ", snapshot.waiting())).append(about);
			}

			// The menu opens under the button, which needs the button before it exists.
			UiButton[] give = new UiButton[1];
			give[0] = new UiButton(Text.tr("ui.snapshot.give", "Give back..."), () -> openGive(give[0], snapshot));
			give[0].active = open;
			all.add(new EntryRow(AdminTool.SNAPSHOTS.icon(), Text.plain(snapshot.name()), about)
				.on(() -> open)
				.button(give[0])
				.button(new UiButton(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(Text.tr("ui.delete", "Delete"), open
					? Text.tr("ui.snapshot.ask_delete_open", "%s players did not get their things back from %s. Delete it anyway? They are gone for good then.", snapshot.players() - snapshot.given(), snapshot.name())
					: Text.tr("ui.snapshot.ask_delete", "Delete the snapshot %s? Everyone got their things back.", snapshot.name()),
					Text.tr("ui.delete", "Delete"), () -> Console.run("/omen snapshot delete " + snapshot.id() + " confirm"))).look(UiButton.Look.DANGER)));
		}

		this.rows.setRows(all);
	}

	private static void openGive(UiButton under, View.SnapshotInfo snapshot) {
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.of(Text.tr("ui.snapshot.everyone", "Everyone in it"), () -> Actions.confirm(Text.tr("ui.snapshot.give", "Give back..."),
			Text.tr("ui.snapshot.ask_give", "Put everyone in %s back to how they were? What they carry now is replaced and gone.", snapshot.name()),
			Text.tr("ui.snapshot.give_now", "Give back"), () -> Console.run("/omen snapshot restore " + snapshot.id()))));
		items.add(MenuItem.of(Text.tr("ui.loadout.player", "A player..."), () -> UiScreen.show(new PlayerPopup(Text.tr("ui.loadout.pick_player", "Which player?"),
			player -> Console.run("/omen snapshot restore " + snapshot.id() + " " + player)))));

		if (snapshot.waiting() > 0) {
			items.add(MenuItem.of(Text.tr("ui.snapshot.stop_waiting", "Do not wait for who is missing"), () -> Console.run("/omen snapshot cancel " + snapshot.id())));
		}

		Menu.openUnder(items, new Area(under.getX(), under.getY(), under.getWidth(), under.getHeight()));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
