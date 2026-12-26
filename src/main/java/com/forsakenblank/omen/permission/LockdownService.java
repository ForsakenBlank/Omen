package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.feature.StopReason;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonObject;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** The emergency brakes: lockdown for one player, and the panic button for everyone. */
public final class LockdownService implements Savable {
	private final OmenServer omen;
	private final JsonFile file;
	private final Map<UUID, Lock> locks = new LinkedHashMap<>();
	private boolean held;

	public LockdownService(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("lockdown.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.held = json.get("panicHold").getAsBoolean();
				json.getAsJsonObject("players").entrySet().forEach(entry -> this.locks.put(UUID.fromString(entry.getKey()), Lock.read(entry.getValue().getAsJsonObject())));
			} catch (RuntimeException e) {
				this.held = false;
				this.locks.clear();
				this.file.keepBroken();
			}
		}
	}

	public boolean isLocked(UUID player) {
		return this.locks.containsKey(player);
	}

	public Map<UUID, Lock> locks() {
		return Collections.unmodifiableMap(this.locks);
	}

	/** If the panic button is held, which keeps every ability off. */
	public boolean isHeld() {
		return this.held;
	}

	public void lock(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOCKDOWN);

		if (this.omen.permissions.isOwner(target.id())) {
			throw new RefusedException(Text.tr("lockdown.owner", "The owner cannot be locked down."));
		}

		if (this.isLocked(target.id())) {
			throw new RefusedException(Text.tr("lockdown.already", "%s is already locked down.", target.name()));
		}

		this.locks.put(target.id(), new Lock(target.name(), actor.name(), Instant.now().truncatedTo(ChronoUnit.SECONDS)));
		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(target.id());

		if (player != null) {
			this.omen.features.stopAll(player, StopReason.LOCKDOWN);
			this.omen.weapons.stop(player.getUUID());
			this.omen.spectate.stop(player, null);
			player.sendSystemMessage(Text.bad(Text.tr("lockdown.you", "You are locked down. You cannot use anything in Omen until an admin removes it.")));
		}

		// Also when they are not here, because null members stay for a moment.
		this.omen.army.lockedDown(target.id());
		this.changed(actor, "lockdown on", target.name(), "free", "locked down");
	}

	public void unlock(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOCKDOWN);

		if (this.locks.remove(target.id()) == null) {
			throw new RefusedException(Text.tr("lockdown.not", "%s is not locked down.", target.name()));
		}

		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(target.id());

		if (player != null) {
			player.sendSystemMessage(Text.tr("lockdown.you_free", "You are no longer locked down."));
		}

		this.changed(actor, "lockdown off", target.name(), "locked down", "free");
	}

	/** Turns off every ability of everyone. Gives how many were turned off. */
	public int panic(Actor actor, boolean hold) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PANIC);
		boolean wasHeld = this.held;
		this.held |= hold;
		int count = 0;
		this.omen.weapons.stopAll();
		this.omen.army.sendAllAway();

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			int stopped = this.omen.features.stopAll(player, StopReason.PANIC) + (this.omen.spectate.stop(player, null) ? 1 : 0);
			count += stopped;

			if (stopped > 0) {
				player.sendSystemMessage(Text.bad(Text.tr("panic.you", "An admin turned off all abilities.")));
			}
		}

		// What players left behind who are not here anymore.
		this.omen.areas.clear();
		this.changed(actor, hold ? "panic and hold" : "panic", "everyone", wasHeld ? "held" : "not held",
			(this.held ? "held" : "not held") + ", abilities turned off: " + count);
		return count;
	}

	public void release(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PANIC);

		if (!this.held) {
			throw new RefusedException(Text.tr("panic.not_held", "The panic button is not being held."));
		}

		this.held = false;
		this.changed(actor, "panic release", "everyone", "held", "not held");
	}

	private void changed(Actor actor, String action, String target, String before, String after) {
		this.omen.saves.changed(this);
		this.omen.saves.flush();
		this.omen.permissions.accessChanged();
		this.omen.audit.record(actor, action, target, before, after);
	}

	@Override
	public void save() {
		JsonObject players = new JsonObject();
		this.locks.forEach((id, lock) -> players.add(id.toString(), lock.write()));
		JsonObject json = new JsonObject();
		json.addProperty("panicHold", this.held);
		json.add("players", players);
		this.file.save(json);
	}

	/** Who is locked down or frozen, by whom and since when. */
	public record Lock(String name, String by, Instant since) {
		public JsonObject write() {
			JsonObject json = new JsonObject();
			json.addProperty("name", this.name);
			json.addProperty("by", this.by);
			json.addProperty("since", this.since.toString());
			return json;
		}

		public static Lock read(JsonObject json) {
			return new Lock(json.get("name").getAsString(), json.get("by").getAsString(), Instant.parse(json.get("since").getAsString()));
		}
	}
}
