package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * An enchantment with its highest level, typed as "sharpness 3". Which enchantments there are depends on the world, so that is
 * only checked while a value is changed on the server, and not when it is read from a file.
 */
public final class EnchantmentCapType extends SettingType<EnchantmentCap> {
	public static final EnchantmentCapType INSTANCE = new EnchantmentCapType();
	/** 255 is the highest level that Minecraft can save. */
	public static final WholeType LEVEL = new WholeType(0, 255);

	private EnchantmentCapType() {
		super("enchantment_cap");
	}

	@Override
	public EnchantmentCap parse(String text) throws RefusedException {
		String[] parts = text.trim().toLowerCase(Locale.ROOT).split("\\s+");
		Identifier id = parts.length == 2 ? Identifier.tryParse(parts[0]) : null;
		OmenServer omen = OmenServer.ifOnThread();

		if (id == null || omen != null && !omen.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).containsKey(id)) {
			throw this.refuse(text);
		}

		return new EnchantmentCap(id, LEVEL.parse(parts[1]));
	}

	@Override
	public String format(EnchantmentCap value) {
		return value.enchantment() + " " + value.count();
	}

	@Override
	public Component describe() {
		return Text.tr("type.enchantment_cap", "an enchantment and its highest level, such as sharpness 3. Level 0 bans it");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null || builder.getRemaining().contains(" ")
			? builder.buildFuture()
			: SharedSuggestionProvider.suggestResource(omen.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).keySet(), builder);
	}
}
