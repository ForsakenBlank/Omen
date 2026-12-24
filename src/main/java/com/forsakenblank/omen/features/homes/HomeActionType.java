package com.forsakenblank.omen.features.homes;

import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Typed as the name of a home, or as {@code set}, {@code delete} or {@code list}. */
final class HomeActionType extends SettingType<HomeAction> {
	static final HomeActionType INSTANCE = new HomeActionType();
	/** The name when none is given. */
	static final String NORMAL = "home";

	private static final String SET = "set";
	private static final String DELETE = "delete";
	private static final String LIST = "list";
	private static final Set<String> TAKEN = Set.of(SET, DELETE, LIST);

	private HomeActionType() {
		super("home_action");
	}

	/** No home can have a name that starts with one of the words, because then there would be no way to go there. */
	static boolean isTaken(String name) {
		return TAKEN.contains(name.trim().split("\\s+", 2)[0].toLowerCase(Locale.ROOT));
	}

	@Override
	public HomeAction parse(String text) throws RefusedException {
		String[] parts = text.trim().split("\\s+", 2);
		String rest = parts.length > 1 ? parts[1] : "";

		return switch (parts[0].toLowerCase(Locale.ROOT)) {
			case SET -> new HomeAction.Save(Names.check(rest.isEmpty() ? NORMAL : rest));
			case DELETE -> new HomeAction.Delete(Names.check(rest));
			case LIST -> {
				if (!rest.isEmpty()) {
					throw this.refuse(text);
				}

				yield new HomeAction.ShowAll();
			}
			default -> new HomeAction.Go(Names.check(text));
		};
	}

	@Override
	public String format(HomeAction value) {
		return switch (value) {
			case HomeAction.Go go -> go.name();
			case HomeAction.Save save -> SET + " " + save.name();
			case HomeAction.Delete delete -> DELETE + " " + delete.name();
			case HomeAction.ShowAll all -> LIST;
		};
	}

	@Override
	public Component describe() {
		return Text.tr("type.home_action", "the name of a home, set <name>, delete <name>, or list");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return suggest(builder, List.of());
	}

	/** @param homes the IDs of the homes a player has */
	static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, Collection<String> homes) {
		String typed = builder.getRemainingLowerCase();

		for (String word : List.of(SET, DELETE)) {
			if (typed.startsWith(word + " ")) {
				return SharedSuggestionProvider.suggest(homes, builder.createOffset(builder.getStart() + word.length() + 1));
			}
		}

		return SharedSuggestionProvider.suggest(Stream.concat(homes.stream(), Stream.of(SET, DELETE, LIST)), builder);
	}
}
