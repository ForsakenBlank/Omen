package com.forsakenblank.omen.features.inventoryview;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;

/** Writes items for the audit log, with everything that makes them special. */
final class ItemTexts {
	/** Enough for enchantments and a name. A full shulker box can be much longer. */
	private static final int MAX_LENGTH = 600;

	private ItemTexts() {
	}

	static String describe(ItemStack stack, RegistryAccess registries) {
		if (stack.isEmpty()) {
			return "nothing";
		}

		String text = stack.getCount() + " x " + BuiltInRegistries.ITEM.getKey(stack.getItem());
		DataComponentPatch special = stack.getComponentsPatch();

		if (special.isEmpty()) {
			return text;
		}

		String details = DataComponentPatch.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), special)
			.result().map(Object::toString).orElse("");
		return text + " " + (details.length() <= MAX_LENGTH ? details : details.substring(0, MAX_LENGTH) + "...");
	}
}
