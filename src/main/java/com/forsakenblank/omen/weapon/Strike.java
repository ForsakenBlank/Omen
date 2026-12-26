package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.moderation.blocks.BlockWatcher;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import org.jspecify.annotations.Nullable;

/**
 * One use of a super weapon: a warning over the target, then everything that its {@link Salvo} makes, until all of that is
 * gone. Keeps the chunks it needs active meanwhile. The settings are the ones from when it was fired.
 */
public final class Strike {
	/** This ticket ends by itself after two seconds, also when nobody takes it back. It is never saved. */
	private static final TicketType TICKET = TicketType.ENDER_PEARL;
	private static final int TICKET_EVERY = 5;
	/** A ticket with this radius only makes the chunk in its middle tick entities. */
	private static final int TICKING = 2;
	/** How long to wait for chunks until something is left out, in ticks. */
	public static final int PATIENCE = 200;
	/** How far above the ground something starts at least. */
	private static final double CLEARANCE = 5;
	/** How far under a ceiling something starts, so that it does not touch it. */
	private static final double UNDER_CEILING = 1.2;
	private static final int BEEP_EVERY = 10;
	private static final int DUST_EVERY = 2;
	private static final double DUST_STEP = 15;
	private static final double DUST_HEIGHT = 12;
	private static final DustParticleOptions DUST = new DustParticleOptions(0xFF3020, 3);

	/**
	 * The settings that every weapon has.
	 *
	 * @param delay in ticks
	 * @param self  if it hurts whoever used it
	 * @param team  if it hurts their team
	 */
	public record Rules(int delay, boolean warns, boolean breaksBlocks, boolean drops, boolean self, boolean team) {
	}

	private final OmenServer omen;
	private final Weapons weapons;
	private final ServerLevel level;
	private final UUID shooter;
	/** For logs. How they looked when they fired. */
	private final LifeEntry.Person person;
	private final Aim aim;
	private final Zone zone;
	private final Rules rules;
	private final Salvo salvo;
	private final Loot loot = new Loot();
	/** Everything of it that is in the world, with the age of this strike at which it goes away. */
	private final Map<Entity, Integer> flying = new HashMap<>();
	private int age;
	/** The age when the first one was made, or -1. */
	private int launched = -1;
	private boolean emptied;
	/** If nothing but leaves is between the target and the sky. */
	private boolean open;
	private int room;

	Strike(OmenServer omen, ServerPlayer shooter, Aim aim, Zone zone, Rules rules, Salvo salvo) {
		this(omen, shooter, omen.identity.person(shooter), aim, zone, rules, salvo);
	}

	/** @param person who it counts for in logs, when that is someone else than the shooter, such as for a bot */
	Strike(OmenServer omen, ServerPlayer shooter, LifeEntry.Person person, Aim aim, Zone zone, Rules rules, Salvo salvo) {
		this.omen = omen;
		this.weapons = omen.weapons;
		this.level = shooter.level();
		this.shooter = shooter.getUUID();
		this.person = person;
		this.aim = aim;
		this.zone = zone;
		this.rules = rules;
		this.salvo = salvo;
	}

	// What it is about

	public OmenServer omen() {
		return this.omen;
	}

	public ServerLevel level() {
		return this.level;
	}

	public RandomSource random() {
		return this.level.random;
	}

	public UUID shooterId() {
		return this.shooter;
	}

	/** Whoever fired it, also when that is a bot. Null while they are offline. */
	public @Nullable ServerPlayer shooter() {
		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(this.shooter);
		return player == null ? this.omen.bots.body(this.shooter) : player;
	}

	/** Just in front of the block that was aimed at. */
	public Vec3 target() {
		return this.aim.place();
	}

	/** The block that was aimed at. */
	public BlockPos block() {
		return this.aim.block();
	}

	public Zone zone() {
		return this.zone;
	}

	Rules rules() {
		return this.rules;
	}

	Loot loot() {
		return this.loot;
	}

	/** How much of it is in the world. */
	int flying() {
		return this.flying.size();
	}

	// Making things

	/** If something can be made at this place now. Never loads a chunk by itself. */
	public boolean isReady(double x, double z) {
		return this.level.isPositionEntityTicking(BlockPos.containing(x, this.target().y, z));
	}

	public boolean hasRoom() {
		return this.room > 0;
	}

	/**
	 * Puts something in the world that belongs to this strike.
	 *
	 * @param life how many ticks it can stay at most
	 * @return false when something kept it out of the world
	 */
	public <E extends Entity & Explosive> boolean add(E explosive, int life) {
		this.room--;

		if (!this.level.addFreshEntity(explosive)) {
			return false;
		}

		this.flying.put(explosive, this.age + life);
		return true;
	}

	/** If the target is under the open sky. Otherwise things start under the ceiling. */
	public boolean isOpen() {
		return this.open;
	}

	/**
	 * Where something has to start to come down here. In a cave that is under the ceiling. When this place is inside of a wall
	 * of the cave, it starts over the target, and has to fly to the side.
	 */
	public Vec3 above(double x, double z, double height) {
		Vec3 target = this.target();

		if (this.open) {
			double ground = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
			return new Vec3(x, Math.max(target.y + height, ground + CLEARANCE), z);
		}

		Vec3 here = new Vec3(x, target.y + 0.5, z);
		BlockPos pos = BlockPos.containing(here);
		boolean free = this.level.getBlockState(pos).getCollisionShape(this.level, pos).isEmpty();
		return this.underCeiling(free ? here : target, height);
	}

	private Vec3 underCeiling(Vec3 from, double height) {
		BlockHitResult ceiling = this.level.clip(new ClipContext(from, from.add(0, height, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		return ceiling.getType() == HitResult.Type.MISS ? ceiling.getLocation() : new Vec3(from.x, Math.max(from.y, ceiling.getLocation().y - UNDER_CEILING), from.z);
	}

	/** If there is time left in this tick. When not, whatever wants to go off has to ask again in the next one. */
	public boolean mayExplode() {
		return this.weapons.mayExplode();
	}

	/**
	 * Every explosion of a weapon goes through here.
	 *
	 * @param source what goes off
	 * @param dig    what it breaks as well, or null
	 */
	void explode(Entity source, Vec3 place, Blast blast, @Nullable Dig dig) {
		if (blast.power() <= 0 && dig == null) {
			return;
		}

		long start = System.nanoTime();
		StrikeExplosion explosion = new StrikeExplosion(this, source, place, blast, dig);
		BlockWatcher.explodeFor(this.person, explosion::run);
		this.weapons.exploded(explosion, System.nanoTime() - start);
	}

	/** Runs something that changes blocks, and counts it as done by whoever fired this. */
	void asShooter(Runnable action) {
		BlockWatcher.explodeFor(this.person, action);
	}

	/** If this strike can hurt someone or something. Asks every rule there is, and tells nobody. */
	boolean mayHurt(Entity victim) {
		if (victim instanceof Explosive own && !own.isVulnerable() || !this.rules.breaksBlocks && (victim instanceof BlockAttachedEntity || victim instanceof ArmorStand)) {
			return false;
		}

		if (this.weapons.isBanned(this.level, victim.position()) || this.salvo.spares(victim)) {
			return false;
		}

		if (victim.getUUID().equals(this.shooter)) {
			return this.rules.self;
		}

		if (!(victim instanceof ServerPlayer player)) {
			return true;
		}

		if (!this.rules.team && this.omen.teams.areTogether(this.shooter, player.getUUID())) {
			return false;
		}

		ServerPlayer attacker = this.shooter();
		return attacker != null ? Attacks.allows(attacker, player) : !this.omen.grace.isOn() && !this.omen.arenas.isPeaceful(this.level, player.position());
	}

	// Ticking

	void tick(int room) {
		this.room = room;

		if (this.age % TICKET_EVERY == 0) {
			this.keepActive();
		}

		if (this.age < this.rules.delay) {
			if (this.rules.warns) {
				this.warn();
			}

			this.salvo.waits(this, this.age);
		} else if (this.launched >= 0 || this.launch()) {
			this.emptied = this.emptied || this.salvo.fire(this, this.age - this.launched);
		}

		this.age++;

		for (var all = this.flying.entrySet().iterator(); all.hasNext(); ) {
			Map.Entry<Entity, Integer> entry = all.next();

			// Something can also stand still because its chunk does not tick, so it cannot do this by itself.
			if (entry.getValue() <= this.age) {
				entry.getKey().discard();
			}

			if (entry.getKey().isRemoved()) {
				all.remove();
			}
		}
	}

	/** Gives false while the target is not there yet. */
	private boolean launch() {
		Vec3 target = this.target();

		if (!this.isReady(target.x, target.z)) {
			// The world cannot load it, so nothing comes.
			this.emptied = this.age - this.rules.delay > PATIENCE;
			return false;
		}

		this.launched = this.age;
		this.open = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(target.x), Mth.floor(target.z)) <= target.y + 1.5;
		return true;
	}

	boolean isOver() {
		return this.emptied && this.flying.isEmpty();
	}

	/** Takes away everything that is still in the air, and leaves what was collected of the blocks. */
	void end() {
		boolean stopped = !this.isOver();
		// Removing one can never make another one go off.
		List.copyOf(this.flying.keySet()).forEach(Entity::discard);
		this.flying.clear();
		this.emptied = true;
		this.loot.spill(this.level, this.target());
		this.salvo.ended(this, stopped);
	}

	private void keepActive() {
		int around = Mth.ceil((this.zone.radius() + this.zone.reach()) / SectionPos.SECTION_SIZE) + TICKING;
		int steps = Mth.ceil(this.zone.length() / SectionPos.SECTION_SIZE);

		for (int step = 0; step <= steps; step++) {
			this.keepActive(new ChunkPos(BlockPos.containing(this.zone.along(steps == 0 ? 0 : (double) step / steps))), around);
		}

		// What flies there from further away, or got lost.
		Set<ChunkPos> others = new HashSet<>();
		this.flying.keySet().forEach(explosive -> others.add(explosive.chunkPosition()));
		others.forEach(chunk -> this.keepActive(chunk, TICKING + 1));
	}

	private void keepActive(ChunkPos chunk, int radius) {
		this.level.getChunkSource().addTicketWithRadius(TICKET, chunk, radius);
	}

	private void warn() {
		if (this.age % DUST_EVERY == 0) {
			int steps = Mth.ceil(this.zone.length() / DUST_STEP);

			for (int step = 0; step <= steps; step++) {
				Vec3 place = steps == 0 ? this.zone.from() : this.zone.along((double) step / steps);
				// One packet with many of them, spread along a line that goes up.
				this.level.sendParticles(DUST, true, true, place.x, place.y + DUST_HEIGHT, place.z, 12, 0.05, DUST_HEIGHT / 2, 0.05, 0);
			}
		}

		if (this.age % BEEP_EVERY == 0) {
			// Higher and higher until it hits.
			float pitch = 0.6F + 1.4F * this.age / this.rules.delay;
			Vec3 target = this.target();
			this.level.playSound(null, target.x, target.y, target.z, SoundEvents.NOTE_BLOCK_BIT, SoundSource.PLAYERS, 5, pitch);
		}
	}
}
