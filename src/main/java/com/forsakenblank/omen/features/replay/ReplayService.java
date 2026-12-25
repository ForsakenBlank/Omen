package com.forsakenblank.omen.features.replay;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.GameType;

import org.jspecify.annotations.Nullable;

/** Records the last moments of everyone, and keeps the last death of each player until the server stops. */
public final class ReplayService {
	private static final int TICKS_PER_SECOND = 20;
	private static final int MOST_KEPT = 200;

	private final OmenServer omen;
	private final Map<UUID, Recorder> recorders = new HashMap<>();
	/** By player, the oldest death first. */
	private final Map<UUID, Replay> replays = new LinkedHashMap<>();

	public ReplayService(OmenServer omen) {
		this.omen = omen;
	}

	public void tick() {
		if (!this.omen.settings.get(Features.DEATH_REPLAY.records)) {
			this.recorders.clear();
			return;
		}

		int size = this.omen.settings.get(Features.DEATH_REPLAY.seconds) * TICKS_PER_SECOND;

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.gameMode() == GameType.SPECTATOR) {
				this.recorders.remove(player.getUUID());
				continue;
			}

			this.recorders.compute(player.getUUID(), (id, old) -> old == null || old.size() != size ? new Recorder(size) : old).record(player, false);
		}
	}

	/** Before anything they had on is taken off. */
	public void died(ServerPlayer player) {
		Recorder recorder = this.recorders.remove(player.getUUID());

		if (recorder == null) {
			return;
		}

		recorder.record(player, true);
		boolean unseen = this.omen.identity.isUnseen(player) || !this.omen.identity.plainLook(player).equals(player.getUUID());
		byte layers = 0;

		for (PlayerModelPart part : PlayerModelPart.values()) {
			layers |= (byte) (player.isModelPartShown(part) ? part.getMask() : 0);
		}

		// The newest one goes to the end.
		this.replays.remove(player.getUUID());
		this.replays.put(player.getUUID(), new Replay(player.getGameProfile(), player.level().dimension(), System.currentTimeMillis(), unseen, layers,
			player.getMainArm(), recorder.take()));
		Iterator<UUID> oldest = this.replays.keySet().iterator();

		while (this.replays.size() > MOST_KEPT) {
			oldest.next();
			oldest.remove();
		}

		this.omen.views.changed();
	}

	/** Tells a player that they can see how they died. */
	public void respawned(ServerPlayer player) {
		if (this.replays.containsKey(player.getUUID()) && this.omen.permissions.allowed(Actor.of(player), Nodes.feature(Features.DEATH_REPLAY.id()))) {
			player.sendSystemMessage(Text.muted(Text.tr("replay.hint", "Type %s to see how you died.",
				Text.clickable(Text.value("/replay"), "/omen use death_replay", Text.tr("click.type", "Click to type this command")))));
		}
	}

	public void left(UUID player) {
		this.recorders.remove(player);
	}

	/** What someone can watch, the newest first. */
	public List<Replay> visible(ServerPlayer viewer) {
		List<Replay> found = new ArrayList<>();
		this.replays.values().stream().filter(replay -> this.maySee(viewer, replay)).forEach(found::addFirst);
		return found;
	}

	/** Players see their own, and admins see all of them. A death that nobody could connect with a player stays like that. */
	private boolean maySee(ServerPlayer viewer, Replay replay) {
		return replay.player().equals(viewer.getUUID())
			|| this.omen.permissions.allowed(Actor.of(viewer), AdminTool.REPLAY.node()) && (!replay.unseen() || this.omen.identity.seesThrough(viewer));
	}

	/** @param name null for their own */
	void watch(Activation activation, @Nullable String name) throws RefusedException {
		ServerPlayer viewer = activation.player();
		Replay replay;

		if (name == null || name.equalsIgnoreCase(viewer.getGameProfile().name())) {
			replay = this.replays.get(viewer.getUUID());

			if (replay == null) {
				throw new RefusedException(this.omen.settings.get(Features.DEATH_REPLAY.records)
					? Text.tr("replay.none", "You did not die since the server started.")
					: Text.tr("replay.off", "Deaths are not recorded on this server."));
			}
		} else {
			this.omen.permissions.require(Actor.of(viewer), AdminTool.REPLAY);
			replay = this.visible(viewer).stream().filter(found -> found.name().equalsIgnoreCase(name)).findFirst()
				.orElseThrow(() -> new RefusedException(Text.tr("replay.none_of", "There is no death of %s since the server started.", name)));
		}

		ServerLevel level = this.omen.server.getLevel(replay.world());

		if (level == null) {
			throw new RefusedException(Text.tr("replay.no_world", "The world where it happened does not exist anymore."));
		}

		this.omen.spectate.start(activation, new ReplayScene(level, replay));
	}
}
