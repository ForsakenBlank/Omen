package com.forsakenblank.omen.items.recipe;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.items.ItemEntry;
import com.forsakenblank.omen.rules.EnchantmentCaps;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import org.jspecify.annotations.Nullable;

/** What an own recipe makes. */
public sealed interface Result {
	/** A new one every time. Empty when it cannot be made. */
	ItemStack make(OmenServer omen);

	/** Any item with everything about it, such as a name and enchantments. The stack must not be changed. */
	record OfItem(ItemStack stack) implements Result {
		@Override
		public ItemStack make(OmenServer omen) {
			ItemStack made = this.stack.copy();
			cap(made, DataComponents.ENCHANTMENTS);
			cap(made, DataComponents.STORED_ENCHANTMENTS);
			return made;
		}

		/** RUL-07 counts for recipes too. */
		private static void cap(ItemStack stack, DataComponentType<ItemEnchantments> type) {
			ItemEnchantments wanted = stack.get(type);

			if (wanted != null && !wanted.isEmpty()) {
				stack.set(type, EnchantmentCaps.limit(ItemEnchantments.EMPTY, wanted));
			}
		}
	}

	/** An Omen item, which always is a new one with all of its uses. */
	record OfOmen(Part.OmenRef omen) implements Result {
		@Override
		public ItemStack make(OmenServer server) {
			ItemEntry entry = this.find(server);
			return entry == null ? ItemStack.EMPTY : server.items.create(entry);
		}

		public @Nullable ItemEntry find(OmenServer server) {
			return server.items.find(this.omen.kind(), this.omen.key());
		}
	}

	default boolean isSame(Result other) {
		return switch (this) {
			case OfOmen of -> of.equals(other);
			case OfItem of -> other instanceof OfItem item && ItemStack.isSameItemSameComponents(of.stack, item.stack);
		};
	}
}
