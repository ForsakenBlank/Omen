package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.rules.tracking.TrackedPlace;
import com.forsakenblank.omen.storage.ItemSlots;

import java.util.List;
import java.util.UUID;

import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;

import org.jspecify.annotations.Nullable;

/** What is in the chest of a team. Everyone who has it open uses the same object. */
public final class TeamChest extends SimpleContainer {
	static final int SLOTS = 54;
	private static final String ITEMS = "Items";

	private final UUID id;
	private final List<Tag> unreadable;
	/** If something changed that is not on its way to the file yet. */
	boolean dirty;
	/** The team was deleted, and its file with it. */
	boolean gone;

	TeamChest(UUID id, @Nullable CompoundTag content, DynamicOps<Tag> ops) {
		super(SLOTS);
		this.id = id;
		this.unreadable = content == null ? List.of() : ItemSlots.read(content.getListOrEmpty(ITEMS), this, ops, true);
	}

	UUID id() {
		return this.id;
	}

	/** Also counts items that cannot be read right now. */
	boolean hasNothing() {
		return this.isEmpty() && this.unreadable.isEmpty();
	}

	@Override
	public void setChanged() {
		super.setChanged();
		this.dirty = true;
		this.tellTrackers();
	}

	void tellTrackers() {
		ItemTracker.containerChanged(this, TrackedPlace.ofPlayer(TrackedPlace.Kind.TEAM_CHEST, this.id, 0));
	}

	/** A copy of everything in it, ready for another thread. */
	CompoundTag write(DynamicOps<Tag> ops) {
		CompoundTag content = new CompoundTag();
		content.put(ITEMS, ItemSlots.write(this, SLOTS, this.unreadable, ops).copy());
		return content;
	}
}
