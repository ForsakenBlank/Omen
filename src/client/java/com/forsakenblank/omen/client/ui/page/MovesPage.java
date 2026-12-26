package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.ShareFolder;
import com.forsakenblank.omen.moves.MoveSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** NUL-17: every move that null members learned, and recording new ones. */
public final class MovesPage extends ViewPage<View.Moves> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton record = new UiButton(Text.tr("ui.move.record", "Record"), this::record)
		.look(UiButton.Look.PRIMARY)
		.hint(Text.tr("ui.move.record.hint", "Closes this and records what you do against whoever you look at, or against the closest test dummy or bot"));
	private final UiButton importButton = new UiButton(Text.tr("ui.preset.import", "Import"), () ->
		UiScreen.show(new ImportPopup(ShareFolder.MOVES, Text.tr("ui.move.import_title", "Import a move from config/omen/moves"))))
		.hint(Text.tr("ui.move.import.hint", "Make a move of a file on your computer"));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openSetting(NullSettings.USE_MOVES))
		.hint(Text.tr("ui.move.settings.hint", "The switch for all moves, and how long a recording can be"));
	/** The game goes on as soon as the server says that the recording started. */
	private boolean starts;

	public MovesPage() {
		super(AdminTool.MOVES.displayName(), AdminTool.MOVES.icon(), View.Moves.class);
	}

	static void run(String what) {
		Console.run("/omen moves " + what);
	}

	private void record() {
		this.starts = true;
		run("record");
	}

	private void askName() {
		UiScreen.show(TextPopup.name(Text.tr("ui.move.new", "Name of the new move"), "", name -> run("stop " + name)));
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.MOVES.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings, this.importButton, this.record);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(NullSettings.PAGE));
	}

	@Override
	public void opened() {
		this.starts = false;
		super.opened();
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.MOVES, "", 1);
	}

	@Override
	protected void show(View.Moves view) {
		if (this.starts && view.recording().isPresent()) {
			this.starts = false;
			Minecraft.getInstance().setScreen(null);
			return;
		}

		this.record.active = view.recording().isEmpty();
		List<AbstractWidget> all = new ArrayList<>();

		if (!view.available()) {
			all.add(new Label(Text.tr("bot.missing", "Bots do not work, because Carpet could not be loaded. The server log has the details.")).colour(Theme.bad()));
		}

		if (!view.inUse()) {
			all.add(new Label(Text.tr("ui.move.all_off", "Null members use none of these right now, because the switch for all moves is off. It is under Settings.")).colour(Theme.bad()));
		}

		view.recording().ifPresent(recording -> all.add(new EntryRow(Items.REDSTONE_TORCH, recording, Text.tr("ui.move.recording_hint", "Close this and show the move. Time without doing anything is left out"))
			.on(() -> true)
			.button(new UiButton(Text.tr("ui.move.throw_away", "Throw away"), () -> run("cancel")).look(UiButton.Look.DANGER))
			.button(new UiButton(Text.tr("ui.move.save", "Stop and save..."), this::askName).look(UiButton.Look.PRIMARY))));

		all.add(new Label(Text.tr("ui.move.note", "Press Record next to a test dummy, show what the null members should do, and come back here to save it. The command /omen moves record starts and stops it too, so you can put it on a key.")).colour(Theme.textMuted()));

		if (!view.moves().isEmpty()) {
			all.add(new Heading(Text.tr("ui.move.all", "Moves")));
			view.moves().forEach(move -> all.add(this.row(move)));
		}

		this.rows.setRows(all);
	}

	/** If a switch of a move is on, from what the server sent. */
	static boolean isOn(View.MoveInfo move) {
		return Boolean.parseBoolean(move.values().getOrDefault(MoveSettings.ON.key(), "false"));
	}

	private EntryRow row(View.MoveInfo move) {
		boolean on = isOn(move);
		Component name = Text.plain(move.name());
		// The menu opens under the button, which only has a place later.
		UiButton[] more = new UiButton[1];
		more[0] = new UiButton(Text.tr("ui.preset.more", "More"), () -> Menu.openUnder(menu(move), new Area(more[0].getX(), more[0].getY(), more[0].getWidth(), more[0].getHeight())));
		return new EntryRow(move.icon(), name, move.about())
			.on(() -> on)
			.button(new Toggle(name, () -> on, wanted -> run((wanted ? "on " : "off ") + move.id())), Toggle.WIDTH)
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new MovePage(move.id()))))
			.button(more[0]);
	}

	private static List<MenuItem> menu(View.MoveInfo move) {
		return List.of(
			MenuItem.of(Text.tr("ui.move.try", "Try on a test dummy"), () -> tryOut(move.id())),
			MenuItem.of(Text.tr("ui.rename", "Rename"), () -> askRename(move)),
			MenuItem.of(Text.tr("ui.move.copy", "Copy"), () -> askCopy(move)),
			MenuItem.of(Text.tr("ui.preset.export", "Export to a file"), () -> FileTransfer.export(ShareFolder.MOVES, move.id())),
			MenuItem.of(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(
				Text.tr("ui.move.delete", "Delete move"),
				Text.tr("ui.move.ask_delete", "Delete the move %s? Null members forget it, and it cannot be brought back.", move.name()),
				Text.tr("ui.delete", "Delete"),
				() -> run("delete " + move.id()))));
	}

	static void tryOut(String id) {
		run("try " + id);
	}

	static void askRename(View.MoveInfo move) {
		UiScreen.show(TextPopup.name(Text.tr("ui.rename", "Rename"), move.name(), name -> run("rename " + move.id() + " " + name)));
	}

	static void askCopy(View.MoveInfo move) {
		UiScreen.show(TextPopup.name(Text.tr("ui.move.copy", "Copy"), move.name(), name -> run("copy " + move.id() + " " + name)));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
