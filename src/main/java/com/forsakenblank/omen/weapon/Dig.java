package com.forsakenblank.omen.weapon;

/**
 * A square shaft that an explosion breaks as well, from where it goes off down to a height. That is how a stab shot always
 * gets to bedrock, whatever the ground is made of.
 *
 * @param x     the lowest X of it
 * @param z     the lowest Z of it
 * @param toY   the last height that is broken
 */
record Dig(int x, int z, int width, int toY) {
}
