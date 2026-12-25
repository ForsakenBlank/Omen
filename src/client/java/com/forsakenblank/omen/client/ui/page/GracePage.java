package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.setting.DurationType;

import java.util.List;

import net.minecraft.network.chat.Component;

/** Starts and stops a grace period. */
public final class GracePage extends ViewPage<View.Grace> {
	private static final int MAX_TIME_LENGTH = 20;

	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(RuleSettings.COMBAT));

	public GracePage() {
		super(AdminTool.GRACE.displayName(), AdminTool.GRACE.icon(), View.Grace.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.GRACE.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(RuleSettings.COMBAT));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.GRACE, "", 1);
	}

	@Override
	protected void show(View.Grace view) {
		boolean on = view.left() > 0;
		EntryRow row = new EntryRow(AdminTool.GRACE.icon(), AdminTool.GRACE.displayName(), on
			? Text.tr("grace.left", "The grace period goes on for %s.", DurationType.secondsLeft(view.left()))
			: Text.tr("grace.not_on", "There is no grace period right now."))
			.on(() -> on);

		if (on) {
			row.button(new UiButton(Text.tr("ui.grace.stop", "Stop"), () -> Console.run("/omen grace stop")).look(UiButton.Look.DANGER));
		} else {
			row.button(new UiButton(Text.tr("ui.grace.start", "Start %s", DurationType.text(view.normal())), () -> Console.run("/omen grace start")).look(UiButton.Look.PRIMARY));
		}

		row.button(new UiButton(on ? Text.tr("ui.grace.change", "Change time...") : Text.tr("ui.grace.other", "Other time..."), () -> askTime(view)));
		this.rows.setRows(List.of(row, new Label(Text.tr("ui.grace.note", "Players cannot hurt each other, also not with arrows, pets, crystals or bad potions. Everything else still hurts. Everyone sees a bar with the time that is left.")).colour(Theme.textMuted())));
	}

	private static void askTime(View.Grace view) {
		DurationType type = (DurationType) RuleSettings.GRACE_TIME.type();
		String now = DurationType.text(view.normal());
		UiScreen.show(new TextPopup(AdminTool.GRACE.displayName(), Text.tr("ui.grace.time", "How long"), now, MAX_TIME_LENGTH,
			typed -> Console.run("/omen grace start " + DurationType.text(type.parse(typed)))));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
