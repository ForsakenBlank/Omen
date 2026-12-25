package com.forsakenblank.omen.features.replay;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

/** Remembers the last moments of one player in a ring of a fixed size. Starts again in another dimension. */
final class Recorder {
	private final Frame[] frames;
	private int next;
	private int count;
	private @Nullable ResourceKey<Level> world;
	private List<ItemStack> gear = List.of();
	private boolean swinging;
	private int swingTime;
	private int hurtTime;

	Recorder(int size) {
		this.frames = new Frame[size];
	}

	int size() {
		return this.frames.length;
	}

	void clear() {
		this.next = 0;
		this.count = 0;
	}

	/** @param dying if everything they had may have dropped already, so that the gear from before counts */
	void record(ServerPlayer player, boolean dying) {
		if (this.world != player.level().dimension()) {
			this.world = player.level().dimension();
			this.clear();
		}

		if (!dying || this.gear.isEmpty()) {
			this.lookAtGear(player);
		}

		this.frames[this.next] = new Frame(player.position(), player.getYRot(), player.getXRot(), player.getPose(), this.flags(player), this.gear);
		this.next = (this.next + 1) % this.frames.length;
		this.count = Math.min(this.count + 1, this.frames.length);
	}

	private void lookAtGear(ServerPlayer player) {
		boolean same = this.gear.size() == Frame.SLOTS.size();

		for (int i = 0; same && i < Frame.SLOTS.size(); i++) {
			same = ItemStack.matches(this.gear.get(i), player.getItemBySlot(Frame.SLOTS.get(i)));
		}

		if (!same) {
			this.gear = Frame.SLOTS.stream().map(slot -> player.getItemBySlot(slot).copy()).toList();
		}
	}

	private int flags(ServerPlayer player) {
		boolean offhand = player.getUsedItemHand() == InteractionHand.OFF_HAND;
		// A swing can start again before the last one is over.
		boolean swings = player.swinging && (!this.swinging || player.swingTime < this.swingTime);
		boolean hurt = player.hurtTime > this.hurtTime;
		this.swinging = player.swinging;
		this.swingTime = player.swingTime;
		this.hurtTime = player.hurtTime;

		return (player.onGround() ? Frame.ON_GROUND : 0)
			| (player.isOnFire() ? Frame.ON_FIRE : 0)
			| (player.isShiftKeyDown() ? Frame.SNEAKING : 0)
			| (player.isSprinting() ? Frame.SPRINTING : 0)
			| (player.isSwimming() ? Frame.SWIMMING : 0)
			| (player.isFallFlying() ? Frame.GLIDING : 0)
			| (player.isUsingItem() ? Frame.USING : 0)
			| (player.isUsingItem() && offhand ? Frame.USING_OFFHAND : 0)
			| (swings ? player.swingingArm == InteractionHand.OFF_HAND ? Frame.SWINGS_OFFHAND : Frame.SWINGS : 0)
			| (hurt ? Frame.HURT : 0);
	}

	/** From the oldest to the newest. */
	List<Frame> take() {
		List<Frame> result = new ArrayList<>(this.count);

		for (int i = 0; i < this.count; i++) {
			result.add(this.frames[Math.floorMod(this.next - this.count + i, this.frames.length)]);
		}

		return List.copyOf(result);
	}
}
