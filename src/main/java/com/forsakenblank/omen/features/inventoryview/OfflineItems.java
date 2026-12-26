package com.forsakenblank.omen.features.inventoryview;

import com.forsakenblank.omen.features.enderchest.EnderChestSize;
import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.rules.tracking.TrackedPlace;
import com.forsakenblank.omen.storage.ItemSlots;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.Util;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/**
 * What is in the file of a player who is offline. Only the items in it are changed, and everything else stays as it is.
 * Everyone who looks at the same player shares one of these, see {@link OfflineInventories}.
 */
final class OfflineItems implements ViewedItems {
	private static final int SLOTS = Inventory.SLOT_OFFHAND + 1;
	private static final String INVENTORY = "Inventory";
	private static final String ENDER_CHEST = "EnderItems";

	private final OfflineInventories all;
	private final NameAndId owner;
	private final Path folder;
	private final DynamicOps<Tag> ops;
	private final CompoundTag content;
	private final Box inventory = new Box(SLOTS, TrackedPlace.Kind.INVENTORY);
	private final Box enderChest = new Box(EnderChestSize.MOST_SLOTS, TrackedPlace.Kind.ENDER_CHEST);
	private final List<Tag> unreadable;
	private final List<Tag> unreadableEnder;
	/** What is worn, by slot, when it cannot be read. */
	private final Map<String, Tag> unreadableWorn = new HashMap<>();
	private boolean dirty;
	int users;
	/** If the owner of the server was told that it cannot be saved. */
	boolean reported;

	private final class Box extends SimpleContainer {
		private final TrackedPlace.Kind kind;

		private Box(int slots, TrackedPlace.Kind kind) {
			super(slots);
			this.kind = kind;
		}

		@Override
		public void setChanged() {
			super.setChanged();
			OfflineItems.this.dirty = true;
			ItemTracker.containerChanged(this, TrackedPlace.ofPlayer(this.kind, OfflineItems.this.owner.id(), 0));
		}
	}

	OfflineItems(OfflineInventories all, NameAndId owner, Path folder, CompoundTag content, DynamicOps<Tag> ops) {
		this.all = all;
		this.owner = owner;
		this.folder = folder;
		this.content = content;
		this.ops = ops;
		this.unreadable = ItemSlots.read(content.getListOrEmpty(INVENTORY), this.inventory, ops, false);
		this.unreadableEnder = ItemSlots.read(content.getListOrEmpty(ENDER_CHEST), this.enderChest, ops, false);
		CompoundTag worn = content.getCompoundOrEmpty(LivingEntity.TAG_EQUIPMENT);

		for (String slot : worn.keySet()) {
			Tag tag = worn.get(slot);
			int number = slotNumber(slot);
			Optional<ItemStack> stack = number < 0 ? Optional.empty() : ItemStack.CODEC.parse(ops, tag).result();

			if (stack.isPresent()) {
				this.inventory.items.set(number, stack.get());
			} else {
				this.unreadableWorn.put(slot, tag);
			}
		}
	}

	/** The number in an inventory, or -1 when players do not use it. */
	private static int slotNumber(String name) {
		for (Map.Entry<Integer, EquipmentSlot> entry : Inventory.EQUIPMENT_SLOT_MAPPING.int2ObjectEntrySet()) {
			if (entry.getValue().getSerializedName().equals(name) && entry.getKey() < SLOTS) {
				return entry.getKey();
			}
		}

		return -1;
	}

	@Override
	public NameAndId owner() {
		return this.owner;
	}

	@Override
	public Container inventory() {
		return this.inventory;
	}

	@Override
	public Container enderChest() {
		return this.enderChest;
	}

	@Override
	public @Nullable ServerPlayer player() {
		return null;
	}

	@Override
	public boolean isCurrent() {
		return this.all.isOpen(this);
	}

	boolean isDirty() {
		return this.dirty;
	}

	/** Writes right away and not on the IO thread, because the player can join and read it at any moment. */
	@Override
	public void save() {
		if (!this.dirty) {
			return;
		}

		this.content.put(INVENTORY, ItemSlots.write(this.inventory, Inventory.INVENTORY_SIZE, this.unreadable, this.ops));
		this.content.put(ENDER_CHEST, ItemSlots.write(this.enderChest, EnderChestSize.MOST_SLOTS, this.unreadableEnder, this.ops));
		this.content.put(LivingEntity.TAG_EQUIPMENT, this.worn());
		// The items are written the way this version does it.
		NbtUtils.addCurrentDataVersion(this.content);

		try {
			this.write();
			this.dirty = false;
			this.reported = false;
		} catch (IOException e) {
			this.all.failed(this, e);
		}
	}

	private CompoundTag worn() {
		CompoundTag worn = new CompoundTag();
		this.unreadableWorn.forEach(worn::put);
		Inventory.EQUIPMENT_SLOT_MAPPING.forEach((number, slot) -> {
			ItemStack stack = this.inventory.getItem(number);

			if (!stack.isEmpty()) {
				ItemStack.CODEC.encodeStart(this.ops, stack).resultOrPartial(this.all::warn).ifPresent(tag -> worn.put(slot.getSerializedName(), tag));
			}
		});
		return worn;
	}

	/** The same steps as Minecraft, so that there is always a whole file. */
	private void write() throws IOException {
		String name = this.owner.id().toString();
		Path file = this.folder.resolve(name + ".dat");
		Path temporary = Files.createTempFile(this.folder, name + "-", ".dat");
		NbtIo.writeCompressed(this.content, temporary);

		if (!Util.safeReplaceOrMoveFile(file, temporary, this.folder.resolve(name + ".dat_old"), false)) {
			throw new IOException("Could not replace " + file);
		}
	}

	@Override
	public void letGo() {
		this.all.letGo(this);
	}
}
