package com.forsakenblank.omen.bot.brain;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.pathfinder.PathType;

/**
 * Minecraft only finds paths for mobs, and bots are players. So this mob stands where the bot is while a path is looked for.
 * It has the size of a player, and is never in the world.
 */
final class PathBody extends Mob {
	private boolean wet;
	private int drop;

	PathBody(ServerLevel level) {
		super(EntityType.ZOMBIE, level);
		this.refreshDimensions();
		// Never through what hurts. Water is slower, but fine.
		this.setPathfindingMalus(PathType.LAVA, -1);
		this.setPathfindingMalus(PathType.DAMAGE_FIRE, -1);
		this.setPathfindingMalus(PathType.DANGER_FIRE, 4);
		this.setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, 8);
		this.setPathfindingMalus(PathType.WATER, 1);
		this.setPathfindingMalus(PathType.WATER_BORDER, 0);
		this.setPathfindingMalus(PathType.UNPASSABLE_RAIL, 0);
	}

	/** @param drop how many blocks down it dares to jump */
	void stand(Entity body, int drop) {
		this.setPos(body.position());
		this.setOnGround(body.onGround());
		this.wet = body.isInWater();
		this.drop = drop;
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return EntityType.PLAYER.getDimensions();
	}

	@Override
	public boolean isInWater() {
		return this.wet;
	}

	@Override
	public int getMaxFallDistance() {
		return this.drop;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
