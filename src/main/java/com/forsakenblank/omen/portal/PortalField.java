package com.forsakenblank.omen.portal;

import net.minecraft.world.phys.Vec3;

/**
 * An area in which portals are scattered.
 *
 * @param focus    what all of them face
 * @param nearest  how far away from it they are at least, to the side
 * @param furthest how far away they are at most
 * @param highest  how far above it the highest ones hang. 0 for only on the ground
 * @param uneven   how much higher or lower the ground under them can be
 * @param turned   how many degrees they can look past it, so that they do not look like they were lined up
 * @param smallest the smallest scale, for where there is little room
 */
public record PortalField(Vec3 focus, double nearest, double furthest, double highest, int uneven, float turned, double smallest) {
}
