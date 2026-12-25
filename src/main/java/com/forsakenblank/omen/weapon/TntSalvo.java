package com.forsakenblank.omen.weapon;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** TNT that comes down at places that were chosen before, one layer after the other. */
final class TntSalvo implements Salvo {
	/** Longer than any fall. TNT that is still there after this is stuck somewhere. */
	private static final int LIFE = 20 * 40;

	private final List<Round> rounds;
	private final double height;
	private final int fuse;
	private final Blast blast;
	/** How wide the shaft is that is dug, or 0. */
	private final int shaft;
	private int next;
	/** The highest block of the shaft. Only known when the first TNT falls. */
	private int top = Integer.MIN_VALUE;

	/**
	 * One piece of TNT.
	 *
	 * @param tick       when it is due
	 * @param fromMiddle if it starts over the target and flies to the side while it falls
	 * @param depth      how far down it digs, where 1 is the bottom of the world
	 */
	record Round(int tick, double x, double z, boolean fromMiddle, double depth) {
		static Round at(int tick, double x, double z) {
			return new Round(tick, x, z, false, 0);
		}
	}

	/** @param rounds in the order in which they are due */
	TntSalvo(List<Round> rounds, double height, int fuse, Blast blast, int shaft) {
		this.rounds = rounds;
		this.height = height;
		this.fuse = fuse;
		this.blast = blast;
		this.shaft = shaft;
	}

	@Override
	public boolean fire(Strike strike, int ticks) {
		while (this.next < this.rounds.size() && this.rounds.get(this.next).tick <= ticks && strike.hasRoom()) {
			Round round = this.rounds.get(this.next);

			if (strike.isReady(round.x, round.z)) {
				strike.add(this.make(strike, round), LIFE);
			} else if (ticks - round.tick < Strike.PATIENCE) {
				break;
			}

			this.next++;
		}

		return this.next >= this.rounds.size();
	}

	private StrikeTnt make(Strike strike, Round round) {
		Vec3 target = strike.target();
		Vec3 start = round.fromMiddle ? strike.above(target.x, target.z, this.height) : strike.above(round.x, round.z, this.height);
		return new StrikeTnt(strike, start, StrikeTnt.throwTo(start, round.x, round.z, start.y - target.y), this.blast, this.fuse, this.dig(strike, round));
	}

	private Dig dig(Strike strike, Round round) {
		if (this.shaft == 0) {
			return null;
		}

		BlockPos block = strike.block();

		if (this.top == Integer.MIN_VALUE) {
			this.top = strike.isOpen() ? strike.level().getHeight(Heightmap.Types.MOTION_BLOCKING, block.getX(), block.getZ()) - 1 : block.getY();
		}

		int bottom = strike.level().getMinY();
		return new Dig(corner(block.getX(), this.shaft), corner(block.getZ(), this.shaft), this.shaft, this.top - Mth.ceil((this.top - bottom) * round.depth));
	}

	/** The lowest block of a row of blocks around this one. */
	static int corner(int middle, int width) {
		return middle - (width - 1) / 2;
	}
}
