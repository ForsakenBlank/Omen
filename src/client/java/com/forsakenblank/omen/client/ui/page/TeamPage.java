package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.FieldRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** One team: its colour, friendly fire, chest and players. */
final class TeamPage extends ViewPage<View.Teams> {
	private final String id;
	private final RowList rows = this.add(new RowList(Text.tr("ui.team.gone", "This team was deleted.")));
	private final UiButton rename = new UiButton(Text.tr("ui.loadout.rename", "Rename"), this::rename);
	private final UiButton delete = new UiButton(Text.tr("ui.delete", "Delete"), this::delete).look(UiButton.Look.DANGER);
	private View.@Nullable TeamInfo team;

	TeamPage(String id) {
		super(AdminTool.TEAMS.displayName(), Items.WHITE_BANNER, View.Teams.class);
		this.id = id;
	}

	@Override
	public Component name() {
		return this.team == null ? super.name() : Text.plain(this.team.name());
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.TEAMS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.rename, this.delete);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.TEAMS, "", 1);
	}

	private void rename() {
		if (this.team != null) {
			UiScreen.show(TextPopup.name(this.rename.getMessage(), this.team.name(), name -> Console.run("/omen team rename " + this.id + " " + name)));
		}
	}

	private void delete() {
		if (this.team != null) {
			Actions.confirm(Text.tr("ui.delete", "Delete"),
				Text.tr("ui.team.ask_delete", "Delete the team %s? When there are still items in its chest, it stays, and the console says how to go on.", this.team.name()),
				Text.tr("ui.delete", "Delete"), () -> Console.run("/omen team delete " + this.id));
		}
	}

	@Override
	protected void show(View.Teams view) {
		this.team = view.teams().stream().filter(found -> found.id().equals(this.id)).findFirst().orElse(null);
		View.TeamInfo team = this.team;
		this.rename.active = team != null;
		this.delete.active = team != null;

		if (team == null) {
			this.rows.setRows(List.of());
			return;
		}

		List<AbstractWidget> all = new ArrayList<>();
		all.add(new FieldRow(Text.tr("ui.event.colour", "Colour"), EventFields.colours(() -> EventFields.colour(team.colour()), colour -> Console.run("/omen team colour " + this.id + " " + colour.id()))));
		all.add(new EntryRow(Items.IRON_SWORD, Text.tr("ui.team.fire", "Friendly fire"), Text.tr("ui.team.fire.description", "Players in this team can hurt each other."))
			.on(team::friendlyFire)
			.button(new Toggle(Text.tr("ui.team.fire", "Friendly fire"), team::friendlyFire, on -> Console.run("/omen team friendlyfire " + this.id + (on ? " on" : " off"))), Toggle.WIDTH));
		all.add(new EntryRow(Items.CHEST, Text.tr("ui.team.chest", "Team chest"), Text.tr("ui.team.chest.description", "Its players open it with /teamchest. You can look into it from here."))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> {
				Console.run("/omen team chest " + this.id);
				Minecraft.getInstance().setScreen(null);
			})));
		all.add(new Heading(Text.tr("ui.team.players", "Players"), new UiButton(Text.tr("ui.team.add", "Add..."), () ->
			UiScreen.show(new PlayerPopup(Text.tr("ui.loadout.pick_player", "Which player?"), player -> Console.run("/omen team add " + this.id + " " + player))))));

		for (View.Member member : team.members()) {
			all.add(new EntryRow(Picture.ofPlayer(member.id()), Text.plain(member.name()), TeamsPage.name(team))
				.button(new UiButton(Text.tr("ui.remove", "Remove"), () -> Console.run("/omen team remove " + PageTexts.argument(member.id(), member.name())))));
		}

		this.rows.setRows(all);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
