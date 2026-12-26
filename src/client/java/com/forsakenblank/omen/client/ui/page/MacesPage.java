package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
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

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** How many maces there are, and where each one was last seen. */
public final class MacesPage extends ViewPage<View.Maces> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton previous = new UiButton(Text.tr("ui.previous", "Previous"), () -> this.go(this.page - 1));
	private final UiButton next = new UiButton(Text.tr("ui.next", "Next"), () -> this.go(this.page + 1));
	private final UiButton limit = new UiButton(Text.tr("ui.mace.limit", "Limit"), () -> Actions.openPage(RuleSettings.ITEMS))
		.hint(Text.tr("ui.mace.limit.hint", "Change how many maces there can be"));
	private int page = 1;

	public MacesPage() {
		super(AdminTool.MACES.displayName(), AdminTool.MACES.icon(), View.Maces.class);
	}

	private void go(int page) {
		this.page = page;
		this.previous.active = false;
		this.next.active = false;
		this.watch();
	}

	@Override
	public Component name() {
		View.Maces view = this.view();
		return view == null ? super.name() : view.limit() == 0
			? Text.tr("mace.title", "Maces: %s", view.count())
			: Text.tr("mace.title_limit", "Maces: %s of %s", view.count(), view.limit());
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.MACES.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.limit, this.previous, this.next);
	}

	@Override
	public void refresh() {
		this.limit.visible = ClientState.has(Nodes.settings(RuleSettings.ITEMS));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.MACES, "", this.page);
	}

	@Override
	protected void show(View.Maces view) {
		this.previous.active = this.page > 1;
		this.next.active = view.more();
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("mace.note", "Places that are not loaded cannot be searched, so maces in there are shown where they were last seen. Maces from before Omen count once they are seen: when a player has them, or when the place where they are gets loaded.")).colour(Theme.textMuted()));

		if (view.maces().isEmpty()) {
			all.add(new Label(Text.tr("ui.mace.none", "No mace has been seen yet.")).colour(Theme.textMuted()));
		}

		view.maces().forEach(mace -> all.add(row(mace)));
		this.rows.setRows(all);
	}

	/** When something that is tracked was last seen, and its ID. */
	static Component seen(View.MaceInfo mace) {
		return mace.seen() < 0
			? Text.plain(mace.id())
			: mace.seen() == 0
				? Text.tr("ui.mace.now", "It is there now. ID %s", mace.id())
				: Text.tr("ui.mace.seen", "Last seen %s. ID %s", Times.date(mace.seen()), mace.id());
	}

	private static EntryRow row(View.MaceInfo mace) {
		return new EntryRow(AdminTool.MACES.icon(), mace.place(), seen(mace))
			.on(() -> mace.seen() == 0)
			.button(new UiButton(Text.tr("ui.mace.forget", "Forget"), () -> Actions.confirm(
				Text.tr("ui.mace.forget", "Forget"),
				Text.tr("ui.mace.ask_forget", "Stop counting this mace? Only do this when it cannot exist anymore, for example because that part of the world was deleted. The mace itself does not change, and counts again when it is seen."),
				Text.tr("ui.mace.forget", "Forget"),
				() -> Console.run("/omen maces forget " + mace.id())))
				.hint(Text.tr("ui.mace.forget.hint", "For maces that cannot exist anymore")));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
