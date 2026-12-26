package com.forsakenblank.omen.features.smokebomb;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.area.Areas;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.decoy.DecoyBody;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.net.SmokePayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Who is inside of smoke, and who may know that. That is a secret: the body of someone who is completely inside is only sent to
 * the games of players who are close enough to see them in there. X-Sense, Tracker and mobs ask here too.
 */
public final class SmokeService {
	private static final int LOOK_EVERY = 2;
	/** Bodies are sent from a bit further away than someone can see, so that they do not appear out of nothing. */
	private static final double MARGIN = 1;
	/** How far away from the edge a game is told about a cloud, for its fog. */
	private static final double NEAR = 48;
	/** Without Omen, the effect is renewed long before it fades. */
	private static final int BLIND_TICKS = 40;
	private static final int BLIND_EVERY = 10;

	private final OmenServer omen;
	/** Everyone who was inside the last time. */
	private Set<LivingEntity> inside = Set.of();
	/** Whose name tag is hidden from whom, by the one who looks. */
	private Map<UUID, Set<UUID>> nameless = Map.of();
	/** The clouds that games with Omen know about. */
	private final Map<UUID, SmokePayload> told = new HashMap<>();
	/** Who has the blindness effect because of smoke. */
	private final Set<UUID> blinded = new HashSet<>();

	public SmokeService(OmenServer omen) {
		this.omen = omen;
	}

	// Asking

	private static List<Smoke> around(Level level, Vec3 place) {
		Areas areas = Areas.having(Smoke.class, level);
		return areas == null ? List.of() : areas.at(Smoke.class, level, place);
	}

	/** If any cloud is somewhere. A quick way to skip work that is only needed then. */
	public boolean isAny() {
		return this.omen.areas.has(Smoke.class);
	}

	/** If this is a player, or looks like one, and is inside of smoke. Mobs do not notice them, wherever the mobs are. */
	public static boolean isInside(@Nullable Entity entity) {
		return (entity instanceof Player || entity instanceof DecoyBody) && !around(entity.level(), Area.middle(entity)).isEmpty();
	}

	/** If smoke keeps this player from finding someone, however close they are. */
	public boolean conceals(ServerPlayer viewer, Entity target) {
		return target != viewer && isIn(around(target.level(), Area.middle(target)), this.idOf(viewer));
	}

	private static boolean isIn(List<Smoke> smokes, UUID viewer) {
		for (Smoke smoke : smokes) {
			if (!smoke.isClearFor(viewer)) {
				return true;
			}
		}

		return false;
	}

	/** Null members see like their leader does. */
	private UUID idOf(ServerPlayer viewer) {
		return this.omen.army.behind(viewer).getUUID();
	}

	/** If smoke is between two, because one of them is inside, and they are too far from each other to see through it. */
	public boolean isBetween(ServerPlayer viewer, Entity target) {
		if (target == viewer || Areas.having(Smoke.class, viewer.level()) == null) {
			return false;
		}

		UUID id = this.idOf(viewer);
		double distance = Math.sqrt(target.getBoundingBox().distanceToSqr(viewer.getEyePosition()));
		Predicate<Smoke> blocks = smoke -> !smoke.isClearFor(id) && distance > smoke.sight();
		return around(target.level(), Area.middle(target)).stream().anyMatch(blocks) || around(viewer.level(), viewer.getEyePosition()).stream().anyMatch(blocks);
	}

	/** If the game of a player must not be told that someone is here, because they are inside of smoke and too far away to be seen. */
	public boolean hidesBody(ServerPlayer viewer, Entity target) {
		if (!(target instanceof LivingEntity) || target == viewer || Areas.having(Smoke.class, target.level()) == null) {
			return false;
		}

		for (Smoke smoke : around(target.level(), Area.middle(target))) {
			// Whoever sticks out can be seen.
			if (smoke.covers(target.getBoundingBox()) && !smoke.isClearFor(viewer.getUUID())) {
				double seen = smoke.sight() + MARGIN;
				return target.getBoundingBox().distanceToSqr(viewer.getEyePosition()) > seen * seen
					&& viewer.getCamera() != target && !viewer.isPassengerOfSameVehicle(target) && !this.omen.identity.seesThrough(viewer);
			}
		}

		return false;
	}

	/**
	 * If the name tag of someone is hidden from a player. Only when they can see who it is about, because hiding the name of
	 * someone far away would tell that they are inside.
	 */
	public boolean hidesName(ServerPlayer viewer, ServerPlayer target) {
		return this.nameless.getOrDefault(viewer.getUUID(), Set.of()).contains(target.getUUID());
	}

	/** The fake players inside, whose name tags are hidden like those of players. */
	public List<ServerPlayer> botsInside() {
		return this.inside.isEmpty() ? List.of() : this.inside.stream().filter(BotService::isBot).map(entity -> (ServerPlayer) entity).toList();
	}

	// Ticking

	public void tick() {
		boolean any = this.isAny();

		if (!any && this.inside.isEmpty() && this.nameless.isEmpty() && this.told.isEmpty() && this.blinded.isEmpty()) {
			return;
		}

		// When the last one is gone, everything goes back at once.
		if (any && this.omen.scheduler.now() % LOOK_EVERY != 0) {
			return;
		}

		List<ServerPlayer> players = this.omen.server.getPlayerList().getPlayers();
		Set<LivingEntity> before = this.inside;
		this.inside = this.findInside();
		this.updateBodies(before, players);
		this.updateNames(players);
		players.forEach(this::updateSight);
	}

	private Set<LivingEntity> findInside() {
		Set<LivingEntity> found = new LinkedHashSet<>();

		for (Smoke smoke : this.omen.areas.all(Smoke.class)) {
			found.addAll(smoke.level().getEntitiesOfClass(LivingEntity.class, smoke.box(), entity -> !entity.isRemoved() && smoke.contains(entity)));
		}

		return found;
	}

	private void updateBodies(Set<LivingEntity> before, List<ServerPlayer> players) {
		Set<LivingEntity> all = new LinkedHashSet<>(before);
		all.addAll(this.inside);

		for (LivingEntity entity : all) {
			if (entity.isRemoved()) {
				continue;
			}

			players.forEach(viewer -> this.omen.identity.refreshTracking(viewer, entity));
			boolean isIn = this.inside.contains(entity);

			if (isIn != before.contains(entity)) {
				if (entity instanceof ServerPlayer player) {
					// The locator bar would show where they are.
					player.level().getWaypointManager().remakeConnections(player);
				} else if (entity instanceof DecoyBody decoy) {
					decoy.hideName(isIn);
				}
			}
		}
	}

	private void updateNames(List<ServerPlayer> players) {
		Map<UUID, Set<UUID>> next = new HashMap<>();

		for (LivingEntity entity : this.inside) {
			if (!(entity instanceof ServerPlayer target)) {
				continue;
			}

			for (ServerPlayer viewer : players) {
				if (viewer.level() == target.level() && this.conceals(viewer, target) && !this.hidesBody(viewer, target)) {
					next.computeIfAbsent(viewer.getUUID(), id -> new HashSet<>()).add(target.getUUID());
				}
			}
		}

		if (!next.equals(this.nameless)) {
			this.nameless = next;
			this.omen.identity.nameTagsChanged();
		}
	}

	// What someone inside sees

	private void updateSight(ServerPlayer player) {
		if (this.omen.handshake.hasOmen(player.getUUID())) {
			this.tell(player);
		} else {
			this.blind(player);
		}
	}

	/** Their game makes the fog by itself, so that it is there as soon as they walk in. */
	private void tell(ServerPlayer player) {
		List<SmokePayload.Cloud> clouds = new ArrayList<>();
		// Someone who flies around as a spectator sees everything. Whoever watches a player sees what that one does.
		boolean isFree = player.isSpectator() && !SpectateService.isWatching(player);

		for (Smoke smoke : this.omen.areas.all(Smoke.class)) {
			if (!isFree && smoke.level() == player.level() && !smoke.isClearFor(player.getUUID()) && smoke.centre().closerThan(player.position(), smoke.radius() + NEAR)) {
				clouds.add(new SmokePayload.Cloud(smoke.centre(), (float) smoke.radius(), (float) smoke.sight()));
			}
		}

		SmokePayload next = new SmokePayload(clouds);
		SmokePayload last = this.told.getOrDefault(player.getUUID(), SmokePayload.NOTHING);

		if (next.equals(last)) {
			return;
		}

		if (clouds.isEmpty()) {
			this.told.remove(player.getUUID());
		} else {
			this.told.put(player.getUUID(), next);
		}

		ServerPlayNetworking.send(player, next);
	}

	private void blind(ServerPlayer player) {
		boolean isBlind = player.isAlive() && !player.isSpectator() && isIn(around(player.level(), player.getEyePosition()), player.getUUID());

		if (!isBlind) {
			if (this.blinded.remove(player.getUUID())) {
				clearEyes(player);
			}
		} else if (this.blinded.add(player.getUUID()) || this.omen.scheduler.now() % BLIND_EVERY == 0) {
			player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS, 0, false, false, false));
		}
	}

	/** Only takes away the effect that smoke gave them, and not one from somewhere else. */
	private static void clearEyes(ServerPlayer player) {
		MobEffectInstance effect = player.getEffect(MobEffects.BLINDNESS);

		if (effect != null && !effect.isVisible() && !effect.showIcon() && effect.endsWithin(BLIND_TICKS)) {
			player.removeEffect(MobEffects.BLINDNESS);
		}
	}

	/** Before they are saved. */
	public void left(ServerPlayer player) {
		this.told.remove(player.getUUID());

		if (this.blinded.remove(player.getUUID())) {
			clearEyes(player);
		}
	}
}
