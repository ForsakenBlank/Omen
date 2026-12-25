package com.forsakenblank.omen.event.arena;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.storage.BlockData;

import java.util.List;
import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

import org.jspecify.annotations.Nullable;

/** Saves or resets an arena, a bit in every tick. Runs from a tick and never while a player does something, so nothing of it is in the block log. */
final class ArenaJob {
	/** Without telling the blocks next to it. Everything around fits already, because all of it comes back exactly as it was. */
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	/** The rest waits for the next tick when it takes longer than this, in nanoseconds. */
	private static final long LONGEST = 8_000_000;
	/** A chunk that is not there after this many ticks is left out. */
	private static final int LONGEST_WAIT = 20 * 30;
	/** Water that flowed meanwhile and what fell down is found by looking again. */
	private static final int MOST_ROUNDS = 3;

	final Arena arena;
	final Actor actor;
	final ArenaCopy copy;
	final boolean resets;
	private final ServerLevel level;
	private int part;
	private int index;
	private int round = 1;
	private int waited;
	private int changedNow;
	private int changedThisRound;
	/** How many blocks were different. */
	int changed;
	/** How many things that lay around or walked around were taken away. */
	int cleared;
	/** How many parts could not be loaded. */
	int missed;

	private ArenaJob(Arena arena, Actor actor, ServerLevel level, ArenaCopy copy, boolean resets) {
		this.arena = arena;
		this.actor = actor;
		this.level = level;
		this.copy = copy;
		this.resets = resets;
	}

	static ArenaJob save(Arena arena, Actor actor, ServerLevel level) {
		return new ArenaJob(arena, actor, level, ArenaCopy.empty(arena.min(), arena.max()), false);
	}

	static ArenaJob reset(Arena arena, Actor actor, ServerLevel level, ArenaCopy copy) {
		return new ArenaJob(arena, actor, level, copy, true);
	}

	/** In percent. Looking again is quick, so it does not count. */
	int progress() {
		return this.round > 1 || this.copy.parts.isEmpty() ? 100 : (int) (100L * this.part / this.copy.parts.size());
	}

	/**
	 * Gives true when everything is done.
	 *
	 * @param most how many blocks may change
	 */
	boolean tick(int most) {
		long end = System.nanoTime() + LONGEST;
		this.changedNow = 0;

		while (this.part < this.copy.parts.size()) {
			ArenaCopy.Part now = this.copy.parts.get(this.part);
			LevelChunk chunk = this.chunk(now.min);

			if (chunk == null) {
				if (++this.waited < LONGEST_WAIT) {
					return false;
				}

				this.missed += this.round == 1 ? 1 : 0;
				this.nextPart();
				continue;
			}

			this.waited = 0;

			if (this.index == 0) {
				this.entities(now);
			}

			while (this.index < now.size()) {
				if (this.changedNow >= most || (this.index & 255) == 0 && System.nanoTime() >= end) {
					// At least a bit of every part, so that it always goes on.
					if (this.index > 0 || this.changedNow > 0) {
						return false;
					}
				}

				try {
					if (this.resets) {
						this.reset(chunk, now, this.index);
					} else {
						this.save(chunk, now, this.index);
					}
				} catch (RuntimeException e) {
					Omen.LOGGER.error("The arena {} has a problem at {}", this.arena.id(), now.pos(this.index).toShortString(), e);
				}

				this.index++;
			}

			this.nextPart();

			if (System.nanoTime() >= end) {
				break;
			}
		}

		if (this.part < this.copy.parts.size()) {
			return false;
		}

		if (!this.resets || this.changedThisRound == 0 || this.round >= MOST_ROUNDS) {
			return true;
		}

		this.round++;
		this.part = 0;
		this.changedThisRound = 0;
		return false;
	}

	private void nextPart() {
		this.part++;
		this.index = 0;
		this.waited = 0;
	}

	/** Asks for the chunk and what is in it without waiting for it. Null while it is not there. */
	private @Nullable LevelChunk chunk(BlockPos pos) {
		ChunkPos place = new ChunkPos(pos);
		LevelChunk chunk = this.level.getChunkSource().getChunkNow(place.x, place.z);

		// Keeps it loaded until all of its parts are done.
		if (chunk == null || !this.level.areEntitiesLoaded(place.toLong())) {
			this.level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SPAWN, place, 0);
			return null;
		}

		return chunk;
	}

	private void save(LevelChunk chunk, ArenaCopy.Part now, int index) {
		BlockPos pos = now.pos(index);
		BlockState state = chunk.getBlockState(pos);
		BlockEntity block = state.hasBlockEntity() ? chunk.getBlockEntity(pos) : null;
		now.set(index, state, block == null ? null : BlockData.of(block));
	}

	private void reset(LevelChunk chunk, ArenaCopy.Part now, int index) {
		BlockPos pos = now.pos(index);
		BlockState goal = now.state(index);
		BlockState state = chunk.getBlockState(pos);
		CompoundTag data = now.data(index);
		boolean different = state != goal;

		if (different) {
			// What is in it goes away with it, and does not drop.
			this.level.setBlock(pos, goal, QUIETLY);
		}

		if (goal.hasBlockEntity()) {
			BlockEntity block = chunk.getBlockEntity(pos);
			CompoundTag stored = block == null ? null : BlockData.of(block);

			if (block != null && !Objects.equals(stored, data)) {
				BlockData.put(this.level, pos, data == null ? new CompoundTag() : data);
				different = true;
			}
		}

		if (different) {
			this.changedNow++;
			this.changedThisRound++;

			if (this.round == 1) {
				this.changed++;
			}
		}
	}

	private void entities(ArenaCopy.Part now) {
		AABB area = AABB.encapsulatingFullBlocks(now.min, now.max);

		if (!this.resets) {
			this.level.getEntitiesOfClass(Mob.class, area).forEach(mob -> this.copy.mobs.add(mob.getUUID()));
			return;
		}

		for (Entity entity : List.copyOf(this.level.getEntitiesOfClass(Entity.class, area, this::isLeftOver))) {
			entity.discard();
			this.cleared++;
		}
	}

	/** What does not belong to the arena. Pets and mobs with a name are somebody's, so they stay. */
	private boolean isLeftOver(Entity entity) {
		return switch (entity) {
			case ItemEntity item -> true;
			case ExperienceOrb orb -> true;
			case Projectile projectile -> true;
			case PrimedTnt tnt -> true;
			case FallingBlockEntity block -> true;
			case AreaEffectCloud cloud -> true;
			case Mob mob -> !this.copy.mobs.contains(mob.getUUID()) && !mob.hasCustomName()
				&& !(mob instanceof OwnableEntity pet && pet.getOwnerReference() != null);
			default -> false;
		};
	}
}
