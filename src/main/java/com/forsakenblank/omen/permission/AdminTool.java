package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Admin tools, each with its own permission. */
public enum AdminTool {
	PLAYERS("players", "Players", "See who is online, their roles, and what they may do.", Items.PLAYER_HEAD),
	ROLES("roles", "Manage roles", "Create, change and delete roles, and choose who is in them.", Items.NAME_TAG),
	ACCESS("access", "Manage access", "Give or take permissions of single players.", Items.TRIPWIRE_HOOK),
	LOCKDOWN("lockdown", "Lockdown", "Stop a player from using anything in Omen.", Items.IRON_BARS),
	PANIC("panic", "Panic button", "Turn off every ability for everyone.", Items.BELL),
	PRESETS("presets", "Settings presets", "Save all settings under a name, and switch between them.", Items.BUNDLE),
	AUDIT("audit", "Audit log", "Read what admins did.", Items.WRITABLE_BOOK),
	BOTS("bots", "Test dummies", "Make bots that can be hit, or that hit back, to try things out alone.", Items.TARGET),
	CONSOLE("console", "Admin console", "Watch what admins do while it happens, with a command line under it.", Items.COMMAND_BLOCK),
	SEE_HIDDEN("see_hidden", "See hidden players", "See who is cloaked or disguised, and the real names of everyone. Can be switched off to see what others see.", Items.SPYGLASS),
	USE_FOR("use_for", "Use for others", "Use a feature as another player.", Items.LEAD),
	LIVES("lives", "Lives", "Give, take and set lives, read the life and health log, and undo entries of it.", Items.TOTEM_OF_UNDYING),
	REVEAL("reveal", "Reveal person", "See who is really behind an entry of the life log that was made while cloaked or disguised.", Items.ENDER_EYE),
	REPLAY("replay", "Death replays", "Watch the last seconds before anyone's death. Players can always see their own.", Items.RECOVERY_COMPASS),
	MACES("maces", "Mace tracker", "See how many maces there are and where each one was last seen.", Items.MACE),
	GRACE("grace", "Grace period", "Start and stop a time in which players cannot hurt each other.", Items.WHITE_BANNER),
	BORDER("border", "World border", "Change the size and middle of the world border, and start its stages.", Items.BARRIER),
	FREEZE("freeze", "Freeze players", "Keep a player where they are. They cannot do anything, and nothing can hurt them.", Items.ICE),
	PUNISH("punish", "Punishments", "Warn, mute, kick and ban players, and read what happened before.", Items.WOODEN_AXE),
	BLOCK_LOG("block_log", "Block and chest logs", "See who placed and broke blocks, and who took things out of chests.", Items.SPYGLASS),
	ROLLBACK("rollback", "Rollback", "Undo what one player changed in an area.", Items.CLOCK),
	CHEAT_FLAGS("cheat_flags", "Cheat flags", "Get a message when a player does something that is not possible, and read older ones.", Items.REDSTONE_TORCH),
	ADMIN_CHAT("admin_chat", "Admin chat", "Read and write in a chat that only people with this permission see.", Items.WRITABLE_BOOK),
	LOADOUTS("loadouts", "Loadouts", "Save sets of abilities and traits, and give them to players and roles at once.", Items.ARMOR_STAND),
	TEAMS("teams", "Teams", "Make teams, choose who is in them, and switch friendly fire on or off.", Items.WHITE_BANNER),
	ARENAS("arenas", "Arenas", "Mark areas with their own rules, save them, and put them back how they were.", Items.IRON_SWORD),
	TITLES("titles", "Titles and countdowns", "Show big titles, boss bars and countdowns, and play sounds, for everyone or a group.", Items.BELL),
	SCOREBOARD("scoreboard", "Scoreboard and timer", "Show a sidebar with points, lives and the time that is left, and give points.", Items.OAK_SIGN),
	ROLE_DRAW("role_draw", "Role draw", "Give secret roles such as hunter or traitor to random players, and see who got what.", Items.FILLED_MAP),
	SNAPSHOTS("snapshots", "Snapshots", "Save the inventory, health and place of players, and give everything back once.", Items.ENDER_CHEST),
	POLLS("polls", "Polls", "Ask players something, and see the votes while they come in.", Items.PAPER),
	PREVIEW("preview", "Preview as player", "See the Omen screen the way a player or role sees it, without changing anything.", Items.ENDER_PEARL);

	private final String id;
	private final String name;
	private final String description;
	private final Item icon;

	AdminTool(String id, String name, String description, Item icon) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.icon = icon;
	}

	public String id() {
		return this.id;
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
