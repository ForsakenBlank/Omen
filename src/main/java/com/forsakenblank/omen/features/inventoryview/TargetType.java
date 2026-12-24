package com.forsakenblank.omen.features.inventoryview;

import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** The name or UUID of any player. */
final class TargetType extends SettingType<String> {
	static final TargetType INSTANCE = new TargetType();
	private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

	private TargetType() {
		super("target_player");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String target = text.trim();

		if (!OnlineNames.isValid(target) && !UUID.matcher(target).matches()) {
			throw this.refuse(text);
		}

		return target;
	}

	@Override
	public String format(String value) {
		return value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.target_player", "the name or UUID of a player, who does not have to be online");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(OnlineNames.get(), builder);
	}
}
