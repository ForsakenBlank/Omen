package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** SWP-08: how many there are of every super weapon, and where each one was last seen. */
final class WeaponTrackerPage extends ViewPage<View.WeaponTracker> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton previous = new UiButton(Text.tr("ui.previous", "Previous"), () -> this.go(this.page - 1));
	private final UiButton next = new UiButton(Text.tr("ui.next", "Next"), () -> this.go(this.page + 1));
	private int page = 1;

	WeaponTrackerPage() {
		super(Text.tr("ui.weapon.tracker_title", "Weapon tracker"), AdminTool.WEAPONS.icon(), View.WeaponTracker.class);
	}

	private void go(int page) {
		this.page = page;
		this.previous.active = false;
		this.next.active = false;
		this.watch();
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.WEAPONS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.previous, this.next);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.WEAPON_TRACKER, "", this.page);
	}

	@Override
	protected void show(View.WeaponTracker view) {
		this.previous.active = this.page > 1;
		this.next.active = view.more();
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.weapon.tracker_note", "Places that are not loaded cannot be searched, so weapons in there are shown where they were last seen. A limit is a setting of each weapon, called Most that can exist.")).colour(Theme.textMuted()));

		if (view.counts().isEmpty()) {
			all.add(new Label(Text.tr("ui.weapon.tracker_none", "No super weapon has been seen yet.")).colour(Theme.textMuted()));
		} else {
			all.add(new Heading(Text.tr("ui.weapon.tracker_counts", "How many")));
			view.counts().forEach(count -> all.add(new EntryRow(count.icon(), Text.plain(count.name()), count.limit() == 0
				? Text.tr("ui.weapon.tracker_no_limit", "%s, no limit", count.count())
				: Text.tr("weapon.tracker_of", "%s of %s", count.count(), count.limit()))));
		}

		if (!view.weapons().isEmpty()) {
			all.add(new Heading(Text.tr("ui.weapon.tracker_places", "Where they are")));
			view.weapons().forEach(weapon -> all.add(row(weapon)));
		}

		this.rows.setRows(all);
	}

	private static EntryRow row(View.WeaponPlace weapon) {
		View.MaceInfo where = weapon.where();
		return new EntryRow(weapon.icon(), Component.literal(weapon.name() + ": ").append(where.place()), MacesPage.seen(where))
			.on(() -> where.seen() == 0)
			.button(new UiButton(Text.tr("ui.mace.forget", "Forget"), () -> Actions.confirm(
				Text.tr("ui.mace.forget", "Forget"),
				Text.tr("ui.weapon.ask_forget", "Stop counting this super weapon? Only do this when it cannot exist anymore, for example because that part of the world was deleted. The weapon itself does not change, and counts again when it is seen."),
				Text.tr("ui.mace.forget", "Forget"),
				() -> ItemShelf.WEAPONS.run("forget " + where.id())))
				.hint(Text.tr("ui.weapon.forget.hint", "For weapons that cannot exist anymore")));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
