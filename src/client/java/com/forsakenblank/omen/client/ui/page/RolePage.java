package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.setting.ColourField;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.FieldRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.setting.ColourType;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** One role: its name, its colour, and who is in it. */
public final class RolePage extends ViewPage<View.Roles> {
	private final String id;
	private final RowList rows = this.add(new RowList(Text.tr("ui.role.gone", "This role was deleted.")));
	private final FieldRow name;
	private final FieldRow colour;
	private final EntryRow permissions;
	private final UiButton delete;
	private View.@Nullable RoleInfo role;

	public RolePage(String id) {
		super(AdminTool.ROLES.displayName(), Items.NAME_TAG, View.Roles.class);
		this.id = id;
		Component nameLabel = Text.tr("ui.name", "Name");
		Component colourLabel = Text.tr("role.info_colour", "Colour");
		this.name = new FieldRow(nameLabel, new ValueField(nameLabel, Names.MAX_LENGTH, () -> this.role == null ? "" : this.role.tag().name(),
			typed -> Console.run("/omen role rename " + id + " " + Names.check(typed))));
		this.colour = new FieldRow(colourLabel, new ColourField(colourLabel, () -> this.role == null ? 0 : this.role.tag().colour(),
			picked -> Console.run("/omen role colour " + id + " " + ColourType.INSTANCE.format(picked))));
		this.permissions = new EntryRow(AdminTool.ACCESS.icon(), Text.tr("ui.role.permissions", "Permissions"), Text.tr("ui.role.permissions.description", "What this role can use, and at which levels."))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(AccessPage.ofRole(id))));
		this.delete = new UiButton(Text.tr("ui.role.delete", "Delete role"), this::delete).look(UiButton.Look.DANGER);
	}

	@Override
	public Component name() {
		return this.role == null ? super.name() : this.role.tag().displayName();
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ROLES.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.delete);
	}

	@Override
	public void refresh() {
		this.delete.visible = !this.id.equals(Role.DEFAULT) && !this.id.equals(Role.ADMIN);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ROLES, "", 1);
	}

	private void delete() {
		Actions.confirm(this.delete.getMessage(),
			Text.tr("ui.role.ask_delete", "Delete the role %s? Its permissions and the list of who is in it are lost.", this.name()),
			Text.tr("ui.delete", "Delete"),
			() -> {
				Console.run("/omen role delete " + this.id);
				Actions.back();
			});
	}

	private void addPlayer() {
		UiScreen.show(new PlayerPopup(Text.tr("ui.role.add_player", "Add a player"), player -> Console.run("/omen role add " + this.id + " " + player)));
	}

	@Override
	protected void show(View.Roles view) {
		this.role = view.roles().stream().filter(found -> found.tag().id().equals(this.id)).findFirst().orElse(null);

		if (this.role == null) {
			this.delete.active = false;
			this.rows.setRows(List.of());
			return;
		}

		List<AbstractWidget> all = new ArrayList<>(List.of(this.name, this.colour, this.permissions));

		if (this.id.equals(Role.DEFAULT)) {
			all.add(new Label(Text.tr("ui.role.default", "Everyone always has this role, so it has no list of players.")).colour(Theme.textMuted()));
		} else {
			all.add(new Heading(Text.tr("ui.role.players", "Players"), new UiButton(Text.tr("ui.role.add_player", "Add a player"), this::addPlayer)));
			this.role.members().forEach(member -> all.add(new EntryRow(Picture.ofPlayer(member.id()), Text.plain(member.name()), Text.tr("ui.role.member", "Has this role"))
				.button(new UiButton(Text.tr("ui.remove", "Remove"), () ->
					Console.run("/omen role remove " + this.id + " " + PageTexts.argument(member.id(), member.name()))))));

			if (this.role.members().isEmpty()) {
				all.add(new Label(Text.tr("ui.role.nobody", "Nobody has this role yet.")).colour(Theme.textMuted()));
			}
		}

		this.rows.setRows(all);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
