package com.forsakenblank.omen.net.view;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.Audience;
import com.forsakenblank.omen.event.BoardList;
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.event.arena.Arena;
import com.forsakenblank.omen.event.arena.ArenaRule;
import com.forsakenblank.omen.event.arena.Arenas;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.features.voidchest.VoidSearch;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.items.recipe.OwnRecipe;
import com.forsakenblank.omen.items.recipe.Part;
import com.forsakenblank.omen.items.recipe.Result;
import com.forsakenblank.omen.lives.LifeTexts;
import com.forsakenblank.omen.log.AuditEntry;
import com.forsakenblank.omen.log.FlagEntry;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.log.PunishmentEntry;
import com.forsakenblank.omen.moderation.CheatFlags;
import com.forsakenblank.omen.moderation.Mute;
import com.forsakenblank.omen.moderation.Punishments;
import com.forsakenblank.omen.moderation.blocks.BlockTexts;
import com.forsakenblank.omen.moderation.blocks.Inspector;
import com.forsakenblank.omen.moderation.blocks.LogQuery;
import com.forsakenblank.omen.moderation.blocks.RollbackPlan;
import com.forsakenblank.omen.moderation.blocks.Rollbacks;
import com.forsakenblank.omen.moves.Move;
import com.forsakenblank.omen.moves.MoveSettings;
import com.forsakenblank.omen.null_army.NullBoss;
import com.forsakenblank.omen.null_army.NullGear;
import com.forsakenblank.omen.null_army.NullKit;
import com.forsakenblank.omen.null_army.NullRaid;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.permission.Access;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Grants;
import com.forsakenblank.omen.permission.LockdownService;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.permission.PermissionService;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.permission.TempGrant;
import com.forsakenblank.omen.rules.Border;
import com.forsakenblank.omen.rules.BorderStageType;
import com.forsakenblank.omen.rules.RecipeRules;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.rules.tracking.Tracked;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.SettingScope;
import com.forsakenblank.omen.weapon.WeaponTracker;
import com.forsakenblank.omen.weapon.Weapons;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;

import org.jspecify.annotations.Nullable;

/** Sends players what they have open in the UI, and keeps it up to date. Checks their access every time. */
public final class ViewService {
	public static final int AUDIT_PAGE = 50;
	private static final int LIST_PAGE = 50;
	private static final int LOADOUT_HISTORY = 20;
	/** Some entries of the audit log hold a whole role or preset. The file has all of it. */
	private static final int MAX_TEXT_LENGTH = 1500;
	private static final char PAGE_END = ':';
	private static final ChoiceType<NullKit> KITS = new ChoiceType<>(NullKit.class);

	private final OmenServer omen;
	private final Map<UUID, Watcher> watchers = new HashMap<>();
	private boolean changed;

	public ViewService(OmenServer omen) {
		this.omen = omen;
	}

	/** Someone who has something open. */
	private static final class Watcher {
		private final WatchPayload asked;
		/** The player it is about, if there is one. Only looked up once, because that can ask Mojang. */
		private @Nullable NameAndId target;
		private @Nullable View sent;
		/** How many entries the log had when it was read. */
		private long logEntries;

		private Watcher(WatchPayload asked) {
			this.asked = asked;
		}
	}

	/** Something changed that can be in a view. At the end of the tick, everyone gets what is different. */
	public void changed() {
		this.changed = true;
	}

	public void forget(UUID player) {
		this.watchers.remove(player);
	}

	public void watch(ServerPlayer player, WatchPayload asked) {
		this.forget(player.getUUID());

		if (asked.kind() == WatchPayload.Kind.NOTHING) {
			return;
		}

		Watcher watcher = new Watcher(asked);

		try {
			this.requireAccess(Actor.of(player), asked);
			String name = targetPlayer(asked);
			watcher.target = name == null ? null : this.omen.players.find(name);
		} catch (RefusedException e) {
			// Not watched, so asking again is the only way to get something else.
			this.send(player, watcher, new View.Refused(e.reason()));
			return;
		}

		this.watchers.put(player.getUUID(), watcher);

		if (asked.kind() == WatchPayload.Kind.AUDIT) {
			this.readAudit(player, watcher);
		} else if (asked.kind() == WatchPayload.Kind.LIFE_LOG) {
			this.readLifeLog(player, watcher);
		} else if (this.reads(player, watcher)) {
			return;
		} else if (isSearch(asked)) {
			this.searchVoidChest(player, watcher);
		} else {
			this.refresh(player, watcher);
		}
	}

	private static boolean isSearch(WatchPayload asked) {
		return asked.kind() == WatchPayload.Kind.VOID_CHEST && !asked.target().isBlank();
	}

	/** If it is sent again when something changes. Not for what is read from files. */
	private static boolean followsAlong(WatchPayload asked) {
		return switch (asked.kind()) {
			case AUDIT, LIFE_LOG, PUNISHMENTS, BLOCK_LOG, FLAGS, WEAPON_LOG -> false;
			default -> !isSearch(asked);
		};
	}

	/** A number that goes up when a log has to be read again, or -1 when it stays as it is while someone reads it. */
	private long logEntries(WatchPayload.Kind kind) {
		return switch (kind) {
			case LIFE_LOG -> this.omen.lives.log.recorded();
			case PUNISHMENTS -> this.omen.punishments.log.recorded();
			case FLAGS -> this.omen.flags.log.recorded();
			case WEAPON_LOG -> this.omen.weapons.log.recorded();
			// Only the switch for inspect mode, because new entries would move everything.
			case BLOCK_LOG -> this.omen.inspector.changes();
			default -> -1;
		};
	}

	/** Starts reading one of the logs of moderation. Gives false when this is about something else. */
	private boolean reads(ServerPlayer player, Watcher watcher) {
		watcher.logEntries = this.logEntries(watcher.asked.kind());

		switch (watcher.asked.kind()) {
			case PUNISHMENTS -> this.readPunishments(player, watcher);
			case FLAGS -> this.readFlags(player, watcher);
			case WEAPON_LOG -> this.readWeaponLog(player, watcher);
			case BLOCK_LOG -> this.readBlockLog(player, watcher);
			default -> {
				return false;
			}
		}

		return true;
	}

	private static @Nullable String targetPlayer(WatchPayload asked) {
		String target = asked.target();
		return switch (asked.kind()) {
			case PLAYER -> target;
			case PLAYER_SETTINGS -> target.substring(target.indexOf(PAGE_END) + 1);
			case ACCESS -> target.startsWith(WatchPayload.Kind.PLAYER_PREFIX) ? target.substring(WatchPayload.Kind.PLAYER_PREFIX.length()) : null;
			default -> null;
		};
	}

	public void flush() {
		if (!this.changed) {
			return;
		}

		this.changed = false;

		for (Map.Entry<UUID, Watcher> entry : List.copyOf(this.watchers.entrySet())) {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(entry.getKey());

			// A page of the audit log stays as it is, because new entries would move it.
			if (player != null && followsAlong(entry.getValue().asked)) {
				this.refresh(player, entry.getValue());
			} else if (player != null && entry.getValue().logEntries != this.logEntries(entry.getValue().asked.kind())) {
				try {
					this.requireAccess(Actor.of(player), entry.getValue().asked);

					if (!this.reads(player, entry.getValue()) && entry.getValue().asked.kind() == WatchPayload.Kind.LIFE_LOG) {
						this.readLifeLog(player, entry.getValue());
					}
				} catch (RefusedException e) {
					this.send(player, entry.getValue(), new View.Refused(e.reason()));
					this.watchers.remove(entry.getKey());
				}
			}
		}
	}

	private void refresh(ServerPlayer player, Watcher watcher) {
		View view;

		try {
			Actor actor = Actor.of(player);
			this.requireAccess(actor, watcher.asked);
			view = this.build(actor, watcher);
		} catch (RefusedException e) {
			view = new View.Refused(e.reason());
		}

		if (!view.equals(watcher.sent)) {
			this.send(player, watcher, view);
		}
	}

	private void send(ServerPlayer player, Watcher watcher, View view) {
		watcher.sent = view;
		ServerPlayNetworking.send(player, new ViewPayload(watcher.asked.request(), view));
	}

	private void requireAccess(Actor actor, WatchPayload asked) throws RefusedException {
		switch (asked.kind()) {
			case NOTHING -> {
			}
			case SETTINGS, OWN_SETTINGS -> {
				SettingPage page = page(asked);

				if (!this.omen.settings.canSee(actor, page)) {
					throw new RefusedException(Text.tr("setting.hidden_page", "You do not have access to the settings of %s.", page.name()));
				}
			}
			case PLAYER_SETTINGS, ROLE_SETTINGS -> {
				SettingPage page = page(asked);

				if (!this.omen.permissions.allowed(actor, Nodes.settings(page))) {
					throw new RefusedException(Text.tr("setting.hidden_page", "You do not have access to the settings of %s.", page.name()));
				}
			}
			case PLAYERS, PLAYER -> this.omen.permissions.require(actor, AdminTool.PLAYERS);
			case ROLES -> this.omen.permissions.require(actor, AdminTool.ROLES);
			case ACCESS -> this.omen.permissions.require(actor, asked.target().startsWith(WatchPayload.Kind.ROLE) ? AdminTool.ROLES : AdminTool.ACCESS);
			case LOCKDOWN -> this.omen.permissions.require(actor, AdminTool.LOCKDOWN);
			case AUDIT -> this.omen.permissions.require(actor, AdminTool.AUDIT);
			case CONSOLE -> this.omen.permissions.require(actor, AdminTool.CONSOLE);
			case PRESETS -> this.omen.permissions.require(actor, AdminTool.PRESETS);
			case VOID_CHEST -> this.requireFeature(actor, Features.VOID_CHEST);
			case HOMES -> this.requireFeature(actor, Features.HOMES);
			case DUMMIES -> this.omen.permissions.require(actor, AdminTool.BOTS);
			case WATCHABLE -> this.requireFeature(actor, Features.SPECTATE);
			case REPLAYS -> {
				if (!this.omen.permissions.allowed(actor, AdminTool.REPLAY.node())) {
					this.requireFeature(actor, Features.DEATH_REPLAY);
				}
			}
			case MACES -> this.omen.permissions.require(actor, AdminTool.MACES);
			case GRACE -> this.omen.permissions.require(actor, AdminTool.GRACE);
			case BORDER -> this.omen.permissions.require(actor, AdminTool.BORDER);
			case FROZEN -> this.omen.permissions.require(actor, AdminTool.FREEZE);
			case PUNISHMENTS -> this.omen.permissions.require(actor, AdminTool.PUNISH);
			case BLOCK_LOG -> this.omen.permissions.require(actor, AdminTool.BLOCK_LOG);
			case ROLLBACKS -> this.omen.permissions.require(actor, AdminTool.ROLLBACK);
			case FLAGS -> this.omen.permissions.require(actor, AdminTool.CHEAT_FLAGS);
			case ADMIN_CHAT -> this.omen.permissions.require(actor, AdminTool.ADMIN_CHAT);
			case LOADOUTS -> this.omen.permissions.require(actor, AdminTool.LOADOUTS);
			case TEAMS -> this.omen.permissions.require(actor, AdminTool.TEAMS);
			case ARENAS -> this.omen.permissions.require(actor, AdminTool.ARENAS);
			case SHOWS -> this.omen.permissions.require(actor, AdminTool.TITLES);
			case SCOREBOARD -> this.omen.permissions.require(actor, AdminTool.SCOREBOARD);
			case ROLE_DRAW -> this.omen.permissions.require(actor, AdminTool.ROLE_DRAW);
			case SNAPSHOTS -> this.omen.permissions.require(actor, AdminTool.SNAPSHOTS);
			case POLLS -> {
				if (!this.omen.permissions.allowed(actor, AdminTool.POLLS.node())) {
					this.requireFeature(actor, Features.POLLS);
				}
			}
			case ITEMS -> this.omen.permissions.require(actor, AdminTool.ITEMS);
			case WEAPONS, WEAPON_LOG, WEAPON_TRACKER -> this.omen.permissions.require(actor, AdminTool.WEAPONS);
			case OWN_RECIPES -> this.omen.permissions.require(actor, AdminTool.RECIPES);
			case NULLS, NULL_GEAR -> this.omen.permissions.require(actor, AdminTool.NULL);
			case NULL_ORDERS -> this.requireFeature(actor, Features.NULL_ORDERS);
			case MOVES -> this.omen.permissions.require(actor, AdminTool.MOVES);
			case RECIPES -> {
				if (!this.omen.settings.canSee(actor, RuleSettings.ITEMS)) {
					throw new RefusedException(Text.tr("setting.hidden_page", "You do not have access to the settings of %s.", RuleSettings.ITEMS.name()));
				}
			}
			case LIFE_LOG -> {
				if (!this.omen.permissions.allowed(actor, AdminTool.REVEAL.node())) {
					this.omen.permissions.require(actor, AdminTool.LIVES);
				}
			}
		}
	}

	private void requireFeature(Actor actor, Feature feature) throws RefusedException {
		if (!this.omen.permissions.allowed(actor, Nodes.feature(feature.id()))) {
			throw new RefusedException(Text.tr("feature.denied", "You do not have access to %s.", feature.name()));
		}
	}

	private static SettingPage page(WatchPayload asked) throws RefusedException {
		String target = asked.target();
		boolean suffixed = asked.kind() == WatchPayload.Kind.PLAYER_SETTINGS || asked.kind() == WatchPayload.Kind.ROLE_SETTINGS;
		String id = suffixed && target.indexOf(PAGE_END) >= 0 ? target.substring(0, target.indexOf(PAGE_END)) : target;
		SettingPage page = SettingRegistry.page(id);

		if (page == null) {
			throw new RefusedException(Text.tr("setting.unknown_page", "There is no settings page called %s.", id));
		}

		return page;
	}

	private View build(Actor actor, Watcher watcher) throws RefusedException {
		return switch (watcher.asked.kind()) {
			case SETTINGS -> this.settings(actor, page(watcher.asked), SettingScope.SERVER);
			case OWN_SETTINGS -> this.settings(actor, page(watcher.asked), new SettingScope.OfPlayer(actor.requireId(), actor.name()));
			case PLAYER_SETTINGS -> {
				NameAndId target = Objects.requireNonNull(watcher.target);
				yield this.settings(actor, page(watcher.asked), new SettingScope.OfPlayer(target.id(), target.name()));
			}
			case ROLE_SETTINGS -> {
				String target = watcher.asked.target();
				Role role = this.omen.roles.require(target.substring(target.indexOf(PAGE_END) + 1));
				yield this.settings(actor, page(watcher.asked), new SettingScope.OfRole(role));
			}
			case LOADOUTS -> this.loadouts();
			case TEAMS -> new View.Teams(this.omen.teams.all().stream().map(team -> new View.TeamInfo(team.id(), team.name(), team.colour().id(), team.friendlyFire(),
				team.members().entrySet().stream().map(member -> new View.Member(member.getKey(), member.getValue()))
					.sorted(Comparator.comparing(View.Member::name, String.CASE_INSENSITIVE_ORDER)).toList())).toList());
			case ARENAS -> this.arenas(Objects.requireNonNull(actor.player()));
			case SHOWS -> new View.Shows(this.omen.announcer.shows().stream()
				.map(show -> new View.ShowInfo(show.number(), show.isCountdown(), show.text(), show.audience().describe(), show.left())).toList(), this.groups());
			case SCOREBOARD -> this.board(actor);
			case ROLE_DRAW -> this.draw();
			case SNAPSHOTS -> new View.Snapshots(this.omen.snapshots.all().stream()
				.map(snapshot -> new View.SnapshotInfo(snapshot.id(), snapshot.name(), snapshot.time(), snapshot.by(), snapshot.players().size(), snapshot.given().size(), snapshot.due().size()))
				.toList(), this.groups());
			case POLLS -> this.polls(Objects.requireNonNull(actor.player()));
			case PLAYERS -> this.players(actor, this.known(actor), true);
			case PLAYER -> {
				UUID id = Objects.requireNonNull(watcher.target).id();
				View.Players found = this.players(actor, List.of(id), true);
				yield new View.Players(found.players(), found.roles(), this.temporary(id));
			}
			case LOCKDOWN -> this.players(actor, this.onlineAndLocked(actor), false);
			case ROLES -> this.roles();
			case ACCESS -> this.access(watcher);
			case CONSOLE -> audit(this.omen.audit.recent(), false);
			case PRESETS -> this.presets();
			case VOID_CHEST -> this.voidChest(actor.requireId(), "", List.of());
			case HOMES -> this.homes(actor.requireId());
			case DUMMIES -> this.dummies();
			case WATCHABLE -> this.watchable(Objects.requireNonNull(actor.player()));
			case REPLAYS -> this.replays(Objects.requireNonNull(actor.player()));
			case MACES -> this.maces(actor, watcher.asked.page());
			case RECIPES -> this.recipes(watcher.asked);
			case ITEMS -> new View.Items(this.omen.items.saved.all().stream().map(ViewService::savedItem).toList(), this.groups());
			case WEAPON_TRACKER -> this.weaponTracker(actor, watcher.asked.page());
			case WEAPONS -> new View.Items(this.omen.weapons.saved.all().stream().map(ViewService::savedItem).toList(), this.groups());
			case OWN_RECIPES -> this.ownRecipes();
			case NULLS -> this.nulls(actor);
			case NULL_ORDERS -> {
				ServerPlayer leader = Objects.requireNonNull(actor.player());
				yield new View.NullOrders(this.omen.army.countLedBy(leader.getUUID()), this.omen.army.orders.orderOf(leader).id(), this.omen.army.orders.shapeOf(leader).id(),
					this.omen.army.orders.mayAttackEveryone(leader), this.omen.army.totem.carrier() == leader);
			}
			case NULL_GEAR -> this.nullGear(KITS.parse(watcher.asked.target()));
			case MOVES -> this.moves(Objects.requireNonNull(actor.player()));
			case GRACE -> new View.Grace(this.omen.grace.left(), this.omen.settings.get(RuleSettings.GRACE_TIME));
			case BORDER -> this.border();
			case FROZEN -> this.frozen(actor);
			case ROLLBACKS -> this.rollbacks(actor);
			case ADMIN_CHAT -> this.adminChat(Objects.requireNonNull(actor.player()));
			case AUDIT, LIFE_LOG, PUNISHMENTS, BLOCK_LOG, FLAGS, WEAPON_LOG, NOTHING -> throw new IllegalStateException(watcher.asked.kind() + " has no view that follows along");
		};
	}

	// Settings

	private View settings(Actor actor, SettingPage page, SettingScope scope) {
		Map<String, String> values = new HashMap<>();
		List<String> changed = new ArrayList<>();

		for (Setting<?> setting : page.settings()) {
			values.put(setting.key(), this.valueText(setting, scope));

			if (this.omen.settings.isChanged(setting, scope)) {
				changed.add(setting.key());
			}
		}

		// Nobody else changes anything about the owner.
		boolean ownerOnly = scope instanceof SettingScope.OfPlayer of && this.omen.permissions.isOwner(of.id()) && !this.omen.permissions.isOwner(actor);
		return new View.Settings(!ownerOnly && this.omen.settings.canEdit(actor, page, scope), values, changed,
			this.omen.permissions.allowed(actor, Nodes.settings(page)) ? this.roleTags() : List.of());
	}

	private <T> String valueText(Setting<T> setting, SettingScope scope) {
		return setting.type().format(this.omen.settings.get(setting, scope));
	}

	private View presets() {
		return new View.Presets(this.omen.presets.all().stream()
			.map(preset -> new View.PresetInfo(preset.id(), preset.name(), preset.settings().changed().size(), this.omen.settings.differences(preset.settings()).size()))
			.sorted(Comparator.comparing(View.PresetInfo::name, String.CASE_INSENSITIVE_ORDER))
			.toList());
	}

	// Players and roles

	/** Everyone online, and everyone who is offline but has something in Omen. */
	private Set<UUID> known(Actor actor) {
		Set<UUID> ids = this.onlineAndLocked(actor);
		this.omen.roles.all().forEach(role -> ids.addAll(role.members()));
		this.omen.players.loaded().stream().filter(player -> !player.grants.all().isEmpty() || !player.temporary.isEmpty()).forEach(player -> ids.add(player.id));
		return ids;
	}

	private Set<UUID> onlineAndLocked(Actor actor) {
		Set<UUID> ids = new HashSet<>(this.omen.lockdown.locks().keySet());
		this.omen.identity.known(actor).forEach(player -> ids.add(player.getUUID()));
		return ids;
	}

	private View.Players players(Actor actor, Collection<UUID> ids, boolean withRoles) {
		return new View.Players(
			ids.stream().map(id -> this.player(actor, id, withRoles))
				.sorted(Comparator.comparing((View.PlayerInfo player) -> !player.online()).thenComparing(View.PlayerInfo::name, String.CASE_INSENSITIVE_ORDER))
				.toList(),
			withRoles ? this.roleTags() : List.of(), List.of());
	}

	private List<View.TempInfo> temporary(UUID player) {
		long now = System.currentTimeMillis();
		return this.omen.temporary.of(player).stream()
			.map(grant -> new View.TempInfo(grant.kind() == TempGrant.Kind.ROLE, grant.target(), this.omen.temporary.describe(grant), grant.left(now), grant.isPaused()))
			.toList();
	}

	private View loadouts() {
		return new View.Loadouts(
			this.omen.loadouts.all().stream().map(loadout -> {
				Map<String, Integer> levels = new HashMap<>();
				loadout.features().forEach((id, grant) -> levels.put(id, grant.levels()));
				return new View.LoadoutInfo(loadout.id(), loadout.name(), levels);
			}).toList(),
			this.roleTags(),
			// The rest can only be undone by its number.
			this.omen.loadouts.history().stream().limit(LOADOUT_HISTORY)
				.map(given -> new View.LoadoutGiven(given.number(), given.time(), given.by(), given.describe()))
				.toList());
	}

	// Events

	private List<View.GroupInfo> groups() {
		return Audience.groups(this.omen).map(group -> new View.GroupInfo(group.text(), group.describe())).toList();
	}

	private View arenas(ServerPlayer player) {
		Arenas.Selection selection = this.omen.arenas.selection(player);
		Arena working = this.omen.arenas.working();
		return new View.Arenas(
			this.omen.arenas.all().stream().map(arena -> new View.ArenaInfo(arena.id(), arena.name(), arena.describeArea(), arena.allowed().stream().map(ArenaRule::id).toList(),
				List.copyOf(arena.blocked()), arena.box(), arena.colour().id(), arena.savedAt())).toList(),
			this.omen.arenas.isSelecting(player),
			selection == null || selection.first() == null ? "" : corner(selection.first()),
			selection == null || selection.second() == null ? "" : corner(selection.second()),
			working == null ? "" : working.id(),
			this.omen.arenas.progress());
	}

	private static String corner(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private View board(Actor actor) {
		boolean real = this.omen.identity.seesThrough(actor);
		return new View.Board(this.omen.board.isOn(), this.omen.board.timeLeft(), this.omen.board.isPaused(), this.omen.settings.get(EventSettings.BOARD_LISTS) == BoardList.TEAMS,
			this.omen.board.places().stream().map(place -> new View.PlaceInfo(place.id(), real ? place.name() : place.shown(), place.points(), place.lives(), place.isOut())).toList());
	}

	private View draw() {
		return new View.Draw(
			this.omen.draw.roles().stream().map(role -> new View.DrawRoleInfo(role.id(), role.name(), role.count(), role.colour().id(), role.task(), role.loadout())).toList(),
			this.omen.draw.drawn().entrySet().stream().map(one -> new View.DrawnInfo(one.getKey(), one.getValue().player(), one.getValue().role().displayName())).toList(),
			this.omen.loadouts.all().stream().map(loadout -> new View.LoadoutTag(loadout.id(), loadout.name())).toList(),
			this.groups());
	}

	private View polls(ServerPlayer player) {
		Actor actor = Actor.of(player);
		boolean admin = this.omen.permissions.allowed(actor, AdminTool.POLLS.node());
		long now = System.currentTimeMillis();
		return new View.Polls(this.omen.polls.all().stream().filter(poll -> admin || this.omen.polls.isFor(poll, player)).map(poll -> {
			Integer own = poll.votes().get(player.getUUID());
			// Whole seconds, so that it only counts as different once per second.
			long left = !poll.isOpen() ? 0 : poll.until() == 0 ? -1 : Math.ceilDiv(Math.max(0, poll.until() - now), 1000L) * 1000;
			return new View.PollInfo(poll.number(), poll.question(), poll.answers(),
				this.omen.polls.showsVotes(poll, actor) ? IntStream.range(0, poll.answers().size()).map(poll::votesFor).boxed().toList() : List.of(),
				poll.votes().size(), own == null ? 0 : own + 1, this.omen.polls.isFor(poll, player), poll.isOpen(), left);
		}).toList(), admin ? this.groups() : List.of());
	}

	/** Someone who is hidden from whoever looks at this is shown as offline. */
	private View.PlayerInfo player(Actor actor, UUID id, boolean withRoles) {
		LockdownService.Lock lock = this.omen.lockdown.locks().get(id);
		Optional<View.LockInfo> frozen = Optional.ofNullable(this.omen.freeze.lock(id)).map(ViewService::lockInfo);
		ServerPlayer bot = this.omen.bots.body(id);

		if (bot != null) {
			return new View.PlayerInfo(id, bot.getGameProfile().name(), true, false, "", List.of(), Optional.empty(), Optional.empty(), -1, frozen);
		}

		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);
		boolean online = player != null && this.omen.identity.mayKnow(actor.player(), player);
		String version = online ? this.omen.handshake.version(id) : null;
		return new View.PlayerInfo(
			id,
			this.omen.players.name(id),
			online,
			this.omen.permissions.isOwner(id),
			version == null ? "" : version,
			withRoles ? this.omen.roles.permanentOf(id).stream().filter(role -> !role.isDefault()).map(Role::id).toList() : List.of(),
			Optional.ofNullable(lock).map(ViewService::lockInfo),
			online && this.omen.identity.seesThrough(actor) ? Optional.ofNullable(this.omen.identity.describe(player)) : Optional.empty(),
			this.omen.lives.enabled() ? this.omen.lives.lives(id) : -1,
			frozen);
	}

	private static View.LockInfo lockInfo(LockdownService.Lock lock) {
		return new View.LockInfo(lock.by(), lock.since().toEpochMilli());
	}

	private static View.RoleTag tag(Role role) {
		return new View.RoleTag(role.id(), role.name(), role.colour());
	}

	private List<View.RoleTag> roleTags() {
		return this.omen.roles.all().stream().map(ViewService::tag).toList();
	}

	private View roles() {
		return new View.Roles(this.omen.roles.all().stream().map(role -> new View.RoleInfo(
			tag(role),
			role.inherits(),
			role.members().stream()
				.map(id -> new View.Member(id, this.omen.players.name(id)))
				.sorted(Comparator.comparing(View.Member::name, String.CASE_INSENSITIVE_ORDER))
				.toList())).toList());
	}

	private View access(Watcher watcher) throws RefusedException {
		String target = watcher.asked.target();
		NameAndId player = watcher.target;

		if (player != null) {
			return this.access(
				Component.literal(player.name()),
				this.omen.permissions.isOwner(player.id()),
				this.omen.players.get(player.id()).grants,
				node -> this.omen.permissions.check(player.id(), node));
		}

		if (target.startsWith(WatchPayload.Kind.ROLE)) {
			Role role = this.omen.roles.require(target.substring(WatchPayload.Kind.ROLE.length()));
			return this.access(role.displayName(), false, role.grants,
				node -> Objects.requireNonNullElseGet(this.omen.permissions.ofRole(role, node), PermissionService::nothing));
		}

		return new View.OfAccess(Component.empty(), false, Map.of(), Map.of(), this.roleTags());
	}

	private View access(Component name, boolean fixed, Grants own, Function<String, Access> result) {
		Map<String, View.Result> results = new HashMap<>();

		for (String node : Nodes.all()) {
			Access access = result.apply(node);
			results.put(node, new View.Result(access.allowed(), access.levels(), access.edit(), access.source()));
		}

		return new View.OfAccess(name, fixed, Map.copyOf(own.all()), results, this.roleTags());
	}

	// Storage and homes

	private View voidChest(UUID player, String searched, List<VoidSearch.Found> found) {
		int pages = Features.VOID_CHEST.pages(this.omen, player);
		return new View.VoidChest(
			pages,
			this.omen.players.get(player).voidPages.entrySet().stream()
				.filter(entry -> entry.getKey() <= pages)
				.map(entry -> new View.PageInfo(entry.getKey(), entry.getValue().name(), Optional.ofNullable(entry.getValue().item())))
				.toList(),
			searched,
			found.stream().map(item -> new View.FoundItem(item.page(), item.item(), item.name(), Optional.ofNullable(item.inside()), item.count())).toList());
	}

	private void searchVoidChest(ServerPlayer player, Watcher watcher) {
		UUID id = player.getUUID();
		String text = watcher.asked.target();

		Features.VOID_CHEST.find(this.omen, id, text).whenCompleteAsync((found, error) -> {
			ServerPlayer reader = this.omen.server.getPlayerList().getPlayer(id);

			if (reader == null || this.watchers.get(id) != watcher) {
				return;
			}

			this.send(reader, watcher, error == null
				? this.voidChest(id, text, found)
				: new View.Refused(Text.tr("void.failed", "Your Void chest could not be loaded. Nothing in it changed. The server log has the details.")));
		}, this.omen.server);
	}

	private View homes(UUID player) {
		return new View.Homes(Features.HOMES.most(this.omen, player), this.omen.players.get(player).homes.values().stream()
			.map(home -> new View.HomeInfo(home.name(), home.worldName(), BlockPos.containing(home.place())))
			.toList());
	}

	// Test dummies

	private View dummies() {
		return new View.Dummies(BotService.available(), this.omen.dummies.all().stream().map(dummy -> new View.DummyInfo(
			dummy.body().getUUID(),
			dummy.name(),
			Mth.ceil(dummy.body().getHealth()),
			dummy.hearts(),
			dummy.hitsPerSecond(),
			Dummy.SLOTS.stream().map(slot -> Optional.of(dummy.body().getItemBySlot(slot)).filter(item -> !item.isEmpty()).map(ItemStack::getItem)).toList(),
			dummy.followedName())).toList());
	}

	// Null

	private View nulls(Actor actor) {
		List<View.NullInfo> members = this.omen.army.members().stream().map(member -> {
			ServerPlayer body = member.body();
			UUID leader = this.omen.army.shownLeader(actor.player(), member);
			return new View.NullInfo(member.id(), body == null ? Util.NIL_UUID : body.getUUID(), member.name(), member.kind(),
				leader == null ? "" : this.omen.players.name(leader), body == null ? 0 : Mth.ceil(body.getHealth()), body == null ? 0 : Mth.ceil(body.getMaxHealth()), member.doing());
		}).toList();
		NullRaid.Plan plan = NullRaid.Plan.normal(this.omen);
		Map<String, Integer> styles = new HashMap<>();
		plan.force().styles().forEach((style, count) -> styles.put(style.id(), count));
		ServerPlayer carrier = this.omen.army.totem.carrier();
		Component totem = carrier != null && this.omen.identity.mayKnow(actor.player(), carrier)
			? Text.tr("null.totem.carrier", "%s carries the Totem of Null.", carrier.getGameProfile().name())
			: Text.tr("null.totem.nobody", "Nobody carries the Totem of Null.");
		return new View.Nulls(BotService.available(), members, this.omen.settings.get(NullSettings.MOST_AT_ONCE), this.omen.army.describeSkin(), totem,
			Optional.ofNullable(this.omen.army.raid()).map(NullRaid::describe), Optional.ofNullable(this.omen.army.boss()).map(NullBoss::describe), this.groups(),
			new View.NullPlan(plan.waves(), plan.force().soldiers(), plan.force().commanders(), styles, plan.boss(), plan.pause(), plan.arrival().id()));
	}

	private View moves(ServerPlayer viewer) {
		return new View.Moves(BotService.available(), this.omen.settings.get(NullSettings.USE_MOVES), Optional.ofNullable(this.omen.moves.recording(viewer)),
			this.omen.moves.saved.all().stream().map(move -> {
				Map<String, String> values = new HashMap<>();
				List<String> changed = new ArrayList<>();

				for (Setting<?> setting : MoveSettings.PAGE.settings()) {
					values.put(setting.key(), valueText(move, setting));

					if (move.isChanged(setting)) {
						changed.add(setting.key());
					}
				}

				return new View.MoveInfo(move.id(), move.name(), move.icon(), move.describe(), move.describeNeeds(), this.omen.moves.describeUsers(move), values, changed);
			}).sorted(Comparator.comparing(View.MoveInfo::name, String.CASE_INSENSITIVE_ORDER)).toList(),
			this.omen.army.members().stream().map(member -> new View.BotTag(member.name(), member.kind())).toList());
	}

	private static <T> String valueText(Move move, Setting<T> setting) {
		return setting.type().format(move.get(setting));
	}

	private View nullGear(NullKit kit) {
		return new View.NullGear(this.omen.army.gear.all(kit), this.omen.army.gear.changes(kit).stream().map(NullGear.Slot::id).toList());
	}

	// Spectating

	private View watchable(ServerPlayer viewer) {
		UUID watched = this.omen.spectate.watched(viewer);
		return new View.Watchable(SpectateService.isWatching(viewer), this.omen.spectate.watchable(viewer).stream().map(player -> {
			UUID look = this.omen.identity.look(viewer, player);
			boolean showsLives = this.omen.lives.enabled() && look.equals(player.getUUID()) && !BotService.isBot(player);
			return new View.WatchInfo(look, this.omen.identity.nameFor(viewer, player), worldName(player.level().dimension()),
				showsLives ? this.omen.lives.lives(player.getUUID()) : -1, player.getUUID().equals(watched));
		}).toList());
	}

	private View replays(ServerPlayer viewer) {
		return new View.Replays(SpectateService.isWatching(viewer), this.omen.replays.visible(viewer).stream()
			.map(replay -> new View.ReplayInfo(replay.player(), replay.name(), worldName(replay.world()), replay.time()))
			.toList());
	}

	private static String worldName(ResourceKey<Level> world) {
		return world.identifier().toShortString();
	}

	// World rules

	private static <T> List<T> page(Stream<T> all, int page) {
		// One more than fits, to know if there is a next page.
		return all.skip((Math.max(1, page) - 1L) * LIST_PAGE).limit(LIST_PAGE + 1L).toList();
	}

	private View maces(Actor actor, int page) {
		List<Tracked> maces = page(this.omen.maces.all().stream(), page);
		return new View.Maces(this.omen.maces.count(), this.omen.maces.limit(),
			maces.stream().limit(LIST_PAGE).map(mace -> this.place(actor, this.omen.maces, mace)).toList(),
			maces.size() > LIST_PAGE);
	}

	private View.MaceInfo place(Actor actor, ItemTracker tracker, Tracked one) {
		return new View.MaceInfo(one.shortId(), tracker.describe(one), !this.showsWhenSeen(actor, one) ? -1 : tracker.isSeenNow(one) ? 0 : one.seen());
	}

	private View weaponTracker(Actor actor, int page) {
		WeaponTracker tracker = this.omen.weapons.tracker;
		List<View.WeaponCount> counts = new ArrayList<>();
		List<View.WeaponPlace> places = new ArrayList<>();

		for (SavedItem weapon : this.omen.weapons.saved.all()) {
			if (tracker.count(weapon) > 0 || WeaponTracker.limit(weapon) > 0) {
				counts.add(new View.WeaponCount(weapon.look().item(), weapon.name(), tracker.count(weapon), WeaponTracker.limit(weapon)));
			}
		}

		List<Tracked> found = page(tracker.all().stream(), page);

		for (Tracked one : found.stream().limit(LIST_PAGE).toList()) {
			SavedItem weapon = tracker.weaponOf(one);

			// Those of a weapon that was just deleted are gone within a second.
			if (weapon != null) {
				places.add(new View.WeaponPlace(weapon.look().item(), weapon.name(), this.place(actor, tracker, one)));
			}
		}

		return new View.WeaponTracker(counts, places, found.size() > LIST_PAGE);
	}

	/** When a mace or super weapon was seen would tell that its player is online, also to those who may not know that. */
	public boolean showsWhenSeen(Actor actor, Tracked mace) {
		ServerPlayer holder = mace.place().kind().ofPlayer() ? this.omen.server.getPlayerList().getPlayer(mace.place().holder()) : null;
		return holder == null || this.omen.identity.mayKnow(actor.player(), holder);
	}

	private View recipes(WatchPayload asked) {
		boolean onlyOff = asked.target().startsWith(WatchPayload.Kind.ONLY_OFF);
		String text = onlyOff ? asked.target().substring(WatchPayload.Kind.ONLY_OFF.length()) : asked.target();
		List<RecipeRules.Entry> recipes = page(this.omen.recipes.find(text, onlyOff), asked.page());
		return new View.Recipes(recipes.stream().limit(LIST_PAGE)
			.map(recipe -> new View.RecipeInfo(recipe.key().identifier().toString(), recipe.result(), recipe.name(), recipe.station(), this.omen.recipes.isSwitchedOff(recipe)))
			.toList(), this.omen.settings.get(RuleSettings.RECIPES_OFF).size(), recipes.size() > LIST_PAGE);
	}

	private static View.ItemInfo savedItem(SavedItem item) {
		Map<String, String> values = new HashMap<>();
		List<String> changed = new ArrayList<>();

		for (Setting<?> setting : item.kind().page().settings()) {
			values.put(setting.key(), valueText(item, setting));

			if (item.isChanged(setting)) {
				changed.add(setting.key());
			}
		}

		return new View.ItemInfo(item.id(), item.kind().id(), item.name(), item.look().item(), item.kind().summary(item), values, changed);
	}

	private static <T> String valueText(SavedItem item, Setting<T> setting) {
		return setting.type().format(item.get(setting));
	}

	private View ownRecipes() {
		return new View.OwnRecipes(
			this.omen.ownRecipes.all().stream().map(recipe -> {
				OwnRecipe.Plan plan = recipe.plan();
				return new View.OwnRecipeInfo(recipe.id(), plan.name(), plan.kind(), plan.parts().stream().map(View.PartInfo::of).toList(),
					plan.result() instanceof Result.OfItem item ? item.stack() : ItemStack.EMPTY,
					plan.result() instanceof Result.OfOmen of ? Optional.of(of.omen()) : Optional.empty(),
					plan.time(), plan.experience(), plan.limit(), recipe.made(), this.omen.ownRecipes.isOn(recipe), Optional.ofNullable(this.omen.ownRecipes.problem(recipe)));
			}).toList(),
			this.omen.items.entries().map(entry -> new View.OmenItem(new Part.OmenRef(entry.kind().id(), entry.key()), entry.name(), entry.look().item())).toList());
	}

	private View border() {
		Border border = this.omen.border;
		WorldBorder main = border.main();
		return new View.Border((int) Math.round(main.getSize()), (int) Math.round(border.movingFor() > 0 ? main.getLerpTarget() : main.getSize()), border.movingFor(),
			(int) Math.round(main.getCenterX()), (int) Math.round(main.getCenterZ()),
			border.isRunning() ? border.stage() : 0, border.total(), border.untilNext(),
			this.omen.settings.get(RuleSettings.BORDER_STAGES).stream().map(BorderStageType.INSTANCE::format).toList());
	}

	// Life log

	private void readLifeLog(ServerPlayer player, Watcher watcher) {
		String name = watcher.asked.target().trim();
		int skip = (int) Math.min(Integer.MAX_VALUE, (Math.max(1, watcher.asked.page()) - 1L) * AUDIT_PAGE);
		UUID id = player.getUUID();
		watcher.logEntries = this.omen.lives.log.recorded();

		this.omen.lives.log.read(entry -> name.isEmpty() || entry.target().shown().equalsIgnoreCase(name) || entry.cause().shown().equalsIgnoreCase(name), skip, AUDIT_PAGE + 1)
			.whenCompleteAsync((lines, error) -> {
				ServerPlayer reader = this.omen.server.getPlayerList().getPlayer(id);

				if (reader == null || this.watchers.get(id) != watcher) {
					return;
				}

				if (error != null) {
					Omen.LOGGER.error("Could not read the life log", error);
					this.send(reader, watcher, new View.Refused(Text.tr("lives.log_failed", "The life log could not be read. The server log has the details.")));
				} else {
					this.send(reader, watcher, new View.LifeLog(lines.stream().limit(AUDIT_PAGE).map(line -> new View.LifeLine(
						line.entry().id(),
						line.entry().time().toEpochMilli(),
						LifeTexts.describe(line.entry()),
						LifeTexts.hidden(line.entry()),
						line.undone(),
						line.entry().kind() != LifeEntry.Kind.UNDO && !line.undone())).toList(), lines.size() > AUDIT_PAGE));
				}
			}, this.omen.server);
	}

	// Moderation

	private View frozen(Actor actor) {
		Set<UUID> ids = new HashSet<>(this.omen.freeze.players().keySet());
		this.omen.identity.known(actor).forEach(player -> ids.add(player.getUUID()));
		this.omen.dummies.all().forEach(dummy -> ids.add(dummy.body().getUUID()));
		return this.players(actor, ids, false);
	}

	private View rollbacks(Actor actor) {
		RollbackPlan plan = this.omen.rollbacks.waiting(actor);
		List<Component> waiting = new ArrayList<>();

		if (plan != null) {
			waiting.add(Rollbacks.describe(plan));

			if (plan.skipped() > 0) {
				waiting.add(Rollbacks.describeSkipped(plan));
			}
		}

		return new View.Rollbacks(waiting, this.omen.rollbacks.progress(), this.omen.rollbacks.isUndoing(), this.omen.rollbacks.past().stream()
			.map(past -> new View.PastRollback(past.id(), past.time(), past.by(), past.target().name(),
				past.middle().getX() + " " + past.middle().getZ() + ", " + worldName(past.world()), past.blocks(), past.items(), past.undone()))
			.toList());
	}

	private View adminChat(ServerPlayer reader) {
		return new View.AdminChat(this.omen.adminChat.isTalking(reader), this.omen.adminChat.lines().stream()
			.filter(line -> {
				ServerPlayer writer = line.writer() == null ? null : this.omen.server.getPlayerList().getPlayer(line.writer());
				return writer == null || this.omen.dead.mayRead(reader, writer);
			})
			.map(line -> {
				ServerPlayer writer = line.writer() == null ? null : this.omen.server.getPlayerList().getPlayer(line.writer());
				String name = writer == null ? line.name()
					: this.omen.identity.mayKnow(reader, writer) ? this.omen.identity.nameFor(reader, writer) : Text.tr("identity.someone", "Someone").getString();
				return new View.ChatLine(line.time(), name, line.text());
			}).toList());
	}

	/** Sends a page of a log after it was read, unless the player went on to something else meanwhile. */
	private <T> void sendLater(ServerPlayer player, Watcher watcher, CompletableFuture<List<T>> reading, Component failed, Function<List<T>, View> view) {
		UUID id = player.getUUID();
		reading.whenCompleteAsync((entries, error) -> {
			ServerPlayer reader = this.omen.server.getPlayerList().getPlayer(id);

			if (reader == null || this.watchers.get(id) != watcher) {
				return;
			}

			if (error != null) {
				Omen.LOGGER.error("Could not read a log for the UI", error);
				this.send(reader, watcher, new View.Refused(failed));
			} else {
				this.send(reader, watcher, view.apply(entries));
			}
		}, this.omen.server);
	}

	private static int skip(Watcher watcher) {
		return (int) Math.min(Integer.MAX_VALUE, (Math.max(1, watcher.asked.page()) - 1L) * AUDIT_PAGE);
	}

	private void readPunishments(ServerPlayer player, Watcher watcher) {
		String name = watcher.asked.target().trim();
		this.sendLater(player, watcher, this.omen.punishments.log.read(name, skip(watcher), AUDIT_PAGE + 1),
			Text.tr("punish.log_failed", "The history could not be read. The server log has the details."), entries -> {
				List<Component> now = new ArrayList<>();
				boolean muted = false;
				boolean banned = false;

				if (!name.isEmpty()) {
					try {
						NameAndId target = this.omen.players.find(name);
						Mute mute = this.omen.punishments.mute(target.id());
						UserBanListEntry ban = this.omen.punishments.ban(target);
						muted = mute != null;
						banned = ban != null;

						if (mute != null) {
							now.add(mute.until() == 0
								? Text.tr("punish.now_muted", "%s is muted until someone ends it.", target.name())
								: Text.tr("punish.now_muted_for", "%s is muted for %s.", target.name(), DurationType.secondsLeft(Math.max(0, mute.until() - System.currentTimeMillis()))));
						}

						if (ban != null) {
							now.add(ban.getExpires() == null
								? Text.tr("punish.now_banned", "%s is banned until someone ends it.", target.name())
								: Text.tr("punish.now_banned_for", "%s is banned for %s.", target.name(), DurationType.secondsLeft(Math.max(0, ban.getExpires().getTime() - System.currentTimeMillis()))));
						}
					} catch (RefusedException e) {
						now.add(e.reason());
					}
				}

				return new View.Punishments(muted, banned, now, entries.stream().limit(AUDIT_PAGE)
					.map(entry -> new View.LogLine(entry.time().toEpochMilli(), Punishments.describe(entry), iconOf(entry.kind()), "")).toList(), entries.size() > AUDIT_PAGE);
			});
	}

	private static Item iconOf(PunishmentEntry.Kind kind) {
		return switch (kind) {
			case WARN -> Items.PAPER;
			case MUTE -> Items.BARRIER;
			case KICK -> Items.LEATHER_BOOTS;
			case BAN -> Items.IRON_BARS;
			case UNMUTE, UNBAN -> Items.LIME_DYE;
		};
	}

	private void readFlags(ServerPlayer player, Watcher watcher) {
		boolean reveals = this.omen.inspector.reveals(Actor.of(player));
		this.sendLater(player, watcher, this.omen.flags.log.read(watcher.asked.target().trim(), reveals, skip(watcher), AUDIT_PAGE + 1),
			Text.tr("flag.log_failed", "The flags could not be read. The server log has the details."),
			entries -> new View.Flags(this.omen.flags.isPaused(), entries.stream().limit(AUDIT_PAGE)
				.map(entry -> new View.LogLine(entry.time().toEpochMilli(), CheatFlags.describe(entry, reveals), iconOf(entry.kind()), entry.place())).toList(), entries.size() > AUDIT_PAGE));
	}

	private static Item iconOf(FlagEntry.Kind kind) {
		return switch (kind) {
			case REACH -> Items.FISHING_ROD;
			case SPEED -> Items.SUGAR;
			case FLIGHT -> Items.FEATHER;
			case ATTACKS -> Items.IRON_SWORD;
		};
	}

	private void readWeaponLog(ServerPlayer player, Watcher watcher) {
		boolean reveals = this.omen.inspector.reveals(Actor.of(player));
		this.sendLater(player, watcher, this.omen.weapons.log.read(watcher.asked.target().trim(), reveals, skip(watcher), AUDIT_PAGE + 1),
			Text.tr("weapon.log_failed", "The log could not be read. The server log has the details."),
			entries -> new View.WeaponLog(entries.stream().limit(AUDIT_PAGE)
				.map(entry -> new View.LogLine(entry.time().toEpochMilli(), Weapons.describe(entry, reveals), Items.FISHING_ROD, entry.place())).toList(), entries.size() > AUDIT_PAGE));
	}

	private void readBlockLog(ServerPlayer player, Watcher watcher) {
		LogQuery query;

		try {
			query = LogQuery.read(watcher.asked.target());
		} catch (RefusedException e) {
			this.send(player, watcher, new View.Refused(e.reason()));
			return;
		}

		boolean reveals = this.omen.inspector.reveals(Actor.of(player));
		boolean inspecting = this.omen.inspector.isOn(player);
		this.sendLater(player, watcher, this.omen.inspector.find(query, reveals, skip(watcher), AUDIT_PAGE + 1), Inspector.failed(),
			entries -> new View.BlockLog(inspecting, entries.stream().limit(AUDIT_PAGE).map(entry -> new View.LogLine(entry.time(), BlockTexts.describe(entry, reveals),
				BlockTexts.icon(entry), entry.pos().getX() + " " + entry.pos().getY() + " " + entry.pos().getZ())).toList(), entries.size() > AUDIT_PAGE));
	}

	// Audit log

	private void readAudit(ServerPlayer player, Watcher watcher) {
		String name = watcher.asked.target().isBlank() ? null : watcher.asked.target().trim();
		int skip = (int) Math.min(Integer.MAX_VALUE, (Math.max(1, watcher.asked.page()) - 1L) * AUDIT_PAGE);
		UUID id = player.getUUID();

		// One more than fits, to know if there is a next page.
		this.omen.audit.read(name, skip, AUDIT_PAGE + 1).whenCompleteAsync((entries, error) -> {
			ServerPlayer reader = this.omen.server.getPlayerList().getPlayer(id);

			if (reader == null || this.watchers.get(id) != watcher) {
				return;
			}

			if (error != null) {
				Omen.LOGGER.error("Could not read the audit log", error);
				this.send(reader, watcher, new View.Refused(Text.tr("audit.failed", "The audit log could not be read. The server log has the details.")));
			} else {
				this.send(reader, watcher, audit(entries.stream().limit(AUDIT_PAGE).toList(), entries.size() > AUDIT_PAGE));
			}
		}, this.omen.server);
	}

	private static View audit(List<AuditEntry> entries, boolean more) {
		return new View.Audit(entries.stream().map(entry -> new View.AuditLine(
			entry.time().toEpochMilli(),
			entry.actorName(),
			entry.action(),
			shorten(entry.target()),
			shorten(entry.before()),
			shorten(entry.after()))).toList(), more);
	}

	private static String shorten(String text) {
		return text.length() <= MAX_TEXT_LENGTH ? text : text.substring(0, MAX_TEXT_LENGTH) + "...";
	}
}
