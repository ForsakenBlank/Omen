package com.forsakenblank.omen.event.snapshot;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.NbtFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.event.Audience;
import com.forsakenblank.omen.permission.AdminTool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

import org.jspecify.annotations.Nullable;

/**
 * EVT-07: keeps what players have, and gives it back once.
 *
 * <p>Which snapshots a player got back is written in their own player file, together with their inventory. So after a crash
 * either both are there or neither, and nobody can get the same things twice or lose them. The list in {@code snapshots.json}
 * only follows that. A snapshot is announced as saved after its file and the list are really on the disk.
 */
public final class Snapshots implements Savable {
	/** The IDs of the snapshots that a player got their things back from. */
	private static final AttachmentType<List<String>> GIVEN = AttachmentRegistry.create(Omen.id("snapshots_given"),
		builder -> builder.persistent(Codec.STRING.listOf()).copyOnDeath());
	/** Older ones are deleted when everyone got their things back. */
	private static final int MOST_DONE = 20;
	private static final int ID_LENGTH = 8;
	private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz0123456789";

	private final OmenServer omen;
	private final JsonFile file;
	private final Path folder;
	/** Newest first. */
	private final List<Snapshot> snapshots = new ArrayList<>();
	/** The last file that was read, because many players often need the same one. */
	private @Nullable String loadedId;
	private @Nullable CompoundTag loaded;

	/** What happened when things were given back. */
	public record Given(int now, int later, int before) {
	}

	/**
	 * @param skipped names of players who were left out, because they are dead right now
	 */
	public record Taken(Snapshot snapshot, List<String> skipped) {
	}

	public Snapshots(OmenServer omen) {
		this.omen = omen;
		this.folder = omen.folder.resolve("snapshots");
		this.file = new JsonFile(omen.folder.resolve("snapshots.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("snapshots")) {
					this.snapshots.add(Snapshot.read(element.getAsJsonObject()));
				}
			} catch (RuntimeException e) {
				this.snapshots.clear();
				this.file.keepBroken();
			}
		}
	}

	/** Call this while the game starts, before any player is loaded. */
	public static void register() {
	}

	public List<Snapshot> all() {
		return Collections.unmodifiableList(this.snapshots);
	}

	public Snapshot require(String id) throws RefusedException {
		return this.snapshots.stream().filter(snapshot -> snapshot.id().equals(id)).findFirst()
			.orElseThrow(() -> new RefusedException(Text.tr("snapshot.unknown", "There is no snapshot with the ID %s.", id)));
	}

	private Path path(String id) {
		return this.folder.resolve(id + ".nbt");
	}

	private String freeId() {
		while (true) {
			StringBuilder id = new StringBuilder();

			for (int i = 0; i < ID_LENGTH; i++) {
				id.append(LETTERS.charAt(ThreadLocalRandom.current().nextInt(LETTERS.length())));
			}

			// A file without an entry is from a crash while it was saved.
			if (this.snapshots.stream().noneMatch(snapshot -> snapshot.id().equals(id.toString())) && !Files.exists(this.path(id.toString()))) {
				return id.toString();
			}
		}
	}

	// Taking

	/** Keeps what everyone has right now. The answer comes when it is safe on the disk. */
	public CompletableFuture<Taken> take(Actor actor, Audience audience, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SNAPSHOTS);
		String clean = name.isBlank() ? audience.describe().getString() : name;
		clean = Names.check(clean.length() > Names.MAX_LENGTH ? clean.substring(0, Names.MAX_LENGTH) : clean);
		List<ServerPlayer> players = audience.players(this.omen);
		Snapshot snapshot = new Snapshot(this.freeId(), clean, System.currentTimeMillis(), actor.name());
		CompoundTag content = new CompoundTag();
		List<String> skipped = new ArrayList<>();

		for (ServerPlayer player : players) {
			if (!player.isAlive()) {
				skipped.add(player.getGameProfile().name());
				continue;
			}

			// Whoever watches someone is somewhere else.
			this.omen.spectate.stop(player, null);
			// What is on the cursor or in a crafting grid belongs to them too.
			player.closeContainer();
			content.put(player.getUUID().toString(), PlayerCopy.take(this.omen, player));
			snapshot.players.put(player.getUUID(), player.getGameProfile().name());
		}

		if (snapshot.players.isEmpty()) {
			throw new RefusedException(Text.tr("snapshot.nobody", "There is nobody to save."));
		}

		Path path = this.path(snapshot.id());
		return this.omen.io.supply(() -> {
			NbtFile.write(path, content);
			return true;
		}).thenComposeAsync(done -> {
			this.snapshots.addFirst(snapshot);
			this.tidy();
			this.omen.audit.record(actor, "snapshot", snapshot.id(), "", snapshot.name() + ": " + snapshot.players.size() + " players");
			this.changed();
			// The list was handed to the same thread just now, so this comes after it is written.
			return this.omen.io.supply(() -> new Taken(snapshot, skipped));
		}, this.omen.server);
	}

	/** Only ever deletes what nobody can get anything from anymore. */
	private void tidy() {
		List<Snapshot> done = this.snapshots.stream().filter(snapshot -> !snapshot.isOpen()).toList();

		for (int i = MOST_DONE; i < done.size(); i++) {
			this.remove(done.get(i));
		}
	}

	private void remove(Snapshot snapshot) {
		this.snapshots.remove(snapshot);
		Path path = this.path(snapshot.id());
		// The list first, so that it never names a file that is gone.
		this.changed();
		this.omen.io.run("delete " + path, () -> Files.deleteIfExists(path));
	}

	// Giving back

	/** Everyone who is here gets their things back now, and everyone else as soon as they are. */
	public Given giveBack(Actor actor, Snapshot snapshot) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SNAPSHOTS);
		return this.giveBack(actor, snapshot, Set.copyOf(snapshot.players.keySet()));
	}

	public Given giveBack(Actor actor, Snapshot snapshot, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SNAPSHOTS);

		if (!snapshot.players.containsKey(target.id())) {
			throw new RefusedException(Text.tr("snapshot.not_in", "%s is not in that snapshot.", target.name()));
		}

		return this.giveBack(actor, snapshot, Set.of(target.id()));
	}

	private Given giveBack(Actor actor, Snapshot snapshot, Set<UUID> players) throws RefusedException {
		// Before anything changes for anyone.
		this.content(snapshot);
		int before = 0;
		int now = 0;
		int later = 0;

		for (UUID id : players) {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);

			if (snapshot.given.contains(id) || player != null && hasGot(player, snapshot)) {
				snapshot.given.add(id);
				snapshot.due.remove(id);
				before++;
				continue;
			}

			snapshot.due.add(id);

			if (player != null && this.give(player, snapshot)) {
				now++;
			} else {
				later++;
			}
		}

		if (now + later == 0) {
			this.changed();
			throw new RefusedException(Text.tr("snapshot.done", "Everyone already got their things back from this snapshot. That works only once."));
		}

		this.omen.audit.record(actor, "snapshot give back", snapshot.id(), "", now + " players now, " + later + " later");
		this.changed();
		return new Given(now, later, before);
	}

	private static boolean hasGot(ServerPlayer player, Snapshot snapshot) {
		return player.getAttachedOrElse(GIVEN, List.of()).contains(snapshot.id());
	}

	/** Gives false when it has to wait, because the player is dead or their things could not be read. */
	private boolean give(ServerPlayer player, Snapshot snapshot) {
		if (!player.isAlive()) {
			return false;
		}

		CompoundTag copy;

		try {
			copy = this.content(snapshot).getCompound(player.getUUID().toString()).orElse(null);
		} catch (RefusedException e) {
			Omen.LOGGER.error("{} could not get their things back from the snapshot {}", player.getGameProfile().name(), snapshot.id());
			return false;
		}

		if (copy == null) {
			Omen.LOGGER.error("The snapshot {} has nothing for {}", snapshot.id(), player.getGameProfile().name());
			return false;
		}

		this.omen.spectate.stop(player, null);
		int unreadable = PlayerCopy.put(this.omen, player, copy);
		List<String> got = new ArrayList<>(player.getAttachedOrElse(GIVEN, List.of()));
		// Snapshots that do not exist anymore do not have to be remembered.
		got.removeIf(id -> this.snapshots.stream().noneMatch(other -> other.id().equals(id)));
		got.add(snapshot.id());
		player.setAttached(GIVEN, List.copyOf(got));
		// Their things and the note that they have them go to the disk in one file.
		this.omen.storage.saveNow(player);
		snapshot.given.add(player.getUUID());
		snapshot.due.remove(player.getUUID());
		player.sendSystemMessage(Text.tr("snapshot.you_got", "You are back to how you were in the snapshot %s.", snapshot.name()));

		if (unreadable > 0) {
			player.sendSystemMessage(Text.bad(Text.tr("snapshot.unreadable", "%s of your items could not be read, because their mod is missing. Tell an admin before the snapshot is deleted.", unreadable)));
			this.omen.problems.report(unreadable + " items of " + player.getGameProfile().name() + " in the snapshot " + snapshot.id() + " could not be read. They are still in snapshots/" + snapshot.id() + ".nbt.");
		}

		return true;
	}

	private CompoundTag content(Snapshot snapshot) throws RefusedException {
		if (this.loaded != null && snapshot.id().equals(this.loadedId)) {
			return this.loaded;
		}

		try {
			NbtFile.Result read = NbtFile.read(this.path(snapshot.id()));

			if (read.content() != null) {
				this.loadedId = snapshot.id();
				this.loaded = read.content();
				return this.loaded;
			}

			this.omen.problems.report("The snapshot " + snapshot.id() + " could not be read" + (read.broken() == null ? ", because its file is gone." : ". It was kept as snapshots/" + read.broken() + "."));
		} catch (IOException e) {
			Omen.LOGGER.error("Could not read the snapshot {}", snapshot.id(), e);
		}

		throw new RefusedException(Text.tr("snapshot.broken", "The file of this snapshot could not be read. Nothing changed. The server log has the details."));
	}

	/** Players who are waiting for their things get them when they join, and after they respawn. */
	public void appeared(ServerPlayer player) {
		UUID id = player.getUUID();
		boolean changed = false;

		// The oldest first, so that they end like in the newest one.
		for (Snapshot snapshot : List.copyOf(this.snapshots).reversed()) {
			// After a crash, their own file can know more than the list.
			if (!snapshot.given.contains(id) && hasGot(player, snapshot)) {
				snapshot.given.add(id);
				snapshot.due.remove(id);
				changed = true;
			} else if (snapshot.due.contains(id)) {
				changed |= this.give(player, snapshot);
			}
		}

		if (changed) {
			this.changed();
		}
	}

	/** Forgets who was waiting. They can still get their things back later. */
	public void stopWaiting(Actor actor, Snapshot snapshot) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SNAPSHOTS);

		if (snapshot.due.isEmpty()) {
			throw new RefusedException(Text.tr("snapshot.nobody_waits", "Nobody is waiting for their things from this snapshot."));
		}

		this.omen.audit.record(actor, "snapshot stop waiting", snapshot.id(), snapshot.due.size() + " players", "");
		snapshot.due.clear();
		this.changed();
	}

	/** @param sure needed when someone did not get their things back yet */
	public void delete(Actor actor, Snapshot snapshot, boolean sure) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SNAPSHOTS);

		if (snapshot.isOpen() && !sure) {
			Set<UUID> open = new HashSet<>(snapshot.players.keySet());
			open.removeAll(snapshot.given);
			throw new RefusedException(Text.tr("snapshot.ask_delete", "%s players did not get their things back from it. To delete it anyway: %s", open.size(),
				Text.value("/omen snapshot delete " + snapshot.id() + " confirm")));
		}

		this.omen.audit.record(actor, "snapshot delete", snapshot.id(), snapshot.given.size() + " of " + snapshot.players.size() + " given back", "");
		this.remove(snapshot);
	}

	private void changed() {
		this.omen.saves.changed(this);
		// Right away, because a crash can come at any moment of an event.
		this.omen.saves.flush();
		this.omen.views.changed();
	}

	@Override
	public void save() {
		JsonArray list = new JsonArray();
		this.snapshots.forEach(snapshot -> list.add(snapshot.write()));
		JsonObject json = new JsonObject();
		json.add("snapshots", list);
		this.file.save(json);
	}
}
