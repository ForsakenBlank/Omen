package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.SettingType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;

/**
 * Reads debuffs: {@code hunger 2 on_use}, {@code health 1 every_second}, {@code xp 3 on_end}, {@code item diamond 1 on_use}
 * or {@code effect slowness 2 10s on_end}. When it happens can be left out, and is on use then.
 */
public final class DebuffType extends SettingType<Debuff> {
	public static final DebuffType INSTANCE = new DebuffType();
	private static final ChoiceType<Debuff.Type> TYPE = new ChoiceType<>(Debuff.Type.class);
	private static final ChoiceType<Debuff.When> WHEN = new ChoiceType<>(Debuff.When.class);
	private static final DurationType DURATION = new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(1));

	private DebuffType() {
		super("debuff");
	}

	/** What has to be typed for a kind of debuff, in order. */
	private static List<SettingType<?>> parts(Debuff.Type type) {
		List<SettingType<?>> parts = new ArrayList<>();
		parts.add(TYPE);

		if (type == Debuff.Type.ITEM) {
			parts.add(RegistryType.ITEM);
		} else if (type == Debuff.Type.EFFECT) {
			parts.add(RegistryType.EFFECT);
		}

		parts.add(new WholeType(1, type.maxStrength));

		if (type == Debuff.Type.EFFECT) {
			parts.add(DURATION);
		}

		parts.add(WHEN);
		return parts;
	}

	@Override
	public Debuff parse(String text) throws RefusedException {
		String[] words = text.trim().split("\\s+");
		Debuff.Type type = TYPE.parse(words[0]);
		int expected = parts(type).size();

		if (words.length != expected && words.length != expected - 1) {
			throw this.refuse(text);
		}

		Item item = null;
		MobEffect effect = null;
		int next = 1;

		if (type == Debuff.Type.ITEM) {
			item = RegistryType.ITEM.parse(words[next++]);
		} else if (type == Debuff.Type.EFFECT) {
			effect = RegistryType.EFFECT.parse(words[next++]);
		}

		int strength = new WholeType(1, type.maxStrength).parse(words[next++]);
		long duration = type == Debuff.Type.EFFECT ? DURATION.parse(words[next++]) : 0;
		Debuff.When when = next < words.length ? WHEN.parse(words[next]) : Debuff.When.ON_USE;
		return new Debuff(type, when, strength, duration, item, effect);
	}

	@Override
	public String format(Debuff value) {
		List<String> words = new ArrayList<>();
		words.add(value.type().id());

		if (value.item() != null) {
			words.add(RegistryType.ITEM.format(value.item()));
		}

		if (value.effect() != null) {
			words.add(RegistryType.EFFECT.format(value.effect()));
		}

		words.add(Integer.toString(value.strength()));

		if (value.type() == Debuff.Type.EFFECT) {
			words.add(DURATION.format(value.duration()));
		}

		words.add(value.when().id());
		return String.join(" ", words);
	}

	@Override
	public Component describe() {
		return Text.tr("type.debuff", "a debuff such as: hunger 2 on_use, health 1 every_second, xp 3 on_end, item diamond 1 on_use, or effect slowness 2 10s on_end");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		String typed = builder.getRemaining();
		String[] words = typed.split(" ", -1);
		SettingType<?> part = TYPE;

		if (words.length > 1) {
			List<SettingType<?>> parts;

			try {
				parts = parts(TYPE.parse(words[0]));
			} catch (RefusedException e) {
				return builder.buildFuture();
			}

			if (words.length > parts.size()) {
				return builder.buildFuture();
			}

			part = parts.get(words.length - 1);
		}

		SuggestionsBuilder last = builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1);
		return part instanceof WholeType ? SharedSuggestionProvider.suggest(List.of("1", "2", "3"), last) : part.suggest(last);
	}
}
