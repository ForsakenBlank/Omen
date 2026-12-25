package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** The first word of a command, without the slash. */
public final class CommandNameType extends SettingType<String> {
	public static final CommandNameType INSTANCE = new CommandNameType();
	/** Without this one nobody could switch the others on again. */
	private static final String ALWAYS_ON = "omen";
	private static final int MAX_LENGTH = 64;

	private CommandNameType() {
		super("command");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String name = text.trim().toLowerCase(Locale.ROOT);
		name = name.startsWith("/") ? name.substring(1) : name;

		if (name.equals(ALWAYS_ON)) {
			throw new RefusedException(Text.tr("command.always_on", "/omen cannot be switched off, because it is needed to switch commands on again."));
		}

		if (name.isEmpty() || name.length() > MAX_LENGTH || !name.matches("[^\\s,]+")) {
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
		return Text.tr("type.command", "the first word of a command, such as gamemode");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null
			? builder.buildFuture()
			: SharedSuggestionProvider.suggest(omen.server.getCommands().getDispatcher().getRoot().getChildren().stream()
				.map(CommandNode::getName).filter(name -> !name.equals(ALWAYS_ON)), builder);
	}
}
