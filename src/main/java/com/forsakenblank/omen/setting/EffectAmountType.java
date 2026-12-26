package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

/** A potion effect with its strength and time, typed as "speed 2 1m". The time is 0s for as long as whoever has it is there. */
public final class EffectAmountType extends SettingType<EffectAmount> {
	public static final EffectAmountType INSTANCE = new EffectAmountType();
	public static final WholeType STRENGTH = new WholeType(1, 256);
	public static final DurationType TIME = new DurationType(0, TimeUnit.DAYS.toMillis(1));

	private EffectAmountType() {
		super("effect_amount");
	}

	public static ListType<EffectAmount> list(int maxSize) {
		return new ListType<>("effect_amount_list", INSTANCE, maxSize, EffectAmount::effect);
	}

	@Override
	public EffectAmount parse(String text) throws RefusedException {
		String[] parts = text.trim().split("\\s+");

		if (parts.length != 3) {
			throw this.refuse(text);
		}

		return new EffectAmount(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(RegistryType.EFFECT.parse(parts[0])), STRENGTH.parse(parts[1]), TIME.parse(parts[2]));
	}

	@Override
	public String format(EffectAmount value) {
		return value.effect().getRegisteredName() + " " + value.strength() + " " + TIME.format(value.time());
	}

	@Override
	public Component describe() {
		return Text.tr("type.effect_amount", "a potion effect with its strength and time, such as speed 2 1m, where 0s is for as long as it is there");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		String typed = builder.getRemaining();
		SuggestionsBuilder last = builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1);
		return switch (typed.split(" ", -1).length) {
			case 1 -> RegistryType.EFFECT.suggest(builder);
			case 2 -> SharedSuggestionProvider.suggest(List.of("1", "2", "3"), last);
			case 3 -> TIME.suggest(last);
			default -> builder.buildFuture();
		};
	}
}
