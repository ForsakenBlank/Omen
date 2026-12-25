package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PickPopup;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

	private void addTemporary() {
		String role = this.id;
		UiScreen.show(new PlayerPopup(Text.tr("ui.role.add_player", "Add a player"), player -> TempPopups.askTime(player, new String[] {"role", role, ""})));
	}

	private void addInherit(View.Roles view) {
		List<PickPopup.Choice<String>> choices = view.roles().stream()
			.map(View.RoleInfo::tag)
			// Loops are refused, and Default is something everyone has anyway.
			.filter(tag -> !tag.id().equals(this.id) && !tag.id().equals(Role.DEFAULT)
				&& !this.role.inherits().contains(tag.id()) && !reaches(view, tag.id(), this.id))
			.map(tag -> PickPopup.Choice.of(tag.id(), tag.displayName(), tag.id(), Picture.of(Items.NAME_TAG)))
			.toList();
		UiScreen.show(new PickPopup<>(Text.tr("ui.role.inherit_add", "Copy which role?"), false, choices,
			other -> Console.run("/omen role inherit " + this.id + " add " + other)));
	}

	/** If a role copies another one, itself or through what it copies. */
	private static boolean reaches(View.Roles view, String from, String to) {
		Set<String> seen = new HashSet<>();
		Deque<String> left = new ArrayDeque<>(List.of(from));

		while (!left.isEmpty()) {
			String next = left.pop();

			if (next.equals(to)) {
				return true;
			}

			if (seen.add(next)) {
				view.roles().stream().filter(found -> found.tag().id().equals(next)).forEach(found -> left.addAll(found.inherits()));
			}
		}

		return false;
	}

	/** The priority, and the roles this one copies. */
	private void addOrder(List<AbstractWidget> all, View.Roles view) {
		int place = view.roles().indexOf(this.role) + 1;

		if (!this.id.equals(Role.DEFAULT)) {
			EntryRow row = new EntryRow(Items.LADDER, Text.tr("ui.role.priority", "Priority: place %s", place),
				Text.tr("ui.role.priority.description", "When two roles disagree, the higher one decides. Place 1 is the highest."));
			UiButton top = new UiButton(Text.tr("ui.role.top", "Top"), () -> Console.run("/omen role move " + this.id + " top"));
			UiButton up = new UiButton(Text.plain("▲"), () -> Console.run("/omen role move " + this.id + " up"));
			UiButton down = new UiButton(Text.plain("▼"), () -> Console.run("/omen role move " + this.id + " down"));
			UiButton bottom = new UiButton(Text.tr("ui.role.bottom", "Bottom"), () -> Console.run("/omen role move " + this.id + " bottom"));
			top.active = up.active = place > 1;
			down.active = bottom.active = place < view.roles().size() - 1;
			all.add(row.button(top).button(up).button(down).button(bottom));
		}

		all.add(new Heading(Text.tr("ui.role.inherits", "Copies everything from"), new UiButton(Text.tr("ui.role.inherit_button", "Add a role"), () -> this.addInherit(view))));

		for (String other : this.role.inherits()) {
			view.roles().stream().filter(found -> found.tag().id().equals(other)).findFirst().ifPresent(found ->
				all.add(new EntryRow(Items.NAME_TAG, found.tag().displayName(), RolesPage.describe(found))
					.button(new UiButton(Text.tr("ui.remove", "Remove"), () -> Console.run("/omen role inherit " + this.id + " remove " + other)))));
		}

		if (this.role.inherits().isEmpty()) {
			all.add(new Label(Text.tr("ui.role.inherits_nothing", "It copies no other role. What it says itself counts first.")).colour(Theme.textMuted()));
		}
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
		this.addOrder(all, view);

		if (ClientState.has(AdminTool.PREVIEW.node())) {
			all.add(new EntryRow(AdminTool.PREVIEW.icon(), AdminTool.PREVIEW.displayName(), Text.tr("ui.role.preview", "See the screen as someone with only this role does."))
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Console.run("/omen preview role " + this.id))));
		}

		if (this.id.equals(Role.DEFAULT)) {
			all.add(new Label(Text.tr("ui.role.default", "Everyone always has this role, so it has no list of players.")).colour(Theme.textMuted()));
		} else {
			all.add(new Heading(Text.tr("ui.role.players", "Players"), new UiButton(Text.tr("ui.role.add_player", "Add a player"), this::addPlayer)));
			all.add(new EntryRow(Items.CLOCK, Text.tr("ui.role.add_temporary", "Add for a time"), Text.tr("ui.role.add_temporary.description", "They have the role until the time is over."))
				.button(new UiButton(Text.tr("ui.temp.choose", "Choose..."), this::addTemporary)));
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
