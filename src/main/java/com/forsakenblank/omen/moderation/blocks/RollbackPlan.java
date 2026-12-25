package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.log.LogArea;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

/**
 * What a rollback would change.
 *
 * @param target  whose changes are undone
 * @param skipped how many places are left alone, because someone else changed them after it
 */
public record RollbackPlan(LifeEntry.Person target, LogArea area, BlockPos middle, int radius, long time, List<Block> blocks, List<Items> items, int skipped) {
	/** @param data what is stored in the block, or null */
	public record Block(BlockPos pos, BlockState goal, @Nullable CompoundTag data) {
	}

	/**
	 * @param item   one of them
	 * @param amount how many go back in, below 0 for what is taken out again
	 * @param slot   where they were
	 */
	public record Items(BlockPos pos, ItemStack item, int amount, int slot) {
	}

	/** How many items move, in and out together. */
	public int itemCount() {
		return this.items.stream().mapToInt(items -> Math.abs(items.amount)).sum();
	}

	public boolean isEmpty() {
		return this.blocks.isEmpty() && this.items.isEmpty();
	}
}
