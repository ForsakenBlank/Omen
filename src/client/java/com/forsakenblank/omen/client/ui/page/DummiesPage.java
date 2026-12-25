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
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.dummy.DummyService;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** Every test dummy, with a button to make one. */
public final class DummiesPage extends ViewPage<View.Dummies> {
	private static final int MAX_NAME_LENGTH = 16;

	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton spawn = new UiButton(Text.tr("ui.dummy.spawn", "Spawn"), () -> Console.run("/omen dummy spawn"))
		.look(UiButton.Look.PRIMARY)
		.hint(Text.tr("ui.dummy.spawn.hint", "Make a test dummy in front of you"));
	private final UiButton named = new UiButton(Text.tr("ui.dummy.named", "With a name..."), DummiesPage::askName);
	private final UiButton removeAll = new UiButton(Text.tr("ui.dummy.remove_all", "Remove all"), () -> Console.run("/omen dummy remove " + DummyService.ALL))
		.look(UiButton.Look.DANGER);

	public DummiesPage() {
		super(AdminTool.BOTS.displayName(), AdminTool.BOTS.icon(), View.Dummies.class);
	}

	private static void askName() {
		UiScreen.show(new TextPopup(Text.tr("ui.dummy.new", "New test dummy"), Text.tr("ui.name", "Name"), "", MAX_NAME_LENGTH, typed -> {
			String name = typed.trim();

			if (!OnlineNames.isValid(name)) {
				throw new RefusedException(Text.tr("dummy.bad_name", "The name of a test dummy can have at most 16 letters, numbers and _."));
			}

			Console.run("/omen dummy spawn " + name);
		}));
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.BOTS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.spawn, this.named, this.removeAll);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.DUMMIES, "", 1);
	}

	@Override
	protected void show(View.Dummies view) {
		this.spawn.active = view.available();
		this.named.active = view.available();
		this.removeAll.active = !view.dummies().isEmpty();
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(view.available()
			? Text.tr("ui.dummy.note", "A test dummy counts as a player for hits, cloaks, traits and abilities. When it has no health left, it comes back. All of them are gone when the server stops, and nothing they have ever drops.")
			: Text.tr("bot.missing", "Bots do not work, because Carpet could not be loaded. The server log has the details."))
			.colour(view.available() ? Theme.textMuted() : Theme.bad()));

		if (view.available() && view.dummies().isEmpty()) {
			all.add(new Label(Text.tr("ui.dummy.none", "There are no test dummies yet. Spawn makes one in front of you.")).colour(Theme.textMuted()));
		}

		view.dummies().forEach(dummy -> all.add(new EntryRow(Picture.ofPlayer(dummy.id()), Text.plain(dummy.name()), DummyPage.describe(dummy))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new DummyPage(dummy.name()))))
			.button(new UiButton(Text.tr("ui.remove", "Remove"), () -> Console.run("/omen dummy remove " + dummy.name())))));
		this.rows.setRows(all);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
