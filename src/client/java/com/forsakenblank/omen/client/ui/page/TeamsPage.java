package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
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
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Every team. */
public final class TeamsPage extends ViewPage<View.Teams> {
	private final RowList rows = this.add(new RowList(Text.tr("ui.team.none", "There are no teams yet. A team has a colour, a chat and a chest of its own.")));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(EventSettings.PAGE));
	private final UiButton create = new UiButton(Text.tr("ui.loadout.new", "New"), () ->
		UiScreen.show(TextPopup.name(Text.tr("ui.team.new_title", "New team"), "", name -> Console.run("/omen team create " + name))));

	public TeamsPage() {
		super(AdminTool.TEAMS.displayName(), AdminTool.TEAMS.icon(), View.Teams.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.TEAMS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings, this.create);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(EventSettings.PAGE));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.TEAMS, "", 1);
	}

	@Override
	protected void show(View.Teams view) {
		this.rows.setRows(view.teams().stream().map(team -> new EntryRow(Items.WHITE_BANNER, name(team), members(team))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new TeamPage(team.id()))))).toList());
	}

	static Component name(View.TeamInfo team) {
		return Component.literal(team.name()).withStyle(EventFields.colour(team.colour()).formatting());
	}

	private static Component members(View.TeamInfo team) {
		return team.members().isEmpty() ? Text.tr("ui.team.empty", "Nobody is in it yet") : Text.plain(String.join(", ", team.members().stream().map(View.Member::name).toList()));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
