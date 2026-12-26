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
import com.forsakenblank.omen.client.ui.pick.PickPopup;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.null_army.NullArrival;
import com.forsakenblank.omen.null_army.NullBossSettings;
import com.forsakenblank.omen.null_army.NullKit;
import com.forsakenblank.omen.null_army.NullOrder;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.null_army.NullShape;
import com.forsakenblank.omen.null_army.NullStyle;
import com.forsakenblank.omen.null_army.NullStyleSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** NUL-01: every null member that is here, who leads them, and making and sending them away. Also orders for all of them, the Totem of Null, and raids. */
public final class NullPage extends ViewPage<View.Nulls> {
	private static final WholeType COUNT = new WholeType(0, NullSettings.MOST);
	private static final int MAX_DIGITS = 3;
	private static final int MAX_TIME_LENGTH = 20;
	private static final int HEALTH_PER_HEART = 2;
	private static final String ME = "me";
	private static final String NOBODY = "nobody";

	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton spawn = new UiButton(Text.tr("ui.null.spawn", "Spawn..."), NullPage::askSpawn)
		.look(UiButton.Look.PRIMARY)
		.hint(Text.tr("ui.null.spawn.hint", "Make null members around you"));
	private final UiButton raid = new UiButton(Text.tr("ui.null.raid", "Raid..."), this::askRaid)
		.hint(Text.tr("ui.null.raid.hint", "Send null members in waves to attack someone"));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(NullSettings.PAGE));
	private final UiButton styles = new UiButton(Text.tr("ui.null.styles", "Styles"), () -> Actions.openPage(NullStyleSettings.PAGE))
		.hint(Text.tr("ui.null.styles.hint", "How divers, archers, healers and cart users fight, and what they have"));
	private final UiButton removeAll = new UiButton(Text.tr("ui.null.remove_all", "Send all away"), () -> Console.run("/omen null remove all")).look(UiButton.Look.DANGER);

	public NullPage() {
		super(AdminTool.NULL.displayName(), AdminTool.NULL.icon(), View.Nulls.class);
	}

	private static void askSpawn() {
		FormPopup popup = new FormPopup(Text.tr("ui.null.spawn_title", "Spawn null members"), Text.tr("ui.null.spawn_now", "Spawn"));
		TextField soldiers = popup.text(Text.tr("ui.null.soldiers", "Soldiers"), MAX_DIGITS, "10");
		Map<NullStyle, TextField> styles = styleFields(popup, Map.of());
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
			Console.run("/omen null spawn " + COUNT.parse(soldiers.getValue()) + " " + typed + " " + leader[0] + typed(styles, ""));
		});
		UiScreen.show(popup);
	}

	/** One field for each fighting style, with how many of them come. */
	private static Map<NullStyle, TextField> styleFields(FormPopup popup, Map<String, Integer> normal) {
		Map<NullStyle, TextField> fields = new EnumMap<>(NullStyle.class);
		NullStyle.SPECIAL.forEach(style -> fields.put(style, popup.text(many(style), MAX_DIGITS, String.valueOf(normal.getOrDefault(style.id(), 0)))));
		return fields;
	}

	private static Component many(NullStyle style) {
		return switch (style) {
			case BASIC -> Text.tr("ui.null.soldiers", "Soldiers");
			case DIVER -> Text.tr("ui.null.divers", "Divers");
			case ARCHER -> Text.tr("ui.null.archers", "Archers");
			case HEALER -> Text.tr("ui.null.healers", "Healers");
			case CART -> Text.tr("ui.null.carts", "Cart users");
		};
	}

	/**
	 * What was filled in, for the end of a command.
	 *
	 * @param none what stands there when there are none
	 */
	private static String typed(Map<NullStyle, TextField> fields, String none) throws RefusedException {
		List<String> all = new ArrayList<>();

		for (Map.Entry<NullStyle, TextField> field : fields.entrySet()) {
			int count = field.getValue().getValue().isBlank() ? 0 : COUNT.parse(field.getValue().getValue());

			if (count > 0) {
				all.add(field.getKey().id() + " " + count);
			}
		}

		return all.isEmpty() ? none : " " + String.join(", ", all);
	}

	/** NUL-15: the boss comes to where the player is. */
	private static void askBoss() {
		FormPopup popup = new FormPopup(Text.tr("ui.null.boss_title", "Boss fight"), Text.tr("ui.border.start", "Start"));
		TextField soldiers = popup.text(Text.tr("ui.null.soldiers", "Soldiers"), MAX_DIGITS, "0");
		Map<NullStyle, TextField> styles = styleFields(popup, Map.of());
		TextField commanders = popup.text(Text.tr("ui.null.commanders", "Commanders"), MAX_DIGITS, "0");
		popup.note(Text.tr("ui.null.boss_note", "The boss comes to where you are, and these come with it. With 0 everywhere it comes alone. It attacks every player who is near, but nobody in creative mode. Whoever beats all of its phases gets the reward."));
		popup.onSave(() -> Console.run("/omen null boss start " + COUNT.parse(soldiers.getValue()) + " " + COUNT.parse(commanders.getValue()) + typed(styles, "")));
		UiScreen.show(popup);
	}

	private static void askOrder() {
		UiScreen.show(new PickPopup<>(Text.tr("ui.null.order_which", "Which order?"), false, orders(), typed -> {
			if (typed.equals(NullOrder.ATTACK.id())) {
				UiScreen.show(new PlayerPopup(Text.tr("ui.null.order_who", "Who should they attack?"), name -> Console.run("/omen null order " + typed + " " + name)));
			} else {
				Console.run("/omen null order " + typed);
			}
		}));
	}

	/** As they are typed. A formation is there once for every shape. */
	private static List<PickPopup.Choice<String>> orders() {
		List<PickPopup.Choice<String>> all = new ArrayList<>();

		for (NullOrder order : NullOrder.values()) {
			if (order != NullOrder.FORMATION) {
				all.add(PickPopup.Choice.of(order.id(), order.displayName(), order.id(), Picture.of(Items.GOAT_HORN)));
				continue;
			}

			for (NullShape shape : NullShape.values()) {
				String typed = order.id() + " " + shape.id();
				all.add(PickPopup.Choice.of(typed, Text.tr("null.order.formation", "Formation: %s", shape.displayName()), typed, Picture.of(Items.WHITE_BANNER)));
			}
		}

		return all;
	}

	private void askRaid() {
		View.Nulls view = this.view();

		if (view == null) {
			return;
		}

		List<View.GroupInfo> goals = new ArrayList<>(List.of(new View.GroupInfo("here", Text.tr("ui.null.raid_here", "This place"))));
		goals.addAll(view.groups());
		FormPopup popup = new FormPopup(Text.tr("ui.null.raid_title", "Null raid"), Text.tr("ui.border.start", "Start"));
		EventFields.Who who = new EventFields.Who(goals);
		popup.row(Text.tr("ui.null.raid_who", "Who they attack"), who.field());
		TextField waves = popup.text(Text.tr("ui.null.raid_waves", "Waves"), MAX_DIGITS, String.valueOf(view.plan().waves()));
		TextField soldiers = popup.text(Text.tr("ui.null.raid_soldiers", "Soldiers in each wave"), MAX_DIGITS, String.valueOf(view.plan().soldiers()));
		Map<NullStyle, TextField> styles = styleFields(popup, view.plan().styles());
		TextField commanders = popup.text(Text.tr("ui.null.raid_commanders", "Commanders in each wave"), MAX_DIGITS, String.valueOf(view.plan().commanders()));
		boolean[] boss = {view.plan().boss()};
		Component bossLabel = Text.tr("ui.null.raid_boss", "Boss in the last wave");
		popup.row(bossLabel, new Toggle(bossLabel, () -> boss[0], on -> boss[0] = on));
		TextField pause = popup.text(Text.tr("ui.null.raid_pause", "Time between waves"), MAX_TIME_LENGTH, DurationType.text(view.plan().pause()));
		List<NullArrival> arrivals = List.of(NullArrival.values());
		NullArrival[] arrival = {arrivals.stream().filter(how -> how.id().equals(view.plan().arrival())).findFirst().orElse(NullArrival.SMOKE)};
		Component label = Text.tr("ui.null.raid_arrival", "How they come");
		popup.row(label, new Dropdown<>(label, arrivals, arrival[0], NullArrival::displayName, picked -> arrival[0] = picked));
		popup.note(Text.tr("ui.null.raid_note", "It is over when all of them are dead, or when everyone who is attacked died or left. Nobody leads them, so the Totem of Null does nothing, unless the settings say so. Players in creative mode are never attacked."));
		popup.onSave(() -> Console.run("/omen null raid start " + who.id() + " " + NullSettings.RAID_WAVES.type().parse(waves.getValue()) + " " + COUNT.parse(soldiers.getValue()) + " "
			+ COUNT.parse(commanders.getValue()) + " " + DurationType.text(((DurationType) NullSettings.RAID_PAUSE.type()).parse(pause.getValue())) + " " + arrival[0].id()
			+ (boss[0] ? " boss" : " no_boss") + typed(styles, " none")));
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
		return List.of(this.settings, this.styles, this.raid, this.spawn, this.removeAll);
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(NullSettings.PAGE));
		this.styles.visible = ClientState.has(Nodes.settings(NullStyleSettings.PAGE));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.NULLS, "", 1);
	}

	@Override
	protected void show(View.Nulls view) {
		this.spawn.active = view.available();
		this.removeAll.active = !view.members().isEmpty();
		this.raid.active = view.available() && view.raid().isEmpty();
		List<AbstractWidget> all = new ArrayList<>();

		if (!view.available()) {
			all.add(new Label(Text.tr("bot.missing", "Bots do not work, because Carpet could not be loaded. The server log has the details.")).colour(Theme.bad()));
		}

		all.add(new Label(Text.tr("ui.null.note", "Many of them cost server speed. They are never saved, and are gone when the server stops.")).colour(Theme.textMuted()));
		all.add(new Label(view.skin()).colour(Theme.textMuted()));

		view.raid().ifPresent(raid -> {
			all.add(new Heading(Text.tr("ui.null.raid_now", "Raid")));
			all.add(new EntryRow(Items.OMINOUS_BOTTLE, Text.tr("ui.null.raid_runs", "A raid is going on"), raid)
				.button(new UiButton(Text.tr("ui.grace.stop", "Stop"), () -> Console.run("/omen null raid stop")).look(UiButton.Look.DANGER)));
		});

		all.add(new Heading(Text.tr("ui.null.boss", "Boss")));
		all.add(this.bossRow(view));
		all.add(new Heading(Text.tr("ui.null.totem", "Totem of Null")));
		all.add(new EntryRow(Items.TOTEM_OF_UNDYING, Text.tr("ui.null.totem_name", "Whoever carries it leads all of them"), view.totem())
			.button(new UiButton(Text.tr("ui.items.give", "Give..."), () -> UiScreen.show(new PlayerPopup(Text.tr("ui.null.totem_who", "Who gets a new Totem of Null? Older ones stop working."), name -> Console.run("/omen null totem " + name))))));
		all.add(new Heading(Text.tr("ui.null.orders", "Orders for all of them")));
		all.add(new EntryRow(Items.GOAT_HORN, Text.tr("ui.null.orders_all", "Whoever leads them"), Text.tr("ui.null.orders_all.hint", "Every null member that is here gets the order"))
			.button(new UiButton(Text.tr("ui.null.give_order", "Give"), NullPage::askOrder)));
		all.add(new Heading(Text.tr("ui.null.gear", "What they wear and carry")));

		for (NullKit kit : NullKit.values()) {
			all.add(gearRow(kit));
		}

		all.add(new Heading(Text.tr("ui.null.here", "Here now: %s of %s", view.members().size(), view.most())));

		if (view.members().isEmpty()) {
			all.add(new Label(Text.tr("ui.null.none", "There are no null members.")).colour(Theme.textMuted()));
		}

		view.members().forEach(member -> all.add(new EntryRow(Picture.ofPlayer(member.body()), Text.plain(member.name()), describe(member))
			.button(new UiButton(Text.tr("ui.null.remove", "Send away"), () -> Console.run("/omen null remove " + member.id())))));
		this.rows.setRows(all);
	}

	private EntryRow bossRow(View.Nulls view) {
		EntryRow row = new EntryRow(Items.NETHER_STAR, Text.tr("ui.null.boss_name", "Commander boss fight"),
			view.boss().orElseGet(() -> Text.tr("ui.null.boss_hint", "One named commander with several phases, and a reward for whoever beats it")));

		if (ClientState.has(Nodes.settings(NullBossSettings.PAGE))) {
			row.button(new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(NullBossSettings.PAGE)));
		}

		if (view.boss().isPresent()) {
			return row.button(new UiButton(Text.tr("ui.grace.stop", "Stop"), () -> Console.run("/omen null boss stop")).look(UiButton.Look.DANGER));
		}

		UiButton start = new UiButton(Text.tr("ui.null.boss_start", "Start..."), NullPage::askBoss).look(UiButton.Look.PRIMARY);
		start.active = view.available();
		return row.button(start);
	}

	private static EntryRow gearRow(NullKit kit) {
		return new EntryRow(switch (kit) {
			case SOLDIER -> Items.NETHERITE_SWORD;
			case DIVER -> Items.MACE;
			case ARCHER -> Items.BOW;
			case HEALER -> Items.SPLASH_POTION;
			case CART -> Items.TNT_MINECART;
			case COMMANDER -> Items.NETHERITE_CHESTPLATE;
			case BOSS -> Items.NETHER_STAR;
		}, kit.displayName(), Text.tr("ui.null.gear.items", "Armour, weapons and shield, with enchantments and trims, and what else they carry"))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new NullGearPage(kit))));
	}

	/** Everything about one in a line. */
	private static Component describe(View.NullInfo member) {
		Component leader = member.leader().isEmpty() ? Text.tr("null.no_leader", "nobody") : Text.plain(member.leader());

		return member.fullHealth() == 0
			? Text.tr("ui.null.entry_away", "%s, led by %s, %s", member.kind(), leader, member.doing())
			: Text.tr("ui.null.entry", "%s, led by %s, %s, %s of %s hearts", member.kind(), leader, member.doing(), hearts(member.health()), hearts(member.fullHealth()));
	}

	private static String hearts(int health) {
		return health % HEALTH_PER_HEART == 0 ? String.valueOf(health / HEALTH_PER_HEART) : health / HEALTH_PER_HEART + ".5";
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
