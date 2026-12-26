package com.forsakenblank.omen.area;

import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.movement.MovementService;

import java.util.List;
import java.util.UUID;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * A round area in a world that an ability made, such as smoke or a bubble. It belongs to a player, and has the level and the
 * settings that the ability was used with. {@link Areas} keeps all of them and knows what is where.
 */
public abstract class Area {
	/** Why an area is not there anymore. */
	public enum End {
		TIME,
		/** Its owner made a new one, and cannot have more. */
		REPLACED,
		/** Its owner or an admin took it back. */
		TAKEN,
		/** Its owner may not use the ability anymore, or it does not work at this place now. */
		LOST,
		/** What it was attached to is gone, or it had an error. */
		BROKEN,
		/** It did what it was there for. */
		USED_UP
	}

	protected final OmenServer omen;
	private final Activation activation;
	private final UUID owner;
	private final double radius;
	private final long startedAt;
	/** 0 when the ability it belongs to ends it. */
	private final long endsAt;
	private ServerLevel level;
	private Vec3 centre;
	private boolean over;

	/** @param time how long it stays in milliseconds, or 0 when the ability that it belongs to ends it */
	protected Area(Activation activation, ServerLevel level, Vec3 centre, double radius, long time) {
		this.omen = activation.omen();
		this.activation = activation;
		this.owner = activation.player().getUUID();
		this.level = level;
		this.centre = centre;
		this.radius = radius;
		this.startedAt = this.omen.scheduler.now();
		this.endsAt = time == 0 ? 0 : this.startedAt + MovementService.ticks(time);
	}

	// About it

	public final Activation activation() {
		return this.activation;
	}

	public final int abilityLevel() {
		return this.activation.level();
	}

	public final UUID ownerId() {
		return this.owner;
	}

	/** Null while they are offline. The one in {@link #activation} can be an old body. */
	public final @Nullable ServerPlayer owner() {
		return this.omen.server.getPlayerList().getPlayer(this.owner);
	}

	public final ServerLevel level() {
		return this.level;
	}

	public final Vec3 centre() {
		return this.centre;
	}

	public final double radius() {
		return this.radius;
	}

	final long startedAt() {
		return this.startedAt;
	}

	/** If it has a time of its own. Then it also stays when its owner dies or leaves. */
	final boolean standsAlone() {
		return this.endsAt != 0;
	}

	final boolean isDue(long now) {
		return this.standsAlone() && now >= this.endsAt;
	}

	/** Ticks until its own time is over. */
	protected final long ticksLeft() {
		return Math.max(0, this.endsAt - this.omen.scheduler.now());
	}

	public final boolean isOver() {
		return this.over;
	}

	final void setOver() {
		this.over = true;
	}

	/** Only {@link Areas#move} calls this, because it has to know. */
	final void place(ServerLevel level, Vec3 centre) {
		this.level = level;
		this.centre = centre;
	}

	// Where it is

	public final boolean contains(Vec3 place) {
		return this.centre.distanceToSqr(place) <= this.radius * this.radius;
	}

	/** If the middle of someone or something in the same world is inside. */
	public final boolean contains(Entity entity) {
		return this.contains(middle(entity));
	}

	/** If nothing of a box sticks out. */
	public final boolean covers(AABB box) {
		double x = Math.max(Math.abs(box.minX - this.centre.x), Math.abs(box.maxX - this.centre.x));
		double y = Math.max(Math.abs(box.minY - this.centre.y), Math.abs(box.maxY - this.centre.y));
		double z = Math.max(Math.abs(box.minZ - this.centre.z), Math.abs(box.maxZ - this.centre.z));
		return x * x + y * y + z * z <= this.radius * this.radius;
	}

	/** What counts as the place of someone. Their feet can be in the ground, and their head can stick out. */
	public static Vec3 middle(Entity entity) {
		return entity.getBoundingBox().getCenter();
	}

	public final AABB box() {
		return AABB.ofSize(this.centre, this.radius * 2, this.radius * 2, this.radius * 2);
	}

	// Who it is about

	/** If this is the owner, or someone in their team. */
	public final boolean isOwn(UUID player) {
		return this.owner.equals(player) || this.omen.teams.areTogether(this.owner, player);
	}

	/** Like {@link #isOwn}, also for the pets, decoys and null members of all of them. */
	public final boolean isFriend(LivingEntity other) {
		if (this.omen.decoys.isOf(other, this.owner)) {
			return true;
		}

		ServerPlayer behind = Attacks.playerBehind(other);
		return behind != null && this.isOwn(this.omen.army.behind(behind).getUUID());
	}

	/** If the rules let the owner hurt someone, also while the owner is offline. */
	protected final boolean mayHurt(LivingEntity victim) {
		ServerPlayer owner = this.owner();

		if (owner != null) {
			return Attacks.allows(owner, victim);
		}

		return !(victim instanceof ServerPlayer) || !this.omen.grace.isOn() && !this.omen.arenas.isPeaceful(this.level, victim.position());
	}

	// What it does

	/** Every tick, also while nobody is near. */
	protected void tick(long age) {
	}

	/** It is gone already. */
	protected void ended(End reason) {
	}

	/** Shows many particles at once to everyone near. */
	protected final void show(List<Packet<? super ClientGamePacketListener>> particles, double range) {
		if (particles.isEmpty()) {
			return;
		}

		for (ServerPlayer player : this.level.players()) {
			if (player.position().closerThan(this.centre, range + this.radius)) {
				show(player, particles);
			}
		}
	}

	protected static void show(ServerPlayer player, List<Packet<? super ClientGamePacketListener>> particles) {
		player.connection.send(new ClientboundBundlePacket(particles));
	}
}
