package com.forsakenblank.omen.features.disguise;

import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/** Reads the ID of a mob or the name of a player. {@code player:cow} is the player who is called Cow. */
final class DisguiseTargetType extends SettingType<DisguiseTarget> {
	static final DisguiseTargetType INSTANCE = new DisguiseTargetType();
	private static final String PLAYER = "player:";
	/** They live, but are no mobs. A dragon is made of parts whose IDs would get mixed up with those of other entities. */
	private static final Set<EntityType<?>> NOT_POSSIBLE = Set.of(EntityType.PLAYER, EntityType.ARMOR_STAND, EntityType.MANNEQUIN, EntityType.ENDER_DRAGON);

	private DisguiseTargetType() {
		super("disguise_target");
	}

	static boolean isPossible(EntityType<?> type) {
		return DefaultAttributes.hasSupplier(type) && !NOT_POSSIBLE.contains(type);
	}

	@Override
	public DisguiseTarget parse(String text) throws RefusedException {
		String typed = text.trim();

		if (typed.toLowerCase(Locale.ROOT).startsWith(PLAYER)) {
			typed = typed.substring(PLAYER.length());
		} else {
			Identifier id = Identifier.tryParse(typed.toLowerCase(Locale.ROOT));
			EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).filter(DisguiseTargetType::isPossible).orElse(null);

			if (type != null) {
				return new DisguiseTarget(type, null);
			}
		}

		if (!OnlineNames.isValid(typed)) {
			throw this.refuse(text);
		}

		return new DisguiseTarget(null, typed);
	}

	@Override
	public String format(DisguiseTarget value) {
		return value.mob() == null ? PLAYER + value.player() : Objects.toString(BuiltInRegistries.ENTITY_TYPE.getKey(value.mob()));
	}

	@Override
	public Component describe() {
		return Text.tr("type.disguise_target", "a mob such as cow, or the name of a player");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.stream().filter(DisguiseTargetType::isPossible).map(BuiltInRegistries.ENTITY_TYPE::getKey), builder);
		return SharedSuggestionProvider.suggest(OnlineNames.get(), builder);
	}
}
