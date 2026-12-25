package com.forsakenblank.omen.net.view;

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
import net.minecraft.world.item.Item;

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
	 */
	record Settings(boolean canEdit, Map<String, String> values, List<String> changed) implements View {
		private static final StreamCodec<ByteBuf, Settings> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Settings::canEdit,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(SettingType.MAX_TEXT)), Settings::values,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Settings::changed,
			Settings::new);
	}

	/** @param roles every role, from the highest priority to the lowest */
	record Players(List<PlayerInfo> players, List<RoleTag> roles) implements View {
		private static final StreamCodec<RegistryFriendlyByteBuf, Players> CODEC = StreamCodec.composite(
			PlayerInfo.CODEC.apply(ByteBufCodecs.list()), Players::players,
			RoleTag.CODEC.apply(ByteBufCodecs.list()), Players::roles,
			Players::new);
	}

	/**
	 * @param version the Omen version on their game, or empty
	 * @param look    what is different about how others see them. Empty for who may not know that
	 * @param roles   the IDs of their roles, without Default
	 * @param lives   the lives left, or -1 when lives are off
	 */
	record PlayerInfo(UUID id, String name, boolean online, boolean owner, String version, List<String> roles, Optional<LockInfo> lock, Optional<Component> look, int lives) {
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
}
