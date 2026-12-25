package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.event.Polls;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** Voting, with the results as they come in. Whoever may start polls can do that here too. */
public final class PollsPage extends ViewPage<View.Polls> {
	private static final int FIELDS = 6;

	private final RowList rows = this.add(new RowList(Text.tr("ui.poll.none", "Nothing is being asked right now.")));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(EventSettings.PAGE));
	private final UiButton create = new UiButton(Text.tr("ui.poll.new", "New poll..."), this::askNew).look(UiButton.Look.PRIMARY);

	public PollsPage() {
		super(AdminTool.POLLS.displayName(), AdminTool.POLLS.icon(), View.Polls.class);
	}

	private static boolean isAdmin() {
		return ClientState.has(AdminTool.POLLS.node());
	}

	@Override
	public boolean visible() {
		return isAdmin() || ClientState.access(Features.POLLS.id()) != null;
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings, this.create);
	}

	@Override
	public void refresh() {
		this.settings.visible = isAdmin() && ClientState.has(Nodes.settings(EventSettings.PAGE));
		this.create.visible = isAdmin();
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.POLLS, "", 1);
	}

	@Override
	protected void show(View.Polls view) {
		List<AbstractWidget> all = new ArrayList<>();

		for (View.PollInfo poll : view.polls()) {
			UiButton end = isAdmin() && poll.open()
				? new UiButton(Text.tr("ui.poll.end", "End"), () -> Console.run("/omen poll end " + poll.number())).look(UiButton.Look.DANGER)
				: null;
			all.add(new Heading(Text.plain(poll.question()), end));
			MutableComponent state = Text.tr("poll.votes", "%s votes", poll.total());

			if (!poll.open()) {
				state.append(", ").append(Text.tr("poll.closed", "over"));
			} else if (poll.left() >= 0) {
				state.append(", ").append(Text.tr("ui.time_left", "%s left", DurationType.secondsLeft(poll.left())));
			}

			if (poll.votes().isEmpty()) {
				state.append(", ").append(Text.tr("ui.poll.secret", "the results come at the end"));
			}

			all.add(new Label(state).colour(Theme.textMuted()));
			int most = poll.votes().stream().mapToInt(votes -> votes).max().orElse(0);

			for (int i = 0; i < poll.answers().size(); i++) {
				all.add(answer(poll, i, most));
			}
		}

		this.rows.setRows(all);
	}

	private static EntryRow answer(View.PollInfo poll, int index, int most) {
		int number = index + 1;
		boolean own = poll.own() == number;
		MutableComponent about = Component.empty();

		if (!poll.votes().isEmpty()) {
			int votes = poll.votes().get(index);
			about.append(Text.tr("poll.votes", "%s votes", votes));

			if (poll.total() > 0) {
				about.append(" (" + Math.round(100.0 * votes / poll.total()) + "%)");
			}

			if (!poll.open() && votes == most && most > 0) {
				about.append(", ").append(Text.tr("ui.poll.won", "won"));
			}
		}

		if (own) {
			about.append(about.getSiblings().isEmpty() ? "" : ", ").append(Text.tr("ui.poll.yours", "your vote"));
		}

		EntryRow row = new EntryRow(own ? Items.LIME_DYE : Items.PAPER, Text.plain(poll.answers().get(index)), about).on(() -> own);

		if (poll.open() && poll.mine()) {
			row.button(new UiButton(Text.tr("ui.poll.vote", "Vote"), () -> Console.run("/omen vote " + poll.number() + " " + number)).selected(() -> own));
		}

		return row;
	}

	private void askNew() {
		View.Polls view = this.view();

		if (view == null) {
			return;
		}

		FormPopup popup = new FormPopup(Text.tr("ui.poll.new_title", "New poll"), Text.tr("ui.border.start", "Start"));
		EventFields.Who who = new EventFields.Who(view.groups());
		TextField question = popup.text(Text.tr("ui.poll.question", "Question"), Polls.MOST_LETTERS, "");
		List<TextField> answers = new ArrayList<>();

		for (int i = 1; i <= FIELDS; i++) {
			answers.add(popup.text(Text.tr("ui.poll.answer", "Answer %s", i), Polls.MOST_LETTERS, ""));
		}

		TextField time = popup.text(Text.tr("ui.poll.time", "Time, or nothing to end it yourself"), 20, "1m");
		popup.row(EventFields.Who.label(), who.field());
		popup.onSave(() -> {
			// This sign separates them in the command.
			List<String> given = answers.stream().map(field -> field.getValue().trim().replace('|', '/')).filter(answer -> !answer.isEmpty()).toList();

			if (given.size() < 2) {
				throw new RefusedException(Text.tr("ui.poll.two", "Fill in at least two answers."));
			}

			Console.run("/omen poll start " + who.id() + " " + (time.getValue().isBlank() ? "stay" : EventFields.time(time.getValue())) + " "
				+ EventFields.required(question.getValue()).replace('|', '/') + " | " + String.join(" | ", given));
		});
		UiScreen.show(popup);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
