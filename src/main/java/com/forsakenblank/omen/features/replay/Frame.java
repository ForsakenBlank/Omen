package com.forsakenblank.omen.features.replay;

import java.util.List;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * How a player was in one tick.
 *
 * @param flags the {@code FLAG} values of what they were doing
 * @param gear  what they wore and held, in the order of {@link #SLOTS}. The same list as before when nothing changed
 */
record Frame(Vec3 place, float yaw, float pitch, Pose pose, int flags, List<ItemStack> gear) {
	static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
	static final int ON_GROUND = 1;
	static final int ON_FIRE = 1 << 1;
	static final int SNEAKING = 1 << 2;
	static final int SPRINTING = 1 << 3;
	static final int SWIMMING = 1 << 4;
	static final int GLIDING = 1 << 5;
	/** Such as eating, blocking or drawing a bow. */
	static final int USING = 1 << 6;
	static final int USING_OFFHAND = 1 << 7;
	/** A swing of the arm began in this tick. */
	static final int SWINGS = 1 << 8;
	static final int SWINGS_OFFHAND = 1 << 9;
	/** They were hit in this tick. */
	static final int HURT = 1 << 10;

	boolean has(int flag) {
		return (this.flags & flag) != 0;
	}
}
