package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Everything that was done about a player, or about everyone, with buttons for more. */
public final class PunishmentsPage extends LogPage<View.Punishments> {
	private final Label now = this.add(new Label(Component.empty()).colour(Theme.bad()));
	private final UiButton punish = new UiButton(Text.tr("ui.punish.open", "Punish..."), () -> UiScreen.show(new PunishPopup(PunishPopup.Kind.WARN, this.player())))
		.look(UiButton.Look.DANGER);
	private final UiButton unmute = new UiButton(Text.tr("ui.punish.unmute", "Unmute"), () -> Console.run("/omen unmute " + this.player()));
	private final UiButton unban = new UiButton(Text.tr("ui.punish.unban", "Unban"), () -> Console.run("/omen unban " + this.player()));

	/** @param player a name or UUID, or empty for everyone */
	public PunishmentsPage(String player) {
		super(AdminTool.PUNISH, View.Punishments.class, WatchPayload.Kind.PUNISHMENTS, player, Text.tr("punish.nothing", "There is nothing here."));
	}

	@Override
	public List<UiButton> buttons() {
		List<UiButton> buttons = new ArrayList<>(List.of(this.unmute, this.unban, this.punish));
		buttons.addAll(super.buttons());
		return buttons;
	}

	@Override
	public void refresh() {
		this.unmute.visible = this.view() != null && this.view().muted();
		this.unban.visible = this.view() != null && this.view().banned();
	}

	@Override
	protected void show(View.Punishments view) {
		super.show(view);
		MutableComponent text = Component.empty();
		view.now().forEach(line -> text.append(text.getSiblings().isEmpty() ? "" : "\n").append(line));
		this.now.setMessage(text);
		this.refresh();
		Actions.rearrange();
	}

	@Override
	protected List<View.LogLine> entries(View.Punishments view) {
		return view.entries();
	}

	@Override
	protected boolean more(View.Punishments view) {
		return view.more();
	}

	@Override
	protected int headerHeight(int width) {
		return this.view() == null || this.view().now().isEmpty() ? 0 : this.now.heightFor(width);
	}

	@Override
	protected void arrangeHeader(Area area) {
		put(this.now, area);
	}
}
