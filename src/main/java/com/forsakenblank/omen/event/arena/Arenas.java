package com.forsakenblank.omen.event.arena;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.NbtFile;
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.features.possess.PossessService;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.permission.AdminTool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.gson.JsonObject;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * EVT-02 and EVT-03: areas with their own rules, and putting them back how they were. Who may do what in them is asked from
 * {@link ArenaRules}, {@link Attacks} and the activation of features.
 */
public final class Arenas {
	private static final int MOST_ARENAS = 100;
	/** Saving more than this would need too much memory. */
	private static final long MOST_BLOCKS = 10_000_000;
	private static final String EXTENSION = ".json";
	private static final int SHOW_EVERY = 10;

	private final OmenServer omen;
	private final Path folder;
	private final Map<String, Arena> arenas = new TreeMap<>();
	private final ArenaBoxes boxes;
	/** What admins have selected, until they leave. */
	private final Map<UUID, Selection> selections = new HashMap<>();
	/** Whose clicks choose the corners. */
	private final Set<UUID> selecting = new HashSet<>();
	/** Where players were in the last tick, when that was allowed. */
	private final Map<UUID, Place> places = new HashMap<>();
	/** Who may go anywhere until the next tick, because an admin moved them. */
	private final Set<UUID> free = new HashSet<>();
	/** The arenas each player is in. Only has players who are in one. */
	private final Map<UUID, Set<String>> inside = new HashMap<>();
	private @Nullable ArenaJob job;
	/** A copy is on its way from the disk or to it. */
	private @Nullable Arena busy;

	/** @param first null while only the other corner is chosen */
	public record Selection(ResourceKey<Level> world, @Nullable BlockPos first, @Nullable BlockPos second) {
	}

	private record Place(ServerPlayer body, ServerLevel level, Vec3 pos) {
	}

	public Arenas(OmenServer omen) {
		this.omen = omen;
		this.folder = omen.folder.resolve("arenas");
		this.boxes = new ArenaBoxes(omen);

		if (!Files.isDirectory(this.folder)) {
			return;
		}

		try (Stream<Path> files = Files.list(this.folder)) {
			files.map(file -> file.getFileName().toString())
				.filter(file -> file.endsWith(EXTENSION))
				.forEach(file -> this.load(file.substring(0, file.length() - EXTENSION.length())));
		} catch (IOException e) {
			Omen.LOGGER.error("Could not read {}", this.folder, e);
			omen.problems.report("The arenas could not be read.");
		}

		// After everything else is there.
		omen.scheduler.after(1, this::finishResets);
	}

	private void load(String id) {
		JsonFile file = this.file(id);
		JsonObject json = file.load();

		if (json != null) {
			try {
				this.arenas.put(id, Arena.read(id, file, json));
			} catch (RefusedException | RuntimeException e) {
				file.keepBroken();
			}
		}
	}

	private JsonFile file(String id) {
		return new JsonFile(this.folder.resolve(id + EXTENSION), List.of(), this.omen.io, this.omen.problems);
	}

	private Path copyFile(Arena arena) {
		return this.folder.resolve(arena.id() + ".nbt");
	}

	public Collection<Arena> all() {
		return Collections.unmodifiableCollection(this.arenas.values());
	}

	public @Nullable Arena get(String id) {
		return this.arenas.get(id);
	}

	public Arena require(String id) throws RefusedException {
		Arena arena = this.arenas.get(id);

		if (arena == null) {
			throw new RefusedException(Text.tr("arena.unknown", "There is no arena called %s.", id));
		}

		return arena;
	}

	// What is allowed

	/** If the rules do not count for this player at all. */
	private boolean isFree(ServerPlayer player) {
		// Whoever is inside of a mob is a spectator too, but the mob can do everything that a player can.
		return player.isSpectator() && !PossessService.isInside(player) || BotService.isBot(player) || this.omen.settings.get(EventSettings.ARENA_FREE, player.getUUID());
	}

	/** An arena at this place that forbids something, or null. */
	private @Nullable Arena forbidding(Level level, BlockPos pos, ArenaRule rule) {
		for (Arena arena : this.arenas.values()) {
			if (!arena.allows(rule) && arena.contains(level, pos)) {
				return arena;
			}
		}

		return null;
	}

	/** If blocks at this place are protected, whoever wants to change them. */
	public boolean isProtected(Level level, BlockPos pos) {
		return this.forbidding(level, pos, ArenaRule.BUILDING) != null;
	}

	/** If this player cannot build here. Tells them. Safe to call from any thread and on both sides. */
	public static boolean refusesBuilding(@Nullable Player who, BlockPos pos) {
		OmenServer omen = who instanceof ServerPlayer ? OmenServer.ifOnThread() : null;

		if (omen == null || omen.arenas.arenas.isEmpty()) {
			return false;
		}

		ServerPlayer player = (ServerPlayer) who;
		Arena arena = omen.arenas.forbidding(player.level(), pos, ArenaRule.BUILDING);

		if (arena == null || omen.arenas.isFree(player)) {
			return false;
		}

		player.displayClientMessage(Text.bad(Text.tr("arena.no_building", "You cannot build in %s.", arena.name())), true);
		return true;
	}

	/** If the rules of arenas count for the player behind something. True when it was nobody. */
	boolean isBound(@Nullable Entity cause) {
		ServerPlayer player = Attacks.playerBehind(cause);
		return player == null || !this.isFree(player);
	}

	/** If players cannot hurt each other at this place, whoever does it. For when the one who did it is not here anymore. */
	public boolean isPeaceful(Level level, Vec3 place) {
		return this.arenas.values().stream().anyMatch(arena -> !arena.allows(ArenaRule.PVP) && arena.contains(level, place));
	}

	/** Why one player cannot hurt another, or null when they can. */
	public @Nullable Component fightRefusal(ServerPlayer attacker, ServerPlayer victim) {
		if (this.arenas.isEmpty()) {
			return null;
		}

		for (Arena arena : this.arenas.values()) {
			if (!arena.allows(ArenaRule.PVP) && (arena.contains(attacker.level(), attacker.position()) || arena.contains(victim.level(), victim.position()))) {
				// Only the attacker counts, because the other one did not do anything.
				return this.isFree(attacker) ? null : Text.tr("arena.no_fighting", "Players cannot hurt each other in %s.", arena.name());
			}
		}

		return null;
	}

	/** The arena that stops a player from using something where they are now, or null. */
	private @Nullable Arena blocking(ServerPlayer player, Feature feature) {
		// Whoever watches someone is not really there.
		if (this.arenas.isEmpty() || SpectateService.isWatching(player)) {
			return null;
		}

		for (Arena arena : this.arenas.values()) {
			if (arena.blocked.contains(feature.id()) && arena.contains(player.level(), player.position())) {
				return this.isFree(player) ? null : arena;
			}
		}

		return null;
	}

	/** If something does not work where the player is now. */
	public boolean blocks(ServerPlayer player, Feature feature) {
		return this.blocking(player, feature) != null;
	}

	/**
	 * If something does not work at a place, wherever the player is.
	 *
	 * @param player who used it, or null when they are offline
	 */
	public boolean blocksAt(@Nullable ServerPlayer player, Level level, Vec3 place, Feature feature) {
		return this.blockingAt(player, level, place, feature) != null;
	}

	private @Nullable Arena blockingAt(@Nullable ServerPlayer player, Level level, Vec3 place, Feature feature) {
		for (Arena arena : this.arenas.values()) {
			if (arena.blocked.contains(feature.id()) && arena.contains(level, place)) {
				return player != null && this.isFree(player) ? null : arena;
			}
		}

		return null;
	}

	/** For abilities that put something somewhere else than where the player is. */
	public void requireWorksAt(ServerPlayer player, Vec3 place, Feature feature) throws RefusedException {
		Arena arena = this.blockingAt(player, player.level(), place, feature);

		if (arena != null) {
			throw new RefusedException(Text.tr("arena.no_feature", "%s does not work in %s.", feature.name(), arena.name()));
		}
	}

	/** Step 4 of every use of a feature. */
	public void requireWorks(ServerPlayer player, Feature feature) throws RefusedException {
		Arena arena = this.blocking(player, feature);

		if (arena != null) {
			throw new RefusedException(Text.tr("arena.no_feature", "%s does not work in %s.", feature.name(), arena.name()));
		}
	}

	// Going in and out

	/** Refuses a teleport that goes over the edge of an arena where that is not allowed. */
	public void requireMove(ServerPlayer player, ServerLevel level, Vec3 to) throws RefusedException {
		Component refusal = this.isFree(player) ? null : this.crossing(player.level(), player.position(), level, to);

		if (refusal != null) {
			throw new RefusedException(refusal);
		}
	}

	/** The same for something in the world of a player that is not in the place of the player, such as a mob that they control. */
	public void requireMove(ServerPlayer player, Vec3 from, Vec3 to) throws RefusedException {
		Component refusal = this.arenas.isEmpty() || this.isFree(player) ? null : this.crossing(player.level(), from, player.level(), to);

		if (refusal != null) {
			throw new RefusedException(refusal);
		}
	}

	private @Nullable Component crossing(Level fromLevel, Vec3 from, Level toLevel, Vec3 to) {
		for (Arena arena : this.arenas.values()) {
			boolean before = arena.contains(fromLevel, from);
			boolean after = arena.contains(toLevel, to);

			if (!before && after && !arena.allows(ArenaRule.ENTERING)) {
				return Text.tr("arena.no_entering", "You cannot go into %s.", arena.name());
			}

			if (before && !after && !arena.allows(ArenaRule.LEAVING)) {
				return Text.tr("arena.no_leaving", "You cannot leave %s.", arena.name());
			}
		}

		return null;
	}

	/** An admin or Omen itself is about to move someone. That may go anywhere. */
	public static void letPass(Entity entity) {
		OmenServer omen = entity instanceof ServerPlayer ? OmenServer.ifOnThread() : null;

		if (omen != null) {
			omen.arenas.free.add(entity.getUUID());
		}
	}

	/** Every tick, after everything that moves players. */
	public void tick() {
		this.tickJob();

		if (!this.arenas.isEmpty()) {
			this.omen.server.getPlayerList().getPlayers().forEach(this::follow);
		} else if (!this.inside.isEmpty()) {
			this.omen.server.getPlayerList().getPlayers().forEach(this::lookWhere);
		}

		this.free.clear();
		this.boxes.tick(this);
	}

	private void follow(ServerPlayer player) {
		UUID id = player.getUUID();

		// They go back to where they were after watching.
		if (SpectateService.isWatching(player)) {
			return;
		}

		if (!player.isAlive()) {
			this.places.remove(id);
			return;
		}

		Place before = this.places.get(id);
		// Someone with a new body died or left the End, and was put somewhere by the game.
		boolean checked = before != null && before.body == player && !this.free.contains(id) && !this.isFree(player);
		Component refusal = checked ? this.crossing(before.level, before.pos, player.level(), player.position()) : null;

		if (refusal != null) {
			player.displayClientMessage(Text.bad(refusal), true);
			this.omen.movement.teleport(player, before.level, before.pos, player.getYRot(), player.getXRot());
			return;
		}

		this.places.put(id, new Place(player, player.level(), player.position()));
		this.lookWhere(player);
	}

	/** Abilities that do not work in an arena end when someone goes in, and traits come back when they leave. */
	private void lookWhere(ServerPlayer player) {
		Set<String> now = this.arenas.values().stream().filter(arena -> arena.contains(player.level(), player.position())).map(Arena::id).collect(Collectors.toSet());
		Set<String> before = now.isEmpty() ? this.inside.remove(player.getUUID()) : this.inside.put(player.getUUID(), now);

		if (!now.equals(before == null ? Set.of() : before)) {
			this.omen.features.arenaChanged(player);
		}
	}

	/** What is allowed changed, for everyone who is in an arena already. */
	public void rulesChanged() {
		this.omen.server.getPlayerList().getPlayers().forEach(this.omen.features::arenaChanged);
		this.omen.views.changed();
	}

	public void left(UUID player) {
		this.selections.remove(player);
		this.selecting.remove(player);
		this.places.remove(player);
		this.free.remove(player);
		this.inside.remove(player);
		this.boxes.left(player);
		ArenaRules.left(player);
	}

	// Selecting

	public @Nullable Selection selection(ServerPlayer player) {
		return this.selections.get(player.getUUID());
	}

	/** If the clicks of this player choose corners. */
	public boolean isSelecting(ServerPlayer player) {
		return this.selecting.contains(player.getUUID()) && this.omen.permissions.allowed(Actor.of(player), AdminTool.ARENAS.node());
	}

	/** Gives if it is on now. */
	public boolean setSelecting(Actor actor, boolean on) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		UUID id = actor.requirePlayer().getUUID();

		if (on) {
			this.selecting.add(id);
		} else {
			this.selecting.remove(id);
		}

		this.omen.views.changed();
		return on;
	}

	/** @param second which of the two corners */
	public void select(ServerPlayer player, BlockPos pos, boolean second) throws RefusedException {
		this.omen.permissions.require(Actor.of(player), AdminTool.ARENAS);
		ResourceKey<Level> world = player.level().dimension();
		Selection before = this.selection(player);
		// Corners in two worlds do not belong together.
		BlockPos other = before == null || before.world != world ? null : second ? before.first : before.second;
		BlockPos place = pos.immutable();
		this.selections.put(player.getUUID(), second ? new Selection(world, other, place) : new Selection(world, place, other));
		player.displayClientMessage(Text.tr("arena.corner", "Corner %s is at %s.", second ? 2 : 1, place.getX() + " " + place.getY() + " " + place.getZ()), true);
		this.omen.views.changed();
	}

	private Selection requireSelection(Actor actor) throws RefusedException {
		Selection selection = this.selection(actor.requirePlayer());

		if (selection == null || selection.first == null || selection.second == null) {
			throw new RefusedException(Text.tr("arena.no_selection", "Select two corners first. Use %s and click on blocks, or %s where you stand.",
				Text.value("/omen arena select"), Text.value("/omen arena corner 1")));
		}

		return selection;
	}

	// Changes

	public Arena create(Actor actor, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		Selection selection = this.requireSelection(actor);
		String clean = Names.check(name);
		String id = Names.id(clean);

		if (this.arenas.containsKey(id)) {
			throw new RefusedException(Text.tr("arena.exists", "There already is an arena called %s.", id));
		}

		if (this.arenas.size() >= MOST_ARENAS) {
			throw new RefusedException(Text.tr("arena.too_many", "There can be at most %s arenas.", MOST_ARENAS));
		}

		Arena arena = new Arena(id, this.file(id), clean, selection.world, BlockPos.min(selection.first, selection.second), BlockPos.max(selection.first, selection.second));
		this.arenas.put(id, arena);
		this.selections.remove(actor.requireId());
		this.selecting.remove(actor.requireId());
		this.changed(actor, "arena create", arena, "", arena.describeArea());
		return arena;
	}

	/** Moves it to what is selected. The saved blocks were of the old place, so they go away. */
	public void move(Actor actor, Arena arena) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		this.requireIdle(arena);
		Selection selection = this.requireSelection(actor);
		String before = arena.describeArea();
		arena.world = selection.world;
		arena.min = BlockPos.min(selection.first, selection.second);
		arena.max = BlockPos.max(selection.first, selection.second);
		arena.savedAt = 0;
		this.deleteCopy(arena);
		this.selections.remove(actor.requireId());
		this.selecting.remove(actor.requireId());
		this.changed(actor, "arena area", arena, before, arena.describeArea());
	}

	public void rename(Actor actor, Arena arena, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		String before = arena.name;
		arena.name = Names.check(name);
		this.changed(actor, "arena rename", arena, before, arena.name);
	}

	public void delete(Actor actor, Arena arena) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		this.requireIdle(arena);
		this.arenas.remove(arena.id());
		this.omen.saves.forget(arena);
		arena.delete();
		this.deleteCopy(arena);
		this.omen.audit.record(actor, "arena delete", arena.id(), arena.describeArea(), "");
		this.rulesChanged();
	}

	private void deleteCopy(Arena arena) {
		Path file = this.copyFile(arena);
		this.omen.io.run("delete " + file, () -> Files.deleteIfExists(file));
	}

	public void allow(Actor actor, Arena arena, ArenaRule rule, boolean allowed) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		String before = arena.allows(rule) ? "allowed" : "forbidden";

		if (allowed) {
			arena.allowed.add(rule);
		} else {
			arena.allowed.remove(rule);
		}

		this.changed(actor, "arena " + rule.id(), arena, before, allowed ? "allowed" : "forbidden");
	}

	/** Lets abilities, traits and tools work in an arena, or not. */
	public void block(Actor actor, Arena arena, Collection<Feature> features, boolean blocked) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		String before = arena.blocked.size() + " blocked";
		List<String> ids = features.stream().map(Feature::id).toList();

		if (blocked) {
			arena.blocked.addAll(ids);
		} else {
			ids.forEach(arena.blocked::remove);
		}

		this.changed(actor, blocked ? "arena block" : "arena unblock", arena, before, ids.size() == 1 ? ids.getFirst() : ids.size() + " features");
	}

	public void showBox(Actor actor, Arena arena, boolean shown) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		String before = arena.box ? "on" : "off";
		arena.box = shown;
		this.changed(actor, "arena box", arena, before, shown ? "on" : "off");
	}

	public void colour(Actor actor, Arena arena, LifeColour colour) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		String before = arena.colour.id();
		arena.colour = colour;
		this.changed(actor, "arena colour", arena, before, colour.id());
	}

	private void changed(Actor actor, String action, Arena arena, String before, String after) {
		this.omen.audit.record(actor, action, arena.id(), before, after);
		this.omen.saves.changed(arena);
		this.rulesChanged();
	}

	// Saving and resetting

	/** What is being saved or reset right now, or null. */
	public @Nullable Arena working() {
		return this.job != null ? this.job.arena : this.busy;
	}

	/** In percent. */
	public int progress() {
		return this.job == null ? 0 : this.job.progress();
	}

	private void requireIdle(Arena arena) throws RefusedException {
		if (this.working() == arena) {
			throw new RefusedException(Text.tr("arena.working", "%s is being saved or reset right now. Wait until that is done.", arena.name()));
		}
	}

	private void requireNothingRuns() throws RefusedException {
		Arena working = this.working();

		if (working != null) {
			throw new RefusedException(Text.tr("arena.working", "%s is being saved or reset right now. Wait until that is done.", working.name()));
		}
	}

	private ServerLevel level(Arena arena) throws RefusedException {
		ServerLevel level = this.omen.server.getLevel(arena.world);

		if (level == null) {
			throw new RefusedException(Text.tr("rollback.no_world", "The dimension %s does not exist anymore.", arena.world.identifier().toString()));
		}

		return level;
	}

	public void saveBlocks(Actor actor, Arena arena) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		this.requireNothingRuns();
		ServerLevel level = this.level(arena);

		if (arena.size() > MOST_BLOCKS) {
			throw new RefusedException(Text.tr("arena.too_large", "%s has %s blocks. At most %s can be saved.", arena.name(), arena.size(), MOST_BLOCKS));
		}

		this.job = ArenaJob.save(arena, actor, level);
		this.omen.audit.record(actor, "arena save", arena.id(), "", arena.size() + " blocks");
		this.omen.views.changed();
	}

	public void reset(Actor actor, Arena arena) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ARENAS);
		this.requireNothingRuns();
		ServerLevel level = this.level(arena);

		if (arena.savedAt == 0) {
			throw new RefusedException(Text.tr("arena.not_saved", "%s was never saved. Do that first, while it looks the way it should.", arena.name()));
		}

		Path file = this.copyFile(arena);
		this.busy = arena;
		this.omen.audit.record(actor, "arena reset", arena.id(), "", "");
		this.omen.views.changed();
		this.omen.io.supply(() -> {
			NbtFile.Result read = NbtFile.read(file);

			if (read.content() == null) {
				throw new IOException("There is nothing usable in " + file);
			}

			return ArenaCopy.read(read.content());
		}).whenCompleteAsync((copy, error) -> {
			this.busy = null;

			if (error != null) {
				Omen.LOGGER.error("Could not read the saved arena {}", arena.id(), error);
				arena.resetting = false;
				this.omen.saves.changed(arena);
				this.tell(actor, Text.bad(Text.tr("arena.reset_failed", "The saved blocks of %s could not be read. Nothing changed. The server log has the details.", arena.name())));
			} else {
				arena.resetting = true;
				this.omen.saves.changed(arena);
				this.omen.saves.flush();
				this.job = ArenaJob.reset(arena, actor, level, copy);
			}

			this.omen.views.changed();
		}, this.omen.server);
	}

	/** The server stopped in the middle of a reset. */
	private void finishResets() {
		for (Arena arena : this.arenas.values()) {
			if (arena.resetting && this.working() == null) {
				try {
					this.reset(Actor.OMEN, arena);
				} catch (RefusedException e) {
					Omen.LOGGER.warn("The reset of the arena {} could not go on: {}", arena.id(), e.reason().getString());
					arena.resetting = false;
					this.omen.saves.changed(arena);
				}
			}
		}
	}

	private void tickJob() {
		if (this.job == null) {
			return;
		}

		if (this.job.tick(this.omen.settings.get(EventSettings.ARENA_SPEED))) {
			ArenaJob done = this.job;
			this.job = null;

			if (done.resets) {
				this.finishReset(done);
			} else {
				this.finishSave(done);
			}

			this.omen.views.changed();
		} else if (this.omen.scheduler.now() % SHOW_EVERY == 0) {
			this.omen.views.changed();
		}
	}

	private void finishSave(ArenaJob done) {
		Arena arena = done.arena;

		if (done.missed > 0) {
			this.tell(done.actor, Text.bad(Text.tr("arena.save_missed", "%s was not saved, because parts of it could not be loaded.", arena.name())));
			return;
		}

		this.busy = arena;
		Path file = this.copyFile(arena);
		CompletableFuture<Boolean> writing = this.omen.io.supply(() -> {
			CompoundTag content = done.copy.write();
			NbtFile.write(file, content);
			return true;
		});
		writing.whenCompleteAsync((written, error) -> {
			this.busy = null;

			if (error != null) {
				Omen.LOGGER.error("Could not write the saved arena {}", arena.id(), error);
				this.tell(done.actor, Text.bad(Text.tr("arena.save_failed", "%s could not be saved. The server log has the details.", arena.name())));
			} else {
				arena.savedAt = System.currentTimeMillis();
				this.omen.saves.changed(arena);
				this.tell(done.actor, Text.tr("arena.saved", "Saved %s with %s blocks. Put it back with %s.", arena.name(), arena.size(), Text.value("/omen arena reset " + arena.id())));
			}

			this.omen.views.changed();
		}, this.omen.server);
	}

	private void finishReset(ArenaJob done) {
		Arena arena = done.arena;
		arena.resetting = false;
		this.omen.saves.changed(arena);
		this.tell(done.actor, Text.tr("arena.reset", "%s is back to how it was. %s blocks were different, and %s items, mobs and other things were cleared.",
			arena.name(), done.changed, done.cleared));

		if (done.missed > 0) {
			this.tell(done.actor, Text.bad(Text.tr("arena.reset_missed", "%s parts of it could not be loaded and stay as they are.", done.missed)));
		}

		this.finishResets();
	}

	private void tell(Actor actor, Component message) {
		UUID id = actor.id();
		ServerPlayer player = id == null ? null : this.omen.server.getPlayerList().getPlayer(id);

		if (player != null) {
			player.sendSystemMessage(message);
		} else if (id == null) {
			this.omen.server.sendSystemMessage(message);
		}
	}
}
