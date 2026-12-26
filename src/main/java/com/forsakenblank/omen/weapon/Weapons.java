package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.arena.Arena;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.items.ItemStore;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.log.WeaponEntry;
import com.forsakenblank.omen.log.WeaponLog;
import com.forsakenblank.omen.permission.AdminTool;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * SWP-01: every super weapon and every strike that is going on. Has the limits that all of them share, and takes everything
 * back that is still in the air. What one kind of weapon does is in its {@link WeaponKind}.
 */
public final class Weapons {
	/** How long explosions can take in one tick, in nanoseconds. The rest goes off in the next one. */
	private static final long LONGEST = 20_000_000;
	/** How much can be made in one tick, so that a large ring does not come all at once. */
	private static final int MOST_PER_TICK = 80;
	private static final int MOST_STRIKES = 100;
	/** How many explosions players see and hear in one tick. More would only make their games slow. */
	private static final int MOST_SHOWN = 12;
	/** For how many broken blocks there are pieces that fly around, per explosion. */
	private static final int MOST_DEBRIS = 40;
	/** From how far away explosions can be seen. In Minecraft that is 64. */
	private static final double SEEN_FROM = 256;
	private static final WeightedList<ExplosionParticleInfo> DEBRIS = WeightedList.<ExplosionParticleInfo>builder()
		.add(new ExplosionParticleInfo(ParticleTypes.POOF, 0.5F, 1))
		.add(new ExplosionParticleInfo(ParticleTypes.SMOKE, 1, 1))
		.build();

	private final OmenServer omen;
	public final ItemStore saved;
	public final WeaponLog log;
	public final WeaponTracker tracker;
	private final Sights sights;
	private final List<Strike> strikes = new ArrayList<>();
	/** How long the explosions of this tick took. */
	private long spent;
	private int shown;
	/** Who is first when there is not enough room for all. */
	private int turn;

	/** What a ceasefire stopped. */
	public record Stopped(int strikes, int explosives) {
	}

	public Weapons(OmenServer omen) {
		this.omen = omen;
		this.saved = new ItemStore(omen, "weapons.json", AdminTool.WEAPONS, Arsenal.READY);
		this.log = new WeaponLog(omen);
		this.tracker = new WeaponTracker(omen, this);
		this.sights = new Sights(omen);
	}

	List<Strike> strikes() {
		return this.strikes;
	}

	/** What one shot costs is in the lore of every weapon. */
	public void ammoChanged() {
		ItemKinds.all().forEach(kind -> {
			if (kind instanceof WeaponKind weapon) {
				this.saved.kindChanged(weapon);
			}
		});
	}

	// What is allowed

	private @Nullable Arena bannedArena(Level level, Vec3 place) {
		for (String id : this.omen.settings.get(WeaponSettings.BANNED_ARENAS)) {
			Arena arena = this.omen.arenas.get(id);

			if (arena != null && arena.contains(level, place)) {
				return arena;
			}
		}

		return null;
	}

	/** If super weapons do nothing at this place. */
	boolean isBanned(Level level, Vec3 place) {
		return this.bannedArena(level, place) != null;
	}

	/** If an explosion can break this block. Arenas where building is off are asked before. */
	boolean mayChange(Level level, BlockPos pos) {
		return level.getWorldBorder().isWithinBounds(pos) && !this.isBanned(level, Vec3.atCenterOf(pos));
	}

	/** Refuses a target where super weapons never work. */
	void requireTarget(ServerPlayer player, Aim aim) throws RefusedException {
		if (!player.level().getWorldBorder().isWithinBounds(aim.block())) {
			throw new RefusedException(Text.tr("weapon.border", "That is outside of the world border."));
		}

		Arena arena = this.bannedArena(player.level(), player.position());

		if (arena == null) {
			arena = this.bannedArena(player.level(), aim.place());
		}

		if (arena != null) {
			throw new RefusedException(Text.tr("weapon.arena", "Super weapons do not work in %s.", arena.name()));
		}

		if (this.strikes.size() >= MOST_STRIKES) {
			throw new RefusedException(Text.tr("weapon.too_many", "Too many super weapons are being used right now. Wait a moment."));
		}
	}

	// Firing

	/** For what is no weapon by itself, so it is not in the log of weapons. */
	void start(Strike strike) {
		this.strikes.add(strike);
	}

	void fire(ServerPlayer shooter, SavedItem weapon, Strike strike) {
		this.start(strike);
		BlockPos block = strike.block();
		this.log.record(new WeaponEntry(Instant.now(), this.omen.identity.person(shooter), weapon.id(), weapon.name(),
			block.getX() + " " + block.getY() + " " + block.getZ() + ", " + strike.level().dimension().identifier().toShortString(),
			weapon.kind() instanceof WeaponKind kind && !kind.isAimed() ? 0 : Math.max(1, (int) Math.round(shooter.getEyePosition().distanceTo(strike.target())))));
	}

	/** One use of a weapon in words. */
	public static Component describe(WeaponEntry entry, boolean reveals) {
		String who = reveals ? entry.who().name() : entry.who().shown();
		return entry.distance() == 0
			? Text.tr("weapon.used_here", "%s used %s", who, entry.name())
			: Text.tr("weapon.used", "%s used %s, aimed %s blocks away", who, entry.name(), entry.distance());
	}

	public void tick() {
		this.spent = 0;
		this.shown = 0;

		if (!this.strikes.isEmpty()) {
			this.tickStrikes();
		}

		this.sights.tick();
	}

	private void tickStrikes() {
		int most = this.omen.settings.get(WeaponSettings.MOST_EXPLOSIVES);
		int room = Math.min(MOST_PER_TICK, most - this.strikes.stream().mapToInt(Strike::flying).sum());
		List<Strike> now = List.copyOf(this.strikes);
		this.turn++;

		for (int i = 0; i < now.size(); i++) {
			Strike strike = now.get((i + this.turn) % now.size());
			int before = strike.flying();

			try {
				// What one does not need is left for the others.
				strike.tick(room <= 0 ? 0 : Mth.positiveCeilDiv(room, now.size() - i));
			} catch (RuntimeException e) {
				Omen.LOGGER.error("A super weapon failed, so it was stopped", e);
				this.finish(strike);
				continue;
			}

			room -= Math.max(0, strike.flying() - before);

			if (strike.isOver()) {
				this.finish(strike);
			}
		}
	}

	private void finish(Strike strike) {
		this.strikes.remove(strike);
		strike.end();
	}

	/** At least one goes off in every tick. */
	boolean mayExplode() {
		return this.spent < LONGEST;
	}

	/** Shows an explosion to everyone who can see it, and pushes who was hit. */
	void exploded(StrikeExplosion explosion, long time) {
		this.spent += time;
		// Skulls of someone who is hidden would otherwise go off without a sound. It does not tell who fired them.
		Quiet.asNobody(() -> this.show(explosion));
	}

	private void show(StrikeExplosion explosion) {
		ServerLevel level = explosion.level();
		Vec3 center = explosion.center();
		boolean shows = this.shown++ < MOST_SHOWN;
		ParticleOptions particle = explosion.isSmall() ? ParticleTypes.EXPLOSION : ParticleTypes.EXPLOSION_EMITTER;

		for (ServerPlayer player : level.players()) {
			Optional<Vec3> push = explosion.push(player);

			if (push.isPresent() || shows && player.distanceToSqr(center) < SEEN_FROM * SEEN_FROM) {
				player.connection.send(new ClientboundExplodePacket(center, explosion.radius(), Math.min(MOST_DEBRIS, explosion.broken()), push, particle, SoundEvents.GENERIC_EXPLODE, DEBRIS));
			}
		}

		if (shows) {
			level.gameEvent(explosion.getDirectSourceEntity(), GameEvent.EXPLODE, center);
			this.omen.listeners.exploded(level, center, SoundEvents.GENERIC_EXPLODE);
		}
	}

	// Stopping

	/** Stops every weapon, and removes everything that is in the air. */
	public Stopped ceasefire(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.WEAPONS);
		Stopped stopped = this.stopAll();
		this.omen.audit.record(actor, "weapon ceasefire", "everyone", "", stopped.strikes + " shots with " + stopped.explosives + " explosives");
		return stopped;
	}

	public Stopped stopAll() {
		Stopped stopped = this.stop(strike -> true);
		// Also the ones through which null members leave.
		this.omen.portals.clear();
		return stopped;
	}

	/** Stops everything that this player fired. */
	public void stop(UUID shooter) {
		this.stop(strike -> strike.shooterId().equals(shooter));
	}

	private Stopped stop(Predicate<Strike> which) {
		List<Strike> stopping = this.strikes.stream().filter(which).toList();
		int explosives = stopping.stream().mapToInt(Strike::flying).sum();
		stopping.forEach(this::finish);
		stopping.stream().map(Strike::shooter).distinct().forEach(shooter -> {
			if (shooter != null) {
				shooter.sendSystemMessage(Text.bad(Text.tr("weapon.stopped", "Your super weapon was stopped.")));
			}
		});
		return new Stopped(stopping.size(), explosives);
	}

	public void left(UUID player) {
		this.sights.left(player);
	}
}
