package com.forsakenblank.omen.movement;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** How jumps and dashes look and sound, on the player's own game and for everyone else. */
public final class MoveEffects {
	public static final SoundEvent JUMP_SOUND = SoundEvents.BREEZE_JUMP;
	public static final float JUMP_PITCH = 1.2F;
	public static final SoundEvent DASH_SOUND = SoundEvents.PLAYER_ATTACK_SWEEP;
	public static final float DASH_PITCH = 0.7F;
	public static final float VOLUME = 0.6F;
	public static final int SMOKE = 14;
	public static final double SPREAD = 0.25;
	public static final double HEIGHT = 0.1;
	public static final double SPEED = 0.02;

	private MoveEffects() {
	}
}
