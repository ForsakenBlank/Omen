package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.storage.ItemTree;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

import org.jspecify.annotations.Nullable;

/**
 * RUL-06: how many of an item one player can carry. Carrying means the whole inventory, what is on the cursor and what lies in
 * a crafting grid or another workbench, with everything inside of shulker boxes and bundles. Everything that gives a player
 * items asks here first, so that the rest stays where it is.
 */
public final class ItemLimits {
	/** Standing on an item asks every tick. */
	private static final int TELL_INTERVAL = 20;

	private final OmenServer omen;
	private final Map<UUID, Long> told = new HashMap<>();

	public ItemLimits(OmenServer omen) {
		this.omen = omen;
	}

	/** The rules for this player, or null when nothing limits them. */
	private static @Nullable List<ItemAmount> limits(ServerPlayer player) {
		OmenServer omen = OmenServer.get();

		if (omen == null || player.hasInfiniteMaterials() || BotService.isBot(player)) {
			return null;
		}

		List<ItemAmount> limits = omen.settings.get(RuleSettings.ITEM_LIMITS, player.getUUID());
		return limits.isEmpty() ? null : limits;
	}

	public static boolean applies(ServerPlayer player) {
		return limits(player) != null;
	}

	/** How many of this stack the player may still get. Tells them when that is not all of it. */
	public static int room(ServerPlayer player, ItemStack stack) {
		return room(player, stack, List.of());
	}

	/** The same without telling them, for things that only look. */
	public static boolean hasRoom(ServerPlayer player, ItemStack stack) {
		return find(player, List.of(stack), List.of()).most > 0;
	}

	/** @param leaving what the player gives away in the same moment */
	public static int room(ServerPlayer player, ItemStack stack, List<ItemStack> leaving) {
		Room room = find(player, List.of(stack), leaving);

		if (room.most < stack.getCount() && room.limit != null) {
			tell(player, room.limit);
		}

		return Math.min(room.most, stack.getCount());
	}

	/** For several items that only change hands together. Tells the player when it does not work. */
	public static boolean fitsAll(ServerPlayer player, List<ItemStack> coming, List<ItemStack> leaving) {
		Room room = find(player, coming, leaving);

		if (room.fits || room.limit == null) {
			return true;
		}

		tell(player, room.limit);
		return false;
	}

	/**
	 * @param most  how many of the first stack still fit, which is only useful when there is one
	 * @param fits  if all of it fits
	 * @param limit the rule that is in the way
	 */
	private record Room(int most, boolean fits, @Nullable ItemAmount limit) {
	}

	private static Room find(ServerPlayer player, List<ItemStack> coming, List<ItemStack> leaving) {
		List<ItemAmount> limits = limits(player);
		int most = Integer.MAX_VALUE;
		ItemAmount reason = null;

		if (limits == null) {
			return new Room(most, true, null);
		}

		for (ItemAmount limit : limits) {
			int all = count(coming, limit.item());

			if (all == 0) {
				continue;
			}

			int free = limit.count() - carried(player, limit.item(), coming) + count(leaving, limit.item());
			// What is inside of a stack counts for every one of it.
			int each = Math.max(1, all / Math.max(1, coming.getFirst().getCount()));

			if (free < all && free / each < most) {
				most = Math.max(0, free / each);
				reason = limit;
			}
		}

		return new Room(most, reason == null, reason);
	}

	private static int count(List<ItemStack> stacks, Item item) {
		int count = 0;

		for (ItemStack stack : stacks) {
			count += ItemTree.count(stack, item);
		}

		return count;
	}

	/** @param coming not counted when it is on the cursor already, for example because the screen closes */
	private static int carried(ServerPlayer player, Item item, List<ItemStack> coming) {
		int count = 0;
		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			count += countUnless(coming, inventory.getItem(slot), item);
		}

		for (ItemStack stack : player.inventoryMenu.getCraftSlots().getItems()) {
			count += countUnless(coming, stack, item);
		}

		AbstractContainerMenu menu = player.containerMenu;
		count += countUnless(coming, menu.getCarried(), item);

		if (menu != player.inventoryMenu && isWorkbench(menu)) {
			for (Slot slot : menu.slots) {
				if (isInput(menu, slot, player)) {
					count += countUnless(coming, slot.getItem(), item);
				}
			}
		}

		return count;
	}

	private static int countUnless(List<ItemStack> coming, ItemStack stack, Item item) {
		for (ItemStack other : coming) {
			if (other == stack) {
				return 0;
			}
		}

		return ItemTree.count(stack, item);
	}

	private static void tell(ServerPlayer player, ItemAmount limit) {
		OmenServer omen = OmenServer.get();
		long now = omen.scheduler.now();
		Long last = omen.itemLimits.told.get(player.getUUID());

		if (last == null || now - last >= TELL_INTERVAL) {
			omen.itemLimits.told.put(player.getUUID(), now);
			player.displayClientMessage(Text.bad(Text.tr("limit.reached", "You can carry at most %s x %s.", limit.count(), new ItemStack(limit.item()).getItemName())), true);
		}
	}

	public void left(UUID player) {
		this.told.remove(player);
	}

	// Screens

	/** Screens that give everything in them back when they close. */
	private static boolean isWorkbench(AbstractContainerMenu menu) {
		return menu instanceof AbstractCraftingMenu
			|| menu instanceof ItemCombinerMenu
			|| menu instanceof GrindstoneMenu
			|| menu instanceof EnchantmentMenu
			|| menu instanceof LoomMenu
			|| menu instanceof CartographyTableMenu
			|| menu instanceof StonecutterMenu
			|| menu instanceof BeaconMenu
			|| menu instanceof MerchantMenu;
	}

	/** Where something new appears that is only made when it is taken. */
	private static boolean isResult(AbstractContainerMenu menu, Slot slot) {
		return slot.container instanceof ResultContainer
			|| slot instanceof MerchantResultSlot
			|| menu instanceof LoomMenu loom && slot == loom.getResultSlot();
	}

	/** What lies in a workbench still belongs to the player. */
	public static boolean isInput(AbstractContainerMenu menu, Slot slot, ServerPlayer player) {
		return isWorkbench(menu) && slot.container != player.getInventory() && !isResult(menu, slot);
	}

	/** If the player carries what is in this slot already. */
	private static boolean isOwn(AbstractContainerMenu menu, Slot slot, ServerPlayer player) {
		return slot.container == player.getInventory() || isInput(menu, slot, player);
	}

	/** What is used up when a result is taken. */
	private static List<ItemStack> usedFor(AbstractContainerMenu menu, Slot slot, ServerPlayer player) {
		if (!isResult(menu, slot) || menu instanceof MerchantMenu) {
			return List.of();
		}

		boolean oneOfEach = menu instanceof AbstractCraftingMenu || menu instanceof StonecutterMenu;
		List<ItemStack> used = new ArrayList<>();

		for (Slot other : menu.slots) {
			if (isInput(menu, other, player) && other.hasItem()) {
				used.add(oneOfEach ? other.getItem().copyWithCount(1) : other.getItem());
			}
		}

		return used;
	}

	/** Refuses clicks that exchange whole stacks without asking the slot first. */
	public static boolean refuses(ClickLimit click, int button) {
		Slot slot = click.slot();
		ServerPlayer player = click.player();
		AbstractContainerMenu menu = click.menu();

		if (slot == null || !slot.hasItem() || isOwn(menu, slot, player) || !slot.mayPickup(player)) {
			return false;
		}

		ItemStack stack = slot.getItem();
		ItemStack cursor = menu.getCarried();

		if (click.type() == ClickType.SWAP && (Inventory.isHotbarSlot(button) || button == Inventory.SLOT_OFFHAND)) {
			List<ItemStack> leaving = new ArrayList<>(usedFor(menu, slot, player));
			leaving.add(player.getInventory().getItem(button));
			return room(player, stack, leaving) < stack.getCount();
		}

		if (click.type() != ClickType.PICKUP) {
			return false;
		}

		if (cursor.isEmpty()) {
			// A right click takes something out of a bundle that stays in the container.
			ItemStack inside = button == 1 ? nextOf(stack) : ItemStack.EMPTY;
			return !inside.isEmpty() && room(player, inside) < inside.getCount();
		}

		// Clicking with or on a bundle puts something in it, and does not exchange anything.
		boolean bundled = cursor.getItem() instanceof BundleItem || stack.getItem() instanceof BundleItem;
		return !bundled && slot.mayPlace(cursor) && !ItemStack.isSameItemSameComponents(stack, cursor)
			&& room(player, stack, List.of(cursor)) < stack.getCount();
	}

	private static ItemStack nextOf(ItemStack bundle) {
		BundleContents contents = bundle.getItem() instanceof BundleItem ? bundle.get(DataComponents.BUNDLE_CONTENTS) : null;

		if (contents == null || contents.isEmpty()) {
			return ItemStack.EMPTY;
		}

		int selected = contents.getSelectedItem();
		return contents.getItemUnsafe(selected >= 0 && selected < contents.size() ? selected : 0);
	}

	/** How many can be taken out of a slot with this click. */
	public static int mayTake(ClickLimit click, Slot slot, int wanted) {
		if (click.type() == ClickType.THROW || !slot.hasItem() || isOwn(click.menu(), slot, click.player())) {
			return wanted;
		}

		ItemStack stack = slot.getItem();
		int taken = Math.min(wanted, stack.getCount());
		int room = room(click.player(), stack.copyWithCount(taken), usedFor(click.menu(), slot, click.player()));
		return room >= taken ? wanted : canSplit(slot, click.player()) ? room : 0;
	}

	/**
	 * How many of a stack can go to another part of the screen with a shift click.
	 *
	 * @param to the first slot of where it goes
	 */
	public static int mayMove(ClickLimit click, ItemStack stack, Slot to) {
		Slot from = click.slot();

		if (click.type() != ClickType.QUICK_MOVE || from == null || isOwn(click.menu(), from, click.player()) || !isOwn(click.menu(), to, click.player())) {
			return stack.getCount();
		}

		int room = room(click.player(), stack, usedFor(click.menu(), from, click.player()));
		return room >= stack.getCount() || canSplit(from, click.player()) ? room : 0;
	}

	/** What is made while it is taken can only be taken as a whole. */
	private static boolean canSplit(Slot slot, ServerPlayer player) {
		return slot.allowModification(player) || slot instanceof FurnaceResultSlot;
	}
}
