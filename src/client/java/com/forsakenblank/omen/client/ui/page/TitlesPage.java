package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PickPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.Announcer;
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Titles, boss bars, countdowns and sounds, and what of it runs right now. */
public final class TitlesPage extends ViewPage<View.Shows> {
	private static final int TIME_LENGTH = 20;

	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(EventSettings.PAGE));

	public TitlesPage() {
		super(AdminTool.TITLES.displayName(), AdminTool.TITLES.icon(), View.Shows.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.TITLES.node());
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
		Watching.watch(WatchPayload.Kind.SHOWS, "", 1);
	}

	@Override
	protected void show(View.Shows view) {
		List<View.GroupInfo> groups = view.groups();
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new EntryRow(Items.OAK_SIGN, Text.tr("ui.show.title", "Title"), Text.tr("ui.show.title.description", "Big text in the middle of the screen."))
			.button(new UiButton(Text.tr("ui.show.send", "Send..."), () -> askTitle(groups))));
		all.add(new EntryRow(Items.CLOCK, Text.tr("ui.show.countdown", "Countdown"), Text.tr("ui.show.countdown.description", "Counts down at the top of the screen, with big numbers for the last seconds."))
			.button(new UiButton(Text.tr("ui.show.start", "Start..."), () -> askCountdown(groups))));
		all.add(new EntryRow(Items.DRAGON_HEAD, Text.tr("ui.show.bar", "Boss bar"), Text.tr("ui.show.bar.description", "A text at the top of the screen that stays."))
			.button(new UiButton(Text.tr("ui.show.start", "Start..."), () -> askBar(groups))));
		all.add(new EntryRow(Items.NOTE_BLOCK, Text.tr("ui.show.sound", "Sound"), Text.tr("ui.show.sound.description", "Any sound of Minecraft."))
			.button(new UiButton(Text.tr("ui.show.play", "Play..."), () -> askSound(groups))));

		UiButton stopAll = new UiButton(Text.tr("ui.show.stop_all", "Stop all"), () -> Console.run("/omen show stop")).look(UiButton.Look.DANGER);
		stopAll.active = !view.shows().isEmpty();
		all.add(new Heading(Text.tr("ui.show.running", "Running now"), stopAll));

		if (view.shows().isEmpty()) {
			all.add(new Label(Text.tr("show.none", "No boss bar or countdown is running.")).colour(Theme.textMuted()));
		}

		for (View.ShowInfo show : view.shows()) {
			Component about = show.left() < 0 ? show.audience() : Component.empty().append(show.audience()).append(", ").append(Text.tr("ui.time_left", "%s left", DurationType.secondsLeft(show.left())));
			all.add(new EntryRow(show.countdown() ? Items.CLOCK : Items.DRAGON_HEAD, show.text().isEmpty() ? Text.tr("ui.show.countdown", "Countdown") : Text.plain(show.text()), about)
				.button(new UiButton(Text.tr("ui.border.stop", "Stop"), () -> Console.run("/omen show stop " + show.number()))));
		}

		this.rows.setRows(all);
	}

	private static void askTitle(List<View.GroupInfo> groups) {
		FormPopup popup = new FormPopup(Text.tr("ui.show.title", "Title"), Text.tr("ui.show.send_now", "Send"));
		EventFields.Who who = new EventFields.Who(groups);
		TextField title = popup.text(Text.tr("ui.show.big", "Big text"), Announcer.MOST_LETTERS, "");
		TextField under = popup.text(Text.tr("ui.show.under", "Text under it"), Announcer.MOST_LETTERS, "");
		popup.row(EventFields.Who.label(), who.field());
		// This sign separates the two texts in the command.
		popup.onSave(() -> Console.run("/omen show title " + who.id() + " " + EventFields.required(title.getValue()).replace('|', '/')
			+ (under.getValue().isBlank() ? "" : " | " + under.getValue().trim())));
		UiScreen.show(popup);
	}

	private static void askCountdown(List<View.GroupInfo> groups) {
		FormPopup popup = new FormPopup(Text.tr("ui.show.countdown", "Countdown"), Text.tr("ui.border.start", "Start"));
		EventFields.Who who = new EventFields.Who(groups);
		TextField time = popup.text(Text.tr("ui.temp.time", "Time"), TIME_LENGTH, "10s");
		TextField text = popup.text(Text.tr("ui.show.what_for", "What it counts to"), Announcer.MOST_LETTERS, "");
		popup.row(EventFields.Who.label(), who.field());
		popup.onSave(() -> Console.run(("/omen show countdown " + who.id() + " " + EventFields.time(time.getValue()) + " " + text.getValue()).trim()));
		UiScreen.show(popup);
	}

	private static void askBar(List<View.GroupInfo> groups) {
		FormPopup popup = new FormPopup(Text.tr("ui.show.bar", "Boss bar"), Text.tr("ui.border.start", "Start"));
		EventFields.Who who = new EventFields.Who(groups);
		TextField text = popup.text(Text.tr("ui.show.text", "Text"), Announcer.MOST_LETTERS, "");
		TextField time = popup.text(Text.tr("ui.show.bar_time", "Time, or nothing to keep it"), TIME_LENGTH, "");
		popup.row(EventFields.Who.label(), who.field());
		popup.onSave(() -> Console.run("/omen show bar " + who.id() + " " + (time.getValue().isBlank() ? "stay" : EventFields.time(time.getValue())) + " " + EventFields.required(text.getValue())));
		UiScreen.show(popup);
	}

	private static void askSound(List<View.GroupInfo> groups) {
		List<PickPopup.Choice<String>> sounds = BuiltInRegistries.SOUND_EVENT.keySet().stream().sorted()
			.map(id -> PickPopup.Choice.of(id.toString(), Text.plain(id.getPath()), "", Picture.of(Items.NOTE_BLOCK))).toList();
		UiScreen.show(new PickPopup<>(Text.tr("ui.show.which_sound", "Which sound?"), false, sounds, sound -> {
			FormPopup popup = new FormPopup(Text.plain(sound), Text.tr("ui.show.play_now", "Play"));
			EventFields.Who who = new EventFields.Who(groups);
			popup.row(EventFields.Who.label(), who.field());
			popup.onSave(() -> Console.run("/omen show sound " + who.id() + " " + sound));
			UiScreen.show(popup);
		}));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
