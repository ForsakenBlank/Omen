package com.forsakenblank.omen.moderation.blocks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.DynamicOps;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

/** What a rollback really changed, in the order in which it happened. This is what is needed to undo it. */
record RollbackResult(List<Block> blocks, List<Items> items) {
	/**
	 * @param before how it was before the rollback, with what was stored in it
	 * @param set    what the rollback made of it
	 */
	record Block(BlockPos pos, BlockState before, @Nullable CompoundTag data, BlockState set) {
	}

	/** @param amount how many went in, below 0 for what was taken out */
	record Items(BlockPos pos, ItemStack item, int amount, int slot) {
	}

	RollbackResult() {
		this(new ArrayList<>(), new ArrayList<>());
	}

	private static int number(Map<BlockState, Integer> states, BlockState state) {
		Integer known = states.get(state);

		if (known == null) {
			known = states.size();
			states.put(state, known);
		}

		return known;
	}

	/** Nothing in here changes anymore, so it can be written on another thread. */
	CompoundTag write(DynamicOps<Tag> ops) {
		Map<BlockState, Integer> states = new LinkedHashMap<>();
		long[] places = new long[this.blocks.size()];
		int[] before = new int[places.length];
		int[] set = new int[places.length];
		ListTag data = new ListTag();

		for (int i = 0; i < places.length; i++) {
			Block block = this.blocks.get(i);
			places[i] = block.pos.asLong();
			before[i] = number(states, block.before);
			set[i] = number(states, block.set);

			if (block.data != null) {
				CompoundTag stored = new CompoundTag();
				stored.putInt("block", i);
				stored.put("data", block.data);
				data.add(stored);
			}
		}

		ListTag stateNames = new ListTag();
		states.keySet().forEach(state -> stateNames.add(StringTag.valueOf(BlockStateParser.serialize(state))));
		ListTag items = new ListTag();

		for (Items moved : this.items) {
			CompoundTag tag = new CompoundTag();
			tag.putLong("place", moved.pos.asLong());
			tag.put("item", ItemStack.CODEC.encodeStart(ops, moved.item).getOrThrow());
			tag.putInt("amount", moved.amount);
			tag.putInt("slot", moved.slot);
			items.add(tag);
		}

		CompoundTag tag = new CompoundTag();
		tag.put("states", stateNames);
		tag.putLongArray("places", places);
		tag.putIntArray("before", before);
		tag.putIntArray("set", set);
		tag.put("data", data);
		tag.put("items", items);
		return tag;
	}

	static RollbackResult read(CompoundTag tag, DynamicOps<Tag> ops) throws CommandSyntaxException {
		List<BlockState> states = new ArrayList<>();
		ListTag stateNames = tag.getListOrEmpty("states");

		for (int i = 0; i < stateNames.size(); i++) {
			states.add(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, stateNames.getStringOr(i, ""), false).blockState());
		}

		Map<Integer, CompoundTag> data = new LinkedHashMap<>();
		tag.getListOrEmpty("data").compoundStream().forEach(stored -> data.put(stored.getIntOr("block", -1), stored.getCompoundOrEmpty("data")));
		long[] places = tag.getLongArray("places").orElseThrow();
		int[] before = tag.getIntArray("before").orElseThrow();
		int[] set = tag.getIntArray("set").orElseThrow();
		RollbackResult result = new RollbackResult();

		for (int i = 0; i < places.length; i++) {
			result.blocks.add(new Block(BlockPos.of(places[i]), states.get(before[i]), data.get(i), states.get(set[i])));
		}

		tag.getListOrEmpty("items").compoundStream().forEach(moved -> result.items.add(new Items(
			BlockPos.of(moved.getLongOr("place", 0)),
			ItemStack.CODEC.parse(ops, moved.get("item")).getOrThrow(),
			moved.getIntOr("amount", 0),
			moved.getIntOr("slot", 0))));
		return result;
	}
}
