package com.forsakenblank.omen.items;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/**
 * What an Omen item looks like.
 *
 * @param lore the lines under the name. How many uses are left comes after them by itself
 */
public record ItemLook(Item item, Component name, List<Component> lore, boolean glint) {
}
