package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.area.Forceful;
import com.forsakenblank.omen.event.arena.ArenaRules;
import com.forsakenblank.omen.features.bubble.ShieldedExplosion;
import com.forsakenblank.omen.mixin.weapon.ServerExplosionInvoker;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * An explosion of a super weapon. Finds the blocks and the damage like Minecraft, asks all rules before anything is broken or
 * hurt, and breaks blocks much quicker: hundreds of these can go off within seconds.
 */
final class StrikeExplosion extends ServerExplosion implements Forceful {
	/** Without telling the blocks next to it. Most of those are broken too, and the ones around the hole are told once at the end. */
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
	private static final int AROUND = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	/** What blue wither skulls count hard blocks as. */
	private static final float SOFTENED = 0.8F;
	/** A shaft stops at obsidian and everything that is harder. */
	private static final float MOST_DIGGABLE = 1000;

	private final Strike strike;
	private final Blast blast;
	private final @Nullable Dig dig;
	private int broken;

	StrikeExplosion(Strike strike, Entity source, Vec3 center, Blast blast, @Nullable Dig dig) {
		super(strike.level(), source, strike.level().damageSources().explosion(source, strike.shooter()), new Calculator(strike, blast), center, blast.power(), blast.fire(),
			strike.rules().breaksBlocks() ? BlockInteraction.DESTROY : BlockInteraction.KEEP);
		this.strike = strike;
		this.blast = blast;
		this.dig = dig;
	}

	/** Also right when they are in another dimension or have a new body. */
	@Override
	public @Nullable LivingEntity getIndirectSourceEntity() {
		return this.strike.shooter();
	}

	@Override
	public double force() {
		return this.blast.damage();
	}

	void run() {
		ServerExplosionInvoker minecraft = (ServerExplosionInvoker) (Object) this;
		boolean breaks = this.strike.rules().breaksBlocks();
		List<BlockPos> blocks = new ArrayList<>();

		// The most work by far, so not when nothing comes of it.
		if (breaks || this.blast.fire()) {
			blocks.addAll(minecraft.omen$calculateExplodedPositions());
		}

		if (breaks && this.dig != null) {
			blocks.addAll(ArenaRules.spare(this.level(), this.shaft(this.dig), this.getIndirectSourceEntity()));
		}

		blocks.removeIf(pos -> !this.strike.omen().weapons.mayChange(this.level(), pos));
		// Before the blocks are gone, because they protect whoever stands behind them.
		minecraft.omen$hurtEntities();

		if (breaks) {
			this.breakAll(blocks);
		}

		if (this.blast.fire()) {
			minecraft.omen$createFire(blocks);
		}

		((ShieldedExplosion) (Object) this).omen$payShields();
	}

	private List<BlockPos> shaft(Dig dig) {
		List<BlockPos> blocks = new ArrayList<>();
		int top = Mth.floor(this.center().y) + 1;

		for (int x = dig.x(); x < dig.x() + dig.width(); x++) {
			for (int z = dig.z(); z < dig.z() + dig.width(); z++) {
				for (int y = top; y >= dig.toY(); y--) {
					BlockPos pos = new BlockPos(x, y, z);

					// What is under a bubble holds it up.
					if (((ShieldedExplosion) (Object) this).omen$isShielded(pos)) {
						break;
					}

					BlockState state = this.level().getBlockState(pos);

					if (state.isAir() || state.getBlock() instanceof LiquidBlock) {
						continue;
					}

					if (state.getDestroySpeed(this.level(), pos) < 0 || state.getBlock().getExplosionResistance() > MOST_DIGGABLE) {
						break;
					}

					blocks.add(pos);
				}
			}
		}

		return blocks;
	}

	private void breakAll(List<BlockPos> blocks) {
		ServerLevel level = this.level();
		boolean drops = this.strike.rules().drops();
		int flags = drops ? QUIETLY : QUIETLY | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
		LongSet broken = new LongOpenHashSet(blocks.size());

		for (BlockPos pos : blocks) {
			BlockState state = level.getBlockState(pos);

			if (state.isAir()) {
				continue;
			}

			if (drops) {
				this.collect(pos, state);
			}

			level.setBlock(pos, AIR, flags);
			broken.add(pos.asLong());
		}

		this.broken = broken.size();
		BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();

		for (BlockPos pos : blocks) {
			if (!broken.contains(pos.asLong())) {
				continue;
			}

			for (Direction direction : Direction.values()) {
				next.setWithOffset(pos, direction);

				// Sand has to fall, water has to flow and torches have to go.
				if (!broken.contains(next.asLong()) && !level.getBlockState(next).isAir()) {
					BlockPos neighbour = next.immutable();
					level.neighborShapeChanged(direction.getOpposite(), neighbour, pos, AIR, AROUND, Block.UPDATE_LIMIT);
					level.neighborChanged(neighbour, Blocks.AIR, null);
				}
			}
		}
	}

	/** Remembers what a block drops, and what is in it. */
	private void collect(BlockPos pos, BlockState state) {
		ServerLevel level = this.level();
		BlockEntity block = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;

		if (state.getBlock().dropFromExplosion(this)) {
			LootParams.Builder loot = new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
				.withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
				.withOptionalParameter(LootContextParams.BLOCK_ENTITY, block)
				.withOptionalParameter(LootContextParams.THIS_ENTITY, this.getDirectSourceEntity());
			state.getDrops(loot).forEach(stack -> this.strike.loot().add(stack, false));
		}

		// A shulker box drops with everything in it.
		if (block instanceof Container container && !(block instanceof ShulkerBoxBlockEntity)) {
			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				this.strike.loot().add(container.removeItemNoUpdate(slot), true);
			}
		}
	}

	/** How many blocks it broke. */
	int broken() {
		return this.broken;
	}

	/** How far someone is pushed by it, when they are. */
	Optional<Vec3> push(Player player) {
		return Optional.ofNullable(this.getHitPlayers().get(player)).filter(push -> push.lengthSqr() > 0);
	}

	private static final class Calculator extends ExplosionDamageCalculator {
		private final Strike strike;
		private final Blast blast;

		private Calculator(Strike strike, Blast blast) {
			this.strike = strike;
			this.blast = blast;
		}

		@Override
		public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, FluidState fluid) {
			Optional<Float> normal = super.getBlockExplosionResistance(explosion, level, pos, state, fluid);
			return this.blast.breaksHard() && normal.isPresent() && normal.get() > SOFTENED && WitherBoss.canDestroy(state) ? Optional.of(SOFTENED) : normal;
		}

		@Override
		public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
			return this.blast.damage() > 0 && this.strike.mayHurt(entity);
		}

		@Override
		public float getKnockbackMultiplier(Entity entity) {
			return this.strike.mayHurt(entity) ? 1 : 0;
		}

		@Override
		public float getEntityDamageAmount(Explosion explosion, Entity entity, float seen) {
			return super.getEntityDamageAmount(explosion, entity, seen) * this.blast.damage();
		}
	}
}
