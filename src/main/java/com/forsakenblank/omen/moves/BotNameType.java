package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.null_army.NullMember;
import com.forsakenblank.omen.setting.SettingType;

import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** The name of one null member. */
public final class BotNameType extends SettingType<String> {
	public static final BotNameType INSTANCE = new BotNameType();

	private BotNameType() {
		super("bot_name");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String name = text.trim();

		if (!OnlineNames.isValid(name)) {
			throw this.refuse(text);
		}

		return name;
	}

	@Override
	public String format(String value) {
		return value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.bot_name", "the name of a null member that is here");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null ? builder.buildFuture() : SharedSuggestionProvider.suggest(omen.army.members().stream().map(NullMember::name), builder);
	}
}
