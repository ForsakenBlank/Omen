package com.forsakenblank.omen.bot.motion;

import java.util.Map;

/**
 * Something that a bot can play, and when it does.
 *
 * @param id          tells them apart
 * @param needs       what it has to have, see {@link Motion#needs}
 * @param chance      how often it plays it when it would fit, from 0 to 1
 * @param pause       ticks between two times by the same bot
 * @param distanceOff how many blocks closer or further away than in the motion it can start
 * @param heightOff   the same for how high it is above its target
 * @param healthFrom  the least health that it has to have, as a share of all of it
 * @param mirrors     if it can play it with left and right the other way around
 */
public record Routine(String id, Motion motion, Map<Need, Integer> needs, float chance, int pause, double distanceOff, double heightOff, float healthFrom, boolean mirrors) {
}
