package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** A colour as 0xRRGGBB. Accepts the names Minecraft uses and hex codes. */
public final class ColourType extends SettingType<Integer> {
	public static final ColourType INSTANCE = new ColourType();
	private static final Pattern HEX = Pattern.compile("#?[0-9a-fA-F]{6}");

	private ColourType() {
		super("colour");
	}

	@Override
	public Integer parse(String text) throws RefusedException {
		String name = text.trim().toLowerCase(Locale.ROOT).replace("grey", "gray").replace(' ', '_');

		for (ChatFormatting format : ChatFormatting.values()) {
			if (format.getColor() != null && format.getName().equals(name)) {
				return format.getColor();
			}
		}

		if (!HEX.matcher(name).matches()) {
			throw this.refuse(text);
		}

		return Integer.parseInt(name.replace("#", ""), 16);
	}

	@Override
	public String format(Integer value) {
		return String.format(Locale.ROOT, "#%06X", value);
	}

	@Override
	public Component describe() {
		return Text.tr("type.colour", "a colour name such as gold, or a code such as #FFAA00");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(
			Arrays.stream(ChatFormatting.values()).filter(ChatFormatting::isColor).map(ChatFormatting::getName), builder);
	}
}
