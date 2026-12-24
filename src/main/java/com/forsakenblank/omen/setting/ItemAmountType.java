package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.network.chat.Component;

/** An item with a count, typed as "diamond 2". The count is 1 when it is left out. */
public final class ItemAmountType extends SettingType<ItemAmount> {
	public static final ItemAmountType INSTANCE = new ItemAmountType();
	/** Everything a player can carry of an item that stacks to 64. */
	public static final WholeType COUNT = new WholeType(1, 2304);

	private ItemAmountType() {
		super("item_amount");
	}

	@Override
	public ItemAmount parse(String text) throws RefusedException {
		String[] parts = text.trim().split("\\s+");

		if (parts.length > 2) {
			throw this.refuse(text);
		}

		return new ItemAmount(RegistryType.ITEM.parse(parts[0]), parts.length == 2 ? COUNT.parse(parts[1]) : 1);
	}

	@Override
	public String format(ItemAmount value) {
		return RegistryType.ITEM.format(value.item()) + " " + value.count();
	}

	@Override
	public Component describe() {
		return Text.tr("type.item_amount", "an item and how many, such as diamond 2");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return builder.getRemaining().contains(" ") ? builder.buildFuture() : RegistryType.ITEM.suggest(builder);
	}
}
