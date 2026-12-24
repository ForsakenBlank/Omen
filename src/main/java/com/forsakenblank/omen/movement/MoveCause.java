package com.forsakenblank.omen.movement;

/** Which part of Omen moves a player. */
public enum MoveCause {
	DOUBLE_JUMP,
	DASH,
	WALL_CLIMB,
	WATER_WALKER,
	/** Blink, Swap and everything else that goes through {@link MovementService#teleport}. */
	TELEPORT
}
