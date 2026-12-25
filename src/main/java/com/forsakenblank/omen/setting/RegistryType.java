package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;

/** An item, effect, potion or entity type, typed as its Minecraft ID. */
public final class RegistryType<T> extends SettingType<T> {
	public static final RegistryType<Item> ITEM = new RegistryType<>("item", BuiltInRegistries.ITEM,
		Text.tr("type.item", "a Minecraft item such as diamond"), item -> item != Items.AIR);
	public static final RegistryType<MobEffect> EFFECT = new RegistryType<>("effect", BuiltInRegistries.MOB_EFFECT,
		Text.tr("type.effect", "a potion effect such as slowness"), effect -> true);
	public static final RegistryType<EntityType<?>> ENTITY = new RegistryType<>("entity", BuiltInRegistries.ENTITY_TYPE,
		Text.tr("type.entity", "an entity such as cow"), entity -> true);
	public static final RegistryType<Potion> POTION = new RegistryType<>("potion", BuiltInRegistries.POTION,
		Text.tr("type.potion", "a potion such as strong_strength"), potion -> !potion.getEffects().isEmpty());

	private final Registry<T> registry;
	private final Component description;
	private final Predicate<T> allowed;

	private RegistryType(String id, Registry<T> registry, Component description, Predicate<T> allowed) {
		super(id);
		this.registry = registry;
		this.description = description;
		this.allowed = allowed;
	}

	/** Everything that can be picked. */
	public Stream<T> values() {
		return this.registry.stream().filter(this.allowed);
	}

	@Override
	public T parse(String text) throws RefusedException {
		Identifier id = Identifier.tryParse(text.trim().toLowerCase(Locale.ROOT));
		T value = id == null ? null : this.registry.getOptional(id).filter(this.allowed).orElse(null);

		if (value == null) {
			throw this.refuse(text);
		}

		return value;
	}

	@Override
	public String format(T value) {
		return String.valueOf(this.registry.getKey(value));
	}

	@Override
	public Component describe() {
		return this.description;
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggestResource(
			this.values().map(this.registry::getKey), builder);
	}
}
