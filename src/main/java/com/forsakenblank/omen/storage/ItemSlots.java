package com.forsakenblank.omen.storage;

import com.forsakenblank.omen.Omen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/**
 * Items with their slots, saved the same way as Minecraft does. An item that cannot be read, for example because its mod is
 * missing, is kept as it is and written again, so that it comes back together with the mod.
 */
public final class ItemSlots {
	private ItemSlots() {
	}

	/**
	 * Fills an empty container.
	 *
	 * @param anywhere if an item whose slot is taken may go to another one
	 * @return what did not go in
	 */
	public static List<Tag> read(ListTag saved, SimpleContainer container, DynamicOps<Tag> ops, boolean anywhere) {
		List<Tag> kept = new ArrayList<>();

		for (Tag tag : saved) {
			Optional<ItemStackWithSlot> item = ItemStackWithSlot.CODEC.parse(ops, tag).result();
			int slot = item.isEmpty() ? -1 : item.get().slot();

			if (item.isPresent() && !isFree(container, slot)) {
				slot = anywhere ? firstFree(container) : -1;
			}

			if (slot < 0) {
				kept.add(tag);
			} else {
				// Not with setItem, because that cuts off stacks that are larger than normal.
				container.items.set(slot, item.get().stack());
			}
		}

		if (!kept.isEmpty()) {
			Omen.LOGGER.warn("{} saved items could not be read. They are kept in the file and tried again next time.", kept.size());
		}

		return kept;
	}

	private static boolean isFree(SimpleContainer container, int slot) {
		return slot >= 0 && slot < container.getContainerSize() && container.getItem(slot).isEmpty();
	}

	private static int firstFree(SimpleContainer container) {
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (container.getItem(slot).isEmpty()) {
				return slot;
			}
		}

		return -1;
	}

	/**
	 * @param slots only the first so many slots are written
	 * @param kept  what {@link #read} gave back
	 */
	public static ListTag write(SimpleContainer container, int slots, List<Tag> kept, DynamicOps<Tag> ops) {
		ListTag saved = new ListTag();

		for (int slot = 0; slot < slots; slot++) {
			ItemStack stack = container.getItem(slot);

			if (!stack.isEmpty()) {
				ItemStackWithSlot.CODEC.encodeStart(ops, new ItemStackWithSlot(slot, stack))
					.resultOrPartial(problem -> Omen.LOGGER.error("Could not completely save {}: {}", stack, problem))
					.ifPresent(saved::add);
			}
		}

		saved.addAll(kept);
		return saved;
	}
}
