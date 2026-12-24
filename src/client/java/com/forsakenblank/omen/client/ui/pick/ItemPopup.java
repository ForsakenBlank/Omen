package com.forsakenblank.omen.client.ui.pick;

import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.setting.Choice;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Picks any Minecraft item. Nobody is given the item. */
public final class ItemPopup extends PickPopup<Item> {
	public ItemPopup(Component title, Consumer<Item> onPick) {
		super(title, true, items(), onPick);
	}

	private static List<Choice<Item>> items() {
		return BuiltInRegistries.ITEM.stream()
			.filter(item -> item != Items.AIR)
			.map(item -> Choice.of(item, new ItemStack(item).getHoverName(), String.valueOf(BuiltInRegistries.ITEM.getKey(item)), Picture.of(item)))
			.toList();
	}
}
