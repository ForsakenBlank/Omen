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
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.inventoryview.ViewPart;
import com.forsakenblank.omen.identity.NameSettings;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.permission.Role;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** One player: their roles, their access, and the lockdown switch. */
public final class PlayerPage extends ViewPage<View.Players> {
	private final String target;
	private final RowList rows = this.add(new RowList(Component.empty()));

	/** @param target a name or UUID */
	public PlayerPage(String target) {
		super(AdminTool.PLAYERS.displayName(), Items.PLAYER_HEAD, View.Players.class);
		this.target = target;
	}

	@Override
	public Component name() {
		return this.view() == null ? super.name() : Text.plain(this.view().players().getFirst().name());
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.PLAYERS.node());
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.PLAYER, this.target, 1);
	}

	/** What the player who looks at this has access to changed. */
	@Override
	public void refresh() {
		if (this.view() != null) {
			this.show(this.view());
		}
	}

	@Override
	protected void show(View.Players view) {
		View.PlayerInfo player = view.players().getFirst();
		String argument = PageTexts.argument(player.id(), player.name());
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new EntryRow(Picture.ofPlayer(player.id()), Text.plain(player.name()), PageTexts.describe(player, view.roles())));

		if (player.online()) {
			all.add(new Label(player.version().isEmpty()
				? Text.tr("ui.player.no_omen", "They do not have Omen on their own game, so they can only use commands.")
				: Text.tr("ui.player.version", "They have Omen %s on their own game.", player.version())).colour(Theme.textMuted()));
		}

		if (player.owner()) {
			all.add(new Label(Text.tr("access.info_owner", "This is the owner, who can always use everything.")).colour(Theme.textMuted()));
		}

		if (ClientState.has(AdminTool.ACCESS.node())) {
			all.add(new EntryRow(AdminTool.ACCESS.icon(), Text.tr("ui.player.access", "Access"), Text.tr("ui.player.access.description", "What this player can use, with their own abilities and traits."))
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(AccessPage.ofPlayer(player.id())))));
		}

		if (ClientState.has(Nodes.settings(NameSettings.PAGE))) {
			all.add(new EntryRow(Items.PLAYER_HEAD, NameSettings.PAGE.name(), Text.tr("ui.player.names.description", "Give this player another name or skin, hide their name tag, or leave them off the player list."))
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(SettingsPage.ofPlayer(NameSettings.PAGE, player.id().toString(), Text.plain(player.name()))))));
		}

		if (ClientState.access(Features.INVENTORY_VIEW.id()) != null) {
			all.add(new EntryRow(Features.INVENTORY_VIEW.icon(), Features.INVENTORY_VIEW.name(), Text.tr("ui.player.inventory.description", "See and change what this player has, also when they are offline."))
				.button(new UiButton(ViewPart.INVENTORY.displayName(), () -> Actions.use(Features.INVENTORY_VIEW, 0, argument)))
				.button(new UiButton(ViewPart.ENDER_CHEST.displayName(), () -> Actions.use(Features.INVENTORY_VIEW, 0, argument + " " + ViewPart.ENDER_CHEST.id()))));
		}

		if (ClientState.access(Features.SPECTATE.id()) != null && player.online()) {
			all.add(new EntryRow(Features.SPECTATE.icon(), Features.SPECTATE.name(), Features.SPECTATE.description())
				.button(new UiButton(Text.tr("ui.spectate.watch", "Watch"), () -> Actions.open(SpectatePage.of(player.name())))));
		}

		if (ClientState.has(AdminTool.LIVES.node()) && player.lives() >= 0) {
			all.add(new EntryRow(AdminTool.LIVES.icon(), AdminTool.LIVES.displayName(), Text.tr("ui.player.lives", "Lives left: %s", player.lives()))
				.button(new UiButton(Text.plain("-1"), () -> Console.run("/omen lives take " + argument + " 1")))
				.button(new UiButton(Text.plain("+1"), () -> Console.run("/omen lives give " + argument + " 1")))
				.button(new UiButton(Text.tr("ui.player.set_lives", "Set"), () -> UiScreen.show(new TextPopup(AdminTool.LIVES.displayName(),
					Text.tr("ui.player.set_lives.label", "Number"), String.valueOf(player.lives()), 4, typed -> {
						if (!typed.trim().matches("\\d{1,4}")) {
							throw new RefusedException(Text.tr("ui.player.set_lives.wrong", "That is not a number."));
						}

						Console.run("/omen lives set " + argument + " " + typed.trim());
					})))));
		}

		if (ClientState.has(AdminTool.LOCKDOWN.node())) {
			boolean locked = player.lock().isPresent();
			Toggle toggle = new Toggle(AdminTool.LOCKDOWN.displayName(), () -> locked, on -> Console.run("/omen lockdown " + argument + (on ? "" : " off")));
			toggle.active = !player.owner();
			all.add(new EntryRow(AdminTool.LOCKDOWN.icon(), AdminTool.LOCKDOWN.displayName(),
				player.lock().map(PageTexts::describe).orElseGet(AdminTool.LOCKDOWN::description))
				.button(toggle, Toggle.WIDTH));
		}

		if (ClientState.has(AdminTool.FREEZE.node())) {
			boolean frozen = player.frozen().isPresent();
			Toggle toggle = new Toggle(AdminTool.FREEZE.displayName(), () -> frozen, on -> Console.run("/omen freeze " + argument + (on ? "" : " off")));
			toggle.active = !player.owner();
			all.add(new EntryRow(AdminTool.FREEZE.icon(), Text.tr("ui.player.freeze", "Freeze"),
				player.frozen().map(PageTexts::describeFrozen).orElseGet(AdminTool.FREEZE::description))
				.button(toggle, Toggle.WIDTH));
		}

		if (ClientState.has(AdminTool.PUNISH.node())) {
			EntryRow row = new EntryRow(AdminTool.PUNISH.icon(), AdminTool.PUNISH.displayName(), AdminTool.PUNISH.description())
				.button(new UiButton(Text.tr("ui.punish.history", "History"), () -> Actions.open(new PunishmentsPage(argument))));

			if (!player.owner()) {
				row.button(new UiButton(Text.tr("ui.punish.open", "Punish..."), () -> UiScreen.show(new PunishPopup(PunishPopup.Kind.WARN, argument))).look(UiButton.Look.DANGER));
			}

			all.add(row);
		}

		if (ClientState.has(AdminTool.ROLES.node())) {
			all.add(new Heading(Text.tr("ui.player.roles", "Roles")));
			view.roles().stream().filter(role -> !role.id().equals(Role.DEFAULT)).forEach(role -> {
				boolean has = player.roles().contains(role.id());
				all.add(new EntryRow(Items.NAME_TAG, role.displayName(), Text.plain(role.id()))
					.on(() -> has)
					.button(new Toggle(role.displayName(), () -> has, on -> Console.run("/omen role " + (on ? "add " : "remove ") + role.id() + " " + argument)), Toggle.WIDTH));
			});
		}

		this.rows.setRows(all);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
