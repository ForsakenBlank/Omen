package com.forsakenblank.omen.features.decoy;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Dresses a decoy like its owner. The items only look like the real ones, so there is nothing to gain from them. */
final class Costume {
	private Costume() {
	}

	static void copy(LivingEntity from, LivingEntity to) {
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			// Saddles and horse armour do not fit on a player.
			if (slot.getType() == EquipmentSlot.Type.HAND || slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
				to.setItemSlot(slot, prop(from.getItemBySlot(slot)));
			}
		}
	}

	/** An item that looks the same but does nothing: no protection, no thorns, no totem, and nothing inside. */
	private static ItemStack prop(ItemStack real) {
		if (real.isEmpty()) {
			return ItemStack.EMPTY;
		}

		ItemStack prop = real.copyWithCount(1);
		boolean glint = real.hasFoil();
		prop.remove(DataComponents.ENCHANTMENTS);
		prop.remove(DataComponents.STORED_ENCHANTMENTS);
		prop.remove(DataComponents.DEATH_PROTECTION);
		prop.remove(DataComponents.CONTAINER);
		prop.remove(DataComponents.CONTAINER_LOOT);
		prop.remove(DataComponents.BUNDLE_CONTENTS);
		prop.remove(DataComponents.BLOCK_ENTITY_DATA);
		prop.remove(DataComponents.ENTITY_DATA);
		prop.remove(DataComponents.BUCKET_ENTITY_DATA);
		prop.remove(DataComponents.WRITTEN_BOOK_CONTENT);
		prop.remove(DataComponents.WRITABLE_BOOK_CONTENT);
		prop.remove(DataComponents.DAMAGE);
		prop.remove(DataComponents.MAX_DAMAGE);
		prop.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		prop.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
		return prop;
	}
}
