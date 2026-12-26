package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemClick;
import com.forsakenblank.omen.items.ItemEntry;
import com.forsakenblank.omen.items.ItemStore;
import com.forsakenblank.omen.items.ItemTag;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.items.SavedKind;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingLayer;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DeathProtection;
import net.minecraft.world.item.enchantment.Enchantments;

/** NUL-08: the item that leads every null member. Clicking with it does nothing. Who carries it, and what comes of that, is in {@link NullTotem}. */
public final class TotemOfNull extends SavedKind {
	public TotemOfNull() {
		super("null_totem", "Totem of Null", Items.TOTEM_OF_UNDYING);
	}

	/** What it is like when nobody changed it. */
	public void fill(SettingLayer values) {
		values.put(this.common.glint, true);
	}

	@Override
	public ItemStore store(OmenServer omen) {
		return omen.items.saved;
	}

	@Override
	public List<Component> describe(SavedItem item) {
		return List.of(
			Component.empty().append(this.summary(item)).withStyle(ChatFormatting.BLUE),
			Component.empty().append(Text.tr("null.totem.lore", "All of them die when it pops, or when you die with it")).withStyle(ChatFormatting.DARK_GRAY));
	}

	@Override
	public Component summary(SavedItem item) {
		return Text.tr("null.totem.summary", "Whoever carries it leads every null member");
	}

	/** It is never used by clicking, so it has no uses and needs no permission. */
	@Override
	public boolean matters(SavedItem item, Setting<?> setting) {
		return setting != this.common.uses && setting != this.common.needsPermission;
	}

	@Override
	protected int uses(SavedItem item) {
		return 0;
	}

	@Override
	public boolean takes(ItemEntry entry, ItemClick click) {
		return false;
	}

	@Override
	public ItemUse.Outcome use(ItemUse use) {
		return ItemUse.Outcome.FREE;
	}

	@Override
	protected void finish(OmenServer omen, ItemStack stack) {
		omen.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.VANISHING_CURSE).ifPresent(curse -> stack.enchant(curse, 1));

		// Also when it is made of something else.
		if (omen.settings.get(NullSettings.TOTEM_SAVES)) {
			stack.set(DataComponents.DEATH_PROTECTION, DeathProtection.TOTEM_OF_UNDYING);
		}
	}

	@Override
	public boolean isDead(OmenServer omen, ItemTag tag) {
		return omen.army.totem.isOld(tag);
	}

	@Override
	public Component deadReason() {
		return Text.tr("null.totem.old", "It has no power anymore. A newer one was made.");
	}
}
