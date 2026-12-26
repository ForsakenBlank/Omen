package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.moderation.FreezeService;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * What a bot knows about whoever it fights. It sees everything a bit late, like a player does, and never someone who is hidden.
 * Who that is, is decided in {@link Focus}.
 */
final class Senses {
	/** For how many ticks it is remembered where someone was. */
	private static final int TRAIL = 24;
	private static final double FURTHEST = 64;
	/** Looking this much in its direction is aiming at it. */
	private static final double AIMS = 0.95;
	/** Someone who falls faster than this, and from further above than the other one, comes down on it. */
	private static final double FALLS = -0.5;
	private static final double ABOVE = 2;
	private static final double COMES_DOWN_WITHIN = 8;

	private final Brain brain;
	private final ServerPlayer body;
	private final Vec3[] places = new Vec3[TRAIL];
	private final boolean[] shields = new boolean[TRAIL];
	private final boolean[] aims = new boolean[TRAIL];
	private int newest;
	private int filled;
	private @Nullable LivingEntity watched;
	private boolean sees;
	private long seenAt;
	private Vec3 seenPlace = Vec3.ZERO;

	Senses(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	/** If this one is there and could be fought. Asks all rules, so it is only for thinking. */
	boolean mayFight(@Nullable LivingEntity other) {
		return isThere(this.body, other) && !(other instanceof ArmorStand) && !this.brain.cause.spares(other)
			&& !(other instanceof Player player && (player.isSpectator() || player.getAbilities().invulnerable))
			&& !FreezeService.isFrozen(other) && !LivesService.isGhost(other) && Attacks.allows(this.body, other);
	}

	/** Quick, for every tick. */
	static boolean isThere(ServerPlayer body, @Nullable LivingEntity other) {
		return other != null && other != body && other.isAlive() && other.level() == body.level() && !IdentityService.isHidden(other) && !isInSmoke(body, other);
	}

	/** Bots lose sight of each other in smoke like players do. */
	private static boolean isInSmoke(ServerPlayer body, LivingEntity other) {
		OmenServer omen = OmenServer.get();
		return omen != null && omen.smoke.isBetween(body, other);
	}

	boolean canSee(LivingEntity other) {
		return this.body.distanceToSqr(other) < FURTHEST * FURTHEST && this.body.hasLineOfSight(other);
	}

	void tick(@Nullable LivingEntity target) {
		if (target != this.watched) {
			this.watched = target;
			this.filled = 0;
			this.sees = false;
			this.seenAt = this.brain.now();
			this.seenPlace = target == null ? Vec3.ZERO : target.position();
		}

		if (target != null) {
			this.newest = (this.newest + 1) % TRAIL;
			this.places[this.newest] = target.position();
			this.shields[this.newest] = target.isUsingItem() && target.getUseItem().has(DataComponents.BLOCKS_ATTACKS);
			this.aims[this.newest] = isAiming(target);
			this.filled = Math.min(TRAIL, this.filled + 1);
		}
	}

	void think() {
		LivingEntity target = this.watched;

		if (target != null) {
			this.sees = this.canSee(target);

			if (this.sees) {
				this.seenAt = this.brain.now();
				this.seenPlace = target.position();
			}
		}
	}

	private int index(int ago) {
		return Math.floorMod(this.newest - Math.min(ago, this.filled - 1), TRAIL);
	}

	/** Where the target seems to be, which is a bit behind where it really is. Only while there is one. */
	Vec3 place() {
		int reaction = this.brain.skill().reaction();
		return this.places[this.index(reaction)].add(this.speed().scale(reaction * this.brain.skill().foresight()));
	}

	/** How far the target moves in each tick. */
	Vec3 speed() {
		int reaction = this.brain.skill().reaction();
		int before = Math.min(reaction + 3, this.filled - 1);
		int ticks = before - Math.min(reaction, this.filled - 1);
		return ticks <= 0 ? Vec3.ZERO : this.places[this.index(reaction)].subtract(this.places[this.index(before)]).scale(1.0 / ticks);
	}

	/** If the target has its shield up, and it covers the side where the bot is. */
	boolean isShielded() {
		return this.watched != null && this.filled > 0 && this.shields[this.index(this.brain.skill().reaction())] && faces(this.watched, this.body.position(), 0);
	}

	/** With a bow that is drawn, a trident that is about to be thrown, or a loaded crossbow. */
	private static boolean isAiming(LivingEntity other) {
		Item used = other.isUsingItem() ? other.getUseItem().getItem() : Items.AIR;
		return used instanceof BowItem || used instanceof TridentItem || CrossbowItem.isCharged(other.getMainHandItem()) || CrossbowItem.isCharged(other.getOffhandItem());
	}

	/** If the target is about to shoot at the bot. */
	boolean isAimedAt() {
		return this.watched != null && this.filled > 0 && this.aims[this.index(this.brain.skill().reaction())] && faces(this.watched, this.body.position(), AIMS);
	}

	/** If the target falls down on the bot from above, such as with a mace. */
	boolean isComingDown() {
		if (this.watched == null || this.filled == 0 || this.speed().y > FALLS) {
			return false;
		}

		Vec3 way = this.place().subtract(this.body.position());
		return way.y > ABOVE && way.horizontalDistance() < COMES_DOWN_WITHIN;
	}

	/** @param least 1 for exactly in this direction, 0 for anywhere in front */
	static boolean faces(LivingEntity other, Vec3 place, double least) {
		Vec3 way = place.subtract(other.position()).horizontal().normalize();
		float yaw = other.getYHeadRot() * Mth.DEG_TO_RAD;
		return way.x * -Mth.sin(yaw) + way.z * Mth.cos(yaw) >= least;
	}

	/** If nothing was between them the last time it looked. */
	boolean sees() {
		return this.sees;
	}

	int unseenFor() {
		return (int) (this.brain.now() - this.seenAt);
	}

	/** Where the target was seen last. */
	Vec3 seenPlace() {
		return this.seenPlace;
	}

	/** From its eyes to the closest point of someone, which is what counts for hits. */
	double reachTo(LivingEntity other) {
		return Math.sqrt(other.getBoundingBox().distanceToSqr(this.body.getEyePosition()));
	}
}
