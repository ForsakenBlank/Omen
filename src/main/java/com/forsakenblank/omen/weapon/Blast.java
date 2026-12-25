package com.forsakenblank.omen.weapon;

/**
 * What one explosion of a weapon is like.
 *
 * @param power       the same number as in Minecraft, where TNT has 4
 * @param damage      what the damage is multiplied with
 * @param breaksHard  if it breaks hard blocks such as obsidian too, like a blue wither skull
 */
public record Blast(float power, float damage, boolean fire, boolean breaksHard) {
}
