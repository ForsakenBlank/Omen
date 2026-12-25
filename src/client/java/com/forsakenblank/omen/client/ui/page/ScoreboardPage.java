package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.EventBoard;
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** The sidebar with its points, and the timer. */
public final class ScoreboardPage extends ViewPage<View.Board> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(EventSettings.PAGE));

	public ScoreboardPage() {
		super(AdminTool.SCOREBOARD.displayName(), AdminTool.SCOREBOARD.icon(), View.Board.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.SCOREBOARD.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(EventSettings.PAGE));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.SCOREBOARD, "", 1);
	}

	@Override
	protected void show(View.Board view) {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new EntryRow(Items.OAK_SIGN, Text.tr("ui.board.sidebar", "Sidebar"), Text.tr("ui.board.sidebar.description", "Shows the list and the timer at the right side of the screen of everyone."))
			.on(view::on)
			.button(new Toggle(Text.tr("ui.board.sidebar", "Sidebar"), view::on, on -> Console.run("/omen score " + (on ? "on" : "off"))), Toggle.WIDTH));
		all.add(timer(view));

		UiButton reset = new UiButton(Text.tr("ui.board.reset", "Start over"), () -> Actions.confirm(Text.tr("ui.board.reset", "Start over"),
			Text.tr("ui.board.ask_reset", "Set the points of everyone back to 0?"), Text.tr("ui.board.reset", "Start over"), () -> Console.run("/omen score reset"))).look(UiButton.Look.DANGER);
		reset.active = !view.places().isEmpty();
		all.add(new Heading(view.teams() ? AdminTool.TEAMS.displayName() : Text.tr("ui.team.players", "Players"), reset));

		if (view.places().isEmpty()) {
			all.add(new Label(view.teams() ? Text.tr("ui.board.no_teams", "There are no teams.") : Text.tr("ui.board.empty", "Players are added while the sidebar is on.")).colour(Theme.textMuted()));
		}

		for (int i = 0; i < view.places().size(); i++) {
			all.add(row(view, view.places().get(i), i + 1));
		}

		this.rows.setRows(all);
	}

	private static EntryRow timer(View.Board view) {
		boolean runs = view.timeLeft() > 0;
		EntryRow row = new EntryRow(Items.CLOCK, Text.tr("ui.board.timer", "Timer"), !runs ? Text.tr("timer.nothing", "There is no timer.")
			: view.paused() ? Text.tr("timer.paused", "The timer is paused at %s.", EventBoard.clock(view.timeLeft()))
			: Text.tr("timer.left", "The timer ends in %s.", EventBoard.clock(view.timeLeft()))).on(() -> runs && !view.paused());

		if (runs) {
			row.button(new UiButton(Text.tr("ui.board.more_time", "+1m"), () -> Console.run("/omen timer add 1m")));
			row.button(new UiButton(view.paused() ? Text.tr("ui.board.resume", "Go on") : Text.tr("ui.board.pause", "Pause"), () -> Console.run("/omen timer " + (view.paused() ? "resume" : "pause"))));
			row.button(new UiButton(Text.tr("ui.border.stop", "Stop"), () -> Console.run("/omen timer stop")).look(UiButton.Look.DANGER));
		} else {
			row.button(new UiButton(Text.tr("ui.show.start", "Start..."), () -> UiScreen.show(new TextPopup(Text.tr("ui.board.timer", "Timer"), Text.tr("ui.temp.time", "Time"), "10m", 20,
				typed -> Console.run("/omen timer start " + EventFields.time(typed))))));
		}

		return row;
	}

	private static EntryRow row(View.Board view, View.PlaceInfo place, int number) {
		MutableComponent about = Component.empty().append(Text.tr("board.entry", "%s points", place.points()));

		if (place.lives() >= 0) {
			about.append(", ").append(Text.tr("ui.player.lives", "Lives left: %s", place.lives()));
		}

		if (place.out()) {
			about.append(", ").append(Text.tr("ui.board.out", "out"));
		}

		String who = view.teams() ? "team." + place.id() : PageTexts.argument(UUID.fromString(place.id()), place.name());
		Picture picture = view.teams() ? Picture.of(Items.WHITE_BANNER) : Picture.ofPlayer(UUID.fromString(place.id()));
		EntryRow row = new EntryRow(picture, Component.literal(EventBoard.ordinal(number) + " " + place.name()), about)
			.button(new UiButton(Text.plain("-1"), () -> Console.run("/omen score take " + who + " 1")))
			.button(new UiButton(Text.plain("+1"), () -> Console.run("/omen score add " + who + " 1")))
			.button(new UiButton(Text.tr("ui.player.set_lives", "Set"), () -> UiScreen.show(new TextPopup(Text.plain(place.name()),
				Text.tr("ui.player.set_lives.label", "Number"), view.teams() ? "0" : String.valueOf(place.points()), 8, typed -> {
					if (!typed.trim().matches("-?\\d{1,7}")) {
						throw new RefusedException(Text.tr("ui.player.set_lives.wrong", "That is not a number."));
					}

					Console.run("/omen score set " + who + " " + typed.trim());
				}))).hint(view.teams() ? Text.tr("ui.board.set_team.hint", "The points of the team itself. Those of its players come on top.") : Text.tr("ui.board.set.hint", "Set the points")));

		if (!view.teams()) {
			row.button(new UiButton(place.out() ? Text.tr("ui.board.back_in", "In") : Text.tr("ui.board.set_out", "Out"), () -> Console.run("/omen score " + (place.out() ? "in " : "out ") + who))
				.hint(Text.tr("ui.board.out.hint", "Whoever is out turns grey and keeps their place")));
		}

		return row;
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
