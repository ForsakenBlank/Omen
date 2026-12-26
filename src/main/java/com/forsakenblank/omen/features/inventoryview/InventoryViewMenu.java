package com.forsakenblank.omen.features.inventoryview;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.enderchest.EnderChestSize;
import com.forsakenblank.omen.storage.StorageMenu;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;

import org.jspecify.annotations.Nullable;

/**
 * The inventory or Ender Chest of a player on top, and that of whoever looks at it below. Works on the real items, so both
 * see every change right away and nothing exists twice. Looks like a chest to every game.
 */
public final class InventoryViewMenu extends AbstractContainerMenu implements StorageMenu {
	static final int INVENTORY_ROWS = 5;
	private static final int COLUMNS = 9;
	/** The slots of the inventory without what is worn. */
	private static final int NORMAL_SLOTS = Inventory.INVENTORY_SIZE;
	/** The last row, from the left. */
	private static final List<EquipmentSlot> WORN = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

	private final OmenServer omen;
	private final Activation activation;
	private final ViewedItems items;
	private final ViewPart part;
	private final boolean readOnly;
	/** How many slots on top belong to the other player. The ones after that only fill the row. */
	private final int shown;
	private final int top;
	/** The slots on top that something can be put in with a shift click. */
	private final int normal;
	private boolean unsaved;
	private boolean closed;

	InventoryViewMenu(int id, Inventory own, Activation activation, ViewedItems items, ViewPart part, boolean readOnly) {
		super(part == ViewPart.INVENTORY ? MenuType.GENERIC_9x5 : EnderChestSize.menuType(EnderChestSize.rows()), id);
		this.omen = activation.omen();
		this.activation = activation;
		this.items = items;
		this.part = part;
		this.readOnly = readOnly;

		if (part == ViewPart.INVENTORY) {
			this.addInventory(items.inventory());
			this.normal = NORMAL_SLOTS;
			this.shown = NORMAL_SLOTS + WORN.size() + 1;
			this.top = INVENTORY_ROWS * COLUMNS;
		} else {
			int slots = EnderChestSize.rows() * COLUMNS;

			for (int slot = 0; slot < slots; slot++) {
				this.addSlot(new ViewedSlot(items.enderChest(), slot, null));
			}

			this.normal = slots;
			this.shown = slots;
			this.top = slots;
		}

		this.addStandardInventorySlots(own, 0, 0);
	}

	private void addInventory(Container inventory) {
		for (int slot = COLUMNS; slot < NORMAL_SLOTS; slot++) {
			this.addSlot(new ViewedSlot(inventory, slot, null));
		}

		for (int slot = 0; slot < COLUMNS; slot++) {
			this.addSlot(new ViewedSlot(inventory, slot, null));
		}

		for (EquipmentSlot worn : WORN) {
			this.addSlot(new ViewedSlot(inventory, worn.getIndex(NORMAL_SLOTS), worn));
		}

		this.addSlot(new ViewedSlot(inventory, Inventory.SLOT_OFFHAND, null));

		ItemStack filler = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
		filler.set(DataComponents.CUSTOM_NAME, Text.tr("inventory.filler", "Helmet, chestplate, leggings, boots, offhand")
			.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)));

		while (this.slots.size() < INVENTORY_ROWS * COLUMNS) {
			this.addSlot(new Filler(filler.copy()));
		}
	}

	/** A slot of the other player. Goes around opening and closing, which would move the lid of a chest they have open. */
	private final class ViewedSlot extends Slot {
		private final @Nullable EquipmentSlot worn;

		private ViewedSlot(Container container, int slot, @Nullable EquipmentSlot worn) {
			super(new OnlyItems(container), slot, 0, 0);
			this.worn = worn;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			if (InventoryViewMenu.this.readOnly) {
				return false;
			}

			Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
			return this.worn == null || equippable != null && equippable.slot() == this.worn;
		}

		@Override
		public boolean mayPickup(Player player) {
			return !InventoryViewMenu.this.readOnly;
		}

		@Override
		public int getMaxStackSize() {
			return this.worn == null ? super.getMaxStackSize() : 1;
		}
	}

	/** Fills the row, and tells what is in it. */
	private static final class Filler extends Slot {
		private Filler(ItemStack stack) {
			super(new SimpleContainer(stack), 0, 0, 0);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public boolean mayPickup(Player player) {
			return false;
		}
	}

	public boolean isEnderChest() {
		return this.part == ViewPart.ENDER_CHEST;
	}

	// Moving items

	@Override
	public void clicked(int slot, int button, ClickType type, Player player) {
		// What came back wrong on the player's game is put right after this. The slots that only fill the row never give what is in them, also not a copy in creative mode.
		if (this.readOnly || slot >= this.shown && slot < this.top) {
			return;
		}

		List<ItemStack> before = this.copyShown();
		super.clicked(slot, button, type, player);
		this.record(before);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);

		if (!slot.hasItem() || !slot.mayPickup(player)) {
			return ItemStack.EMPTY;
		}

		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		boolean moved = index < this.top
			? this.moveItemStackTo(stack, this.top, this.slots.size(), true)
			: this.moveItemStackTo(stack, 0, this.normal, false);

		if (!moved) {
			return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}

		return before;
	}

	private List<ItemStack> copyShown() {
		List<ItemStack> copies = new ArrayList<>(this.shown);

		for (int i = 0; i < this.shown; i++) {
			copies.add(this.slots.get(i).getItem().copy());
		}

		return copies;
	}

	/** Puts what one click changed in the audit log. The owner of the items cannot do anything in between. */
	private void record(List<ItemStack> before) {
		List<String> old = new ArrayList<>();
		List<String> now = new ArrayList<>();

		for (int i = 0; i < this.shown; i++) {
			ItemStack stack = this.slots.get(i).getItem();

			if (!ItemStack.matches(before.get(i), stack)) {
				String slot = this.slotName(i) + ": ";
				old.add(slot + ItemTexts.describe(before.get(i), this.omen.server.registryAccess()));
				now.add(slot + ItemTexts.describe(stack, this.omen.server.registryAccess()));
			}
		}

		if (old.isEmpty()) {
			return;
		}

		this.unsaved = true;
		this.omen.audit.record(Actor.of(this.activation.player()), this.isEnderChest() ? "ender chest change" : "inventory change",
			this.items.owner().name(), String.join("; ", old), String.join("; ", now));
	}

	private String slotName(int index) {
		if (this.isEnderChest()) {
			return "row " + (index / COLUMNS + 1) + " slot " + (index % COLUMNS + 1);
		}

		int slot = this.slots.get(index).getContainerSlot();

		if (slot < COLUMNS) {
			return "hotbar " + (slot + 1);
		} else if (slot < NORMAL_SLOTS) {
			return "row " + slot / COLUMNS + " slot " + (slot % COLUMNS + 1);
		}

		return slot == Inventory.SLOT_OFFHAND ? "offhand" : WORN.get(index - NORMAL_SLOTS).getSerializedName();
	}

	// Saving and closing

	@Override
	public Object storage() {
		return this.items.player() == null ? this.items : this.items.player();
	}

	@Override
	public @Nullable ServerPlayer carrier() {
		return this.items.player();
	}

	@Override
	public boolean isUnsaved() {
		return this.unsaved;
	}

	@Override
	public void saveContents() {
		this.items.save();
		this.unsaved = false;
	}

	@Override
	public boolean stillValid(Player player) {
		return !this.closed && player.isAlive() && this.items.isCurrent() && this.omen.features.isStillAllowed(this.activation);
	}

	@Override
	public void removed(Player player) {
		// Puts what is on the cursor in the inventory of whoever looked at it.
		super.removed(player);

		if (this.closed) {
			return;
		}

		this.closed = true;

		if (this.unsaved) {
			this.omen.storage.saveNow(this.activation.player());
		}

		this.items.letGo();
	}

	static Component title(ViewPart part, String name) {
		return part == ViewPart.INVENTORY
			? Text.tr("inventory.title", "Inventory of %s", name)
			: Text.tr("inventory.title_ender", "Ender Chest of %s", name);
	}
}
