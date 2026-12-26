package com.forsakenblank.omen.core;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.area.Areas;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.bot.brain.BrainService;
import com.forsakenblank.omen.combat.LastHits;
import com.forsakenblank.omen.data.IoThread;
import com.forsakenblank.omen.data.PlayerStore;
import com.forsakenblank.omen.data.Problems;
import com.forsakenblank.omen.data.SaveQueue;
import com.forsakenblank.omen.event.Announcer;
import com.forsakenblank.omen.event.EventBoard;
import com.forsakenblank.omen.event.Polls;
import com.forsakenblank.omen.event.RoleDraw;
import com.forsakenblank.omen.event.arena.Arenas;
import com.forsakenblank.omen.event.snapshot.Snapshots;
import com.forsakenblank.omen.event.team.TeamChat;
import com.forsakenblank.omen.event.team.TeamChests;
import com.forsakenblank.omen.event.team.Teams;
import com.forsakenblank.omen.feature.FeatureService;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.decoy.DecoyService;
import com.forsakenblank.omen.features.dummy.DummyService;
import com.forsakenblank.omen.features.eavesdrop.ListenerService;
import com.forsakenblank.omen.features.footprints.FootprintService;
import com.forsakenblank.omen.features.hearts.MaxHearts;
import com.forsakenblank.omen.features.homes.HomeService;
import com.forsakenblank.omen.features.inventoryview.OfflineInventories;
import com.forsakenblank.omen.features.possess.PossessService;
import com.forsakenblank.omen.features.recall.RecallService;
import com.forsakenblank.omen.features.replay.ReplayService;
import com.forsakenblank.omen.features.silence.SilenceService;
import com.forsakenblank.omen.features.smokebomb.SmokeService;
import com.forsakenblank.omen.features.spectate.DeadRules;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.features.voidchest.VoidChests;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.items.OmenItems;
import com.forsakenblank.omen.items.recipe.OwnRecipes;
import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.log.AuditLog;
import com.forsakenblank.omen.log.BlockLog;
import com.forsakenblank.omen.messages.Messages;
import com.forsakenblank.omen.moderation.AdminChat;
import com.forsakenblank.omen.moderation.CheatFlags;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.moderation.Punishments;
import com.forsakenblank.omen.moderation.blocks.BlockWatcher;
import com.forsakenblank.omen.moderation.blocks.Inspector;
import com.forsakenblank.omen.moderation.blocks.Rollbacks;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.moves.Moves;
import com.forsakenblank.omen.net.ConsoleService;
import com.forsakenblank.omen.net.Handshake;
import com.forsakenblank.omen.net.SyncService;
import com.forsakenblank.omen.net.view.ViewService;
import com.forsakenblank.omen.null_army.NullArmy;
import com.forsakenblank.omen.permission.AccessEditor;
import com.forsakenblank.omen.permission.LockdownService;
import com.forsakenblank.omen.permission.PermissionService;
import com.forsakenblank.omen.permission.LoadoutStore;
import com.forsakenblank.omen.permission.RoleStore;
import com.forsakenblank.omen.permission.TemporaryService;
import com.forsakenblank.omen.portal.Portals;
import com.forsakenblank.omen.rules.Border;
import com.forsakenblank.omen.rules.CommandRules;
import com.forsakenblank.omen.rules.DimensionLocks;
import com.forsakenblank.omen.rules.EnchantmentCaps;
import com.forsakenblank.omen.rules.GracePeriod;
import com.forsakenblank.omen.rules.ItemLimits;
import com.forsakenblank.omen.rules.RecipeRules;
import com.forsakenblank.omen.rules.WorldClock;
import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.rules.tracking.Maces;
import com.forsakenblank.omen.setting.PresetStore;
import com.forsakenblank.omen.setting.SettingService;
import com.forsakenblank.omen.storage.StorageService;
import com.forsakenblank.omen.weapon.Weapons;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import org.jspecify.annotations.Nullable;

/** Everything Omen keeps for one running world. Singleplayer makes a new one for every world that is opened. */
public final class OmenServer {
	private static final int SAVE_INTERVAL = 100;
	private static final int TICKS_PER_SECOND = 20;
	private static final int SAME_ERROR_INTERVAL = 60 * TICKS_PER_SECOND;
	private static volatile @Nullable OmenServer current;

	public final MinecraftServer server;
	public final Path folder;
	public final IoThread io = new IoThread("Omen IO");
	public final Problems problems = new Problems();
	public final SaveQueue saves = new SaveQueue();
	public final Scheduler scheduler = new Scheduler();
	public final AuditLog audit;
	public final PlayerStore players;
	public final RoleStore roles;
	public final LockdownService lockdown;
	public final PermissionService permissions;
	public final AccessEditor access;
	public final TemporaryService temporary;
	public final LoadoutStore loadouts;
	public final SettingService settings;
	public final PresetStore presets;
	public final IdentityService identity;
	public final FeatureService features;
	public final MovementService movement;
	public final StorageService storage;
	public final VoidChests voidChests;
	public final OfflineInventories offlineItems;
	public final HomeService homes;
	public final RecallService recall;
	public final SilenceService silence;
	public final LastHits lastHits;
	/** What abilities put in the world: smoke, bubbles, runes and more. */
	public final Areas areas;
	public final SmokeService smoke;
	public final BotService bots;
	public final BrainService brains;
	public final DecoyService decoys;
	public final DummyService dummies;
	/** Pictures of nether portals, for super weapons and null members. */
	public final Portals portals = new Portals();
	public final NullArmy army;
	/** What null members learned from admins. */
	public final Moves moves;
	public final FootprintService footprints;
	public final ListenerService listeners;
	public final Handshake handshake;
	public final SyncService sync;
	public final ConsoleService console;
	public final ViewService views;
	public final LivesService lives;
	public final Messages messages;
	public final DeadRules dead;
	public final SpectateService spectate;
	/** Who is inside of which mob. */
	public final PossessService possess;
	public final ReplayService replays;
	public final Maces maces;
	/** Everything that keeps track of items in the world. */
	public final List<ItemTracker> trackers;
	public final ItemLimits itemLimits;
	public final EnchantmentCaps enchantments;
	public final RecipeRules recipes;
	public final OmenItems items;
	public final Weapons weapons;
	/** The ones that admins made. {@link #recipes} has the rules for all of them. */
	public final OwnRecipes ownRecipes;
	public final DimensionLocks dimensions;
	public final GracePeriod grace;
	public final Border border;
	public final WorldClock clock;
	public final CommandRules commandRules;
	public final FreezeService freeze;
	public final Punishments punishments;
	public final AdminChat adminChat;
	public final BlockLog blockLog;
	public final BlockWatcher blocks;
	public final Inspector inspector;
	public final Rollbacks rollbacks;
	public final CheatFlags flags;
	public final Teams teams;
	public final TeamChat teamChat;
	public final TeamChests teamChests;
	public final Arenas arenas;
	public final Announcer announcer;
	public final EventBoard board;
	public final RoleDraw draw;
	public final Snapshots snapshots;
	public final Polls polls;
	/** When a part last failed. */
	private final Map<String, Long> failed = new HashMap<>();

	private OmenServer(MinecraftServer server) {
		this.server = server;
		this.folder = server.getWorldPath(LevelResource.ROOT).resolve("omen").toAbsolutePath().normalize();
		this.audit = new AuditLog(this);
		this.players = new PlayerStore(this);
		// Before the roles, which ask for temporary ones.
		this.temporary = new TemporaryService(this);
		this.roles = new RoleStore(this);
		this.lockdown = new LockdownService(this);
		this.permissions = new PermissionService(this);
		this.access = new AccessEditor(this);
		this.settings = new SettingService(this);
		this.presets = new PresetStore(this);
		this.loadouts = new LoadoutStore(this);
		this.identity = new IdentityService(this);
		this.features = new FeatureService(this);
		this.movement = new MovementService(this);
		this.storage = new StorageService(this);
		this.voidChests = new VoidChests(this);
		this.offlineItems = new OfflineInventories(this);
		this.homes = new HomeService(this);
		this.recall = new RecallService(this);
		this.silence = new SilenceService(this);
		this.lastHits = new LastHits(this);
		this.areas = new Areas(this);
		this.smoke = new SmokeService(this);
		this.bots = new BotService(this);
		this.brains = new BrainService(this);
		this.decoys = new DecoyService(this);
		this.dummies = new DummyService(this);
		this.army = new NullArmy(this);
		this.moves = new Moves(this);
		this.footprints = new FootprintService(this);
		this.listeners = new ListenerService(this);
		this.handshake = new Handshake(this);
		this.sync = new SyncService(this);
		this.console = new ConsoleService(this);
		this.views = new ViewService(this);
		this.lives = new LivesService(this);
		this.messages = new Messages(this);
		this.dead = new DeadRules(this);
		this.spectate = new SpectateService(this);
		this.possess = new PossessService(this);
		this.replays = new ReplayService(this);
		this.maces = new Maces(this);
		this.itemLimits = new ItemLimits(this);
		this.enchantments = new EnchantmentCaps(this);
		this.recipes = new RecipeRules(this);
		this.items = new OmenItems(this);
		this.weapons = new Weapons(this);
		this.trackers = List.of(this.maces, this.weapons.tracker);
		this.ownRecipes = new OwnRecipes(this);
		this.dimensions = new DimensionLocks(this);
		this.grace = new GracePeriod(this);
		this.border = new Border(this);
		this.clock = new WorldClock(this);
		this.commandRules = new CommandRules(this);
		this.freeze = new FreezeService(this);
		this.punishments = new Punishments(this);
		this.adminChat = new AdminChat(this);
		this.blockLog = new BlockLog(this);
		this.blocks = new BlockWatcher(this);
		this.inspector = new Inspector(this);
		this.rollbacks = new Rollbacks(this);
		this.flags = new CheatFlags(this);
		this.teams = new Teams(this);
		this.teamChat = new TeamChat(this);
		this.teamChests = new TeamChests(this);
		this.arenas = new Arenas(this);
		this.announcer = new Announcer(this);
		this.board = new EventBoard(this);
		this.draw = new RoleDraw(this);
		this.snapshots = new Snapshots(this);
		this.polls = new Polls(this);
		this.scheduler.every(SAVE_INTERVAL, this.saves::flush);
		this.scheduler.every(TICKS_PER_SECOND, () -> this.server.getPlayerList().getPlayers().forEach(this.enchantments::check));
	}

	/** The running server, or null when no world is open. */
	public static @Nullable OmenServer get() {
		return current;
	}

	/** The running server when this is its thread, and otherwise null. For values that can only be checked with what is in the world. */
	public static @Nullable OmenServer ifOnThread() {
		OmenServer omen = current;
		return omen != null && omen.server.isSameThread() ? omen : null;
	}

	static void start(MinecraftServer server) {
		OmenServer old = current;

		if (old != null) {
			old.close();
		}

		OmenServer omen = new OmenServer(server);
		current = omen;
		// Minecraft loaded its recipes before this.
		omen.ownRecipes.load();
	}

	void tick() {
		this.scheduler.tick();
		this.guard("abilities and traits", this.features::tick);
		this.guard("movement", this.movement::tick);
		this.guard("homes", this.homes::tick);
		this.guard("recall marks", this.recall::tick);
		this.guard("silence", this.silence::tick);
		this.guard("areas", this.areas::tick);
		this.guard("decoys", this.decoys::tick);
		// Before everyone who uses them.
		this.guard("portals", this.portals::tick);
		this.guard("null members", this.army::tick);
		this.guard("what fake players think", this.brains::tick);
		this.guard("fake players", this.bots::tick);
		this.guard("test dummies", this.dummies::tick);
		this.guard("learned moves", this.moves::tick);
		this.guard("super weapons", this.weapons::tick);
		this.guard("footprints", this.footprints::tick);
		this.guard("listening points", this.listeners::tick);
		this.guard("replays", this.replays::tick);
		this.guard("the grace period", this.grace::tick);
		this.guard("the world border", this.border::tick);
		this.guard("time and weather", this.clock::tick);
		this.guard("rollbacks", this.rollbacks::tick);
		this.guard("temporary access", this.temporary::tick);
		// After everything of players that moves them.
		this.guard("arenas", this.arenas::tick);
		this.guard("titles and countdowns", this.announcer::tick);
		this.guard("the sidebar", this.board::tick);
		this.guard("polls", this.polls::tick);
		this.guard("changed access", this::accessChanged);
		this.guard("spectating", this.spectate::tick);
		this.guard("lives", this.lives::tick);
		// After everything that can move or push players.
		this.guard("frozen players", this.freeze::tick);
		this.guard("cheat flags", this.flags::tick);
		// After everything that moves players, and before others are told about them.
		this.guard("smoke", this.smoke::tick);
		this.guard("identities", this.identity::flush);
		// After everything that moves items.
		this.guard("maces and super weapons in the world", () -> this.trackers.forEach(ItemTracker::tick));
		this.guard("messages to Omen clients", this.sync::flush);
		this.guard("open pages", this.views::flush);
	}

	/** A mistake in one part must not stop the server, or the parts after it. */
	private void guard(String part, Runnable tick) {
		try {
			tick.run();
		} catch (RuntimeException e) {
			Long last = this.failed.get(part);

			// It probably fails again every tick, which would fill the log.
			if (last == null || this.scheduler.now() - last >= SAME_ERROR_INTERVAL) {
				this.failed.put(part, this.scheduler.now());
				Omen.LOGGER.error("Omen could not take care of {}. This is only logged once a minute", part, e);
			}
		}
	}

	private void accessChanged() {
		if (!this.permissions.takeChanged()) {
			return;
		}

		for (ServerPlayer player : List.copyOf(this.server.getPlayerList().getPlayers())) {
			this.features.recheck(player);
			this.server.getCommands().sendCommands(player);
			this.sync.accessChanged(player);
		}

		this.identity.changed();
	}


	/** Comes before anyone is told that this player joins. */
	public void joining(ServerPlayer player) {
		this.temporary.joining(player);
		this.features.joining(player);
		this.identity.joining(player);
	}

	void joined(ServerPlayer player) {
		this.players.joined(player);
		this.spectate.joined(player);
		MaxHearts.refresh(player);
		this.features.joined(player);
		// Before the health is put back, because this can change the most health they have.
		this.lives.joined(player);
		Features.HEALTH.joined(player);
		this.trackers.forEach(tracker -> tracker.joined(player));
		this.ownRecipes.joined(player);
		this.teams.joined(player);
		// After everything that belongs to how they left, because this replaces it.
		this.snapshots.appeared(player);
		this.draw.joined(player);
		this.polls.joined(player);
		Features.NICKNAME.joined(this, player);
		// Last, because this stops what the others gave back.
		this.freeze.appeared(player);
		this.punishments.joined(player);
		this.sync.accessChanged(player);
		this.sync.activityChanged(player);
		this.views.changed();

		if (this.permissions.isOwner(player.getUUID())) {
			this.problems.show(player);
		}
	}

	void died(ServerPlayer player) {
		this.replays.died(player);
		this.spectate.died(player);
		this.features.died(player);
		this.homes.died(player);
		this.recall.died(player);
	}

	/** @param alive true when they left the End, and false after dying */
	void respawned(ServerPlayer old, ServerPlayer player, boolean alive) {
		MaxHearts.refresh(player);
		this.features.respawned(player);
		// Before lives, which can give them another game mode.
		this.spectate.respawned(player);
		this.lives.respawned(player);
		Features.HEALTH.respawned(old, player, alive);
		this.movement.respawned(player);

		if (!alive) {
			this.replays.respawned(player);
		}

		this.snapshots.appeared(player);

		this.freeze.appeared(player);
	}

	void left(ServerPlayer player) {
		// First, so that they are saved where they belong.
		this.spectate.left(player);
		this.replays.left(player.getUUID());
		this.features.left(player, false);
		this.trackers.forEach(tracker -> tracker.left(player));
		this.itemLimits.left(player.getUUID());
		this.items.left(player.getUUID());
		this.weapons.left(player.getUUID());
		this.army.left(player);
		this.moves.left(player);
		this.grace.left(player);
		this.freeze.left(player.getUUID());
		this.adminChat.left(player.getUUID());
		this.inspector.left(player.getUUID());
		this.rollbacks.left(player.getUUID());
		this.flags.left(player.getUUID());
		this.teamChat.left(player.getUUID());
		this.arenas.left(player.getUUID());
		this.announcer.left(player);
		this.board.left(player.getUUID());
		this.polls.left(player);
		this.temporary.left(player);
		this.movement.forget(player.getUUID());
		this.homes.left(player.getUUID());
		this.recall.left(player.getUUID());
		this.smoke.left(player);
		this.identity.changed();
		this.handshake.forget(player.getUUID());
		this.sync.forget(player.getUUID());
		this.views.forget(player.getUUID());
		this.views.changed();
		this.saves.flush();
	}

	/** Turns everything off while the players are still online, so that they are saved as normal players. */
	void stopping() {
		for (ServerPlayer player : this.server.getPlayerList().getPlayers()) {
			// Also gives them back what is on the cursor, because Minecraft does not do that anymore when it stops.
			StorageService.close(player);
			this.spectate.left(player);
			this.features.left(player, true);
			this.temporary.left(player);
		}

		this.areas.clear();
		this.weapons.stopAll();
		this.rollbacks.stopping();
		this.trackers.forEach(ItemTracker::stopping);
		this.grace.stopping();
		this.border.stopping();
		this.board.stopping();
		this.decoys.close();
		this.moves.close();
		this.dummies.close();
		this.army.close();
		this.bots.close();
		this.brains.close();
		this.saves.flush();
		this.voidChests.flush();
		this.teamChests.flush();
		this.offlineItems.flush();
	}

	void close() {
		this.saves.flush();
		// Players can still change something while they are removed.
		this.blocks.flush();
		this.blockLog.close();
		this.voidChests.close();
		this.teamChests.close();
		this.io.close();

		if (current == this) {
			current = null;
		}
	}
}
