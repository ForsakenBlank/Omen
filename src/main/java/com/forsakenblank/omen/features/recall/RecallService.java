package com.forsakenblank.omen.features.recall;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.homes.Home;
import com.forsakenblank.omen.features.homes.HomeService;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.movement.TeleportEffects;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.setting.DurationType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** The marks of Recall Mark, the players on their way back, and the teammates who were asked to come along. */
public final class RecallService {
	private static final int TICKS_PER_SECOND = 20;
	private static final int PARTICLE_INTERVAL = 10;
	private static final int PARTICLES = 6;

	private final OmenServer omen;
	private final Map<UUID, Trip> trips = new HashMap<>();
	/** By the teammate who was asked. */
	private final Map<UUID, Request> requests = new HashMap<>();
	/** The teammate who just accepted, until the trip starts. */
	private final Map<UUID, UUID> coming = new HashMap<>();

	private record Trip(Activation activation, Mark mark, long arrives, @Nullable UUID mate) {
	}

	private record Request(UUID from, int level, long until) {
	}

	public RecallService(OmenServer omen) {
		this.omen = omen;
	}

	// Marks

	/** The mark of a player, or null when they have none or it is over. */
	private @Nullable Mark mark(UUID player) {
		PlayerData data = this.omen.players.get(player);
		Mark mark = data.recall;

		if (mark != null && mark.until() != 0 && System.currentTimeMillis() >= mark.until()) {
			data.recall = null;
			this.omen.players.changed(data);
			return null;
		}

		return mark;
	}

	Mark requireMark(Activation activation) throws RefusedException {
		Mark mark = this.mark(activation.player().getUUID());

		if (mark == null) {
			throw new RefusedException(Text.tr("recall.none", "You have no mark. Set one with %s.", Text.value("/recall set")));
		}

		return mark;
	}

	void set(Activation activation) {
		ServerPlayer player = activation.player();
		long lasts = activation.setting(Features.RECALL_MARK.lasts);
		PlayerData data = this.omen.players.get(player.getUUID());
		data.recall = new Mark(Home.here("mark", player), lasts == 0 ? 0 : System.currentTimeMillis() + lasts);
		this.omen.players.changed(data);
		player.displayClientMessage(Text.tr("recall.set", "Your mark is here."), true);
	}

	/** The user died. */
	void clear(ServerPlayer player) {
		PlayerData data = this.omen.players.get(player.getUUID());

		if (data.recall != null) {
			data.recall = null;
			this.omen.players.changed(data);
		}
	}

	// Going back

	/** If going back works right now. Checked when it starts, and again when it is time to go. */
	void requireWay(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		Mark mark = this.requireMark(activation);
		Home place = mark.place();
		ServerLevel level = this.level(place);

		if (activation.level() < 3 && level != player.level()) {
			throw new RefusedException(Text.tr("recall.dimension", "Your mark is in another dimension, and only level 3 can go there."));
		}

		int most = activation.setting(Features.RECALL_MARK.range);

		if (activation.level() == 1 && player.position().distanceToSqr(place.place()) > (double) most * most) {
			throw new RefusedException(Text.tr("recall.far", "Your mark is more than %s blocks away, which is too far for level 1.", most));
		}

		HomeService.requirePlace(this.omen, player, level, place.place(), Text.tr("recall.mark", "your mark"));
	}

	private ServerLevel level(Home place) throws RefusedException {
		ServerLevel level = this.omen.server.getLevel(place.world());

		if (level == null) {
			throw new RefusedException(Text.tr("recall.no_world", "The world of your mark does not exist anymore."));
		}

		return level;
	}

	void go(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		UUID id = player.getUUID();
		Mark mark = this.requireMark(activation);
		long time = activation.setting(Features.RECALL_MARK.warmUp);
		UUID mate = this.coming.remove(id);
		Trip trip = new Trip(activation, mark, this.omen.scheduler.now() + (time == 0 ? 0 : MovementService.ticks(time)), mate);

		if (time == 0) {
			this.arrive(trip);
			return;
		}

		this.trips.put(id, trip);
		player.displayClientMessage(Text.tr("recall.going", "Going back in %s.", DurationType.secondsLeft(time)), true);
	}

	private void arrive(Trip trip) throws RefusedException {
		ServerPlayer player = trip.activation.player();
		this.requireWay(trip.activation);
		ServerLevel level = this.level(trip.mark.place());
		ServerPlayer mate = trip.mate == null ? null : this.mateToBring(trip, level);
		this.teleport(player, level, trip.mark.place());

		if (mate != null) {
			this.teleport(mate, level, trip.mark.place());
		}
	}

	private void teleport(ServerPlayer player, ServerLevel level, Home place) {
		ServerPlayer before = Quiet.enter(player);

		try {
			TeleportEffects.show(player, player.position());
			this.omen.movement.teleport(player, level, place.place(), place.yaw(), place.pitch());
			TeleportEffects.show(player, place.place());
		} finally {
			Quiet.leave(before);
		}

		player.displayClientMessage(Text.tr("recall.arrived", "You are back at the mark."), true);
	}

	/** The teammate, when they can still come. Says why not otherwise, and the user goes alone. */
	private @Nullable ServerPlayer mateToBring(Trip trip, ServerLevel level) {
		ServerPlayer player = trip.activation.player();
		ServerPlayer mate = this.omen.server.getPlayerList().getPlayer(trip.mate);
		int range = trip.activation.setting(Features.RECALL_MARK.mateRange) * 2;
		Component reason = null;

		if (mate == null || !mate.isAlive() || mate.isSpectator() || mate.level() != player.level() || !mate.closerThan(player, range)
			|| !this.omen.teams.areTogether(player.getUUID(), trip.mate)) {
			reason = Text.tr("recall.mate_gone", "Your teammate is not with you anymore, so you go alone.");
		} else {
			try {
				this.omen.features.requireNotStopped(mate);
				this.omen.dimensions.requireOpen(level.dimension(), mate);
				this.omen.arenas.requireMove(mate, level, trip.mark.place().place());
			} catch (RefusedException e) {
				reason = Text.tr("recall.mate_blocked", "Your teammate cannot go there, so you go alone.");
				mate.displayClientMessage(Text.bad(e.reason()), true);
			}
		}

		if (reason != null) {
			player.sendSystemMessage(Text.bad(reason));
			return null;
		}

		return mate;
	}

	// Teammates

	/** The teammate with this name, when they can be asked. */
	ServerPlayer requireMate(Activation activation, String name) throws RefusedException {
		ServerPlayer player = activation.player();
		ServerPlayer mate = null;

		for (ServerPlayer other : this.omen.server.getPlayerList().getPlayers()) {
			if (other != player && this.omen.identity.nameFor(player, other).equalsIgnoreCase(name) && this.omen.identity.looksLikePlayer(player, other)) {
				mate = other;
			}
		}

		if (mate == null || !this.omen.teams.areTogether(player.getUUID(), mate.getUUID())) {
			throw new RefusedException(Text.tr("recall.not_mate", "There is no teammate called %s.", name));
		}

		int range = activation.setting(Features.RECALL_MARK.mateRange);

		if (mate.level() != player.level() || !mate.closerThan(player, range)) {
			throw new RefusedException(Text.tr("recall.mate_far", "Your teammate has to be within %s blocks.", range));
		}

		// Nothing is paid for asking, so this has to be checked here.
		long wait = this.omen.features.limits(player, Features.RECALL_MARK).cooldownLeft();

		if (wait > 0) {
			throw new RefusedException(Text.tr("limit.cooldown", "%s is on cooldown for %s.", Features.RECALL_MARK.name(), DurationType.secondsLeft(wait)));
		}

		return mate;
	}

	void ask(Activation activation, ServerPlayer mate) {
		ServerPlayer player = activation.player();
		long time = activation.setting(Features.RECALL_MARK.answerTime);
		this.requests.put(mate.getUUID(), new Request(player.getUUID(), activation.level(), this.omen.scheduler.now() + MovementService.ticks(time)));
		Component accept = Text.tr("recall.accept", "[Accept]").withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand("/omen recall accept")));
		mate.sendSystemMessage(Text.tr("recall.asked", "%s asks you to come along to their mark.", this.omen.identity.seenName(mate, player))
			.append(" ").append(accept));
		player.displayClientMessage(Text.tr("recall.waiting", "Waiting for your teammate to accept."), true);
	}

	public void accept(ServerPlayer mate) throws RefusedException {
		Request request = this.requests.get(mate.getUUID());

		if (request == null || this.omen.scheduler.now() > request.until) {
			throw new RefusedException(Text.tr("recall.no_request", "Nobody is waiting for you."));
		}

		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(request.from);

		if (player == null) {
			this.requests.remove(mate.getUUID());
			throw new RefusedException(Text.tr("recall.asker_gone", "They are not here anymore."));
		}

		this.omen.features.requireNotStopped(mate);

		if (!this.omen.teams.areTogether(player.getUUID(), mate.getUUID())) {
			throw new RefusedException(Text.tr("recall.not_team", "You are not in their team."));
		}

		this.requests.remove(mate.getUUID());
		this.coming.put(player.getUUID(), mate.getUUID());

		try {
			this.omen.features.use(player, Features.RECALL_MARK, request.level, "");
		} catch (RefusedException e) {
			player.sendSystemMessage(Text.bad(e.reason()));
			throw new RefusedException(Text.tr("recall.could_not", "They cannot go back right now."));
		} finally {
			this.coming.remove(player.getUUID());
		}
	}

	// Events

	/** Getting hurt ends the warm up. */
	public void hurt(ServerPlayer player) {
		if (this.trips.remove(player.getUUID()) != null) {
			player.displayClientMessage(Text.bad(Text.tr("recall.hurt", "You got hurt, so you are not going back.")), true);
		}
	}

	public void died(ServerPlayer player) {
		this.trips.remove(player.getUUID());
		this.requests.remove(player.getUUID());
	}

	public void left(UUID player) {
		this.trips.remove(player);
		this.requests.remove(player);
	}

	public void tick() {
		if (!this.trips.isEmpty()) {
			List.copyOf(this.trips.values()).forEach(this::tick);
		}

		long now = this.omen.scheduler.now();

		if (now % TICKS_PER_SECOND == 0) {
			this.requests.values().removeIf(request -> now > request.until);
		}

		if (now % PARTICLE_INTERVAL == 0) {
			this.showMarks();
		}
	}

	private void tick(Trip trip) {
		ServerPlayer player = trip.activation.player();
		UUID id = player.getUUID();

		if (this.omen.server.getPlayerList().getPlayer(id) != player || !player.isAlive()) {
			this.trips.remove(id);
			return;
		}

		if (!this.omen.features.isStillAllowed(trip.activation)) {
			this.trips.remove(id);
			player.displayClientMessage(Text.bad(Text.tr("recall.not_allowed", "You cannot go back right now.")), true);
			return;
		}

		if (this.omen.scheduler.now() < trip.arrives) {
			return;
		}

		this.trips.remove(id);

		try {
			this.arrive(trip);
		} catch (RefusedException e) {
			player.displayClientMessage(Text.bad(e.reason()), true);
		}
	}

	/** Only the user sees their mark. */
	private void showMarks() {
		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			Mark mark = this.mark(player.getUUID());

			if (mark == null || !mark.place().world().equals(player.level().dimension())
				|| this.omen.permissions.levels(player.getUUID(), Features.RECALL_MARK) == Levels.NONE) {
				continue;
			}

			Vec3 place = mark.place().place();
			player.level().sendParticles(player, ParticleTypes.WITCH, false, false, place.x, place.y + 0.2, place.z, PARTICLES, 0.3, 0.1, 0.3, 0);
		}
	}
}
