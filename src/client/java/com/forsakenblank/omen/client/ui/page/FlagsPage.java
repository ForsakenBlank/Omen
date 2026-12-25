package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;

/** What the cheat flags found. */
public final class FlagsPage extends LogPage<View.Flags> {
	private static final Component NOTE = Text.tr("ui.flag.note", "A flag is a hint and not proof. Omen never does anything about it by itself. What Omen moves, and everything while the server is slow, is not flagged.");

	private final Label note = this.add(new Label(NOTE).colour(Theme.textMuted()));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(ModerationSettings.PAGE));

	public FlagsPage() {
		super(AdminTool.CHEAT_FLAGS, View.Flags.class, WatchPayload.Kind.FLAGS, "", Text.tr("flag.nothing", "Nobody was flagged."));
	}

	@Override
	public List<UiButton> buttons() {
		List<UiButton> buttons = new ArrayList<>(super.buttons());
		buttons.addFirst(this.settings);
		return buttons;
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(ModerationSettings.PAGE));
	}

	@Override
	protected void show(View.Flags view) {
		super.show(view);
		this.note.setMessage(view.paused() ? Text.tr("flag.paused", "Nobody is flagged right now, because the server is slow.") : NOTE);
	}

	@Override
	protected List<View.LogLine> entries(View.Flags view) {
		return view.entries();
	}

	@Override
	protected boolean more(View.Flags view) {
		return view.more();
	}

	@Override
	protected int headerHeight(int width) {
		return this.note.heightFor(width);
	}

	@Override
	protected void arrangeHeader(Area area) {
		put(this.note, area);
	}
}
