package com.forsakenblank.omen.client.ui.pick;

import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.items.AbilityType;
import com.forsakenblank.omen.moves.BotNameType;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.setting.Choice;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.CommandNameType;
import com.forsakenblank.omen.setting.EffectAmount;
import com.forsakenblank.omen.setting.EffectAmountType;
import com.forsakenblank.omen.setting.EnchantmentCap;
import com.forsakenblank.omen.setting.EnchantmentCapType;
import com.forsakenblank.omen.setting.EnchantmentLevel;
import com.forsakenblank.omen.setting.EnchantmentLevelType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ItemAmountType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.SettingType;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;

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
			case EffectAmount amount -> amount.effect().value().getDisplayName();
			case EntityType<?> entity -> entity.getDescription();
			case Potion potion -> Text.tr("ui.entry.potion", "%s (%s)", PotionContents.createItemStack(Items.POTION, BuiltInRegistries.POTION.wrapAsHolder(potion)).getHoverName(),
				String.valueOf(BuiltInRegistries.POTION.getKey(potion).getPath()));
			case EnchantmentCap cap -> enchantmentName(cap.enchantment());
			case EnchantmentLevel level -> enchantmentName(level.enchantment());
			case Feature feature -> feature.name();
			case Choice choice -> choice.displayName();
			default -> Text.plain(type.format(value));
		};
	}

	/** Null when there is no picture for it. */
	public static <T> @Nullable Picture picture(T value) {
		return switch (value) {
			case Item item -> Picture.of(item);
			case ItemAmount amount -> Picture.of(amount.item());
			case MobEffect effect -> Picture.of(effect);
			case EffectAmount amount -> Picture.of(amount.effect().value());
			case EntityType<?> entity -> Picture.of(entity);
			case Potion potion -> Picture.of(Items.POTION);
			case EnchantmentCap cap -> Picture.of(Items.ENCHANTED_BOOK);
			case EnchantmentLevel level -> Picture.of(Items.ENCHANTED_BOOK);
			case Feature feature -> Picture.of(feature.icon());
			default -> null;
		};
	}

	private static Component enchantmentName(Identifier id) {
		return enchantment(id).<Component>map(found -> found.value().description()).orElseGet(() -> Text.plain(id.toString()));
	}

	private static Optional<Holder.Reference<Enchantment>> enchantment(Identifier id) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		return connection == null ? Optional.empty() : connection.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(id);
	}

	/** Every enchantment that the world has, at its normal highest level. */
	private static List<PickPopup.Choice<EnchantmentCap>> enchantments() {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();

		if (connection == null) {
			return List.of();
		}

		return connection.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
			.map(found -> PickPopup.Choice.of(new EnchantmentCap(found.key().identifier(), found.value().getMaxLevel()), found.value().description(),
				found.key().identifier().toString(), Picture.of(Items.ENCHANTED_BOOK)))
			.sorted(Comparator.comparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER))
			.toList();
	}

	/** Every command that the player can use. */
	private static List<PickPopup.Choice<String>> commands() {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();

		if (connection == null) {
			return List.of();
		}

		return connection.getCommands().getRoot().getChildren().stream()
			.map(CommandNode::getName)
			.filter(name -> !name.equals("omen"))
			.sorted()
			.map(name -> PickPopup.Choice.of(name, Text.plain("/" + name), name, Picture.of(Items.COMMAND_BLOCK)))
			.toList();
	}

	/** Every null member that is here, as long as a page about their moves is open. */
	private static List<PickPopup.Choice<String>> bots() {
		return Watching.view() instanceof View.Moves moves
			? moves.bots().stream().map(bot -> PickPopup.Choice.of(bot.name(), Text.tr("ui.entry.bot", "%s (%s)", bot.name(), bot.kind()), bot.name(), Picture.of(Items.WITHER_SKELETON_SKULL))).toList()
			: List.of();
	}

	/** Opens the popup for picking one. */
	@SuppressWarnings("unchecked")
	public static <T> void pick(SettingType<T> type, Component title, Consumer<T> onPick) {
		if (type == RegistryType.ITEM) {
			UiScreen.show(new ItemPopup(title, item -> onPick.accept((T) item)));
		} else if (type == ItemAmountType.INSTANCE) {
			UiScreen.show(new ItemPopup(title, item -> onPick.accept((T) new ItemAmount(item, 1))));
		} else if (type == EffectAmountType.INSTANCE) {
			UiScreen.show(new PickPopup<>(title, false, choices(RegistryType.EFFECT),
				effect -> onPick.accept((T) new EffectAmount(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect), 1, TimeUnit.MINUTES.toMillis(1)))));
		} else if (type == EnchantmentCapType.INSTANCE) {
			UiScreen.show(new PickPopup<>(title, false, enchantments(), cap -> onPick.accept((T) cap)));
		} else if (type instanceof EnchantmentLevelType) {
			UiScreen.show(new PickPopup<>(title, false, enchantments(), cap -> onPick.accept((T) new EnchantmentLevel(cap.enchantment(), cap.count()))));
		} else if (type == AbilityType.INSTANCE) {
			UiScreen.show(new PickPopup<>(title, false, AbilityType.all()
				.map(ability -> PickPopup.Choice.of(ability, ability.name(), ability.id(), Picture.of(ability.icon()))).toList(), ability -> onPick.accept((T) ability)));
		} else if (type == CommandNameType.INSTANCE) {
			UiScreen.show(new PickPopup<>(title, false, commands(), name -> onPick.accept((T) name)));
		} else if (type == BotNameType.INSTANCE) {
			UiScreen.show(new PickPopup<>(title, false, bots(), name -> onPick.accept((T) name)));
		} else if (type instanceof ChoiceType<?> choice) {
			UiScreen.show(new PickPopup<>(title, false, choice.choices.stream()
				.map(one -> PickPopup.Choice.of(one, ((Choice) one).displayName(), ((Choice) one).id(), Picture.of(Items.PAPER))).toList(), one -> onPick.accept((T) one)));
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
