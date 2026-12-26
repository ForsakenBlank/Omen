package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.event.arena.ArenaRules;
import com.forsakenblank.omen.features.bubble.BubbleRules;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lightning of a super weapon. For every player's game it is a normal bolt. The server works out who is hurt by itself, because
 * a normal one asks no rules, belongs to nobody, and turns mobs into others.
 */
final class StrikeBolt extends LightningBolt implements Explosive {
	/** The games of players show it for as long as they want. */
	private static final int STAYS = 10;
	/** How far around it someone is hurt, the same as in Minecraft. */
	private static final double WIDE = 3;
	private static final double HIGH = 9;
	private static final int FIRES = 4;
	private static final int BURNS = 5;

	private final Strike strike;
	private final float damage;
	private final boolean fire;
	private int age;

	/** @param damage in half hearts */
	StrikeBolt(Strike strike, Vec3 place, float damage, boolean fire) {
		super(EntityType.LIGHTNING_BOLT, strike.level());
		this.strike = strike;
		this.damage = damage;
		this.fire = fire;
		this.setPos(place);
		this.setVisualOnly(true);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public void tick() {
		if (this.age++ == 0 && this.level() instanceof ServerLevel level) {
			this.hit(level);

			if (this.fire && !BubbleRules.isInside(this)) {
				this.strike.asShooter(() -> this.light(level));
			}
		}

		if (this.age > STAYS) {
			this.discard();
		}
	}

	private void hit(ServerLevel level) {
		AABB around = new AABB(this.getX() - WIDE, this.getY() - WIDE, this.getZ() - WIDE, this.getX() + WIDE, this.getY() + HIGH, this.getZ() + WIDE);
		DamageSource source = new DamageSource(level.damageSources().lightningBolt().typeHolder(), this, this.strike.shooter());

		for (Entity victim : level.getEntities(this, around, entity -> entity.isAlive() && this.strike.mayHurt(entity))) {
			if (BubbleRules.stopsLightning(this, victim)) {
				continue;
			}

			boolean hurt = this.damage > 0 && victim.hurtServer(level, source, this.damage);

			if (hurt && this.fire) {
				victim.igniteForSeconds(BURNS);
			}
		}
	}

	private void light(ServerLevel level) {
		if (!level.canSpreadFireAround(this.blockPosition())) {
			return;
		}

		List<BlockPos> places = new ArrayList<>(List.of(this.blockPosition()));

		for (int i = 0; i < FIRES; i++) {
			places.add(this.blockPosition().offset(this.random.nextInt(3) - 1, this.random.nextInt(3) - 1, this.random.nextInt(3) - 1));
		}

		for (BlockPos pos : ArenaRules.spare(level, places, this.strike.shooter())) {
			if (level.getBlockState(pos).isAir() && this.strike.omen().weapons.mayChange(level, pos) && BaseFireBlock.getState(level, pos).canSurvive(level, pos)) {
				level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
			}
		}
	}
}
