package com.forsakenblank.omen.net.view;

import com.forsakenblank.omen.items.recipe.Part;
import com.forsakenblank.omen.items.recipe.RecipeKind;
import com.forsakenblank.omen.permission.Grant;
import com.forsakenblank.omen.setting.SettingType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** Something on the server that is shown in the UI. Made by {@link ViewService}, and only holds what the player may see. */
public sealed interface View {
	StreamCodec<RegistryFriendlyByteBuf, Item> ITEM_CODEC = ByteBufCodecs.registry(Registries.ITEM);
	StreamCodec<RegistryFriendlyByteBuf, View> CODEC = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().dispatch(View::number, View::codec);

	/** Tells the kinds apart in a packet. */
	private int number() {
		return switch (this) {
			case Refused view -> 0;
			case Settings view -> 1;
			case Players view -> 2;
			case Roles view -> 3;
			case OfAccess view -> 4;
			case Audit view -> 5;
			case Presets view -> 6;
			case VoidChest view -> 7;
			case Homes view -> 8;
			case Dummies view -> 9;
			case LifeLog view -> 10;
			case Watchable view -> 11;
			case Replays view -> 12;
			case Maces view -> 13;
			case Recipes view -> 14;
			case Grace view -> 15;
			case Border view -> 16;
			case Punishments view -> 17;
			case BlockLog view -> 18;
			case Rollbacks view -> 19;
			case Flags view -> 20;
			case AdminChat view -> 21;
			case Loadouts view -> 22;
			case Teams view -> 23;
			case Arenas view -> 24;
			case Shows view -> 25;
			case Board view -> 26;
			case Draw view -> 27;
			case Snapshots view -> 28;
			case Polls view -> 29;
			case Items view -> 30;
			case OwnRecipes view -> 31;
			case WeaponLog view -> 32;
			case Nulls view -> 33;
			case NullGear view -> 34;
			case NullOrders view -> 35;
			case WeaponTracker view -> 36;
			case Moves view -> 37;
		};
	}

	private static StreamCodec<? super RegistryFriendlyByteBuf, ? extends View> codec(int number) {
		return switch (number) {
			case 0 -> Refused.CODEC;
			case 1 -> Settings.CODEC;
			case 2 -> Players.CODEC;
			case 3 -> Roles.CODEC;
			case 4 -> OfAccess.CODEC;
			case 5 -> Audit.CODEC;
			case 6 -> Presets.CODEC;
			case 7 -> VoidChest.CODEC;
			case 8 -> Homes.CODEC;
			case 9 -> Dummies.CODEC;
			case 10 -> LifeLog.CODEC;
			case 11 -> Watchable.CODEC;
			case 12 -> Replays.CODEC;
			case 13 -> Maces.CODEC;
			case 14 -> Recipes.CODEC;
			case 15 -> Grace.CODEC;
			case 16 -> Border.CODEC;
			case 17 -> Punishments.CODEC;
			case 18 -> BlockLog.CODEC;
			case 19 -> Rollbacks.CODEC;
			case 20 -> Flags.CODEC;
			case 21 -> AdminChat.CODEC;
			case 22 -> Loadouts.CODEC;
			case 23 -> Teams.CODEC;
			case 24 -> Arenas.CODEC;
			case 25 -> Shows.CODEC;
			case 26 -> Board.CODEC;
			case 27 -> Draw.CODEC;
			case 28 -> Snapshots.CODEC;
			case 29 -> Polls.CODEC;
			case 30 -> Items.CODEC;
			case 31 -> OwnRecipes.CODEC;
			case 32 -> WeaponLog.CODEC;
			case 33 -> Nulls.CODEC;
			case 34 -> NullGear.CODEC;
			case 35 -> NullOrders.CODEC;
			case 36 -> WeaponTracker.CODEC;
			case 37 -> Moves.CODEC;
			default -> throw new DecoderException("Unknown view " + number);
		};
	}

	/** It cannot be shown, such as when the player lost access or the role was deleted. */
	record Refused(Component reason) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Refused> CODEC = StreamCodec.composite(
			ComponentSerialization.TRUSTED_STREAM_CODEC, Refused::reason,
			Refused::new);
	}

	/**
	 * @param values  by setting key and written as text
	 * @param changed the keys of the settings that have a value of their own here
	 * @param roles   the roles that values can be set for, or empty when the player may not
	 */
	record Settings(boolean canEdit, Map<String, String> values, List<String> changed, List<RoleTag> roles) implements View {
		private static final StreamCodec<ByteBuf, Settings> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Settings::canEdit,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(SettingType.MAX_TEXT)), Settings::values,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Settings::changed,
			RoleTag.CODEC.apply(ByteBufCodecs.list()), Settings::roles,
			Settings::new);
	}

	/**
	 * @param roles     every role, from the highest priority to the lowest
	 * @param temporary what the player has for a time. Only filled when this is about one player
	 */
	record Players(List<PlayerInfo> players, List<RoleTag> roles, List<TempInfo> temporary) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Players> CODEC = StreamCodec.composite(
			PlayerInfo.CODEC.apply(ByteBufCodecs.list()), Players::players,
			RoleTag.CODEC.apply(ByteBufCodecs.list()), Players::roles,
			TempInfo.CODEC.apply(ByteBufCodecs.list()), Players::temporary,
			Players::new);
	}

	/**
	 * A role or ability for a time.
	 *
	 * @param role   if it is a role
	 * @param target the ID of the role or feature
	 * @param left   milliseconds still to go when this was sent
	 */
	record TempInfo(boolean role, String target, Component name, long left, boolean paused) {
		private static final StreamCodec<RegistryFriendlyByteBuf, TempInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, TempInfo::role,
			ByteBufCodecs.STRING_UTF8, TempInfo::target,
			ComponentSerialization.TRUSTED_STREAM_CODEC, TempInfo::name,
			ByteBufCodecs.VAR_LONG, TempInfo::left,
			ByteBufCodecs.BOOL, TempInfo::paused,
			TempInfo::new);
	}

	/**
	 * @param roles    every role, for giving a loadout to one
	 * @param history  the last times one was given, newest first
	 */
	record Loadouts(List<LoadoutInfo> loadouts, List<RoleTag> roles, List<LoadoutGiven> history) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Loadouts> CODEC = StreamCodec.composite(
			LoadoutInfo.CODEC.apply(ByteBufCodecs.list()), Loadouts::loadouts,
			RoleTag.CODEC.apply(ByteBufCodecs.list()), Loadouts::roles,
			LoadoutGiven.CODEC.apply(ByteBufCodecs.list()), Loadouts::history,
			Loadouts::new);
	}

	/** @param levels the levels of each ability and trait in it, as bits, by feature ID */
	record LoadoutInfo(String id, String name, Map<String, Integer> levels) {
		private static final StreamCodec<ByteBuf, LoadoutInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, LoadoutInfo::id,
			ByteBufCodecs.STRING_UTF8, LoadoutInfo::name,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), LoadoutInfo::levels,
			LoadoutInfo::new);
	}

	/** @param time in milliseconds */
	record LoadoutGiven(int number, long time, String by, Component what) {
		private static final StreamCodec<RegistryFriendlyByteBuf, LoadoutGiven> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, LoadoutGiven::number,
			ByteBufCodecs.VAR_LONG, LoadoutGiven::time,
			ByteBufCodecs.STRING_UTF8, LoadoutGiven::by,
			ComponentSerialization.TRUSTED_STREAM_CODEC, LoadoutGiven::what,
			LoadoutGiven::new);
	}

	/**
	 * @param version the Omen version on their game, or empty
	 * @param look    what is different about how others see them. Empty for who may not know that
	 * @param roles   the IDs of their roles, without Default
	 * @param lives   the lives left, or -1 when lives are off
	 * @param frozen  who froze them
	 */
	record PlayerInfo(UUID id, String name, boolean online, boolean owner, String version, List<String> roles, Optional<LockInfo> lock, Optional<Component> look, int lives, Optional<LockInfo> frozen) {
		private static final StreamCodec<RegistryFriendlyByteBuf, PlayerInfo> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, PlayerInfo::id,
			ByteBufCodecs.STRING_UTF8, PlayerInfo::name,
			ByteBufCodecs.BOOL, PlayerInfo::online,
			ByteBufCodecs.BOOL, PlayerInfo::owner,
			ByteBufCodecs.STRING_UTF8, PlayerInfo::version,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), PlayerInfo::roles,
			ByteBufCodecs.optional(LockInfo.CODEC), PlayerInfo::lock,
			ComponentSerialization.TRUSTED_OPTIONAL_STREAM_CODEC, PlayerInfo::look,
			ByteBufCodecs.VAR_INT, PlayerInfo::lives,
			ByteBufCodecs.optional(LockInfo.CODEC), PlayerInfo::frozen,
			PlayerInfo::new);
	}

	/** @param since in milliseconds */
	record LockInfo(String by, long since) {
		private static final StreamCodec<ByteBuf, LockInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, LockInfo::by,
			ByteBufCodecs.VAR_LONG, LockInfo::since,
			LockInfo::new);
	}

	record RoleTag(String id, String name, int colour) {
		private static final StreamCodec<ByteBuf, RoleTag> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, RoleTag::id,
			ByteBufCodecs.STRING_UTF8, RoleTag::name,
			ByteBufCodecs.INT, RoleTag::colour,
			RoleTag::new);

		public MutableComponent displayName() {
			return Component.literal(this.name).withColor(this.colour);
		}
	}

	/** From the highest priority to the lowest. */
	record Roles(List<RoleInfo> roles) implements View {
		private static final StreamCodec<ByteBuf, Roles> CODEC = StreamCodec.composite(
			RoleInfo.CODEC.apply(ByteBufCodecs.list()), Roles::roles,
			Roles::new);
	}

	/** @param inherits the IDs of the roles it copies */
	record RoleInfo(RoleTag tag, List<String> inherits, List<Member> members) {
		private static final StreamCodec<ByteBuf, RoleInfo> CODEC = StreamCodec.composite(
			RoleTag.CODEC, RoleInfo::tag,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), RoleInfo::inherits,
			Member.CODEC.apply(ByteBufCodecs.list()), RoleInfo::members,
			RoleInfo::new);
	}

	record Member(UUID id, String name) {
		private static final StreamCodec<ByteBuf, Member> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Member::id,
			ByteBufCodecs.STRING_UTF8, Member::name,
			Member::new);
	}

	/**
	 * The permissions of a role or player.
	 *
	 * @param name   who it is about. Empty when nothing is chosen yet
	 * @param fixed  true for the owner, who always has everything
	 * @param own    what is set on the role or player itself
	 * @param result what counts in the end
	 * @param roles  every role, for choosing another one
	 */
	record OfAccess(Component name, boolean fixed, Map<String, Grant> own, Map<String, Result> result, List<RoleTag> roles) implements View {
		private static final StreamCodec<ByteBuf, Grant> GRANT_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Grant::allow,
			ByteBufCodecs.VAR_INT, Grant::levels,
			ByteBufCodecs.BOOL, Grant::edit,
			Grant::new);
		private static final StreamCodec<RegistryFriendlyByteBuf, OfAccess> CODEC = StreamCodec.composite(
			ComponentSerialization.TRUSTED_STREAM_CODEC, OfAccess::name,
			ByteBufCodecs.BOOL, OfAccess::fixed,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, GRANT_CODEC), OfAccess::own,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, Result.CODEC), OfAccess::result,
			RoleTag.CODEC.apply(ByteBufCodecs.list()), OfAccess::roles,
			OfAccess::new);
	}

	/** @param source what decided it */
	record Result(boolean allowed, int levels, boolean edit, Component source) {
		private static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Result::allowed,
			ByteBufCodecs.VAR_INT, Result::levels,
			ByteBufCodecs.BOOL, Result::edit,
			ComponentSerialization.TRUSTED_STREAM_CODEC, Result::source,
			Result::new);
	}

	/**
	 * @param entries newest first
	 * @param more    if there are older ones
	 */
	record Audit(List<AuditLine> entries, boolean more) implements View {
		private static final StreamCodec<ByteBuf, Audit> CODEC = StreamCodec.composite(
			AuditLine.CODEC.apply(ByteBufCodecs.list()), Audit::entries,
			ByteBufCodecs.BOOL, Audit::more,
			Audit::new);
	}

	/** @param time in milliseconds */
	record AuditLine(long time, String actor, String action, String target, String before, String after) {
		private static final StreamCodec<ByteBuf, AuditLine> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, AuditLine::time,
			ByteBufCodecs.STRING_UTF8, AuditLine::actor,
			ByteBufCodecs.STRING_UTF8, AuditLine::action,
			ByteBufCodecs.STRING_UTF8, AuditLine::target,
			ByteBufCodecs.STRING_UTF8, AuditLine::before,
			ByteBufCodecs.STRING_UTF8, AuditLine::after,
			AuditLine::new);
	}

	record Presets(List<PresetInfo> presets) implements View {
		private static final StreamCodec<ByteBuf, Presets> CODEC = StreamCodec.composite(
			PresetInfo.CODEC.apply(ByteBufCodecs.list()), Presets::presets,
			Presets::new);
	}

	/**
	 * @param settings    how many settings in it differ from the defaults
	 * @param differences how many settings change when it is used now
	 */
	record PresetInfo(String id, String name, int settings, int differences) {
		private static final StreamCodec<ByteBuf, PresetInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, PresetInfo::id,
			ByteBufCodecs.STRING_UTF8, PresetInfo::name,
			ByteBufCodecs.VAR_INT, PresetInfo::settings,
			ByteBufCodecs.VAR_INT, PresetInfo::differences,
			PresetInfo::new);
	}

	/**
	 * @param pages    how many pages there are
	 * @param labels   the pages that have a name or icon of their own
	 * @param searched what was searched for, or empty when all pages are shown
	 */
	record VoidChest(int pages, List<PageInfo> labels, String searched, List<FoundItem> found) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, VoidChest> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VoidChest::pages,
			PageInfo.CODEC.apply(ByteBufCodecs.list()), VoidChest::labels,
			ByteBufCodecs.STRING_UTF8, VoidChest::searched,
			FoundItem.CODEC.apply(ByteBufCodecs.list()), VoidChest::found,
			VoidChest::new);
	}

	/** @param name empty when it has none */
	record PageInfo(int number, String name, Optional<Item> icon) {
		private static final StreamCodec<RegistryFriendlyByteBuf, PageInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, PageInfo::number,
			ByteBufCodecs.STRING_UTF8, PageInfo::name,
			ByteBufCodecs.optional(ITEM_CODEC), PageInfo::icon,
			PageInfo::new);
	}

	/** @param inside the name of the box or bundle it is in */
	record FoundItem(int page, Item item, Component name, Optional<Component> inside, int count) {
		private static final StreamCodec<RegistryFriendlyByteBuf, FoundItem> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, FoundItem::page,
			ITEM_CODEC, FoundItem::item,
			ComponentSerialization.TRUSTED_STREAM_CODEC, FoundItem::name,
			ComponentSerialization.TRUSTED_OPTIONAL_STREAM_CODEC, FoundItem::inside,
			ByteBufCodecs.VAR_INT, FoundItem::count,
			FoundItem::new);
	}

	/** @param most how many homes this player can have */
	record Homes(int most, List<HomeInfo> homes) implements View {
		private static final StreamCodec<ByteBuf, Homes> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Homes::most,
			HomeInfo.CODEC.apply(ByteBufCodecs.list()), Homes::homes,
			Homes::new);
	}

	record HomeInfo(String name, String world, BlockPos place) {
		private static final StreamCodec<ByteBuf, HomeInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, HomeInfo::name,
			ByteBufCodecs.STRING_UTF8, HomeInfo::world,
			BlockPos.STREAM_CODEC, HomeInfo::place,
			HomeInfo::new);
	}

	/** @param available false when Carpet could not be loaded */
	record Dummies(boolean available, List<DummyInfo> dummies) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Dummies> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Dummies::available,
			DummyInfo.CODEC.apply(ByteBufCodecs.list()), Dummies::dummies,
			Dummies::new);
	}

	/**
	 * @param id            for its face, which the game only has while it is near
	 * @param health        the half hearts it has now
	 * @param hitsPerSecond 0 when it does not hit back
	 * @param gear          in the order of {@code Dummy.SLOTS}
	 * @param follows       the name of a player, or empty
	 */
	record DummyInfo(UUID id, String name, int health, int hearts, double hitsPerSecond, List<Optional<Item>> gear, String follows) {
		private static final StreamCodec<RegistryFriendlyByteBuf, DummyInfo> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, DummyInfo::id,
			ByteBufCodecs.STRING_UTF8, DummyInfo::name,
			ByteBufCodecs.VAR_INT, DummyInfo::health,
			ByteBufCodecs.VAR_INT, DummyInfo::hearts,
			ByteBufCodecs.DOUBLE, DummyInfo::hitsPerSecond,
			ByteBufCodecs.optional(ITEM_CODEC).apply(ByteBufCodecs.list()), DummyInfo::gear,
			ByteBufCodecs.STRING_UTF8, DummyInfo::follows,
			DummyInfo::new);
	}

	/**
	 * A page of the life and health log, newest first.
	 *
	 * @param more if there are older ones
	 */
	record LifeLog(List<LifeLine> entries, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, LifeLog> CODEC = StreamCodec.composite(
			LifeLine.CODEC.apply(ByteBufCodecs.list()), LifeLog::entries,
			ByteBufCodecs.BOOL, LifeLog::more,
			LifeLog::new);
	}

	/**
	 * @param time   in milliseconds
	 * @param text   without the real names of anyone who was hidden
	 * @param hidden if someone in it was hidden or disguised
	 */
	record LifeLine(String id, long time, Component text, boolean hidden, boolean undone, boolean undoable) {
		private static final StreamCodec<RegistryFriendlyByteBuf, LifeLine> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, LifeLine::id,
			ByteBufCodecs.VAR_LONG, LifeLine::time,
			ComponentSerialization.TRUSTED_STREAM_CODEC, LifeLine::text,
			ByteBufCodecs.BOOL, LifeLine::hidden,
			ByteBufCodecs.BOOL, LifeLine::undone,
			ByteBufCodecs.BOOL, LifeLine::undoable,
			LifeLine::new);
	}

	/** @param watching if the player watches something now, also when that is a replay */
	record Watchable(boolean watching, List<WatchInfo> players) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Watchable> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Watchable::watching,
			WatchInfo.CODEC.apply(ByteBufCodecs.list()), Watchable::players,
			Watchable::new);
	}

	/**
	 * @param look  for the face. Not who they really are when they look like someone else
	 * @param world the dimension they are in
	 * @param lives the lives left, or -1 when there is nothing to show
	 */
	record WatchInfo(UUID look, String name, String world, int lives, boolean watched) {
		private static final StreamCodec<ByteBuf, WatchInfo> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, WatchInfo::look,
			ByteBufCodecs.STRING_UTF8, WatchInfo::name,
			ByteBufCodecs.STRING_UTF8, WatchInfo::world,
			ByteBufCodecs.VAR_INT, WatchInfo::lives,
			ByteBufCodecs.BOOL, WatchInfo::watched,
			WatchInfo::new);
	}

	/**
	 * @param watching if the player watches something now
	 * @param replays  newest first
	 */
	record Replays(boolean watching, List<ReplayInfo> replays) implements View {
		private static final StreamCodec<ByteBuf, Replays> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Replays::watching,
			ReplayInfo.CODEC.apply(ByteBufCodecs.list()), Replays::replays,
			Replays::new);
	}

	/** @param time in milliseconds */
	record ReplayInfo(UUID player, String name, String world, long time) {
		private static final StreamCodec<ByteBuf, ReplayInfo> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, ReplayInfo::player,
			ByteBufCodecs.STRING_UTF8, ReplayInfo::name,
			ByteBufCodecs.STRING_UTF8, ReplayInfo::world,
			ByteBufCodecs.VAR_LONG, ReplayInfo::time,
			ReplayInfo::new);
	}

	/**
	 * @param count how many there are
	 * @param limit how many there may be, or 0 when there is no limit
	 */
	record Maces(int count, int limit, List<MaceInfo> maces, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Maces> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Maces::count,
			ByteBufCodecs.VAR_INT, Maces::limit,
			MaceInfo.CODEC.apply(ByteBufCodecs.list()), Maces::maces,
			ByteBufCodecs.BOOL, Maces::more,
			Maces::new);
	}

	/**
	 * @param seen in milliseconds, 0 when it is there right now, and -1 when that is not told
	 */
	record MaceInfo(String id, Component place, long seen) {
		private static final StreamCodec<RegistryFriendlyByteBuf, MaceInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, MaceInfo::id,
			ComponentSerialization.TRUSTED_STREAM_CODEC, MaceInfo::place,
			ByteBufCodecs.VAR_LONG, MaceInfo::seen,
			MaceInfo::new);
	}

	/**
	 * A page of all recipes that were searched for.
	 *
	 * @param off  how many are switched off in total
	 * @param more if there are pages after this one
	 */
	record Recipes(List<RecipeInfo> recipes, int off, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Recipes> CODEC = StreamCodec.composite(
			RecipeInfo.CODEC.apply(ByteBufCodecs.list()), Recipes::recipes,
			ByteBufCodecs.VAR_INT, Recipes::off,
			ByteBufCodecs.BOOL, Recipes::more,
			Recipes::new);
	}

	/** @param station the block it is made in */
	record RecipeInfo(String id, Item result, Component name, Item station, boolean off) {
		private static final StreamCodec<RegistryFriendlyByteBuf, RecipeInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, RecipeInfo::id,
			ITEM_CODEC, RecipeInfo::result,
			ComponentSerialization.TRUSTED_STREAM_CODEC, RecipeInfo::name,
			ITEM_CODEC, RecipeInfo::station,
			ByteBufCodecs.BOOL, RecipeInfo::off,
			RecipeInfo::new);
	}

	/** @param groups who items can be given to at once */
	record Items(List<ItemInfo> items, List<GroupInfo> groups) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Items> CODEC = StreamCodec.composite(
			ItemInfo.CODEC.apply(ByteBufCodecs.list()), Items::items,
			GroupInfo.CODEC.apply(ByteBufCodecs.list()), Items::groups,
			Items::new);
	}

	/**
	 * @param kind    the ID of the {@code SavedKind}, which knows what the settings are
	 * @param about   what it does, in one line
	 * @param values  by setting key and written as text
	 * @param changed the keys of the settings that differ from the defaults
	 */
	record ItemInfo(String id, String kind, String name, Item icon, Component about, Map<String, String> values, List<String> changed) {
		private static final StreamCodec<RegistryFriendlyByteBuf, ItemInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ItemInfo::id,
			ByteBufCodecs.STRING_UTF8, ItemInfo::kind,
			ByteBufCodecs.STRING_UTF8, ItemInfo::name,
			ITEM_CODEC, ItemInfo::icon,
			ComponentSerialization.TRUSTED_STREAM_CODEC, ItemInfo::about,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(SettingType.MAX_TEXT)), ItemInfo::values,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ItemInfo::changed,
			ItemInfo::new);
	}

	/** @param items every Omen item, of all kinds */
	record OwnRecipes(List<OwnRecipeInfo> recipes, List<OmenItem> items) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, OwnRecipes> CODEC = StreamCodec.composite(
			OwnRecipeInfo.CODEC.apply(ByteBufCodecs.list()), OwnRecipes::recipes,
			OmenItem.CODEC.apply(ByteBufCodecs.list()), OwnRecipes::items,
			OwnRecipes::new);
	}

	/** An Omen item that recipes can ask for and make. */
	record OmenItem(Part.OmenRef ref, String name, Item icon) {
		private static final StreamCodec<ByteBuf, Part.OmenRef> REF_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, Part.OmenRef::kind,
			ByteBufCodecs.STRING_UTF8, Part.OmenRef::key,
			Part.OmenRef::new);
		private static final StreamCodec<RegistryFriendlyByteBuf, OmenItem> CODEC = StreamCodec.composite(
			REF_CODEC, OmenItem::ref,
			ByteBufCodecs.STRING_UTF8, OmenItem::name,
			ITEM_CODEC, OmenItem::icon,
			OmenItem::new);
	}

	/**
	 * @param places  what goes in each place. Nothing at all is an empty place
	 * @param result  the item it makes, or empty when it makes an Omen item
	 * @param makes   the Omen item it makes
	 * @param problem why it cannot be made, apart from being switched off
	 */
	record OwnRecipeInfo(String id, String name, RecipeKind kind, List<PartInfo> places, ItemStack result, Optional<Part.OmenRef> makes,
			int time, float experience, int limit, int made, boolean on, Optional<Component> problem) {
		private static final StreamCodec<RegistryFriendlyByteBuf, OwnRecipeInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, OwnRecipeInfo::id,
			ByteBufCodecs.STRING_UTF8, OwnRecipeInfo::name,
			ByteBufCodecs.idMapper(ByIdMap.continuous(RecipeKind::ordinal, RecipeKind.values(), ByIdMap.OutOfBoundsStrategy.ZERO), RecipeKind::ordinal), OwnRecipeInfo::kind,
			PartInfo.CODEC.apply(ByteBufCodecs.list()), OwnRecipeInfo::places,
			ItemStack.OPTIONAL_STREAM_CODEC, OwnRecipeInfo::result,
			ByteBufCodecs.optional(OmenItem.REF_CODEC), OwnRecipeInfo::makes,
			ByteBufCodecs.VAR_INT, OwnRecipeInfo::time,
			ByteBufCodecs.FLOAT, OwnRecipeInfo::experience,
			ByteBufCodecs.VAR_INT, OwnRecipeInfo::limit,
			ByteBufCodecs.VAR_INT, OwnRecipeInfo::made,
			ByteBufCodecs.BOOL, OwnRecipeInfo::on,
			ComponentSerialization.TRUSTED_OPTIONAL_STREAM_CODEC, OwnRecipeInfo::problem,
			OwnRecipeInfo::new);
	}

	record PartInfo(List<Item> items, Optional<Part.OmenRef> omen) {
		private static final StreamCodec<RegistryFriendlyByteBuf, PartInfo> CODEC = StreamCodec.composite(
			ITEM_CODEC.apply(ByteBufCodecs.list()), PartInfo::items,
			ByteBufCodecs.optional(OmenItem.REF_CODEC), PartInfo::omen,
			PartInfo::new);

		static PartInfo of(@Nullable Part part) {
			return part == null ? new PartInfo(List.of(), Optional.empty()) : new PartInfo(part.items(), Optional.ofNullable(part.omen()));
		}

		/** Null for an empty place. */
		public @Nullable Part part() {
			return this.items.isEmpty() && this.omen.isEmpty() ? null : new Part(this.items, this.omen.orElse(null));
		}
	}

	/** @param left how long the grace period still goes on, in milliseconds. 0 when there is none */
	record Grace(long left, long normal) implements View {
		private static final StreamCodec<ByteBuf, Grace> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, Grace::left,
			ByteBufCodecs.VAR_LONG, Grace::normal,
			Grace::new);
	}

	/**
	 * The border of the Overworld. Times are in milliseconds.
	 *
	 * @param target    the size it is going to, or the same as the size
	 * @param movingFor how long that still takes
	 * @param stage     the number of the stage, or 0 when none are running
	 * @param stages    how many are running
	 * @param untilNext when the next stage starts, or 0
	 * @param planned   the stages of the settings, as text
	 */
	record Border(int size, int target, long movingFor, int x, int z, int stage, int stages, long untilNext, List<String> planned) implements View {
		private static final StreamCodec<ByteBuf, Border> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Border::size,
			ByteBufCodecs.VAR_INT, Border::target,
			ByteBufCodecs.VAR_LONG, Border::movingFor,
			ByteBufCodecs.VAR_INT, Border::x,
			ByteBufCodecs.VAR_INT, Border::z,
			ByteBufCodecs.VAR_INT, Border::stage,
			ByteBufCodecs.VAR_INT, Border::stages,
			ByteBufCodecs.VAR_LONG, Border::untilNext,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Border::planned,
			Border::new);
	}

	/**
	 * One line of a log.
	 *
	 * @param time  in milliseconds
	 * @param place where it was, or empty
	 */
	record LogLine(long time, Component text, Item icon, String place) {
		private static final StreamCodec<RegistryFriendlyByteBuf, LogLine> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, LogLine::time,
			ComponentSerialization.TRUSTED_STREAM_CODEC, LogLine::text,
			ITEM_CODEC, LogLine::icon,
			ByteBufCodecs.STRING_UTF8, LogLine::place,
			LogLine::new);
	}

	/**
	 * A page of warnings, mutes, kicks and bans, newest first.
	 *
	 * @param muted  if the player it is about is muted now. False when it is about everyone
	 * @param now    what counts for that player right now, in words
	 * @param more   if there are older ones
	 */
	record Punishments(boolean muted, boolean banned, List<Component> now, List<LogLine> entries, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Punishments> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Punishments::muted,
			ByteBufCodecs.BOOL, Punishments::banned,
			ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list()), Punishments::now,
			LogLine.CODEC.apply(ByteBufCodecs.list()), Punishments::entries,
			ByteBufCodecs.BOOL, Punishments::more,
			Punishments::new);
	}

	/**
	 * A page of where super weapons are.
	 *
	 * @param counts every weapon that exists or has a limit, on every page
	 * @param more   if there is another page
	 */
	record WeaponTracker(List<WeaponCount> counts, List<WeaponPlace> weapons, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, WeaponTracker> CODEC = StreamCodec.composite(
			WeaponCount.CODEC.apply(ByteBufCodecs.list()), WeaponTracker::counts,
			WeaponPlace.CODEC.apply(ByteBufCodecs.list()), WeaponTracker::weapons,
			ByteBufCodecs.BOOL, WeaponTracker::more,
			WeaponTracker::new);
	}

	/** @param limit 0 is no limit */
	record WeaponCount(Item icon, String name, int count, int limit) {
		private static final StreamCodec<RegistryFriendlyByteBuf, WeaponCount> CODEC = StreamCodec.composite(
			ITEM_CODEC, WeaponCount::icon,
			ByteBufCodecs.STRING_UTF8, WeaponCount::name,
			ByteBufCodecs.VAR_INT, WeaponCount::count,
			ByteBufCodecs.VAR_INT, WeaponCount::limit,
			WeaponCount::new);
	}

	/** @param where the same as for a mace */
	record WeaponPlace(Item icon, String name, MaceInfo where) {
		private static final StreamCodec<RegistryFriendlyByteBuf, WeaponPlace> CODEC = StreamCodec.composite(
			ITEM_CODEC, WeaponPlace::icon,
			ByteBufCodecs.STRING_UTF8, WeaponPlace::name,
			MaceInfo.CODEC, WeaponPlace::where,
			WeaponPlace::new);
	}

	/**
	 * A page of who used super weapons, newest first.
	 *
	 * @param more if there are older ones
	 */
	record WeaponLog(List<LogLine> entries, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, WeaponLog> CODEC = StreamCodec.composite(
			LogLine.CODEC.apply(ByteBufCodecs.list()), WeaponLog::entries,
			ByteBufCodecs.BOOL, WeaponLog::more,
			WeaponLog::new);
	}

	/**
	 * A page of who changed blocks and moved items, newest first.
	 *
	 * @param inspecting if inspect mode is on for the player who looks at this
	 * @param more       if there are older ones
	 */
	record BlockLog(boolean inspecting, List<LogLine> entries, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, BlockLog> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, BlockLog::inspecting,
			LogLine.CODEC.apply(ByteBufCodecs.list()), BlockLog::entries,
			ByteBufCodecs.BOOL, BlockLog::more,
			BlockLog::new);
	}

	/**
	 * @param waiting  what the player counted and did not answer yet, one line each. Empty when there is nothing
	 * @param progress how far the one that runs now is, in percent, or -1 when none is
	 * @param undoing  if that one undoes another one
	 * @param past     newest first
	 */
	record Rollbacks(List<Component> waiting, int progress, boolean undoing, List<PastRollback> past) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Rollbacks> CODEC = StreamCodec.composite(
			ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list()), Rollbacks::waiting,
			ByteBufCodecs.VAR_INT, Rollbacks::progress,
			ByteBufCodecs.BOOL, Rollbacks::undoing,
			PastRollback.CODEC.apply(ByteBufCodecs.list()), Rollbacks::past,
			Rollbacks::new);
	}

	/** @param time in milliseconds */
	record PastRollback(String id, long time, String by, String target, String place, int blocks, int items, boolean undone) {
		private static final StreamCodec<ByteBuf, PastRollback> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, PastRollback::id,
			ByteBufCodecs.VAR_LONG, PastRollback::time,
			ByteBufCodecs.STRING_UTF8, PastRollback::by,
			ByteBufCodecs.STRING_UTF8, PastRollback::target,
			ByteBufCodecs.STRING_UTF8, PastRollback::place,
			ByteBufCodecs.VAR_INT, PastRollback::blocks,
			ByteBufCodecs.VAR_INT, PastRollback::items,
			ByteBufCodecs.BOOL, PastRollback::undone,
			PastRollback::new);
	}

	/**
	 * A page of what the cheat flags found, newest first.
	 *
	 * @param paused if nothing is flagged right now, because the server is slow
	 * @param more   if there are older ones
	 */
	record Flags(boolean paused, List<LogLine> entries, boolean more) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Flags> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Flags::paused,
			LogLine.CODEC.apply(ByteBufCodecs.list()), Flags::entries,
			ByteBufCodecs.BOOL, Flags::more,
			Flags::new);
	}

	/**
	 * @param talking if the normal chat of the player who looks at this goes to the admin chat
	 * @param lines   newest first
	 */
	record AdminChat(boolean talking, List<ChatLine> lines) implements View {
		private static final StreamCodec<ByteBuf, AdminChat> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, AdminChat::talking,
			ChatLine.CODEC.apply(ByteBufCodecs.list()), AdminChat::lines,
			AdminChat::new);
	}

	/** @param time in milliseconds */
	record ChatLine(long time, String name, String text) {
		private static final StreamCodec<ByteBuf, ChatLine> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, ChatLine::time,
			ByteBufCodecs.STRING_UTF8, ChatLine::name,
			ByteBufCodecs.STRING_UTF8, ChatLine::text,
			ChatLine::new);
	}

	/**
	 * Something that titles, polls and the like can be for.
	 *
	 * @param id as it is typed in commands
	 */
	record GroupInfo(String id, Component name) {
		private static final StreamCodec<RegistryFriendlyByteBuf, GroupInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, GroupInfo::id,
			ComponentSerialization.TRUSTED_STREAM_CODEC, GroupInfo::name,
			GroupInfo::new);
	}

	record Teams(List<TeamInfo> teams) implements View {
		private static final StreamCodec<ByteBuf, Teams> CODEC = StreamCodec.composite(
			TeamInfo.CODEC.apply(ByteBufCodecs.list()), Teams::teams,
			Teams::new);
	}

	/** @param colour the ID of a {@code LifeColour} */
	record TeamInfo(String id, String name, String colour, boolean friendlyFire, List<Member> members) {
		private static final StreamCodec<ByteBuf, TeamInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, TeamInfo::id,
			ByteBufCodecs.STRING_UTF8, TeamInfo::name,
			ByteBufCodecs.STRING_UTF8, TeamInfo::colour,
			ByteBufCodecs.BOOL, TeamInfo::friendlyFire,
			Member.CODEC.apply(ByteBufCodecs.list()), TeamInfo::members,
			TeamInfo::new);
	}

	/**
	 * @param selecting if the clicks of the player who looks at this choose corners
	 * @param first     the first corner they selected, or empty
	 * @param working   the ID of the arena that is being saved or reset, or empty
	 * @param progress  how far that is, in percent
	 */
	record Arenas(List<ArenaInfo> arenas, boolean selecting, String first, String second, String working, int progress) implements View {
		private static final StreamCodec<ByteBuf, Arenas> CODEC = StreamCodec.composite(
			ArenaInfo.CODEC.apply(ByteBufCodecs.list()), Arenas::arenas,
			ByteBufCodecs.BOOL, Arenas::selecting,
			ByteBufCodecs.STRING_UTF8, Arenas::first,
			ByteBufCodecs.STRING_UTF8, Arenas::second,
			ByteBufCodecs.STRING_UTF8, Arenas::working,
			ByteBufCodecs.VAR_INT, Arenas::progress,
			Arenas::new);
	}

	/**
	 * @param area    where it is, in words
	 * @param allowed the IDs of the rules that allow something
	 * @param blocked the IDs of features that do not work in it
	 * @param colour  the ID of a {@code LifeColour}
	 * @param savedAt in milliseconds, or 0 when it was never saved
	 */
	record ArenaInfo(String id, String name, String area, List<String> allowed, List<String> blocked, boolean box, String colour, long savedAt) {
		private static final StreamCodec<ByteBuf, ArenaInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ArenaInfo::id,
			ByteBufCodecs.STRING_UTF8, ArenaInfo::name,
			ByteBufCodecs.STRING_UTF8, ArenaInfo::area,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ArenaInfo::allowed,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ArenaInfo::blocked,
			ByteBufCodecs.BOOL, ArenaInfo::box,
			ByteBufCodecs.STRING_UTF8, ArenaInfo::colour,
			ByteBufCodecs.VAR_LONG, ArenaInfo::savedAt,
			ArenaInfo::new);
	}

	record Shows(List<ShowInfo> shows, List<GroupInfo> groups) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Shows> CODEC = StreamCodec.composite(
			ShowInfo.CODEC.apply(ByteBufCodecs.list()), Shows::shows,
			GroupInfo.CODEC.apply(ByteBufCodecs.list()), Shows::groups,
			Shows::new);
	}

	/** @param left in milliseconds, or -1 when it stays until someone stops it */
	record ShowInfo(int number, boolean countdown, String text, Component audience, long left) {
		private static final StreamCodec<RegistryFriendlyByteBuf, ShowInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ShowInfo::number,
			ByteBufCodecs.BOOL, ShowInfo::countdown,
			ByteBufCodecs.STRING_UTF8, ShowInfo::text,
			ComponentSerialization.TRUSTED_STREAM_CODEC, ShowInfo::audience,
			ByteBufCodecs.VAR_LONG, ShowInfo::left,
			ShowInfo::new);
	}

	/**
	 * @param timeLeft in milliseconds, or 0 without a timer
	 * @param teams    if the places are of teams and not of players
	 */
	record Board(boolean on, long timeLeft, boolean paused, boolean teams, List<PlaceInfo> places) implements View {
		private static final StreamCodec<ByteBuf, Board> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Board::on,
			ByteBufCodecs.VAR_LONG, Board::timeLeft,
			ByteBufCodecs.BOOL, Board::paused,
			ByteBufCodecs.BOOL, Board::teams,
			PlaceInfo.CODEC.apply(ByteBufCodecs.list()), Board::places,
			Board::new);
	}

	/**
	 * @param id    the UUID of the player or the ID of the team
	 * @param lives -1 when lives are off
	 */
	record PlaceInfo(String id, String name, int points, int lives, boolean out) {
		private static final StreamCodec<ByteBuf, PlaceInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, PlaceInfo::id,
			ByteBufCodecs.STRING_UTF8, PlaceInfo::name,
			ByteBufCodecs.VAR_INT, PlaceInfo::points,
			ByteBufCodecs.VAR_INT, PlaceInfo::lives,
			ByteBufCodecs.BOOL, PlaceInfo::out,
			PlaceInfo::new);
	}

	/**
	 * @param drawn    who got what
	 * @param loadouts what can come with a role
	 */
	record Draw(List<DrawRoleInfo> roles, List<DrawnInfo> drawn, List<LoadoutTag> loadouts, List<GroupInfo> groups) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Draw> CODEC = StreamCodec.composite(
			DrawRoleInfo.CODEC.apply(ByteBufCodecs.list()), Draw::roles,
			DrawnInfo.CODEC.apply(ByteBufCodecs.list()), Draw::drawn,
			LoadoutTag.CODEC.apply(ByteBufCodecs.list()), Draw::loadouts,
			GroupInfo.CODEC.apply(ByteBufCodecs.list()), Draw::groups,
			Draw::new);
	}

	/**
	 * @param count   0 for everyone who gets nothing else
	 * @param colour  the ID of a {@code LifeColour}
	 * @param loadout the ID of a loadout, or empty
	 */
	record DrawRoleInfo(String id, String name, int count, String colour, String task, String loadout) {
		private static final StreamCodec<ByteBuf, DrawRoleInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, DrawRoleInfo::id,
			ByteBufCodecs.STRING_UTF8, DrawRoleInfo::name,
			ByteBufCodecs.VAR_INT, DrawRoleInfo::count,
			ByteBufCodecs.STRING_UTF8, DrawRoleInfo::colour,
			ByteBufCodecs.STRING_UTF8, DrawRoleInfo::task,
			ByteBufCodecs.STRING_UTF8, DrawRoleInfo::loadout,
			DrawRoleInfo::new);
	}

	record DrawnInfo(UUID id, String player, Component role) {
		private static final StreamCodec<RegistryFriendlyByteBuf, DrawnInfo> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, DrawnInfo::id,
			ByteBufCodecs.STRING_UTF8, DrawnInfo::player,
			ComponentSerialization.TRUSTED_STREAM_CODEC, DrawnInfo::role,
			DrawnInfo::new);
	}

	record LoadoutTag(String id, String name) {
		private static final StreamCodec<ByteBuf, LoadoutTag> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, LoadoutTag::id,
			ByteBufCodecs.STRING_UTF8, LoadoutTag::name,
			LoadoutTag::new);
	}

	/** Newest first. */
	record Snapshots(List<SnapshotInfo> snapshots, List<GroupInfo> groups) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Snapshots> CODEC = StreamCodec.composite(
			SnapshotInfo.CODEC.apply(ByteBufCodecs.list()), Snapshots::snapshots,
			GroupInfo.CODEC.apply(ByteBufCodecs.list()), Snapshots::groups,
			Snapshots::new);
	}

	/**
	 * @param time    in milliseconds
	 * @param given   how many players got their things back
	 * @param waiting how many get them as soon as they are here
	 */
	record SnapshotInfo(String id, String name, long time, String by, int players, int given, int waiting) {
		private static final StreamCodec<ByteBuf, SnapshotInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, SnapshotInfo::id,
			ByteBufCodecs.STRING_UTF8, SnapshotInfo::name,
			ByteBufCodecs.VAR_LONG, SnapshotInfo::time,
			ByteBufCodecs.STRING_UTF8, SnapshotInfo::by,
			ByteBufCodecs.VAR_INT, SnapshotInfo::players,
			ByteBufCodecs.VAR_INT, SnapshotInfo::given,
			ByteBufCodecs.VAR_INT, SnapshotInfo::waiting,
			SnapshotInfo::new);
	}

	/**
	 * @param available if bots work at all
	 * @param most      how many there can be at once
	 * @param skin      what players without Omen see, in words
	 */
	record Nulls(boolean available, List<NullInfo> members, int most, Component skin, Component totem, Optional<Component> raid, Optional<Component> boss, List<GroupInfo> groups, NullPlan plan) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Nulls> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Nulls::available,
			NullInfo.CODEC.apply(ByteBufCodecs.list()), Nulls::members,
			ByteBufCodecs.VAR_INT, Nulls::most,
			ComponentSerialization.TRUSTED_STREAM_CODEC, Nulls::skin,
			ComponentSerialization.TRUSTED_STREAM_CODEC, Nulls::totem,
			ByteBufCodecs.optional(ComponentSerialization.TRUSTED_STREAM_CODEC), Nulls::raid,
			ByteBufCodecs.optional(ComponentSerialization.TRUSTED_STREAM_CODEC), Nulls::boss,
			GroupInfo.CODEC.apply(ByteBufCodecs.list()), Nulls::groups,
			NullPlan.CODEC, Nulls::plan,
			Nulls::new);
	}

	/**
	 * How a raid goes when nobody says something else.
	 *
	 * @param styles how many have each style, by the ID of the style
	 */
	record NullPlan(int waves, int soldiers, int commanders, Map<String, Integer> styles, boolean boss, long pause, String arrival) {
		private static final StreamCodec<ByteBuf, NullPlan> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, NullPlan::waves,
			ByteBufCodecs.VAR_INT, NullPlan::soldiers,
			ByteBufCodecs.VAR_INT, NullPlan::commanders,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), NullPlan::styles,
			ByteBufCodecs.BOOL, NullPlan::boss,
			ByteBufCodecs.VAR_LONG, NullPlan::pause,
			ByteBufCodecs.STRING_UTF8, NullPlan::arrival,
			NullPlan::new);
	}

	/**
	 * @param id     for commands, because two commanders can have the same name
	 * @param body   for its face, or the empty ID while it has no body
	 * @param kind   its rank and style
	 * @param leader the name of who leads it, or empty
	 * @param health the half hearts it has now, or 0 while it has no body
	 */
	record NullInfo(UUID id, UUID body, String name, Component kind, String leader, int health, int fullHealth, Component doing) {
		private static final StreamCodec<RegistryFriendlyByteBuf, NullInfo> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, NullInfo::id,
			UUIDUtil.STREAM_CODEC, NullInfo::body,
			ByteBufCodecs.STRING_UTF8, NullInfo::name,
			ComponentSerialization.TRUSTED_STREAM_CODEC, NullInfo::kind,
			ByteBufCodecs.STRING_UTF8, NullInfo::leader,
			ByteBufCodecs.VAR_INT, NullInfo::health,
			ByteBufCodecs.VAR_INT, NullInfo::fullHealth,
			ComponentSerialization.TRUSTED_STREAM_CODEC, NullInfo::doing,
			NullInfo::new);
	}

	/**
	 * @param count    how many null members the player leads
	 * @param order    the ID of the order that they have
	 * @param shape    the ID of the shape for a formation
	 * @param everyone if the player may let them attack everyone
	 * @param totem    if the player carries the Totem of Null
	 */
	record NullOrders(int count, String order, String shape, boolean everyone, boolean totem) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, NullOrders> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, NullOrders::count,
			ByteBufCodecs.STRING_UTF8, NullOrders::order,
			ByteBufCodecs.STRING_UTF8, NullOrders::shape,
			ByteBufCodecs.BOOL, NullOrders::everyone,
			ByteBufCodecs.BOOL, NullOrders::totem,
			NullOrders::new);
	}

	/**
	 * @param items   in the order of {@code NullKit#slots}
	 * @param changed the IDs of the places that differ from the start
	 */
	record NullGear(List<ItemStack> items, List<String> changed) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, NullGear> CODEC = StreamCodec.composite(
			ItemStack.OPTIONAL_LIST_STREAM_CODEC, NullGear::items,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), NullGear::changed,
			NullGear::new);

		/** Two stacks with the same in them are not equal by themselves, so this would be sent again and again. */
		@Override
		public boolean equals(Object other) {
			return other instanceof NullGear(List<ItemStack> theirs, List<String> changes) && ItemStack.listMatches(this.items, theirs) && this.changed.equals(changes);
		}

		@Override
		public int hashCode() {
			return ItemStack.hashStackList(this.items) * 31 + this.changed.hashCode();
		}
	}

	/**
	 * @param available if there can be bots at all
	 * @param inUse     if the switch for all moves is on
	 * @param recording what the player who asks records right now
	 * @param bots      everyone who can be chosen as a single bot
	 */
	record Moves(boolean available, boolean inUse, Optional<Component> recording, List<MoveInfo> moves, List<BotTag> bots) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Moves> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Moves::available,
			ByteBufCodecs.BOOL, Moves::inUse,
			ByteBufCodecs.optional(ComponentSerialization.TRUSTED_STREAM_CODEC), Moves::recording,
			MoveInfo.CODEC.apply(ByteBufCodecs.list()), Moves::moves,
			BotTag.CODEC.apply(ByteBufCodecs.list()), Moves::bots,
			Moves::new);
	}

	/** One null member that is here. */
	record BotTag(String name, Component kind) {
		private static final StreamCodec<RegistryFriendlyByteBuf, BotTag> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, BotTag::name,
			ComponentSerialization.TRUSTED_STREAM_CODEC, BotTag::kind,
			BotTag::new);
	}

	/**
	 * @param about   how long it is, and what it did
	 * @param needs   which items it needs
	 * @param users   who of those who may use it has all of them
	 * @param values  by setting key and written as text
	 * @param changed the keys of the settings that have a value of their own
	 */
	record MoveInfo(String id, String name, Item icon, Component about, Component needs, Component users, Map<String, String> values, List<String> changed) {
		private static final StreamCodec<RegistryFriendlyByteBuf, MoveInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, MoveInfo::id,
			ByteBufCodecs.STRING_UTF8, MoveInfo::name,
			ITEM_CODEC, MoveInfo::icon,
			ComponentSerialization.TRUSTED_STREAM_CODEC, MoveInfo::about,
			ComponentSerialization.TRUSTED_STREAM_CODEC, MoveInfo::needs,
			ComponentSerialization.TRUSTED_STREAM_CODEC, MoveInfo::users,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(SettingType.MAX_TEXT)), MoveInfo::values,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), MoveInfo::changed,
			MoveInfo::new);
	}

	/** @param groups who a new poll can be for. Empty for players who cannot start one */
	record Polls(List<PollInfo> polls, List<GroupInfo> groups) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Polls> CODEC = StreamCodec.composite(
			PollInfo.CODEC.apply(ByteBufCodecs.list()), Polls::polls,
			GroupInfo.CODEC.apply(ByteBufCodecs.list()), Polls::groups,
			Polls::new);
	}

	/**
	 * @param votes how many each answer has, or empty while that is secret
	 * @param total how many voted
	 * @param own   the number of the answer that the player who looks at this picked, or 0
	 * @param mine  if they can vote in it
	 * @param left  in milliseconds, or -1 when it does not end by itself
	 */
	record PollInfo(int number, String question, List<String> answers, List<Integer> votes, int total, int own, boolean mine, boolean open, long left) {
		private static final StreamCodec<ByteBuf, PollInfo> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, PollInfo::number,
			ByteBufCodecs.STRING_UTF8, PollInfo::question,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), PollInfo::answers,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), PollInfo::votes,
			ByteBufCodecs.VAR_INT, PollInfo::total,
			ByteBufCodecs.VAR_INT, PollInfo::own,
			ByteBufCodecs.BOOL, PollInfo::mine,
			ByteBufCodecs.BOOL, PollInfo::open,
			ByteBufCodecs.VAR_LONG, PollInfo::left,
			PollInfo::new);
	}
}
