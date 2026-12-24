package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The homes of the player, with buttons to go there. */
final class HomesPage extends ViewPage<View.Homes> {
	private final RowList rows = this.add(new RowList(Text.tr("ui.home.none", "You have no homes yet. Save here keeps the place where you are under a name.")));
	private final UiButton save = new UiButton(Text.tr("ui.home.save", "Save here"), () ->
		UiScreen.show(TextPopup.name(Text.tr("ui.home.new", "Save this place as a home"), "", name -> run("set " + name))))
		.hint(Text.tr("ui.home.save.hint", "Save the place where you are. The name of a home you have moves that home."));

	HomesPage() {
		super(Features.HOMES.name(), Features.HOMES.icon(), View.Homes.class);
	}

	private static void run(String action) {
		Actions.use(Features.HOMES, 0, action);
	}

	@Override
	public Component name() {
		return this.view() == null ? super.name() : Text.tr("ui.home.title", "Homes, %s of %s", this.view().homes().size(), this.view().most());
	}

	@Override
	public boolean visible() {
		return ClientState.access(Features.HOMES.id()) != null;
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.save);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.HOMES, "", 1);
	}

	@Override
	protected void show(View.Homes view) {
		this.rows.setRows(view.homes().stream().map(HomesPage::row).toList());
	}

	private static EntryRow row(View.HomeInfo home) {
		return new EntryRow(Features.HOMES.icon(), Text.plain(home.name()),
			Text.plain(home.place().getX() + " " + home.place().getY() + " " + home.place().getZ() + ", " + home.world()))
			.button(new UiButton(Text.tr("ui.home.go", "Go"), () -> {
				run(home.name());
				// The player has to see where they are during the warm up.
				Minecraft.getInstance().setScreen(null);
			}).look(UiButton.Look.PRIMARY))
			.button(new UiButton(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(
				Text.tr("ui.home.delete", "Delete home"),
				Text.tr("ui.home.ask_delete", "Delete the home %s? The place itself does not change.", home.name()),
				Text.tr("ui.delete", "Delete"),
				() -> run("delete " + home.name()))));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
