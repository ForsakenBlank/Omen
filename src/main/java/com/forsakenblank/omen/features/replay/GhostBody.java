package com.forsakenblank.omen.features.replay;

import com.forsakenblank.omen.mixin.bot.MannequinInvoker;

import java.util.ArrayList;
import java.util.List;

import com.mojang.datafixers.util.Pair;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * The figure in a replay: see-through, with an outline. It is never added to the world, so nothing there can touch it or
 * notice it. Only the viewer's game is told about it.
 */
final class GhostBody extends Mannequin {
	private static final int SPRINTING_FLAG = 3;
	private static final int SWIMMING_FLAG = 4;
	private static final int GLIDING_FLAG = 7;
	private static final int USING_FLAG = 1;
	private static final int OFFHAND_FLAG = 2;

	private List<ItemStack> gear = List.of();

	GhostBody(ServerLevel level, Replay replay) {
		super(EntityType.MANNEQUIN, level);
		MannequinInvoker access = (MannequinInvoker) (Mannequin) this;
		access.omen$setProfile(ResolvableProfile.createResolved(replay.profile()));
		access.omen$setHideDescription(true);
		this.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, replay.layers());
		this.setMainArm(replay.mainArm());
		this.setNoGravity(true);
		// Spectators see what is invisible as a faint figure.
		this.setInvisible(true);
		this.setGlowingTag(true);
		this.take(replay.frames().getFirst());
	}

	private void take(Frame frame) {
		this.setPos(frame.place());
		this.setYRot(frame.yaw());
		this.setXRot(frame.pitch());
		this.setYHeadRot(frame.yaw());
		this.setPose(frame.pose());
		this.setOnGround(frame.has(Frame.ON_GROUND));
		this.setSharedFlagOnFire(frame.has(Frame.ON_FIRE));
		this.setShiftKeyDown(frame.has(Frame.SNEAKING));
		this.setSharedFlag(SPRINTING_FLAG, frame.has(Frame.SPRINTING));
		this.setSharedFlag(SWIMMING_FLAG, frame.has(Frame.SWIMMING));
		this.setSharedFlag(GLIDING_FLAG, frame.has(Frame.GLIDING));
		this.setLivingEntityFlag(USING_FLAG, frame.has(Frame.USING));
		this.setLivingEntityFlag(OFFHAND_FLAG, frame.has(Frame.USING_OFFHAND));
	}

	/** Everything a game needs after it heard that the ghost exists. */
	List<Packet<?>> looks(Frame frame) {
		List<Packet<?>> packets = new ArrayList<>();
		List<SynchedEntityData.DataValue<?>> data = this.entityData.getNonDefaultValues();
		this.entityData.packDirty();

		if (data != null) {
			packets.add(new ClientboundSetEntityDataPacket(this.getId(), data));
		}

		this.gear = List.of();
		this.dress(frame, packets);
		return packets;
	}

	private void dress(Frame frame, List<Packet<?>> packets) {
		if (frame.gear() == this.gear) {
			return;
		}

		this.gear = frame.gear();
		List<Pair<EquipmentSlot, ItemStack>> items = new ArrayList<>();

		for (int i = 0; i < this.gear.size(); i++) {
			items.add(Pair.of(Frame.SLOTS.get(i), this.gear.get(i)));
		}

		if (!items.isEmpty()) {
			packets.add(new ClientboundSetEquipmentPacket(this.getId(), items));
		}
	}

	/** Goes on to the next moment. Gives what has to be sent, without the movement. */
	List<Packet<?>> play(Frame frame) {
		List<Packet<?>> packets = new ArrayList<>();
		this.take(frame);
		List<SynchedEntityData.DataValue<?>> data = this.entityData.packDirty();

		if (data != null) {
			packets.add(new ClientboundSetEntityDataPacket(this.getId(), data));
		}

		this.dress(frame, packets);

		if (frame.has(Frame.SWINGS) || frame.has(Frame.SWINGS_OFFHAND)) {
			packets.add(new ClientboundAnimatePacket(this, frame.has(Frame.SWINGS) ? ClientboundAnimatePacket.SWING_MAIN_HAND : ClientboundAnimatePacket.SWING_OFF_HAND));
		}

		if (frame.has(Frame.HURT)) {
			packets.add(new ClientboundDamageEventPacket(this, this.damageSources().generic()));
		}

		return packets;
	}

	/** Falls over. */
	Packet<?> death() {
		return new ClientboundEntityEventPacket(this, EntityEvent.DEATH);
	}
}
