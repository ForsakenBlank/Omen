package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.log.BlockEntry;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Entries of the block and chest logs in words. */
public final class BlockTexts {
	private BlockTexts() {
	}

	/** @param reveals if the reader may know who it was when that person was hidden or disguised */
	public static Component describe(BlockEntry entry, boolean reveals) {
		String who = nameOf(entry, reveals);
		return switch (entry) {
			case BlockEntry.Changed changed -> describe(who, changed);
			case BlockEntry.Moved moved -> {
				Component item = moved.item().getHoverName();
				yield moved.amount() > 0
					? Text.tr("blocklog.put", "%s put in %s %s", who, moved.amount(), item)
					: Text.tr("blocklog.took", "%s took %s %s", who, -moved.amount(), item);
			}
			case BlockEntry.RolledBack rolled -> rolled.items()
				? Text.tr("blocklog.rolled_items", "%s undid what %s took or put in here", who, rolled.of().name())
				: Text.tr("blocklog.rolled", "%s undid what %s changed here", who, rolled.of().name());
			case BlockEntry.Restored restored -> Text.tr("blocklog.restored", "%s took back the rollback of what %s did here", who, restored.of().name());
		};
	}

	/** The name that a reader gets to see. */
	public static String nameOf(BlockEntry entry, boolean reveals) {
		return entry.who().hidden() && !reveals ? entry.who().shown() : entry.who().name();
	}

	private static Component describe(String who, BlockEntry.Changed changed) {
		BlockState before = changed.before();
		BlockState after = changed.after();

		if (isGone(before, after)) {
			return changed.data() != null && (changed.data().contains("Items") || changed.data().contains("LootTable"))
				? Text.tr("blocklog.broke_full", "%s broke %s with what was in it", who, before.getBlock().getName())
				: Text.tr("blocklog.broke", "%s broke %s", who, before.getBlock().getName());
		}

		// A bucket was used on a block that can hold water.
		if (before.is(after.getBlock()) && before.getFluidState().isEmpty() != after.getFluidState().isEmpty()) {
			return after.getFluidState().isEmpty()
				? Text.tr("blocklog.drained", "%s took the water out of %s", who, after.getBlock().getName())
				: Text.tr("blocklog.watered", "%s put water in %s", who, after.getBlock().getName());
		}

		// Grass and water make room for whatever is placed there.
		return before.canBeReplaced() || before.is(after.getBlock())
			? Text.tr("blocklog.placed", "%s placed %s", who, after.getBlock().getName())
			: Text.tr("blocklog.replaced", "%s changed %s to %s", who, before.getBlock().getName(), after.getBlock().getName());
	}

	/** If nothing is there now, except for the water that was in the block. */
	private static boolean isGone(BlockState before, BlockState after) {
		return after.isAir() || after.getBlock() instanceof LiquidBlock && !before.getFluidState().isEmpty() && !before.is(after.getBlock());
	}

	public static Item icon(BlockEntry entry) {
		return switch (entry) {
			case BlockEntry.Changed changed -> {
				Item item = (isGone(changed.before(), changed.after()) ? changed.before() : changed.after()).getBlock().asItem();
				yield item == Items.AIR ? Items.BUCKET : item;
			}
			case BlockEntry.Moved moved -> moved.item().getItem();
			case BlockEntry.RolledBack rolled -> Items.CLOCK;
			case BlockEntry.Restored restored -> Items.CLOCK;
		};
	}
}
