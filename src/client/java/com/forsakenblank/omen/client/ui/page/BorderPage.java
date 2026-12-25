package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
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
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.rules.BorderStage;
import com.forsakenblank.omen.rules.BorderStageType;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** The world border: its size and middle, and the stages that change it by themselves. */
public final class BorderPage extends ViewPage<View.Border> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(RuleSettings.WORLD));

	public BorderPage() {
		super(AdminTool.BORDER.displayName(), AdminTool.BORDER.icon(), View.Border.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.BORDER.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(RuleSettings.WORLD));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.BORDER, "", 1);
	}

	@Override
	protected void show(View.Border view) {
		boolean running = view.stage() > 0;
		List<AbstractWidget> all = new ArrayList<>();
		Component size = view.movingFor() > 0
			? Text.tr("ui.border.moving", "%s blocks now, %s blocks in %s", view.size(), view.target(), DurationType.secondsLeft(view.movingFor()))
			: Text.tr("ui.border.blocks", "%s blocks from side to side", view.size());
		all.add(new EntryRow(AdminTool.BORDER.icon(), Text.tr("border.size", "Size"), size)
			.on(() -> view.movingFor() > 0)
			.button(new UiButton(Text.tr("ui.change", "Change..."), () -> UiScreen.show(new PairPopup(Text.tr("border.size", "Size"),
				Text.tr("ui.border.size", "New size in blocks"), String.valueOf(view.size()), Text.tr("ui.border.time", "How long it takes, such as 5m. 0s is right away"), "0s",
				(blocks, time) -> Console.run("/omen border size " + BorderStageType.SIZE.parse(blocks) + " " + DurationType.text(BorderStageType.TIME.parse(time))))))));
		all.add(new EntryRow(Items.COMPASS, Text.tr("border.centre", "Middle"), Text.plain(view.x() + " " + view.z()))
			.button(new UiButton(Text.tr("ui.border.here", "Here"), BorderPage::centreHere).hint(Text.tr("ui.border.here.hint", "Put the middle where you are. In the Nether that is the matching place of the Overworld.")))
			.button(new UiButton(Text.tr("ui.change", "Change..."), () -> UiScreen.show(new PairPopup(Text.tr("border.centre", "Middle"),
				Text.plain("X"), String.valueOf(view.x()), Text.plain("Z"), String.valueOf(view.z()),
				(x, z) -> Console.run("/omen border centre " + coordinate(x) + " " + coordinate(z)))))));

		all.add(new Heading(Text.tr("ui.border.stages", "Stages")));
		MutableComponent state = Component.empty();

		if (running) {
			state.append(Text.tr("border.stage", "Stage %s of %s.", view.stage(), view.stages()));

			if (view.untilNext() > 0) {
				state.append(" ").append(Text.tr("border.next", "The next stage starts in %s.", DurationType.secondsLeft(view.untilNext())));
			}
		} else {
			state.append(Text.tr("ui.border.not_running", "They are not running."));
		}

		UiButton start = new UiButton(running ? Text.tr("ui.border.restart", "Start over") : Text.tr("ui.border.start", "Start"), () -> Console.run("/omen border start")).look(UiButton.Look.PRIMARY);
		start.active = !view.planned().isEmpty();
		UiButton stop = new UiButton(Text.tr("ui.border.stop", "Stop"), () -> Console.run("/omen border stop"))
			.look(UiButton.Look.DANGER)
			.hint(Text.tr("ui.border.stop.hint", "Stops the stages, and leaves the border as it is now"));
		stop.active = running || view.movingFor() > 0;
		all.add(new EntryRow(Items.CLOCK, Text.tr("ui.border.schedule", "Schedule"), state).on(() -> running).button(start).button(stop));

		if (view.planned().isEmpty()) {
			all.add(new Label(Text.tr("ui.border.no_stages", "There are no stages yet. Add them in the settings.")).colour(Theme.textMuted()));
		}

		for (int i = 0; i < view.planned().size(); i++) {
			all.add(new Label(describe(i + 1, view.planned().get(i))));
		}

		this.rows.setRows(all);
	}

	private static Component describe(int number, String stage) {
		try {
			BorderStage read = BorderStageType.INSTANCE.parse(stage);
			return Text.tr("ui.border.planned", "%s. Wait %s, then go to %s blocks in %s", number, DurationType.text(read.delay()), read.size(), DurationType.text(read.time()));
		} catch (RefusedException e) {
			return Text.plain(number + ". " + stage);
		}
	}

	private static int coordinate(String typed) throws RefusedException {
		if (!typed.trim().matches("-?\\d{1,8}")) {
			throw new RefusedException(Text.tr("ui.border.wrong_place", "Type whole numbers, such as 0 or -250."));
		}

		return Integer.parseInt(typed.trim());
	}

	private static void centreHere() {
		var player = Minecraft.getInstance().player;

		if (player != null) {
			double scale = player.level().dimensionType().coordinateScale();
			Console.run("/omen border centre " + Math.round(player.getX() * scale) + " " + Math.round(player.getZ() * scale));
		}
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}

	/** Asks for two things at once. */
	private static final class PairPopup extends Popup {
		private static final int WIDTH = 250;
		private static final int MAX_LENGTH = 20;

		private final Form form = this.add(new Form());
		private final TextField first;
		private final TextField second;
		private final Answer onSave;

		@FunctionalInterface
		private interface Answer {
			void accept(String first, String second) throws RefusedException;
		}

		private PairPopup(Component title, Component firstLabel, String firstText, Component secondLabel, String secondText, Answer onSave) {
			super(title, WIDTH);
			this.onSave = onSave;
			this.first = this.form.row(firstLabel, new TextField(firstLabel, MAX_LENGTH));
			this.second = this.form.row(secondLabel, new TextField(secondLabel, MAX_LENGTH));
			this.first.setQuietly(firstText);
			this.second.setQuietly(secondText);
			this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
			this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
		}

		@Override
		protected void confirm() {
			try {
				this.onSave.accept(this.first.getValue(), this.second.getValue());
				this.close();
			} catch (RefusedException e) {
				this.problem(e.reason());
			}
		}

		@Override
		protected void opened() {
			this.focus(this.form, this.first);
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
