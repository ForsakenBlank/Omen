package com.forsakenblank.omen.features.replay;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.spectate.Scene;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Plays a replay for one viewer. The ghost and the camera behind it only exist in the viewer's game. Both are sent by hand,
 * so nobody else ever hears of them.
 */
final class ReplayScene implements Scene {
	private static final int TICKS_PER_SECOND = 20;
	/** The chunk is there, but the game still has to build it. */
	private static final int LEAD_IN = 30;
	private static final int LONGEST_WAIT = 200;
	/** How long the ghost lies there at the end. */
	private static final int LEAD_OUT = 50;
	private static final int TEXT_EVERY = 10;
	private static final double DISTANCE = 4.5;
	/** What the camera looks at, above the feet. */
	private static final double MIDDLE = 1.3;
	private static final float LOOKS_DOWN = 18;
	/** How much of the way to behind the ghost the camera turns every tick. */
	private static final float TURN = 0.08F;
	private static final double WALL = 0.25;
	private static final int SMOOTH = 3;

	private final Replay replay;
	private final ServerLevel level;
	private final GhostBody ghost;
	private final Display.ItemDisplay camera;
	private float cameraYaw;
	private boolean shown;
	private int waited;
	private int lead;
	private int now;

	ReplayScene(ServerLevel level, Replay replay) {
		this.level = level;
		this.replay = replay;
		this.ghost = new GhostBody(level, replay);
		// Holds no item, so there is nothing to see.
		this.camera = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		this.camera.setPosRotInterpolationDuration(SMOOTH);
		this.cameraYaw = replay.frames().getFirst().yaw();
		this.moveCamera();
	}

	private void moveCamera() {
		Vec3 middle = this.ghost.position().add(0, MIDDLE, 0);
		Vec3 back = Vec3.directionFromRotation(LOOKS_DOWN, this.cameraYaw).scale(-DISTANCE);
		BlockHitResult wall = this.level.clip(new ClipContext(middle, middle.add(back), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, this.ghost));
		double distance = wall.getType() == HitResult.Type.MISS ? DISTANCE : Math.max(0, wall.getLocation().distanceTo(middle) - WALL);
		this.camera.setPos(middle.add(back.scale(distance / DISTANCE)));
		this.camera.setYRot(this.cameraYaw);
		this.camera.setXRot(LOOKS_DOWN);
	}

	@Override
	public void begin(ServerPlayer viewer) {
		viewer.setCamera(this.camera);
	}

	@Override
	public @Nullable Component tick(ServerPlayer viewer) {
		if (viewer.getCamera() != this.camera || viewer.level() != this.level) {
			viewer.setCamera(viewer);
			viewer.setCamera(this.camera);
			this.shown = false;
		}

		if (!this.shown) {
			this.waited++;

			if (this.isReady(viewer) || this.waited >= LONGEST_WAIT) {
				this.show(viewer);
			}

			return null;
		}

		List<Frame> frames = this.replay.frames();

		if (this.lead < LEAD_IN) {
			this.lead++;
		} else if (this.now < frames.size()) {
			this.play(viewer, frames.get(this.now));
			this.now++;
		} else if (this.now == frames.size()) {
			viewer.connection.send(this.ghost.death());
			this.now++;
		} else if (this.now++ > frames.size() + LEAD_OUT) {
			return Text.tr("replay.over", "That was the end of the replay.");
		}

		this.tell(viewer);
		return null;
	}

	/** If the viewer's game has the place where it happens. */
	private boolean isReady(ServerPlayer viewer) {
		ChunkPos chunk = this.ghost.chunkPosition();
		return viewer.connection.hasClientLoaded() && this.level.getChunkSource().chunkMap.isChunkTracked(viewer, chunk.x, chunk.z);
	}

	private void show(ServerPlayer viewer) {
		this.shown = true;
		this.add(viewer, this.ghost);
		this.ghost.looks(this.replay.frames().get(Math.min(this.now, this.replay.frames().size() - 1))).forEach(viewer.connection::send);
		this.add(viewer, this.camera);
		List<SynchedEntityData.DataValue<?>> data = this.camera.getEntityData().getNonDefaultValues();

		if (data != null) {
			viewer.connection.send(new ClientboundSetEntityDataPacket(this.camera.getId(), data));
		}

		viewer.connection.send(new ClientboundSetCameraPacket(this.camera));
	}

	private void add(ServerPlayer viewer, Entity entity) {
		viewer.connection.send(new ClientboundAddEntityPacket(entity.getId(), entity.getUUID(), entity.getX(), entity.getY(), entity.getZ(),
			entity.getXRot(), entity.getYRot(), entity.getType(), 0, Vec3.ZERO, entity.getYHeadRot()));
	}

	private void play(ServerPlayer viewer, Frame frame) {
		List<Packet<?>> packets = this.ghost.play(frame);
		this.cameraYaw = Mth.rotLerp(TURN, this.cameraYaw, frame.yaw());
		this.moveCamera();
		viewer.connection.send(ClientboundEntityPositionSyncPacket.of(this.ghost));
		viewer.connection.send(new ClientboundRotateHeadPacket(this.ghost, Mth.packDegrees(this.ghost.getYHeadRot())));
		viewer.connection.send(ClientboundEntityPositionSyncPacket.of(this.camera));
		packets.forEach(viewer.connection::send);
	}

	private void tell(ServerPlayer viewer) {
		int left = this.replay.frames().size() - this.now;

		if (left > 0 && left % TEXT_EVERY == 0) {
			viewer.displayClientMessage(Text.tr("replay.time_left", "%s, %s seconds before the death. Sneak to stop.", this.replay.name(),
				Math.ceilDiv(left, TICKS_PER_SECOND)), true);
		}
	}

	@Override
	public void end(ServerPlayer viewer) {
		viewer.connection.send(new ClientboundRemoveEntitiesPacket(this.ghost.getId(), this.camera.getId()));
	}
}
