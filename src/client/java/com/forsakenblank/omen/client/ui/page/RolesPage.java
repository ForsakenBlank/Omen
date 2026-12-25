package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Role;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** All roles, from the highest priority to the lowest. */
public final class RolesPage extends ViewPage<View.Roles> {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton create = new UiButton(Text.tr("ui.role.new", "New role"), () ->
		UiScreen.show(TextPopup.name(Text.tr("ui.role.new", "New role"), "", name -> Console.run("/omen role create " + name))));

	public RolesPage() {
		super(AdminTool.ROLES.displayName(), AdminTool.ROLES.icon(), View.Roles.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ROLES.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.create);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ROLES, "", 1);
	}

	@Override
	protected void show(View.Roles view) {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.role.order", "The highest one counts first. Everyone always has the role at the bottom.")).colour(Theme.textMuted()));

		int count = view.roles().size();

		for (int place = 0; place < count; place++) {
			View.RoleInfo role = view.roles().get(place);
			String id = role.tag().id();
			EntryRow row = new EntryRow(Items.NAME_TAG, role.tag().displayName(), describe(role));

			// Default always stays at the bottom.
			if (!id.equals(Role.DEFAULT)) {
				UiButton up = new UiButton(Text.plain("▲"), () -> Console.run("/omen role move " + id + " up"))
					.hint(Text.tr("ui.role.up", "Higher priority"));
				up.active = place > 0;
				UiButton down = new UiButton(Text.plain("▼"), () -> Console.run("/omen role move " + id + " down"))
					.hint(Text.tr("ui.role.down", "Lower priority"));
				down.active = place < count - 2;
				row.button(up).button(down);
			}

			all.add(row
				.button(new UiButton(Text.tr("ui.role.permissions", "Permissions"), () -> Actions.open(AccessPage.ofRole(id))))
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new RolePage(id)))));
		}

		this.rows.setRows(all);
	}

	static Component describe(View.RoleInfo role) {
		MutableComponent text = Component.empty().append(role.tag().id().equals(Role.DEFAULT)
			? Text.tr("role.everyone", "everyone")
			: Text.tr("role.member_count", "%s players", role.members().size()));
		return role.inherits().isEmpty() ? text : text.append(Text.tr("role.list_inherits", ", inherits %s", String.join(", ", role.inherits())));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
