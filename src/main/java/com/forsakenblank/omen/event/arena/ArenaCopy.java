package com.forsakenblank.omen.event.arena;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

/**
 * Every block of an arena as it was when it was saved, with what was stored in them. Split into the same cubes of 16 blocks
 * that the world is made of, so that each part only needs one chunk.
 */
final class ArenaCopy {
	private static final int SIDE = 16;
	private static final String PARTS = "Parts";
	private static final String MOBS = "Mobs";
	private static final String MIN = "Min";
	private static final String MAX = "Max";
	private static final String PALETTE = "Palette";
	private static final String STATES = "States";
	private static final String DATA = "Data";
	private static final String PLACE = "Place";
	private static final String CONTENT = "Content";

	final List<Part> parts = new ArrayList<>();
	/** Mobs that were in there and belong to it. */
	final Set<UUID> mobs = new HashSet<>();

	/** One cube of it, or less at the edges. */
	static final class Part {
		final BlockPos min;
		final BlockPos max;
		private final List<BlockState> palette = new ArrayList<>();
		private final Map<BlockState, Integer> numbers = new HashMap<>();
		/** For every block its place in the palette. There are at most 4096 of each, which fits. */
		private final short[] states;
		/** What is stored in blocks, by their place in this part. */
		private final Map<Integer, CompoundTag> data = new HashMap<>();

		private Part(BlockPos min, BlockPos max) {
			this.min = min;
			this.max = max;
			this.states = new short[(int) Arena.volume(min, max)];
		}

		int size() {
			return this.states.length;
		}

		BlockPos pos(int index) {
			int width = this.max.getX() - this.min.getX() + 1;
			int depth = this.max.getZ() - this.min.getZ() + 1;
			return new BlockPos(this.min.getX() + index % width, this.min.getY() + index / (width * depth), this.min.getZ() + index / width % depth);
		}

		void set(int index, BlockState state, @Nullable CompoundTag content) {
			Integer number = this.numbers.get(state);

			if (number == null) {
				number = this.palette.size();
				this.palette.add(state);
				this.numbers.put(state, number);
			}

			this.states[index] = (short) (int) number;

			if (content == null) {
				this.data.remove(index);
			} else {
				this.data.put(index, content);
			}
		}

		BlockState state(int index) {
			return this.palette.get(this.states[index]);
		}

		@Nullable CompoundTag data(int index) {
			return this.data.get(index);
		}
	}

	/** Cuts an area into parts that are still empty. */
	static ArenaCopy empty(BlockPos min, BlockPos max) {
		ArenaCopy copy = new ArenaCopy();

		// All parts of a chunk come after each other, so that few chunks are needed at the same time.
		for (int x = min.getX(); x <= max.getX(); x = next(x)) {
			for (int z = min.getZ(); z <= max.getZ(); z = next(z)) {
				for (int y = min.getY(); y <= max.getY(); y = next(y)) {
					copy.parts.add(new Part(new BlockPos(x, y, z),
						new BlockPos(Math.min(max.getX(), next(x) - 1), Math.min(max.getY(), next(y) - 1), Math.min(max.getZ(), next(z) - 1))));
				}
			}
		}

		return copy;
	}

	/** Where the next cube begins. */
	private static int next(int coordinate) {
		return Math.floorDiv(coordinate, SIDE) * SIDE + SIDE;
	}

	CompoundTag write() {
		ListTag partTags = new ListTag();

		for (Part part : this.parts) {
			CompoundTag tag = new CompoundTag();
			tag.putIntArray(MIN, corner(part.min));
			tag.putIntArray(MAX, corner(part.max));
			ListTag palette = new ListTag();
			part.palette.forEach(state -> palette.add(NbtUtils.writeBlockState(state)));
			tag.put(PALETTE, palette);

			// Most parts are only air.
			if (part.palette.size() > 1) {
				int[] states = new int[part.states.length];

				for (int i = 0; i < states.length; i++) {
					states[i] = part.states[i];
				}

				tag.putIntArray(STATES, states);
			}

			ListTag contents = new ListTag();
			part.data.forEach((index, content) -> {
				CompoundTag entry = new CompoundTag();
				entry.putInt(PLACE, index);
				entry.put(CONTENT, content);
				contents.add(entry);
			});
			tag.put(DATA, contents);
			partTags.add(tag);
		}

		CompoundTag all = new CompoundTag();
		all.put(PARTS, partTags);
		ListTag mobTags = new ListTag();
		this.mobs.forEach(mob -> mobTags.add(new IntArrayTag(UUIDUtil.uuidToIntArray(mob))));
		all.put(MOBS, mobTags);
		return all;
	}

	static ArenaCopy read(CompoundTag all) throws IOException {
		ArenaCopy copy = new ArenaCopy();

		for (Tag partTag : all.getListOrEmpty(PARTS)) {
			CompoundTag tag = partTag.asCompound().orElseThrow(() -> new IOException("A part of the arena is something else"));
			Part part = new Part(corner(tag, MIN), corner(tag, MAX));

			for (Tag state : tag.getListOrEmpty(PALETTE)) {
				part.palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, state.asCompound().orElseThrow(() -> new IOException("A block of the arena is something else"))));
			}

			int[] states = tag.getIntArray(STATES).orElse(new int[part.states.length]);

			if (states.length != part.states.length) {
				throw new IOException("A part of the arena has the wrong size");
			}

			for (int i = 0; i < states.length; i++) {
				if (states[i] < 0 || states[i] >= part.palette.size()) {
					throw new IOException("A block of the arena is not in the list");
				}

				part.states[i] = (short) states[i];
			}

			for (Tag entry : tag.getListOrEmpty(DATA)) {
				CompoundTag content = entry.asCompound().orElseThrow(() -> new IOException("What is in a block is something else"));
				part.data.put(content.getIntOr(PLACE, 0), content.getCompoundOrEmpty(CONTENT));
			}

			copy.parts.add(part);
		}

		for (Tag mob : all.getListOrEmpty(MOBS)) {
			mob.asIntArray().filter(ids -> ids.length == 4).ifPresent(ids -> copy.mobs.add(UUIDUtil.uuidFromIntArray(ids)));
		}

		return copy;
	}

	private static int[] corner(BlockPos pos) {
		return new int[] {pos.getX(), pos.getY(), pos.getZ()};
	}

	private static BlockPos corner(CompoundTag tag, String key) throws IOException {
		int[] corner = tag.getIntArray(key).filter(found -> found.length == 3).orElseThrow(() -> new IOException("A part of the arena has no place"));
		return new BlockPos(corner[0], corner[1], corner[2]);
	}
}
