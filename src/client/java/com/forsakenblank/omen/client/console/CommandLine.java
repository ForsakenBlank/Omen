package com.forsakenblank.omen.client.console;

import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;

import org.jspecify.annotations.Nullable;

/**
 * Understands what is typed in the console. A slash is not needed, and neither is {@code omen} for the commands under it,
 * so {@code role list} is the same as {@code /omen role list}.
 */
public final class CommandLine {
	private static final String OMEN = "omen ";
	private static final int MAX_NEXT = 8;

	private CommandLine() {
	}

	/**
	 * @param command the whole command, without a slash
	 * @param shift   how much further something is in the command than in what was typed
	 */
	private record Line(String command, int shift) {
	}

	private static @Nullable ClientPacketListener connection() {
		return Minecraft.getInstance().getConnection();
	}

	private static Line read(String typed) {
		int start = 0;

		while (start < typed.length() && typed.charAt(start) == ' ') {
			start++;
		}

		if (start < typed.length() && typed.charAt(start) == '/') {
			return new Line(typed.substring(start + 1), -start - 1);
		}

		String command = typed.substring(start);
		return isUnderOmen(firstWord(command)) ? new Line(OMEN + command, OMEN.length() - start) : new Line(command, -start);
	}

	private static String firstWord(String command) {
		int space = command.indexOf(' ');
		return space < 0 ? command : command.substring(0, space);
	}

	/** Commands that have the same name without {@code omen} win. */
	private static boolean isUnderOmen(String word) {
		ClientPacketListener connection = connection();

		if (connection == null || word.isEmpty() || connection.getCommands().getRoot().getChild(word) != null) {
			return false;
		}

		CommandNode<ClientSuggestionProvider> omen = connection.getCommands().getRoot().getChild(OMEN.trim());
		return omen != null && omen.getChild(word) != null;
	}

	/** The command to run for what was typed, without a slash. */
	public static String command(String typed) {
		return read(typed.trim()).command();
	}

	// Autocomplete

	public static CompletableFuture<Suggestions> suggest(String typed, int cursor) {
		Line line = read(typed);
		String before = typed.substring(0, cursor).stripLeading();

		// While the first word is being typed, it can still become both.
		if (!before.startsWith("/") && !before.contains(" ")) {
			int start = typed.length() - typed.stripLeading().length();
			String plain = typed.substring(start);
			CompletableFuture<Suggestions> all = suggest(typed, cursor, new Line(plain, -start));
			CompletableFuture<Suggestions> omen = suggest(typed, cursor, new Line(OMEN + plain, OMEN.length() - start));
			return all.thenCombine(omen, (first, second) -> Suggestions.merge(typed, List.of(first, second)));
		}

		return suggest(typed, cursor, line);
	}

	private static CompletableFuture<Suggestions> suggest(String typed, int cursor, Line line) {
		ClientPacketListener connection = connection();

		if (connection == null || cursor + line.shift() < 0) {
			return Suggestions.empty();
		}

		CommandDispatcher<ClientSuggestionProvider> commands = connection.getCommands();
		return commands.getCompletionSuggestions(commands.parse(line.command(), connection.getSuggestionsProvider()), cursor + line.shift())
			.thenApply(suggestions -> moveBack(typed, suggestions, line.shift()));
	}

	/** Makes suggestions for the command fit what was typed. */
	private static Suggestions moveBack(String typed, Suggestions suggestions, int shift) {
		if (shift == 0 || suggestions.isEmpty()) {
			return suggestions;
		}

		List<Suggestion> moved = new ArrayList<>();

		for (Suggestion suggestion : suggestions.getList()) {
			moved.add(new Suggestion(moveBack(typed, suggestion.getRange(), shift), suggestion.getText(), suggestion.getTooltip()));
		}

		return new Suggestions(moveBack(typed, suggestions.getRange(), shift), moved);
	}

	private static StringRange moveBack(String typed, StringRange range, int shift) {
		return StringRange.between(Math.clamp(range.getStart() - shift, 0, typed.length()), Math.clamp(range.getEnd() - shift, 0, typed.length()));
	}

	// Checking

	/** What is wrong with this command, or null when it can run. The server checks everything again. */
	static @Nullable Component problem(ClientPacketListener connection, String command) {
		String word = firstWord(command);

		if (connection.getCommands().getRoot().getChild(word) == null) {
			return Text.tr("console.unknown", "There is no command called \"%s\", or you do not have access to it.", word);
		}

		ParseResults<ClientSuggestionProvider> parsed = connection.getCommands().parse(command, connection.getSuggestionsProvider());

		if (parsed.getReader().canRead()) {
			String wrong = parsed.getReader().getRemaining().trim();
			String good = command.substring(0, parsed.getReader().getCursor()).trim();
			Component reason = reason(parsed);
			Component next = next(connection, parsed);

			if (wrong.isEmpty()) {
				return unfinished(next);
			}

			if (reason != null) {
				return Text.tr("console.wrong_reason", "\"%s\" does not work after \"%s\". %s", wrong, good, reason);
			}

			return next == null
				? Text.tr("console.wrong_end", "\"%s\" does not work after \"%s\". Nothing can come after it.", wrong, good)
				: Text.tr("console.wrong", "\"%s\" does not work after \"%s\". It can be: %s", wrong, good, next);
		}

		return parsed.getContext().getLastChild().getCommand() == null ? unfinished(next(connection, parsed)) : null;
	}

	private static Component unfinished(@Nullable Component next) {
		return next == null
			? Text.tr("console.unfinished", "This command is not finished.")
			: Text.tr("console.unfinished_next", "This command is not finished. Next can be: %s", next);
	}

	/** Why the last part did not fit, when there is one clear reason. */
	private static @Nullable Component reason(ParseResults<ClientSuggestionProvider> parsed) {
		Collection<CommandSyntaxException> exceptions = parsed.getExceptions().values();

		if (exceptions.size() != 1) {
			return null;
		}

		CommandSyntaxException exception = exceptions.iterator().next();
		return exception.getType() == CommandSyntaxException.BUILT_IN_EXCEPTIONS.literalIncorrect() ? null : ComponentUtils.fromMessage(exception.getRawMessage());
	}

	/** What can be typed after the part that was understood. */
	private static @Nullable Component next(ClientPacketListener connection, ParseResults<ClientSuggestionProvider> parsed) {
		CommandContextBuilder<ClientSuggestionProvider> last = parsed.getContext().getLastChild();
		return usage(connection, last.getNodes().isEmpty() ? last.getRootNode() : last.getNodes().getLast().getNode());
	}

	private static @Nullable Component usage(ClientPacketListener connection, CommandNode<ClientSuggestionProvider> node) {
		Collection<String> usages = connection.getCommands().getSmartUsage(node, connection.getSuggestionsProvider()).values();

		if (usages.isEmpty()) {
			return null;
		}

		String text = usages.stream().limit(MAX_NEXT).collect(Collectors.joining(", "));
		return Text.plain(usages.size() > MAX_NEXT ? text + ", ..." : text);
	}

	/** A short help for the line that is being typed, or null. */
	public static @Nullable Component help(String typed) {
		ClientPacketListener connection = connection();
		String command = read(typed.stripLeading()).command();

		if (connection == null || !command.contains(" ")) {
			return null;
		}

		ParseResults<ClientSuggestionProvider> parsed = connection.getCommands().parse(command, connection.getSuggestionsProvider());
		return usage(connection, parsed.getContext().findSuggestionContext(command.length()).parent);
	}
}
