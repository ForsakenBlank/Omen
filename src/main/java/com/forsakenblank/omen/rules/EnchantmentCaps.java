package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.setting.EnchantmentCap;
import com.forsakenblank.omen.storage.ItemTree;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import org.jspecify.annotations.Nullable;

/** RUL-07: the highest level of each enchantment, or none at all. */
public final class EnchantmentCaps {
	private final OmenServer omen;
	/** By key, because the items of players come from different places. */
	private Map<ResourceKey<Enchantment>, Integer> caps = Map.of();
	/** The same by the enchantment itself, for places in Minecraft that do not know its key. */
	private Map<Enchantment, Integer> byEnchantment = Map.of();
	private boolean lowers;
	private boolean read;

	public EnchantmentCaps(OmenServer omen) {
		this.omen = omen;
	}

	public void changed() {
		this.read = false;
		// The recipe book shows what own recipes make.
		this.omen.ownRecipes.capsChanged();
	}

	private void readSettings() {
		if (this.read) {
			return;
		}

		this.read = true;
		this.lowers = this.omen.settings.get(RuleSettings.EXISTING_ITEMS) == ExistingItems.LOWERED;
		this.caps = new HashMap<>();
		this.byEnchantment = new IdentityHashMap<>();
		var registry = this.omen.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

		for (EnchantmentCap cap : this.omen.settings.get(RuleSettings.ENCHANTMENT_CAPS)) {
			ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, cap.enchantment());
			this.caps.put(key, cap.count());
			registry.getOptional(key).ifPresent(enchantment -> this.byEnchantment.put(enchantment, cap.count()));
		}
	}

	/** Null when nothing is capped, or when this is not the thread of the server. */
	private static @Nullable EnchantmentCaps active() {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null) {
			return null;
		}

		omen.enchantments.readSettings();
		return omen.enchantments.caps.isEmpty() ? null : omen.enchantments;
	}

	/** The cap, or -1 when there is none. */
	private int cap(Holder<Enchantment> enchantment) {
		return enchantment.unwrapKey().map(key -> this.caps.getOrDefault(key, -1)).orElse(-1);
	}

	/** The highest level that combining items and commands can reach. */
	public static int most(Enchantment enchantment, int normal) {
		EnchantmentCaps caps = active();
		return caps == null ? normal : caps.byEnchantment.getOrDefault(enchantment, normal);
	}

	/** The highest level for an anvil, which must not lower what is on the item already. The rest is cut off later. */
	public static int mostInAnvil(Enchantment enchantment, int normal) {
		return Math.max(normal, most(enchantment, normal));
	}

	public static boolean isBanned(Holder<Enchantment> enchantment) {
		EnchantmentCaps caps = active();
		return caps != null && caps.cap(enchantment) == 0;
	}

	public static Stream<Holder<Enchantment>> withoutBanned(Stream<Holder<Enchantment>> enchantments) {
		return active() == null ? enchantments : enchantments.filter(enchantment -> !isBanned(enchantment));
	}

	public static List<Holder<Enchantment>> withoutBanned(List<Holder<Enchantment>> enchantments) {
		return active() == null ? enchantments : enchantments.stream().filter(enchantment -> !isBanned(enchantment)).toList();
	}

	/** What an enchanting table can give, so that it already shows the right level. */
	public static List<EnchantmentInstance> limit(List<EnchantmentInstance> results) {
		EnchantmentCaps caps = active();

		if (caps != null) {
			// Minecraft takes out of this list later on.
			results = new ArrayList<>(results);
			results.replaceAll(result -> {
				int cap = caps.cap(result.enchantment());
				return cap > 0 && result.level() > cap ? new EnchantmentInstance(result.enchantment(), cap) : result;
			});
		}

		return results;
	}

	/**
	 * Something gives an item new enchantments.
	 *
	 * @param before what was on it. These may stay as high as they are when existing items are kept
	 */
	public static ItemEnchantments limit(ItemEnchantments before, ItemEnchantments after) {
		EnchantmentCaps caps = active();
		return caps == null ? after : caps.limited(after, caps.lowers ? ItemEnchantments.EMPTY : before);
	}

	/** Gives the same object when nothing is too high. */
	private ItemEnchantments limited(ItemEnchantments enchantments, ItemEnchantments allowed) {
		ItemEnchantments.Mutable changed = null;

		for (Holder<Enchantment> enchantment : enchantments.keySet()) {
			int cap = this.cap(enchantment);
			int most = Math.max(cap, allowed.getLevel(enchantment));

			if (cap >= 0 && enchantments.getLevel(enchantment) > most) {
				if (changed == null) {
					changed = new ItemEnchantments.Mutable(enchantments);
				}

				// 0 takes it off.
				changed.set(enchantment, most);
			}
		}

		return changed == null ? enchantments : changed.toImmutable();
	}

	// Existing items

	/** Lowers what a player has and looks at. Called every second. */
	public void check(ServerPlayer player) {
		if (active() == null || !this.lowers) {
			return;
		}

		this.lower(player.getInventory());
		this.lower(player.getEnderChestInventory());
		ItemStack cursor = player.containerMenu.getCarried();

		if (this.lower(cursor)) {
			player.containerMenu.setCarried(cursor);
		}

		for (Slot slot : player.containerMenu.slots) {
			if (slot.container != player.getInventory() && this.lower(slot.getItem())) {
				slot.setChanged();
			}
		}
	}

	private void lower(Container container) {
		boolean changed = false;

		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			changed |= this.lower(container.getItem(slot));
		}

		if (changed) {
			container.setChanged();
		}
	}

	private boolean lower(ItemStack stack) {
		boolean[] tooHigh = new boolean[1];
		// Looking is much cheaper than changing, and nearly always enough.
		ItemTree.visit(stack, (found, inside) -> tooHigh[0] |= this.isTooHigh(found, DataComponents.ENCHANTMENTS) || this.isTooHigh(found, DataComponents.STORED_ENCHANTMENTS));
		return tooHigh[0] && ItemTree.edit(stack, found -> this.lower(found, DataComponents.ENCHANTMENTS) | this.lower(found, DataComponents.STORED_ENCHANTMENTS));
	}

	private boolean isTooHigh(ItemStack stack, DataComponentType<ItemEnchantments> type) {
		ItemEnchantments enchantments = stack.get(type);
		return enchantments != null && !enchantments.isEmpty() && this.limited(enchantments, ItemEnchantments.EMPTY) != enchantments;
	}

	private boolean lower(ItemStack stack, DataComponentType<ItemEnchantments> type) {
		if (!this.isTooHigh(stack, type)) {
			return false;
		}

		stack.set(type, this.limited(stack.get(type), ItemEnchantments.EMPTY));
		return true;
	}
}
