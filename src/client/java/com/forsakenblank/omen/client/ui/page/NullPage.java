package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.OnlinePlayers;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.null_army.NullRank;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** NUL-01: every null member that is here, who leads them, and making and sending them away. */
public final class NullPage extends ViewPage<View.Nulls> {
	private static final WholeType COUNT = new WholeType(0, NullSettings.MOST);
	private static final int MAX_DIGITS = 3;
	private static final int HEALTH_PER_HEART = 2;
	private static final String ME = "me";
	private static final String NOBODY = "nobody";

	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton spawn = new UiButton(Text.tr("ui.null.spawn", "Spawn..."), NullPage::askSpawn)
		.look(UiButton.Look.PRIMARY)
		.hint(Text.tr("ui.null.spawn.hint", "Make null members around you"));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(NullSettings.PAGE));
	private final UiButton removeAll = new UiButton(Text.tr("ui.null.remove_all", "Send all away"), () -> Console.run("/omen null remove all")).look(UiButton.Look.DANGER);

	public NullPage() {
		super(AdminTool.NULL.displayName(), AdminTool.NULL.icon(), View.Nulls.class);
	}

	private static void askSpawn() {
		FormPopup popup = new FormPopup(Text.tr("ui.null.spawn_title", "Spawn null members"), Text.tr("ui.null.spawn_now", "Spawn"));
		TextField soldiers = popup.text(Text.tr("ui.null.soldiers", "Soldiers"), MAX_DIGITS, "10");
		TextField commanders = popup.text(Text.tr("ui.null.commanders", "Commanders"), MAX_DIGITS, "").placeholder(Text.tr("ui.null.auto", "As many as in the settings"));
		String[] leader = {ME};
		List<String> leaders = new ArrayList<>(List.of(ME, NOBODY));
		String own = Minecraft.getInstance().getUser().getName();
		OnlinePlayers.all().stream().map(profile -> profile.name()).filter(name -> !name.equals(own)).forEach(leaders::add);
		Component label = Text.tr("ui.null.leader", "Who leads them");
		popup.row(label, new Dropdown<>(label, leaders, ME, NullPage::leaderName, picked -> leader[0] = picked));
		popup.note(Text.tr("ui.null.spawn_note", "They follow their leader and fight whoever their leader attacks. When nobody leads them, they stay there and fight whoever attacks them, so that is the way to fight against them yourself."));
		popup.onSave(() -> {
			String typed = commanders.getValue().isBlank() ? "auto" : String.valueOf(COUNT.parse(commanders.getValue()));
			Console.run("/omen null spawn " + COUNT.parse(soldiers.getValue()) + " " + typed + " " + leader[0]);
		});
		UiScreen.show(popup);
	}

	private static Component leaderName(String leader) {
		return switch (leader) {
			case ME -> Text.tr("ui.null.me", "Me");
			case NOBODY -> Text.tr("ui.null.nobody", "Nobody");
			default -> Text.plain(leader);
		};
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.NULL.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.settings, this.spawn, this.removeAll);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(NullSettings.PAGE));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.NULLS, "", 1);
	}

	@Override
	protected void show(View.Nulls view) {
		this.spawn.active = view.available();
		this.removeAll.active = !view.members().isEmpty();
		List<AbstractWidget> all = new ArrayList<>();

		if (!view.available()) {
			all.add(new Label(Text.tr("bot.missing", "Bots do not work, because Carpet could not be loaded. The server log has the details.")).colour(Theme.bad()));
		}

		all.add(new Label(Text.tr("ui.null.note", "Many of them cost server speed. They are never saved, and are gone when the server stops.")).colour(Theme.textMuted()));
		all.add(new Label(view.skin()).colour(Theme.textMuted()));
		all.add(new Heading(Text.tr("ui.null.gear", "What they wear and carry")));
		all.add(gearRow(NullRank.SOLDIER, Text.tr("ui.null.gear_soldiers", "Soldiers")));
		all.add(gearRow(NullRank.COMMANDER, Text.tr("ui.null.gear_commanders", "Commanders")));
		all.add(new Heading(Text.tr("ui.null.here", "Here now: %s of %s", view.members().size(), view.most())));

		if (view.members().isEmpty()) {
			all.add(new Label(Text.tr("ui.null.none", "There are no null members.")).colour(Theme.textMuted()));
		}

		view.members().forEach(member -> all.add(new EntryRow(Picture.ofPlayer(member.body()), Text.plain(member.name()), describe(member))
			.button(new UiButton(Text.tr("ui.null.remove", "Send away"), () -> Console.run("/omen null remove " + member.id())))));
		this.rows.setRows(all);
	}

	private static EntryRow gearRow(NullRank rank, Component name) {
		return new EntryRow(rank == NullRank.COMMANDER ? Items.NETHERITE_CHESTPLATE : Items.NETHERITE_SWORD, name, Text.tr("ui.null.gear.hint", "Armour, weapons and shield, with enchantments and trims"))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new NullGearPage(rank))));
	}

	/** Everything about one in a line. */
	private static Component describe(View.NullInfo member) {
		Component rank = (member.commander() ? NullRank.COMMANDER : NullRank.SOLDIER).displayName();
		Component leader = member.leader().isEmpty() ? Text.tr("null.no_leader", "nobody") : Text.plain(member.leader());

		return member.fullHealth() == 0
			? Text.tr("ui.null.entry_away", "%s, led by %s, %s", rank, leader, member.doing())
			: Text.tr("ui.null.entry", "%s, led by %s, %s, %s of %s hearts", rank, leader, member.doing(), hearts(member.health()), hearts(member.fullHealth()));
	}

	private static String hearts(int health) {
		return health % HEALTH_PER_HEART == 0 ? String.valueOf(health / HEALTH_PER_HEART) : health / HEALTH_PER_HEART + ".5";
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
