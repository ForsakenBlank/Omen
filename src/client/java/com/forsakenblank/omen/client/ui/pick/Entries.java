package com.forsakenblank.omen.client.ui.pick;

import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ItemAmountType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.SettingType;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** How single values such as items, effects and entities are shown and picked, by the type of a setting. */
public final class Entries {
	private static final int MAX_TEXT_LENGTH = 200;

	private Entries() {
	}

	public static <T> Component name(SettingType<T> type, T value) {
		return switch (value) {
			case Item item -> new ItemStack(item).getHoverName();
			case ItemAmount amount -> new ItemStack(amount.item()).getHoverName();
			case MobEffect effect -> effect.getDisplayName();
			case EntityType<?> entity -> entity.getDescription();
			default -> Text.plain(type.format(value));
		};
	}

	/** Null when there is no picture for it. */
	public static <T> @Nullable Picture picture(T value) {
		return switch (value) {
			case Item item -> Picture.of(item);
			case ItemAmount amount -> Picture.of(amount.item());
			case MobEffect effect -> Picture.of(effect);
			case EntityType<?> entity -> Picture.of(entity);
			default -> null;
		};
	}

	/** Opens the popup for picking one. */
	@SuppressWarnings("unchecked")
	public static <T> void pick(SettingType<T> type, Component title, Consumer<T> onPick) {
		if (type == RegistryType.ITEM) {
			UiScreen.show(new ItemPopup(title, item -> onPick.accept((T) item)));
		} else if (type == ItemAmountType.INSTANCE) {
			UiScreen.show(new ItemPopup(title, item -> onPick.accept((T) new ItemAmount(item, 1))));
		} else if (type instanceof RegistryType<T> registry) {
			UiScreen.show(new PickPopup<>(title, false, choices(registry), onPick));
		} else {
			UiScreen.show(new TextPopup(title, type.describe(), "", MAX_TEXT_LENGTH, typed -> onPick.accept(type.parse(typed))));
		}
	}

	private static <T> List<PickPopup.Choice<T>> choices(RegistryType<T> type) {
		return type.values()
			.map(value -> PickPopup.Choice.of(value, name(type, value), type.format(value), Objects.requireNonNull(picture(value))))
			.sorted(Comparator.comparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER))
			.toList();
	}
}
