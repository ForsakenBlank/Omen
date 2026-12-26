package com.forsakenblank.omen.bot.brain;

import net.minecraft.server.level.ServerPlayer;

/** A way to fight that only some bots know. While one of them is busy, it moves and hits instead of {@link Footwork} and {@link Swordplay}. */
abstract class Craft {
	final Brain brain;
	final ServerPlayer body;

	Craft(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	/** Decides what to do next. Comes with every thought. */
	void think() {
	}

	/** Every tick, before it moves. Gives true when it took care of moving and hitting by itself. */
	abstract boolean tick();

	/** If nothing else must happen until it is done, such as eating or thinking about where to walk. */
	boolean isBusy() {
		return false;
	}

	/** Lets go of everything it is doing. */
	void rest() {
	}

	/** Another one takes over the body the way it is now, also in the air. */
	void handOver() {
		this.rest();
	}
}
