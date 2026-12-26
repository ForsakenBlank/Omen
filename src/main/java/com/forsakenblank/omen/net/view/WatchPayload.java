package com.forsakenblank.omen.net.view;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;

/**
 * A player has something open in the UI that needs to know what is on the server. They get it now, and again every time it
 * changes, until they ask for something else.
 *
 * @param request comes back with the answer, so that a late answer is not mistaken for this one
 * @param target  what exactly, such as the ID of a settings page
 * @param page    for what is shown in pages, starting at 1
 */
public record WatchPayload(int request, Kind kind, String target, int page) implements CustomPacketPayload {
	private static final int MAX_TARGET_LENGTH = 250;

	public static final Type<WatchPayload> TYPE = new Type<>(Omen.id("watch"));
	public static final StreamCodec<ByteBuf, WatchPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, WatchPayload::request,
		Kind.CODEC, WatchPayload::kind,
		ByteBufCodecs.stringUtf8(MAX_TARGET_LENGTH), WatchPayload::target,
		ByteBufCodecs.VAR_INT, WatchPayload::page,
		WatchPayload::new);

	@Override
	public Type<WatchPayload> type() {
		return TYPE;
	}

	/** What can be watched, with what goes in the target. */
	public enum Kind {
		NOTHING,
		/** The values of a settings page for the whole server. The target is the page. */
		SETTINGS,
		/** The values that count for the player who asks. The target is the page. */
		OWN_SETTINGS,
		/** The values that count for one player. The target is the page, a colon, and the UUID. */
		PLAYER_SETTINGS,
		PLAYERS,
		/** The target is a name or UUID. */
		PLAYER,
		ROLES,
		/** The target is a role ID after {@link #ROLE}, a name or UUID after {@link #PLAYER_PREFIX}, or empty when nothing is chosen yet. */
		ACCESS,
		LOCKDOWN,
		/** The target is the name of a player, or empty for everyone. Does not follow along. */
		AUDIT,
		/** The newest entries of the audit log. */
		CONSOLE,
		PRESETS,
		/** The pages of the player who asks. The target is what to search for, or empty. What was found does not follow along. */
		VOID_CHEST,
		/** The homes of the player who asks. */
		HOMES,
		/** Every test dummy. */
		DUMMIES,
		/** The life log in pages. The target is a player name, or empty for everyone. */
		LIFE_LOG,
		/** Everyone the player who asks can watch. */
		WATCHABLE,
		/** The deaths that the player who asks can watch. */
		REPLAYS,
		/** Every mace, in pages. */
		MACES,
		/** The recipes of the server, in pages. The target is what to search for, after {@link #ONLY_OFF} for only the ones that are off. */
		RECIPES,
		GRACE,
		BORDER,
		/** Everyone online, with who is frozen, and the test dummies. */
		FROZEN,
		/** The history of punishments in pages. The target is a name or UUID, or empty for everyone. */
		PUNISHMENTS,
		/** The block and chest logs in pages. The target is a {@code LogQuery}. New entries do not show up by themselves. */
		BLOCK_LOG,
		/** What waits for an answer, what is running, and what happened. */
		ROLLBACKS,
		/** What the cheat flags found, in pages. The target is a name or UUID, or empty for everyone. */
		FLAGS,
		ADMIN_CHAT,
		/** The values of a settings page for a role. The target is the page, a colon, and the role ID. */
		ROLE_SETTINGS,
		/** Every loadout, and the last times one was given. */
		LOADOUTS,
		/** Every team with its members. */
		TEAMS,
		/** Every arena, and what the player who asks has selected. */
		ARENAS,
		/** The boss bars and countdowns that run. */
		SHOWS,
		/** The sidebar and the timer. */
		SCOREBOARD,
		/** The roles that can be drawn, and who got what. */
		ROLE_DRAW,
		SNAPSHOTS,
		/** The polls for the player who asks, or all of them for whoever may start polls. */
		POLLS,
		/** Every saved Omen item with its settings. */
		ITEMS,
		/** Every super weapon with its settings. */
		WEAPONS,
		/** The uses of super weapons in pages. The target is a name or UUID, or empty for everyone. */
		WEAPON_LOG,
		/** How many there are of every super weapon, and where each one is, in pages. */
		WEAPON_TRACKER,
		/** Every custom recipe, and the Omen items that can go in one. */
		OWN_RECIPES,
		/** Every null member. */
		NULLS,
		/** What one kind of null members wears. The target is the ID of the {@code NullKit}. */
		NULL_GEAR,
		/** What the null members do who the player who asks leads. */
		NULL_ORDERS,
		/** Every move that null members learned, with its settings. */
		MOVES;

		public static final String ROLE = "role:";
		public static final String PLAYER_PREFIX = "player:";
		public static final String ONLY_OFF = "off:";
		private static final StreamCodec<ByteBuf, Kind> CODEC = ByteBufCodecs.idMapper(
			ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Kind::ordinal);
	}
}
