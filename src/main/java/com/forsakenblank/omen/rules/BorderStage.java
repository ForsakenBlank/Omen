package com.forsakenblank.omen.rules;

/**
 * One step of a world border that changes by itself.
 *
 * @param delay how long nothing happens first, in milliseconds
 * @param size from side to side, in blocks
 * @param time how long it takes to get there, in milliseconds
 */
public record BorderStage(long delay, int size, long time) {
}
