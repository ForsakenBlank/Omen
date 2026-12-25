package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.moderation.blocks.LogQuery;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Counts what a player changed around here, rolls it back after a yes, and undoes rollbacks. */
public final class RollbackPage extends ViewPage<View.Rollbacks> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton start = new UiButton(Text.tr("ui.rollback.new", "New rollback..."), () -> UiScreen.show(new CountPopup())).look(UiButton.Look.PRIMARY);

	public RollbackPage() {
		super(AdminTool.ROLLBACK.displayName(), AdminTool.ROLLBACK.icon(), View.Rollbacks.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ROLLBACK.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.start);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ROLLBACKS, "", 1);
	}

	@Override
	protected void show(View.Rollbacks view) {
		boolean busy = view.progress() >= 0;
		this.start.active = !busy;
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.rollback.note", "Puts back what one player broke, placed, took and put in around you. First it only counts, and you decide after that. What others changed after it stays. Each rollback can be undone once."))
			.colour(Theme.textMuted()));

		if (busy) {
			all.add(new EntryRow(AdminTool.ROLLBACK.icon(), view.undoing() ? Text.tr("ui.rollback.undoing", "Undoing a rollback") : Text.tr("ui.rollback.running", "Rolling back"),
				Text.tr("ui.rollback.progress", "%s%% done", view.progress())).on(() -> true));
		}

		if (!view.waiting().isEmpty()) {
			all.add(new Heading(Text.tr("ui.rollback.waiting", "Waiting for you")));
			view.waiting().forEach(line -> all.add(new Label(line)));
			UiButton yes = new UiButton(Text.tr("ui.rollback.do", "Roll back"), () -> Console.run("/omen rollback confirm")).look(UiButton.Look.DANGER);
			yes.active = !busy;
			all.add(new EntryRow(AdminTool.ROLLBACK.icon(), Text.tr("ui.rollback.ask", "Undo all of this?"), Text.tr("ui.rollback.ask.under", "Nothing changed yet."))
				.button(yes)
				.button(new UiButton(Text.tr("ui.cancel", "Cancel"), () -> Console.run("/omen rollback cancel"))));
		}

		all.add(new Heading(Text.tr("rollback.list", "Rollbacks")));

		if (view.past().isEmpty()) {
			all.add(new Label(Text.tr("ui.rollback.none", "There was no rollback yet.")).colour(Theme.textMuted()));
		}

		view.past().forEach(past -> all.add(row(past, busy)));
		this.rows.setRows(all);
	}

	private static EntryRow row(View.PastRollback past, boolean busy) {
		EntryRow row = new EntryRow(past.undone() ? Items.GRAY_DYE : Items.LIME_DYE,
			Text.tr("ui.rollback.entry", "%s: %s blocks and %s items", past.target(), past.blocks(), past.items()),
			Text.tr("ui.rollback.entry.under", "%s by %s, around %s", Times.date(past.time()), past.by(), past.place()));

		if (past.undone()) {
			return row.state(() -> Text.tr("ui.rollback.undone", "Undone. %s", Times.date(past.time())));
		}

		UiButton undo = new UiButton(Text.tr("ui.lives.undo", "Undo"), () -> Actions.confirm(
			Text.tr("ui.lives.undo", "Undo"),
			Text.tr("ui.rollback.ask_undo", "Bring back everything that this rollback changed? This works only once. Places that changed since then stay as they are."),
			Text.tr("ui.lives.undo", "Undo"),
			() -> Console.run("/omen rollback undo " + past.id())));
		undo.active = !busy;
		return row.button(undo);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}

	/** Asks whose changes, how far around and how long ago. */
	private static final class CountPopup extends Popup {
		private static final int WIDTH = 260;
		private static final int MAX_LENGTH = 40;
		private static final WholeType RADIUS = new WholeType(0, ModerationSettings.WIDEST);

		private final Form form = this.add(new Form());
		private final TextField player;
		private final TextField radius;
		private final TextField time;

		private CountPopup() {
			super(AdminTool.ROLLBACK.displayName(), WIDTH);
			Component who = Text.tr("ui.audit.player", "Player");
			this.player = this.form.row(who, new TextField(who, MAX_LENGTH));
			Component far = Text.tr("ui.rollback.radius", "Blocks around you");
			this.radius = this.form.row(far, new TextField(far, 4));
			this.radius.setQuietly("20");
			Component back = Text.tr("ui.rollback.time", "How far back");
			this.time = this.form.row(back, new TextField(back, MAX_LENGTH));
			this.time.setQuietly("1h");
			this.form.wide(new Label(Text.tr("ui.rollback.count.note", "Counts the changes first. Every height is included.")).colour(Theme.textMuted()));
			this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
			this.button(new UiButton(Text.tr("ui.rollback.count", "Count"), this::confirm).look(UiButton.Look.PRIMARY));
		}

		@Override
		protected void confirm() {
			try {
				String name = this.player.getValue().trim();

				if (name.isEmpty() || name.contains(" ")) {
					throw new RefusedException(Text.tr("ui.player.none", "Pick a player or type a name."));
				}

				String command = "/omen rollback count " + name + " " + RADIUS.parse(this.radius.getValue()) + " " + DurationType.text(LogQuery.TIME.parse(this.time.getValue()));
				this.close();
				Console.run(command);
			} catch (RefusedException e) {
				this.problem(e.reason());
			}
		}

		@Override
		protected void opened() {
			this.focus(this.form, this.player);
		}

		@Override
		protected int contentHeight(int width) {
			return this.form.heightFor(width);
		}

		@Override
		protected void arrangeContent(Area area) {
			Group.put(this.form, area);
		}
	}
}
