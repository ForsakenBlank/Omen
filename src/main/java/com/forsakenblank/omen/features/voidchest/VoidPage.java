package com.forsakenblank.omen.features.voidchest;

import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.rules.tracking.TrackedPlace;
import com.forsakenblank.omen.storage.ItemSlots;

import java.util.List;
import java.util.UUID;

import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** One loaded page. There is never more than one object for the same page, however many use it at the same time. */
public final class VoidPage extends SimpleContainer {
	static final int SLOTS = 54;
	private static final String ITEMS = "Items";

	private final UUID owner;
	private final int number;
	private final List<Tag> unreadable;
	/** The name of the file it was in, when that could not be read. Told to the player once. */
	@Nullable String broken;
	/** If something changed that is not on its way to the file yet. */
	boolean dirty;

	VoidPage(UUID owner, int number, @Nullable CompoundTag content, @Nullable String broken, DynamicOps<Tag> ops) {
		super(SLOTS);
		this.owner = owner;
		this.number = number;
		this.broken = broken;
		this.unreadable = content == null ? List.of() : ItemSlots.read(content.getListOrEmpty(ITEMS), this, ops, true);
	}

	int number() {
		return this.number;
	}

	@Override
	public void setChanged() {
		super.setChanged();
		this.dirty = true;
		this.tellTrackers();
	}

	/** Someone can have put a mace or super weapon in it, or taken one out. */
	void tellTrackers() {
		ItemTracker.containerChanged(this, TrackedPlace.ofPlayer(TrackedPlace.Kind.VOID_CHEST, this.owner, this.number));
	}

	/** A copy of everything in it, ready for another thread. */
	CompoundTag write(DynamicOps<Tag> ops) {
		CompoundTag content = new CompoundTag();
		content.put(ITEMS, ItemSlots.write(this, SLOTS, this.unreadable, ops).copy());
		return content;
	}

	/** If the same item is in here already. */
	boolean has(ItemStack stack) {
		return this.items.stream().anyMatch(stored -> ItemStack.isSameItemSameComponents(stored, stack));
	}

	/** Puts as much as possible on stacks that are not full. Takes it off the given stack. */
	void fillStacks(ItemStack stack) {
		for (ItemStack stored : this.items) {
			if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stored, stack)) {
				int moved = Math.min(stack.getCount(), this.getMaxStackSize(stored) - stored.getCount());

				if (moved > 0) {
					stored.grow(moved);
					stack.shrink(moved);
					this.setChanged();
				}
			}
		}
	}

	/** Puts the rest in the first empty slot. */
	void fillEmpty(ItemStack stack) {
		for (int slot = 0; slot < SLOTS && !stack.isEmpty(); slot++) {
			if (this.getItem(slot).isEmpty()) {
				this.setItem(slot, stack.split(this.getMaxStackSize(stack)));
			}
		}
	}
}
