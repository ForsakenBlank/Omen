package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.weapon.Explosive;

import java.util.function.Consumer;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** An ender pearl that falls from the sky with a null member in it. It belongs to nobody, so it teleports nobody, and it hits nobody on the way. */
final class NullPearl extends ThrownEnderpearl implements Explosive {
	private final long until;
	private final Consumer<Vec3> landed;

	/** @param until the tick in which it should have landed */
	NullPearl(ServerLevel level, Vec3 place, long until, Consumer<Vec3> landed) {
		super(EntityType.ENDER_PEARL, level);
		this.until = until;
		this.landed = landed;
		this.setPos(place);
	}

	long until() {
		return this.until;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return false;
	}

	@Override
	protected void onHit(HitResult result) {
		// The game of everyone who sees it shows the particles by itself.
		this.discard();
		this.landed.accept(result.getLocation());
	}

	/** Portals would take it somewhere else. */
	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}
}
