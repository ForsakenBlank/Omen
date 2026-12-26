package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.bot.motion.Routine;

import java.util.List;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** What a bot fights for. Its brain asks again every time and never remembers an answer, because all of it can change at any moment. */
public interface Cause {
	/** Who it stays near. Null when nobody leads it, and also while it must not tell where its leader is. */
	@Nullable LivingEntity leader();

	/** Exactly where it has to stand next to its leader, such as in a formation, and then it looks where the leader looks. Null for anywhere near. */
	default @Nullable Vec3 spot() {
		return null;
	}

	/** Where it waits without a leader. */
	Vec3 post();

	/** Who it should fight, the most important one first. The brain itself leaves out who cannot be fought right now. */
	List<LivingEntity> enemies();

	/** If it never fights this one, whatever happens. */
	boolean spares(LivingEntity other);

	/** Bots with the same side help each other. */
	Object side();

	/** Everyone in its world who it would throw a healing potion at, without itself. Only asked for bots that can {@link Trick#HEAL}. */
	default List<LivingEntity> friends() {
		return List.of();
	}

	/** If this explosive never hurts it, such as one of its own side. Then it does not run from it. */
	default boolean isHarmless(Entity explosive) {
		return false;
	}

	/** What it learned from someone, see {@link Performer}. It uses them when they fit to the situation. */
	default List<Routine> routines() {
		return List.of();
	}

	/**
	 * Puts a burning TNT minecart in the world. Only asked for bots that can use {@link Trick#CARTS}. What it does to whom is up
	 * to whoever makes it.
	 *
	 * @return false when there cannot be one here
	 */
	default boolean placeCart(Vec3 place) {
		return false;
	}
}
