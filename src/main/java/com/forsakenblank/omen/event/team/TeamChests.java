package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.IoThread;
import com.forsakenblank.omen.data.NbtFile;
import com.forsakenblank.omen.permission.AdminTool;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

import org.jspecify.annotations.Nullable;

/**
 * Loads the chests of teams when they are first opened, and saves them. There are only a few of them, so a chest that was
 * loaded stays in memory until the server stops.
 */
public final class TeamChests {
	private static final int RETRY_INTERVAL = 200;

	private final OmenServer omen;
	private final IoThread io = new IoThread("Omen team chests");
	private final Map<UUID, CompletableFuture<TeamChest>> chests = new HashMap<>();
	private boolean reported;

	public TeamChests(OmenServer omen) {
		this.omen = omen;
		// What did not reach the disk before.
		omen.scheduler.every(RETRY_INTERVAL, this::flush);
	}

	private Path file(UUID id) {
		return this.omen.folder.resolve("teamchest").resolve(id + ".nbt");
	}

	private DynamicOps<Tag> ops() {
		return this.omen.server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
	}

	private CompletableFuture<TeamChest> load(EventTeam team) {
		UUID id = team.chest();
		CompletableFuture<TeamChest> known = this.chests.get(id);

		if (known != null) {
			return known;
		}

		Path file = this.file(id);
		CompletableFuture<TeamChest> loading = this.io.supply(() -> NbtFile.read(file)).thenApplyAsync(read -> {
			if (read.broken() != null) {
				this.omen.problems.report("Could not read the chest of the team " + team.id() + ". It was kept as teamchest/" + read.broken() + " and the chest is empty instead.");
			}

			TeamChest chest = new TeamChest(id, read.content(), this.ops());
			chest.tellTrackers();
			return chest;
		}, this.omen.server);
		this.chests.put(id, loading);
		loading.whenCompleteAsync((chest, error) -> {
			if (error != null) {
				Omen.LOGGER.error("Could not load the chest of the team {}", team.id(), error);
				this.chests.remove(id, loading);
			}
		}, this.omen.server);
		return loading;
	}

	/** A chest that is in memory right now, or null. */
	public @Nullable TeamChest loaded(UUID id) {
		CompletableFuture<TeamChest> chest = this.chests.get(id);
		return chest == null || !chest.isDone() || chest.isCompletedExceptionally() ? null : chest.join();
	}

	/** @param allowed if the player may still look into it. Asked all the time while it is open */
	void open(ServerPlayer player, EventTeam team, BooleanSupplier allowed) {
		this.load(team).whenCompleteAsync((chest, error) -> {
			if (error != null) {
				player.sendSystemMessage(Text.bad(failed()));
				return;
			}

			boolean here = this.omen.server.getPlayerList().getPlayer(player.getUUID()) == player && player.isAlive() && !player.isSpectator();

			if (here && !chest.gone && allowed.getAsBoolean()) {
				player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new TeamChestMenu(id, inventory, this.omen, player, chest, allowed),
					Text.tr("team.chest_title", "Chest of %s", team.name())));
			}
		}, this.omen.server);
	}

	public static Component failed() {
		return Text.tr("team.chest_failed", "The team chest could not be loaded. Nothing in it changed. The server log has the details.");
	}

	/** An admin looks into the chest of any team. */
	public void openAny(Actor actor, EventTeam team) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		ServerPlayer player = actor.requirePlayer();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		this.omen.audit.record(actor, "team chest opened", team.id(), "", "");
		this.open(player, team, () -> this.omen.permissions.allowed(Actor.of(player), AdminTool.TEAMS.node()) && this.omen.teams.exists(team)
			&& !this.omen.freeze.isFrozen(player.getUUID()));
	}

	void save(TeamChest chest) {
		if (!chest.dirty || chest.gone) {
			return;
		}

		CompoundTag content = chest.write(this.ops());
		Path file = this.file(chest.id());
		chest.dirty = false;
		this.io.supply(() -> {
			NbtFile.write(file, content);
			return true;
		}).whenCompleteAsync((done, error) -> {
			if (error == null) {
				this.reported = false;
				return;
			}

			Omen.LOGGER.error("Could not save {}. It stays in memory and is tried again", file, error);
			chest.dirty = true;

			if (!this.reported) {
				this.reported = true;
				this.omen.problems.report("Could not save a team chest. It is tried again until it works. Do not stop the server before that. Is the disk full?");
			}
		}, this.omen.server);
	}

	/**
	 * Deletes a team together with its chest. Gives false when there are still items in it, and then nothing happened.
	 *
	 * @param withItems deletes the items too
	 */
	public CompletableFuture<Boolean> delete(Actor actor, EventTeam team, boolean withItems) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		return this.load(team).thenApplyAsync(chest -> {
			if (!this.omen.teams.exists(team)) {
				return true;
			}

			if (!chest.hasNothing() && !withItems) {
				return false;
			}

			try {
				this.omen.teams.delete(actor, team);
			} catch (RefusedException e) {
				throw new IllegalStateException("Lost the permission while deleting", e);
			}

			chest.gone = true;

			for (ServerPlayer player : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
				if (player.containerMenu instanceof TeamChestMenu menu && menu.storage() == chest) {
					player.closeContainer();
				}
			}

			this.chests.remove(team.chest());
			Path file = this.file(team.chest());
			this.io.run("delete " + file, () -> Files.deleteIfExists(file));
			return true;
		}, this.omen.server);
	}

	/** Writes everything that is not on its way to a file yet. */
	public void flush() {
		for (UUID id : List.copyOf(this.chests.keySet())) {
			TeamChest chest = this.loaded(id);

			if (chest != null) {
				this.save(chest);
			}
		}
	}

	public void close() {
		this.flush();
		this.io.close();
	}
}
