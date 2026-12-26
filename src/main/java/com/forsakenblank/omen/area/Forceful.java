package com.forsakenblank.omen.area;

/** Something of Omen that flies or explodes, and knows better than Minecraft how much damage it does. */
public interface Forceful {
	/** For a projectile the damage in half hearts. For an explosion, what its normal damage is multiplied with. */
	double force();
}
