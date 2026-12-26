package com.forsakenblank.omen.features.bubble;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.area.Areas;
import com.forsakenblank.omen.area.Forceful;
import com.forsakenblank.omen.mixin.area.AbstractArrowAccessor;
import com.forsakenblank.omen.mixin.area.FireworkRocketInvoker;
import com.forsakenblank.omen.mixin.area.ProjectileInvoker;
import com.forsakenblank.omen.mixin.area.ThrownTridentAccessor;
import com.forsakenblank.omen.weapon.Explosive;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.AbstractWindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * What a bubble stops. Everything that hurts comes from somewhere, and when that place is outside and the victim is inside, it
 * does not go in:
 *
 * <ul>
 * <li>Hits, beams and everything else with a source: when the damage happens, after all other rules.
 * <li>Projectiles: where they fly into the dome, before they hit anything. TNT stays lying on it.
 * <li>Explosions of every kind, super weapons too: by where their middle is, for bodies and for blocks.
 * <li>Splash potions, lingering clouds and dragon breath: by where their middle is.
 * <li>Lightning always comes from outside.
 * </ul>
 */
public final class BubbleRules {
	private static final Identifier LAST = Omen.id("bubbles");
	/** Vanilla numbers for direct hits, in half hearts. */
	private static final double TRIDENT = 8;
	private static final double LIGHTNING = 5;
	private static final double HARM = 6;
	private static final double OTHER_EFFECT = 2;
	private static final double MOST_FALL_DAMAGE = 40;
	private static final int CLOUD_EVERY = 20;
	/** How far away from the dome something is put that it caught. */
	private static final double GAP = 0.1;
	private static final double BOUNCE = 0.15;
	private static final double SLIDE = 0.6;

	private BubbleRules() {
	}

	/** Call this while the game starts. */
	public static void register() {
		// Last, because a hit that another rule refuses must not cost the bubble anything.
		ServerLivingEntityEvents.ALLOW_DAMAGE.addPhaseOrdering(Event.DEFAULT_PHASE, LAST);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(LAST, (victim, source, damage) -> !stops(victim, source, damage));
	}

	private static List<Bubble> at(Areas areas, Level level, Vec3 place) {
		return areas.at(Bubble.class, level, place);
	}

	/** The bubble that keeps something from getting from one place to another, or null. When it stops at the edge from inside, that costs it nothing. */
	private static @Nullable Bubble between(Areas areas, Level level, Vec3 from, Vec3 to) {
		for (Bubble bubble : at(areas, level, to)) {
			if (!bubble.contains(from)) {
				return bubble;
			}
		}

		for (Bubble bubble : at(areas, level, from)) {
			if (!bubble.letsOut() && !bubble.contains(to)) {
				return bubble;
			}
		}

		return null;
	}

	// Hits

	/** If a bubble stops this damage. Then it has paid for it already. */
	public static boolean stops(Entity victim, DamageSource source, float damage) {
		Areas areas = Areas.having(Bubble.class, victim.level());

		// Such as /kill and the void.
		if (areas == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}

		Vec3 to = Area.middle(victim);

		if (source.getDirectEntity() instanceof Projectile projectile && isSpent(areas, projectile, to)) {
			return true;
		}

		Vec3 from = origin(source);
		Bubble bubble = from == null ? null : between(areas, victim.level(), from, to);

		if (bubble == null) {
			return false;
		}

		bubble.hit(bubble.contains(to) ? damage : 0, bubble.edge(bubble.contains(to) ? from : to));
		return true;
	}

	/** Where damage comes from. Null when it comes from nowhere, such as falling, fire and poison. */
	private static @Nullable Vec3 origin(DamageSource source) {
		Entity direct = source.getDirectEntity();

		if (direct == null) {
			return source.sourcePositionRaw();
		}

		// They come out of the ground right at the victim.
		return Area.middle(direct instanceof EvokerFangs fangs && fangs.getOwner() != null ? fangs.getOwner() : direct);
	}

	/** If a projectile was caught by a bubble before, and someone in it is not hurt by it anymore. */
	private static boolean isSpent(Areas areas, Projectile projectile, Vec3 victim) {
		return at(areas, projectile.level(), victim).stream().anyMatch(bubble -> bubble.isSpent(projectile));
	}

	/** If a projectile flies through someone, because a bubble around them caught it before. */
	public static boolean isHarmless(Projectile projectile, Entity victim) {
		Areas areas = Areas.having(Bubble.class, projectile.level());
		return areas != null && isSpent(areas, projectile, Area.middle(victim));
	}

	// What flies

	/** @param in if it wanted to get in, and not out */
	private record Crossing(Bubble bubble, Vec3 place, boolean in) {
	}

	/** Quick, because it is asked for everything that ticks. */
	public static boolean isWatched(Entity entity) {
		return (entity instanceof Projectile || entity instanceof PrimedTnt || entity instanceof MinecartTNT || entity instanceof FallingBlockEntity)
			&& Areas.having(Bubble.class, entity.level()) != null;
	}

	private static @Nullable Crossing crossing(Areas areas, Entity entity, Vec3 from, Vec3 to, boolean harms) {
		Bubble first = null;
		double closest = Double.MAX_VALUE;
		boolean goesIn = false;

		for (Bubble bubble : areas.near(Bubble.class, entity.level(), new AABB(from, to))) {
			if (bubble.isSpent(entity)) {
				continue;
			}

			boolean in = !bubble.contains(from);

			if (!in && (bubble.letsOut() || !harms)) {
				continue;
			}

			double part = in ? bubble.entry(from, to) : bubble.exit(from, to);

			if (part >= 0 && part < closest) {
				first = bubble;
				closest = part;
				goesIn = in;
			}
		}

		return first == null ? null : new Crossing(first, from.lerp(to, closest), goesIn);
	}

	/** A projectile is about to hit something. Gives true when a bubble on the way there caught it before. */
	public static boolean catches(Projectile projectile, Vec3 to) {
		// It is at the place that it hits already, so this is about where it was before this tick.
		return isWatched(projectile) && caught(projectile, projectile.oldPosition(), to);
	}

	/** Something moved in this tick, and did not hit anything on the way. */
	public static void moved(Entity entity, Vec3 from) {
		Areas areas = entity.isRemoved() ? null : Areas.having(Bubble.class, entity.level());

		if (areas == null) {
			return;
		}

		if (entity instanceof Projectile projectile) {
			caught(projectile, from, projectile.position());
			return;
		}

		// Those can always get out.
		Crossing crossing = crossing(areas, entity, from, entity.position(), false);

		if (crossing == null) {
			return;
		}

		switch (entity) {
			case FallingBlockEntity block -> land(block, crossing);
			case MinecartTNT cart -> {
				cart.setPos(from);
				cart.setDeltaMovement(Vec3.ZERO);
				cart.needsSync = true;

				if (cart instanceof Explosive explosive) {
					explosive.caught();
				}
			}
			default -> rest(entity, crossing);
		}
	}

	private static boolean caught(Projectile projectile, Vec3 from, Vec3 to) {
		Areas areas = Areas.having(Bubble.class, projectile.level());

		// A trident with Loyalty flies back through everything, and a rocket that pulls someone goes where they go.
		if (areas == null || projectile instanceof AbstractArrow arrow && arrow.isNoPhysics()
			|| projectile instanceof FireworkRocketEntity rocket && ((FireworkRocketInvoker) rocket).omen$isAttachedToEntity()) {
			return false;
		}

		double force = force(projectile);
		Crossing crossing = crossing(areas, projectile, from, to, force > 0);

		if (crossing == null) {
			return false;
		}

		Bubble bubble = crossing.bubble;
		Vec3 away = bubble.outwards(crossing.place).scale(crossing.in ? 1 : -1);

		switch (projectile) {
			// It lands on the dome, and takes whoever threw it to where it was before.
			case ThrownEnderpearl pearl -> ((ProjectileInvoker) pearl).omen$onHit(
				new BlockHitResult(crossing.place.add(away.scale(GAP)), Direction.UP, BlockPos.containing(crossing.place), false));
			// Those can be picked up again.
			case AbstractArrow arrow -> {
				bubble.spend(arrow);
				arrow.setPos(crossing.place.add(away.scale(GAP)));
				arrow.setDeltaMovement(away.scale(BOUNCE));
				arrow.needsSync = true;

				if (arrow instanceof ThrownTrident trident) {
					((ThrownTridentAccessor) trident).omen$setDealtDamage(true);
				}
			}
			default -> projectile.discard();
		}

		bubble.hit(crossing.in ? force : 0, crossing.place);
		return true;
	}

	/** TNT lies on the dome and slides down on it, until it goes off outside. */
	private static void rest(Entity tnt, Crossing crossing) {
		Vec3 away = crossing.bubble.outwards(crossing.place);
		Vec3 speed = tnt.getDeltaMovement();
		tnt.setPos(crossing.place.add(away.scale(GAP)));
		tnt.setDeltaMovement(speed.subtract(away.scale(speed.dot(away))).scale(SLIDE));
		tnt.needsSync = true;

		if (tnt instanceof Explosive explosive) {
			explosive.caught();
		}
	}

	/** Only blocks that hurt someone. Sand can fall in. */
	private static void land(FallingBlockEntity block, Crossing crossing) {
		BlockState state = block.getBlockState();

		if (!state.is(BlockTags.ANVIL) && !state.is(Blocks.POINTED_DRIPSTONE)) {
			return;
		}

		if (block.level() instanceof ServerLevel level && block.dropItem && level.getGameRules().get(GameRules.ENTITY_DROPS)) {
			block.setPos(crossing.place.add(crossing.bubble.outwards(crossing.place).scale(GAP)));
			block.spawnAtLocation(level, state.getBlock());
		}

		block.discard();
		crossing.bubble.hit(Mth.clamp(block.fallDistance * 2, 1, MOST_FALL_DAMAGE), crossing.place);
	}

	/** How much a projectile would do to someone it hits, in half hearts. 0 for something harmless. */
	private static double force(Projectile projectile) {
		return switch (projectile) {
			case Forceful own -> own.force();
			case ThrownTrident trident -> TRIDENT;
			case AbstractArrow arrow -> Math.ceil(arrow.getDeltaMovement().length() * ((AbstractArrowAccessor) arrow).omen$getBaseDamage()) * (arrow.isCritArrow() ? 1.25 : 1);
			case AbstractThrownPotion potion -> force(potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY));
			// The hit, or the explosion right after it when that is more.
			case WitherSkull skull -> damage(1, 0);
			case LargeFireball fireball -> damage(1, 0);
			case DragonFireball fireball -> HARM;
			case SmallFireball fireball -> 5;
			case ShulkerBullet bullet -> 4;
			case AbstractWindCharge charge -> 1;
			case LlamaSpit spit -> 1;
			case FireworkRocketEntity rocket -> {
				int stars = ((FireworkRocketInvoker) rocket).omen$getExplosions().size();
				yield stars == 0 ? 0 : 5 + stars * 2;
			}
			default -> 0;
		};
	}

	private static double force(PotionContents potion) {
		double force = 0;

		for (MobEffectInstance effect : potion.getAllEffects()) {
			if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
				force += effect.getEffect().value().isInstantenous() ? HARM * Math.pow(2, effect.getAmplifier()) : OTHER_EFFECT * (effect.getAmplifier() + 1);
			}
		}

		return force;
	}

	// Potions, clouds and lightning

	/** Leaves out everyone who a bubble protects from a splash potion or a cloud. */
	public static List<LivingEntity> shelter(Entity cause, PotionContents potion, List<LivingEntity> all) {
		Areas areas = all.isEmpty() ? null : Areas.having(Bubble.class, cause.level());

		if (areas == null) {
			return all;
		}

		List<LivingEntity> kept = new ArrayList<>();
		Bubble shield = null;

		for (LivingEntity victim : all) {
			Bubble bubble = between(areas, cause.level(), cause.position(), Area.middle(victim));

			if (bubble == null) {
				kept.add(victim);
			} else if (bubble.contains(victim)) {
				shield = bubble;
			}
		}

		// A cloud looks for victims all the time, but only hurts them now and then, and only half as much.
		boolean isCloud = cause instanceof AreaEffectCloud;

		if (shield != null && (!isCloud || cause.tickCount % CLOUD_EVERY == 0)) {
			shield.hit(isCloud ? force(potion) / 2 : force(potion), shield.edge(cause.position()));
		}

		return kept;
	}

	/** If a bubble keeps lightning away from someone. Every bolt strikes several times, and costs only once. */
	public static boolean stopsLightning(LightningBolt bolt, Entity victim) {
		Areas areas = Areas.having(Bubble.class, victim.level());

		if (areas == null) {
			return false;
		}

		List<Bubble> around = at(areas, victim.level(), Area.middle(victim));

		if (around.isEmpty()) {
			return false;
		}

		Bubble bubble = around.getFirst();

		if (bubble.spend(bolt)) {
			bubble.hit(LIGHTNING, bubble.edge(Area.middle(victim).add(0, bubble.radius(), 0)));
		}

		return true;
	}

	/** If lightning struck a bubble, so that it sets nothing on fire. */
	public static boolean isInside(Entity entity) {
		Areas areas = Areas.having(Bubble.class, entity.level());
		return areas != null && !at(areas, entity.level(), entity.position()).isEmpty();
	}

	// Explosions

	/** The bubbles that one explosion does not get through. */
	public static final class Shields {
		private static final Shields NONE = new Shields(List.of(), List.of());
		/** The explosion is outside of those... */
		private final List<Bubble> keepOut;
		/** ...and inside of those, which let nothing out. */
		private final List<Bubble> keepIn;

		private Shields(List<Bubble> keepOut, List<Bubble> keepIn) {
			this.keepOut = keepOut;
			this.keepIn = keepIn;
		}

		public boolean covers(Vec3 place) {
			return this.keepOut.stream().anyMatch(bubble -> bubble.contains(place)) || this.keepIn.stream().anyMatch(bubble -> !bubble.contains(place));
		}

		public boolean isEmpty() {
			return this.keepOut.isEmpty() && this.keepIn.isEmpty();
		}

		/** Takes off what someone right at the edge would have been hurt by. */
		public void pay(ServerExplosion explosion) {
			for (Bubble bubble : this.keepOut) {
				double distance = explosion.center().distanceTo(bubble.centre()) - bubble.radius();
				double times = explosion instanceof Forceful own ? own.force() : explosion.getBlockInteraction() == Explosion.BlockInteraction.TRIGGER_BLOCK ? 0 : 1;
				bubble.hit(damage(explosion.radius(), distance) * times, bubble.edge(explosion.center()));
			}
		}
	}

	public static Shields shields(ServerExplosion explosion) {
		Areas areas = Areas.having(Bubble.class, explosion.level());

		if (areas == null) {
			return Shields.NONE;
		}

		Vec3 centre = explosion.center();
		double reach = explosion.radius() * 2.0;
		List<Bubble> keepOut = new ArrayList<>();
		List<Bubble> keepIn = new ArrayList<>();

		for (Bubble bubble : areas.near(Bubble.class, explosion.level(), AABB.ofSize(centre, reach * 2, reach * 2, reach * 2))) {
			if (!bubble.contains(centre)) {
				if (centre.closerThan(bubble.centre(), bubble.radius() + reach)) {
					keepOut.add(bubble);
				}
			} else if (!bubble.letsOut()) {
				keepIn.add(bubble);
			}
		}

		return keepOut.isEmpty() && keepIn.isEmpty() ? Shields.NONE : new Shields(keepOut, keepIn);
	}

	/** The damage of an explosion to someone at a distance with nothing in between, like Minecraft works it out. */
	public static double damage(double power, double distance) {
		double part = power <= 0 ? 0 : 1 - Math.max(0, distance) / (power * 2);
		return part <= 0 ? 0 : (part * part + part) / 2 * 7 * power * 2 + 1;
	}
}
