package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Admin tools, each with its own permission. The Admin tab shows them by section and in this order. */
public enum AdminTool {
	PLAYERS(Section.PLAYERS, "players", "Players", "See who is online, their roles, and what they may do.", Items.PLAYER_HEAD),
	ROLES(Section.PLAYERS, "roles", "Manage roles", "Create, change and delete roles, and choose who is in them.", Items.NAME_TAG),
	ACCESS(Section.PLAYERS, "access", "Manage access", "Give or take permissions of single players.", Items.TRIPWIRE_HOOK),
	LOADOUTS(Section.PLAYERS, "loadouts", "Loadouts", "Save sets of abilities and traits, and give them to players and roles at once.", Items.ARMOR_STAND),
	PREVIEW(Section.PLAYERS, "preview", "Preview as player", "See the Omen screen the way a player or role sees it, without changing anything.", Items.ENDER_PEARL),
	SEE_HIDDEN(Section.PLAYERS, "see_hidden", "See hidden players", "See who is cloaked or disguised, and the real names of everyone. Can be switched off to see what others see.", Items.SPYGLASS),
	USE_FOR(Section.PLAYERS, "use_for", "Use for others", "Use a feature as another player.", Items.LEAD),
	LIVES(Section.PLAYERS, "lives", "Lives", "Give, take and set lives, read the life and health log, and undo entries of it.", Items.TOTEM_OF_UNDYING),
	REVEAL(Section.PLAYERS, "reveal", "Reveal person", "See who is really behind an entry of the life log that was made while cloaked or disguised.", Items.ENDER_EYE),
	LOCKDOWN(Section.MODERATION, "lockdown", "Lockdown", "Stop a player from using anything in Omen.", Items.IRON_BARS),
	FREEZE(Section.MODERATION, "freeze", "Freeze players", "Keep a player where they are. They cannot do anything, and nothing can hurt them.", Items.ICE),
	PUNISH(Section.MODERATION, "punish", "Punishments", "Warn, mute, kick and ban players, and read what happened before.", Items.WOODEN_AXE),
	ADMIN_CHAT(Section.MODERATION, "admin_chat", "Admin chat", "Read and write in a chat that only people with this permission see.", Items.WRITABLE_BOOK),
	BLOCK_LOG(Section.MODERATION, "block_log", "Block and chest logs", "See who placed and broke blocks, and who took things out of chests.", Items.SPYGLASS),
	ROLLBACK(Section.MODERATION, "rollback", "Rollback", "Undo what one player changed in an area.", Items.CLOCK),
	CHEAT_FLAGS(Section.MODERATION, "cheat_flags", "Cheat flags", "Get a message when a player does something that is not possible, and read older ones.", Items.REDSTONE_TORCH),
	REPLAY(Section.MODERATION, "replay", "Death replays", "Watch the last seconds before anyone's death. Players can always see their own.", Items.RECOVERY_COMPASS),
	AUDIT(Section.MODERATION, "audit", "Audit log", "Read what admins did.", Items.WRITABLE_BOOK),
	GRACE(Section.WORLD, "grace", "Grace period", "Start and stop a time in which players cannot hurt each other.", Items.WHITE_BANNER),
	BORDER(Section.WORLD, "border", "World border", "Change the size and middle of the world border, and start its stages.", Items.BARRIER),
	ITEMS(Section.ITEMS, "items", "Omen items", "Make items that use an ability, change them, and give them to players.", Items.BLAZE_ROD),
	WEAPONS(Section.ITEMS, "weapons", "Super weapons", "Make super weapons, change them, give them to players, and stop everything that is in the air.", Items.FISHING_ROD),
	FIRE_WEAPONS(Section.ITEMS, "fire_weapons", "Use super weapons", "Use super weapons that need a permission.", Items.FIRE_CHARGE),
	RECIPES(Section.ITEMS, "recipes", "Custom recipes", "Make new recipes for crafting tables, furnaces, campfires and stonecutters.", Items.CRAFTING_TABLE),
	MACES(Section.ITEMS, "maces", "Mace tracker", "See how many maces there are and where each one was last seen.", Items.MACE),
	NULL(Section.NULL, "null", "Null", "Make null members, see who leads them, give them orders, choose what they wear, start raids, and send them away.", Items.WITHER_SKELETON_SKULL),
	MOVES(Section.NULL, "moves", "Learned moves", "Record what you do in a fight, such as an elytra dive with a mace, and choose which null members do the same.", Items.ELYTRA),
	NULL_EVERYONE(Section.NULL, "null_everyone", "Null: attack everyone", "Give null members the order to attack everyone near.", Items.NETHERITE_SWORD),
	TEAMS(Section.EVENTS, "teams", "Teams", "Make teams, choose who is in them, and switch friendly fire on or off.", Items.WHITE_BANNER),
	ARENAS(Section.EVENTS, "arenas", "Arenas", "Mark areas with their own rules, save them, and put them back how they were.", Items.IRON_SWORD),
	TITLES(Section.EVENTS, "titles", "Titles and countdowns", "Show big titles, boss bars and countdowns, and play sounds, for everyone or a group.", Items.BELL),
	SCOREBOARD(Section.EVENTS, "scoreboard", "Scoreboard and timer", "Show a sidebar with points, lives and the time that is left, and give points.", Items.OAK_SIGN),
	ROLE_DRAW(Section.EVENTS, "role_draw", "Role draw", "Give secret roles such as hunter or traitor to random players, and see who got what.", Items.FILLED_MAP),
	SNAPSHOTS(Section.EVENTS, "snapshots", "Snapshots", "Save the inventory, health and place of players, and give everything back once.", Items.ENDER_CHEST),
	POLLS(Section.EVENTS, "polls", "Polls", "Ask players something, and see the votes while they come in.", Items.PAPER),
	PANIC(Section.SERVER, "panic", "Panic button", "Turn off every ability for everyone.", Items.BELL),
	PRESETS(Section.SERVER, "presets", "Settings presets", "Save all settings under a name, and switch between them.", Items.BUNDLE),
	CONSOLE(Section.SERVER, "console", "Admin console", "Watch what admins do while it happens, with a command line under it.", Items.COMMAND_BLOCK),
	BOTS(Section.SERVER, "bots", "Test dummies", "Make bots that can be hit, or that hit back, to try things out alone.", Items.TARGET);

	/** The headings of the Admin tab, in this order. Ones without a tool are not shown. */
	public enum Section {
		PLAYERS("players", "Players and access"),
		MODERATION("moderation", "Moderation and logs"),
		WORLD("world", "World and mobs"),
		ITEMS("items", "Items and weapons"),
		NULL("null", "Null"),
		EVENTS("events", "Events"),
		SERVER("server", "Server");

		private final String id;
		private final String name;

		Section(String id, String name) {
			this.id = id;
			this.name = name;
		}

		public Component displayName() {
			return Text.tr("admin.section." + this.id, this.name);
		}
	}

	private final Section section;
	private final String id;
	private final String name;
	private final String description;
	private final Item icon;

	AdminTool(Section section, String id, String name, String description, Item icon) {
		this.section = section;
		this.id = id;
		this.name = name;
		this.description = description;
		this.icon = icon;
	}

	public String id() {
		return this.id;
	}

	public Section section() {
		return this.section;
	}

	public static @Nullable AdminTool find(String id) {
		for (AdminTool tool : values()) {
			if (tool.id.equals(id)) {
				return tool;
			}
		}

		return null;
	}

	public Item icon() {
		return this.icon;
	}

	/** If there is something to open. The others only are permissions. */
	public boolean hasPage() {
		return this != FIRE_WEAPONS && this != NULL_EVERYONE;
	}

	public String node() {
		return Nodes.ADMIN + this.id;
	}

	public Component displayName() {
		return Text.tr("admin." + this.id, this.name);
	}

	public Component description() {
		return Text.tr("admin." + this.id + ".description", this.description);
	}
}
