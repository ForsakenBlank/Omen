package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.NbtFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.log.LogArea;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

/** MOD-03: finds out what one player changed, puts it back after an admin said yes, and can undo that once. */
public final class Rollbacks implements Savable {
	/** How long a count waits for an answer. What others change after it could be lost otherwise. */
	private static final long PATIENCE = 5 * 60 * 1000;
	private static final int MOST_KEPT = 20;
	private static final int SHOW_EVERY = 10;
	private static final int ID_LENGTH = 6;
	private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz0123456789";

	private final OmenServer omen;
	private final JsonFile file;
	private final Path folder;
	/** What admins still have to say yes to, by their ID. */
	private final Map<UUID, Waiting> waiting = new HashMap<>();
	/** Newest first. */
	private final List<Past> past = new ArrayList<>();
	private @Nullable Running running;
	/** An undo is being read from its file. */
	private boolean reading;

	public record Waiting(RollbackPlan plan, long until) {
	}

	/** A rollback that happened. */
	public record Past(String id, String by, LifeEntry.Person target, long time, ResourceKey<Level> world, BlockPos middle, int radius, int blocks, int items, boolean undone) {
		private JsonObject write() {
			JsonObject json = new JsonObject();
			json.addProperty("id", this.id);
			json.addProperty("by", this.by);
			json.addProperty("target", this.target.uuid());
			json.addProperty("targetName", this.target.name());
			json.addProperty("time", this.time);
			json.addProperty("world", this.world.identifier().toString());
			json.addProperty("x", this.middle.getX());
			json.addProperty("y", this.middle.getY());
			json.addProperty("z", this.middle.getZ());
			json.addProperty("radius", this.radius);
			json.addProperty("blocks", this.blocks);
			json.addProperty("items", this.items);
			json.addProperty("undone", this.undone);
			return json;
		}

		private static Past read(JsonObject json) {
			return new Past(json.get("id").getAsString(), json.get("by").getAsString(),
				LifeEntry.Person.plain(json.get("target").getAsString(), json.get("targetName").getAsString()),
				json.get("time").getAsLong(),
				ResourceKey.create(Registries.DIMENSION, Identifier.parse(json.get("world").getAsString())),
				new BlockPos(json.get("x").getAsInt(), json.get("y").getAsInt(), json.get("z").getAsInt()),
				json.get("radius").getAsInt(), json.get("blocks").getAsInt(), json.get("items").getAsInt(), json.get("undone").getAsBoolean());
		}

		private Past asUndone() {
			return new Past(this.id, this.by, this.target, this.time, this.world, this.middle, this.radius, this.blocks, this.items, true);
		}
	}

	/**
	 * @param undoes the rollback that is undone, or null when this is a rollback
	 * @param plan   null when this undoes one
	 */
	private record Running(RollbackJob job, String id, Actor actor, @Nullable Past undoes, @Nullable RollbackPlan plan) {
	}

	public Rollbacks(OmenServer omen) {
		this.omen = omen;
		this.folder = omen.folder.resolve("rollbacks");
		this.file = new JsonFile(omen.folder.resolve("rollbacks.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("rollbacks")) {
					this.past.add(Past.read(element.getAsJsonObject()));
				}
			} catch (RuntimeException e) {
				this.past.clear();
				this.file.keepBroken();
			}
		}
	}

	public List<Past> past() {
		return Collections.unmodifiableList(this.past);
	}

	private static UUID key(Actor actor) {
		return actor.isConsole() ? Util.NIL_UUID : actor.requireId();
	}

	/** What an admin counted and did not answer yet, or null. */
	public @Nullable RollbackPlan waiting(Actor actor) {
		Waiting found = this.waiting.get(key(actor));
		return found == null || System.currentTimeMillis() > found.until ? null : found.plan;
	}

	/** How far the one that runs now is, in percent, or -1 when none is. */
	public int progress() {
		return this.running == null ? -1 : this.running.job.total() == 0 ? 100 : (int) (100L * this.running.job.done() / this.running.job.total());
	}

	public boolean isUndoing() {
		return this.running != null && this.running.undoes != null;
	}

	// Counting

	/** Finds everything that a rollback would change. Nothing happens until {@link #confirm}. */
	public CompletableFuture<RollbackPlan> count(Actor actor, NameAndId target, ServerLevel level, BlockPos middle, int radius, long time) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLLBACK);
		this.omen.permissions.requireNotOwner(actor, target.id());
		this.requireNothingRuns();
		this.waiting.remove(key(actor));
		LogArea area = LogArea.around(level.dimension(), middle, radius, System.currentTimeMillis() - time);
		RollbackPlanner planner = new RollbackPlanner(LifeEntry.Person.plain(target.id().toString(), target.name()));
		return this.omen.blockLog.read(area, planner, () -> planner.plan(area, middle, radius, time));
	}

	/** Keeps what was counted until the admin says yes. */
	public void offer(Actor actor, RollbackPlan plan) {
		if (!plan.isEmpty()) {
			this.waiting.put(key(actor), new Waiting(plan, System.currentTimeMillis() + PATIENCE));
		}

		this.omen.views.changed();
	}

	public void cancel(Actor actor) throws RefusedException {
		if (this.waiting.remove(key(actor)) == null) {
			throw nothingWaits();
		}

		this.omen.views.changed();
	}

	private static RefusedException nothingWaits() {
		return new RefusedException(Text.tr("rollback.nothing_waits", "There is no rollback waiting for you. Count one first with %s.", Text.value("/omen rollback count <player> <radius> <time>")));
	}

	private void requireNothingRuns() throws RefusedException {
		if (this.running != null || this.reading) {
			throw new RefusedException(Text.tr("rollback.busy", "Another rollback is running. Wait until it is done."));
		}
	}

	// Changing

	public void confirm(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLLBACK);
		this.requireNothingRuns();
		RollbackPlan plan = this.waiting(actor);

		if (plan == null) {
			throw nothingWaits();
		}

		ServerLevel level = this.level(plan.area().world());
		this.waiting.remove(key(actor));
		String id = this.freeId();
		this.running = new Running(RollbackJob.of(this.omen, level, plan, id, person(actor)), id, actor, null, plan);
		this.omen.audit.record(actor, "rollback", plan.target().name(), "",
			id + ": " + plan.blocks().size() + " blocks and " + plan.itemCount() + " items of the last " + DurationType.text(plan.time())
				+ ", within " + plan.radius() + " blocks of " + plan.middle().toShortString() + " in " + plan.area().world().identifier());
		this.omen.views.changed();
	}

	/** @param id empty for the newest one */
	public CompletableFuture<Void> undo(Actor actor, String id) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLLBACK);
		this.requireNothingRuns();
		Past found = this.past.stream().filter(one -> id.isEmpty() ? !one.undone : one.id.equals(id)).findFirst().orElse(null);

		if (found == null) {
			throw new RefusedException(id.isEmpty()
				? Text.tr("rollback.nothing_to_undo", "There is no rollback that can be undone.")
				: Text.tr("rollback.unknown", "There is no rollback with the ID %s.", id));
		}

		if (found.undone) {
			throw new RefusedException(Text.tr("rollback.undone_already", "That rollback was undone already."));
		}

		ServerLevel level = this.level(found.world);
		RegistryOps<Tag> ops = this.ops();
		Path path = this.path(found.id);
		this.reading = true;
		return this.omen.io.supply(() -> {
			NbtFile.Result read = NbtFile.read(path);

			if (read.content() == null) {
				throw new IOException("There is nothing usable in " + path);
			}

			return RollbackResult.read(read.content(), ops);
		}).whenCompleteAsync((result, error) -> {
			this.reading = false;

			if (error == null) {
				this.running = new Running(RollbackJob.undo(this.omen, level, result, found.id, person(actor), found.target), found.id, actor, found, null);
				this.replace(found, found.asUndone());
				this.omen.audit.record(actor, "rollback undone", found.target.name(), "", found.id);
			}
		}, this.omen.server).thenApply(result -> null);
	}

	private void replace(Past old, Past now) {
		this.past.replaceAll(one -> one == old ? now : one);
		this.omen.saves.changed(this);
		this.omen.saves.flush();
	}

	private ServerLevel level(ResourceKey<Level> world) throws RefusedException {
		ServerLevel level = this.omen.server.getLevel(world);

		if (level == null) {
			throw new RefusedException(Text.tr("rollback.no_world", "The dimension %s does not exist anymore.", world.identifier().toString()));
		}

		return level;
	}

	private static LifeEntry.Person person(Actor actor) {
		UUID id = actor.id();
		return LifeEntry.Person.plain(id == null ? "" : id.toString(), actor.name());
	}

	private String freeId() {
		while (true) {
			StringBuilder id = new StringBuilder();

			for (int i = 0; i < ID_LENGTH; i++) {
				id.append(LETTERS.charAt(ThreadLocalRandom.current().nextInt(LETTERS.length())));
			}

			if (this.past.stream().noneMatch(one -> one.id.equals(id.toString()))) {
				return id.toString();
			}
		}
	}

	private RegistryOps<Tag> ops() {
		return this.omen.server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
	}

	private Path path(String id) {
		return this.folder.resolve(id + ".nbt");
	}

	public void tick() {
		if (this.running == null) {
			return;
		}

		if (this.running.job.tick(this.omen.settings.get(ModerationSettings.ROLLBACK_SPEED))) {
			this.finish();
		} else if (this.omen.scheduler.now() % SHOW_EVERY == 0) {
			this.omen.views.changed();
		}
	}

	private void finish() {
		Running done = Objects.requireNonNull(this.running);
		this.running = null;
		RollbackJob job = done.job;
		int blocks = job.result().blocks().size();

		if (done.undoes == null) {
			this.keep(done, blocks);
		}

		Component message = done.undoes == null
			? Text.tr("rollback.done", "Rolled back %s blocks and %s items of %s. Undo it with %s.", blocks, job.changedItems(), Objects.requireNonNull(done.plan).target().name(),
				Text.value("/omen rollback undo " + done.id))
			: Text.tr("rollback.undone", "The rollback was undone: %s blocks and %s items are back to how they were.", blocks, job.changedItems());
		this.tell(done.actor, message);

		if (job.failed() > 0) {
			this.tell(done.actor, Text.muted(Text.tr("rollback.failed", "%s changes were not possible, because something else is there now, or a chest is gone, full or empty.", job.failed())));
		}

		this.omen.views.changed();
	}

	/** Remembers what is needed to undo it. */
	private void keep(Running done, int blocks) {
		RollbackPlan plan = Objects.requireNonNull(done.plan);
		RollbackResult result = done.job.result();
		RegistryOps<Tag> ops = this.ops();
		this.omen.io.run("save the rollback " + done.id, () -> NbtFile.write(this.path(done.id), result.write(ops)));
		this.past.addFirst(new Past(done.id, done.actor.name(), plan.target(), System.currentTimeMillis(), plan.area().world(), plan.middle(), plan.radius(),
			blocks, done.job.changedItems(), false));

		while (this.past.size() > MOST_KEPT) {
			Path old = this.path(this.past.removeLast().id);
			this.omen.io.run("delete an old rollback", () -> Files.deleteIfExists(old));
		}

		this.omen.saves.changed(this);
		this.omen.saves.flush();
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

	/** What was done so far can still be undone after the server is back. */
	public void stopping() {
		if (this.running != null) {
			Omen.LOGGER.warn("The server stops during a rollback, so only a part of it is done");
			this.running.job.stop();
			this.finish();
		}
	}

	public void left(UUID player) {
		this.waiting.remove(player);
	}

	@Override
	public void save() {
		JsonArray list = new JsonArray();
		this.past.forEach(one -> list.add(one.write()));
		JsonObject json = new JsonObject();
		json.add("rollbacks", list);
		this.file.save(json);
	}

	// For showing it

	/** What was counted, in words. */
	public static Component describe(RollbackPlan plan) {
		return Text.tr("rollback.count", "%s changed %s blocks and moved %s items within %s blocks of %s in the last %s.",
			plan.target().name(), plan.blocks().size(), plan.itemCount(), plan.radius(),
			plan.middle().getX() + " " + plan.middle().getZ(), DurationType.text(plan.time()));
	}

	public static Component describeSkipped(RollbackPlan plan) {
		return Text.tr("rollback.skipped", "%s more places stay as they are, because someone else changed them after it.", plan.skipped());
	}
}
