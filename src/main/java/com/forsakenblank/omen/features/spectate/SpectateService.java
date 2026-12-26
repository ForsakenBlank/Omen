package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.dummy.Dummy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.level.GameType;

import org.jspecify.annotations.Nullable;

/**
 * Everyone who watches something right now, and how they were before. A viewer is a spectator whose camera is somebody
 * else, and the server moves them along. Nothing about them changes meanwhile, and whatever ends it puts them back.
 */
public final class SpectateService {
	/** Someone who just fought another player cannot disappear. */
	private static final int FIGHT_TICKS = 200;
	/** How long it is tried to put someone back on what they were riding. The chunk may have to load first. */
	private static final int MOUNT_TICKS = 100;
	private static final double MOUNT_DISTANCE = 6;
	/** Scrolling changes the speed in the player's own game, so it is told again now and then. */
	private static final int FREEZE_EVERY = 40;

	private final OmenServer omen;
	private final Map<UUID, Session> sessions = new HashMap<>();
	private final Map<UUID, Mount> mounts = new HashMap<>();
	/** Players whose own game was told that they cannot fly. */
	private final Set<UUID> frozen = new HashSet<>();

	private static final class Session {
		private final ServerPlayer viewer;
		private final Away before;
		private final @Nullable UUID vehicle;
		private Activation activation;
		private Scene scene;
		/** Sneaking ends it, but not when the key was already down at the start. */
		private boolean canSneakOut;

		private Session(ServerPlayer viewer, Away before, @Nullable UUID vehicle, Activation activation, Scene scene) {
			this.viewer = viewer;
			this.before = before;
			this.vehicle = vehicle;
			this.activation = activation;
			this.scene = scene;
		}
	}

	private record Mount(ServerPlayer player, UUID vehicle, long until) {
	}

	public SpectateService(OmenServer omen) {
		this.omen = omen;
	}

	/** Call this while the game starts. */
	public static void register() {
		// Whoever watches someone in the void or in lava is there too. Only /kill still works.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !isWatching(victim) || source.is(DamageTypes.GENERIC_KILL));
	}

	/** If this is a player who watches something right now. Quick to call from mixins. */
	public static boolean isWatching(@Nullable Entity entity) {
		OmenServer omen = entity instanceof ServerPlayer ? OmenServer.get() : null;
		return omen != null && !omen.spectate.sessions.isEmpty() && omen.spectate.sessions.containsKey(entity.getUUID());
	}

	/** If the player's own game does not decide where they are. */
	public static boolean isHeld(ServerPlayer player) {
		OmenServer omen = OmenServer.get();
		return omen != null && (isWatching(player) || omen.dead.isGrounded(player));
	}

	/** The game mode of a player, or the one they get back when they watch something. */
	public GameType modeOf(ServerPlayer player) {
		Away away = this.omen.players.get(player.getUUID()).away;
		return away == null ? player.gameMode() : away.gameMode();
	}

	// Who can be watched

	/** Why this viewer cannot watch someone, or null when they can. Someone who is hidden is never told apart from someone who is not here. */
	@Nullable Component refusal(ServerPlayer viewer, ServerPlayer target) {
		boolean bot = this.omen.bots.body(target.getUUID()) != null;

		if (target == viewer) {
			return Text.tr("spectate.self", "You cannot watch yourself.");
		}

		if (!bot && !this.omen.identity.looksLikePlayer(viewer, target)) {
			// They can have been found by a name that is not their own.
			return unknown(this.nameFor(viewer, target));
		}

		String name = this.nameFor(viewer, target);

		if (!bot && (target.isSpectator() || this.omen.lives.isOut(target.getUUID()))) {
			return Text.tr("spectate.not_playing", "%s is not playing right now.", name);
		}

		return this.omen.dead.allows(viewer, target) ? null : Text.tr("spectate.not_allowed", "You are out of lives and cannot watch %s.", name);
	}

	private static Component unknown(String name) {
		return Text.tr("tracker.unknown", "There is no player called %s online.", name);
	}

	String nameFor(ServerPlayer viewer, ServerPlayer target) {
		return this.omen.identity.nameFor(viewer, target);
	}

	/** The body of a player or test dummy, or null when they are not here. */
	@Nullable ServerPlayer body(UUID id) {
		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);
		return player == null ? this.omen.bots.body(id) : player;
	}

	/** Everyone this viewer can watch, by name. Test dummies come last. */
	public List<ServerPlayer> watchable(ServerPlayer viewer) {
		List<ServerPlayer> found = new ArrayList<>(this.omen.server.getPlayerList().getPlayers().stream()
			.filter(player -> this.refusal(viewer, player) == null)
			.sorted(Comparator.comparing((ServerPlayer player) -> this.nameFor(viewer, player), String.CASE_INSENSITIVE_ORDER))
			.toList());
		this.omen.dummies.all().stream().map(Dummy::body).filter(body -> this.refusal(viewer, body) == null).forEach(found::add);
		return found;
	}

	/** If a viewer does more than watching, such as controlling a mob. */
	private boolean isBusy(ServerPlayer viewer) {
		Session session = this.sessions.get(viewer.getUUID());
		return session != null && !session.scene.isOnlyWatched();
	}

	/** The player that someone watches right now, or null. */
	public @Nullable UUID watched(ServerPlayer viewer) {
		Session session = this.sessions.get(viewer.getUUID());
		return session != null && session.scene instanceof PlayerScene scene ? scene.target() : null;
	}

	// Starting

	/** Watches a player by the name that the viewer knows them by. */
	void watch(Activation activation, String name) throws RefusedException {
		ServerPlayer viewer = activation.player();
		ServerPlayer target = this.omen.identity.byShownName(viewer, name, this.omen.server.getPlayerList().getPlayerByName(name));

		if (target == null) {
			target = this.omen.dummies.body(name);
		}

		if (target == null) {
			throw new RefusedException(unknown(name));
		}

		this.watch(activation, target);
	}

	void watch(Activation activation, ServerPlayer target) throws RefusedException {
		ServerPlayer viewer = activation.player();
		Component refusal = this.refusal(viewer, target);

		if (refusal != null) {
			throw new RefusedException(refusal);
		}

		if (target.getUUID().equals(this.watched(viewer))) {
			throw new RefusedException(Text.tr("spectate.already", "You are watching %s already.", this.nameFor(viewer, target)));
		}

		this.start(activation, new PlayerScene(this.omen, viewer, target));
	}

	/** @param step 1 for the next player and -1 for the one before */
	void turn(Activation activation, int step) throws RefusedException {
		ServerPlayer viewer = activation.player();
		List<ServerPlayer> players = this.watchable(viewer);
		UUID now = this.watched(viewer);
		int index = -1;

		for (int i = 0; i < players.size(); i++) {
			if (players.get(i).getUUID().equals(now)) {
				index = i;
			}
		}

		if (players.isEmpty() || players.size() == 1 && index == 0) {
			throw new RefusedException(Text.tr("spectate.nobody", "There is nobody else to watch."));
		}

		int next = index < 0 ? step > 0 ? 0 : players.size() - 1 : Math.floorMod(index + step, players.size());
		this.watch(activation, players.get(next));
	}

	/** Starts watching something, or goes on with something else. */
	public void start(Activation activation, Scene scene) throws RefusedException {
		ServerPlayer viewer = activation.player();

		if (this.isBusy(viewer)) {
			this.stop(viewer, null);
		}

		Session session = this.sessions.get(viewer.getUUID());

		if (session == null) {
			this.requireReady(viewer, scene);
			session = this.open(viewer, activation, scene);
		} else {
			this.leaveScene(session);
			session.activation = activation;
			session.scene = scene;
		}

		try {
			scene.begin(viewer);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} could not start watching", viewer.getGameProfile().name(), e);
			this.stop(viewer, null);
			throw new RefusedException(Text.tr("feature.error", "%s ran into an error. The server log has the details.", activation.feature().name()));
		}

		this.omen.views.changed();
	}

	private void requireReady(ServerPlayer viewer, Scene scene) throws RefusedException {
		if (!viewer.isAlive() || viewer.isSleeping()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		if (scene.isOnlyWatched() && !this.omen.permissions.isAdmin(viewer.getUUID()) && this.omen.homes.foughtWithin(viewer.getUUID(), FIGHT_TICKS)) {
			throw new RefusedException(Text.tr("spectate.fight", "You just fought another player. Wait a moment."));
		}
	}

	private Session open(ServerPlayer viewer, Activation activation, Scene scene) {
		Entity vehicle = viewer.getVehicle();
		Session session = new Session(viewer, Away.of(viewer), vehicle == null ? null : vehicle.getUUID(), activation, scene);
		PlayerData data = this.omen.players.get(viewer.getUUID());
		data.away = session.before;
		this.omen.players.changed(data);
		// Before Minecraft can save them as a spectator, so that a crash cannot leave them like that.
		this.omen.saves.flush();
		viewer.closeContainer();
		this.mounts.remove(viewer.getUUID());
		// From here on nothing about them changes, not even the parrots on their shoulders.
		this.sessions.put(viewer.getUUID(), session);
		viewer.setGameMode(GameType.SPECTATOR);
		return session;
	}

	// Ending

	private void leaveScene(Session session) {
		session.viewer.setCamera(session.viewer);
		// Also when the server thinks that it was back already.
		session.viewer.connection.send(new ClientboundSetCameraPacket(session.viewer));

		try {
			session.scene.end(session.viewer);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("Something was left behind of what {} watched", session.viewer.getGameProfile().name(), e);
		}
	}

	/** Puts a viewer back as they were. Gives false when they do not watch anything. */
	public boolean stop(ServerPlayer viewer, @Nullable Component message) {
		return this.stop(viewer, message, true, true);
	}

	private boolean stop(ServerPlayer viewer, @Nullable Component message, boolean withMode, boolean save) {
		Session session = this.sessions.get(viewer.getUUID());

		if (session == null || session.viewer != viewer) {
			return false;
		}

		this.leaveScene(session);

		// Someone who died is put back when they respawn.
		if (!viewer.isAlive()) {
			this.sessions.remove(viewer.getUUID());
			return true;
		}

		try {
			session.scene.wayBack(viewer, session.before).restore(this.omen, viewer, withMode);
		} finally {
			this.sessions.remove(viewer.getUUID());
			this.frozen.remove(viewer.getUUID());
		}

		if (save) {
			// The player first, so that a crash in between still finds the way back.
			this.omen.storage.saveNow(viewer);

			if (session.vehicle != null) {
				this.mounts.put(viewer.getUUID(), new Mount(viewer, session.vehicle, this.omen.scheduler.now() + MOUNT_TICKS));
			}
		}

		this.forgetAway(viewer);
		session.scene.over(viewer);
		this.omen.views.changed();

		if (message != null) {
			viewer.sendSystemMessage(message);
		}

		return true;
	}

	private void forgetAway(ServerPlayer player) {
		PlayerData data = this.omen.players.get(player.getUUID());

		if (data.away != null) {
			data.away = null;
			this.omen.players.changed(data);
		}
	}

	// Events

	/** Someone who was watching when the server crashed is still a spectator somewhere. */
	public void joined(ServerPlayer player) {
		Away away = this.omen.players.get(player.getUUID()).away;

		if (away != null && player.isAlive()) {
			away.restore(this.omen, player, true);
			this.forgetAway(player);
		}
	}

	public void died(ServerPlayer player) {
		this.stop(player, null);
	}

	/** Only the game mode, because after dying nothing else is like before. */
	public void respawned(ServerPlayer player) {
		Away away = this.omen.players.get(player.getUUID()).away;

		if (away != null && !this.sessions.containsKey(player.getUUID())) {
			player.setGameMode(away.gameMode());
			this.forgetAway(player);
		}
	}

	/** Before the player is saved. */
	public void left(ServerPlayer player) {
		this.stop(player, null, true, false);
		this.mounts.remove(player.getUUID());
		this.frozen.remove(player.getUUID());
	}

	/** A game was told about an entity. The camera has to be set again after that. */
	public void appeared(ServerPlayer viewer, Entity entity) {
		Session session = this.sessions.get(viewer.getUUID());

		if (session != null) {
			session.scene.appeared(viewer, entity);
		}
	}

	/**
	 * A spectator clicked on something, which makes it their camera in Minecraft.
	 *
	 * @return true when Minecraft must not do that
	 */
	public boolean clicked(ServerPlayer viewer, Entity entity) {
		if (isWatching(viewer)) {
			return true;
		}

		if (!this.omen.lives.isOut(viewer.getUUID())) {
			return false;
		}

		if (entity instanceof ServerPlayer target) {
			this.pick(viewer, target);
			return true;
		}

		return this.omen.dead.isGrounded(viewer);
	}

	/**
	 * A spectator picked someone in Minecraft's own menu, which teleports there.
	 *
	 * @return true when Minecraft must not do that
	 */
	public boolean picked(ServerPlayer viewer, Entity entity) {
		if (this.isBusy(viewer)) {
			return true;
		}

		boolean watching = isWatching(viewer);

		if (!(entity instanceof ServerPlayer target)) {
			return watching || this.omen.dead.isGrounded(viewer);
		}

		if (watching || this.omen.lives.isOut(viewer.getUUID())) {
			this.pick(viewer, target);
			return true;
		}

		return target != viewer && !this.omen.identity.mayKnow(viewer, target);
	}

	/** Through the same checks as the command. */
	private void pick(ServerPlayer viewer, ServerPlayer target) {
		try {
			this.omen.features.use(viewer, Features.SPECTATE, 0, SpectateActionType.watch(this.nameFor(viewer, target)));
		} catch (RefusedException e) {
			viewer.displayClientMessage(Text.bad(e.reason()), true);
		}
	}

	public void tick() {
		List.copyOf(this.sessions.values()).forEach(this::tick);

		if (!this.mounts.isEmpty()) {
			this.mounts.values().removeIf(this::mount);
		}

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			if (isHeld(player)) {
				if (this.frozen.add(player.getUUID()) || this.omen.scheduler.now() % FREEZE_EVERY == 0) {
					freeze(player);
				}
			} else if (this.frozen.remove(player.getUUID())) {
				player.onUpdateAbilities();
			}
		}
	}

	private void tick(Session session) {
		ServerPlayer viewer = session.viewer;

		if (viewer.gameMode() != GameType.SPECTATOR) {
			// Someone gave them another game mode. That one stays.
			this.stop(viewer, null, false, true);
			return;
		}

		if (!this.omen.features.isStillAllowed(session.activation)) {
			this.stop(viewer, lost(session));
			return;
		}

		if (!viewer.isShiftKeyDown()) {
			session.canSneakOut = true;
		} else if (session.canSneakOut && session.scene.isOnlyWatched()) {
			this.stop(viewer, null);
			return;
		}

		Component end;

		try {
			end = session.scene.tick(viewer);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} cannot go on watching", viewer.getGameProfile().name(), e);
			end = lost(session);
		}

		if (end != null) {
			this.stop(viewer, end);
		}
	}

	private static Component lost(Session session) {
		return session.scene.isOnlyWatched() ? Text.tr("spectate.access_lost", "You cannot watch anything right now.")
			: Text.tr("feature.off", "%s is off.", session.activation.feature().name());
	}

	/** Gives true when it is done, or not worth trying anymore. */
	private boolean mount(Mount mount) {
		ServerPlayer player = mount.player;

		if (this.omen.scheduler.now() > mount.until || !player.isAlive() || player.isRemoved() || player.isPassenger()) {
			return true;
		}

		// Sneaking is how they stopped, and would take them off again.
		if (player.isShiftKeyDown()) {
			return false;
		}

		Entity vehicle = player.level().getEntity(mount.vehicle);
		return vehicle != null && (!vehicle.isAlive() || !vehicle.closerThan(player, MOUNT_DISTANCE) || player.startRiding(vehicle, true, false));
	}

	/** Lets the player's own game fly with no speed, so that it does not move away and get pulled back all the time. */
	private static void freeze(ServerPlayer player) {
		Abilities real = player.getAbilities();
		Abilities told = new Abilities();
		told.invulnerable = real.invulnerable;
		told.flying = true;
		told.mayfly = real.mayfly;
		told.instabuild = real.instabuild;
		told.setWalkingSpeed(real.getWalkingSpeed());
		told.setFlyingSpeed(0);
		player.connection.send(new ClientboundPlayerAbilitiesPacket(told));
	}
}
