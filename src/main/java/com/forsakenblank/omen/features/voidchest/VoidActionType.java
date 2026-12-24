package com.forsakenblank.omen.features.voidchest;

import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.SettingType;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Typed as a page number, or as one of the words with what belongs to it, such as {@code rename 3 Ores}. */
final class VoidActionType extends SettingType<VoidAction> {
	static final VoidActionType INSTANCE = new VoidActionType();

	private static final String LIST = "list";
	private static final String RENAME = "rename";
	private static final String ICON = "icon";
	private static final String SEARCH = "search";
	private static final String DEPOSIT = "deposit";

	private VoidActionType() {
		super("void_action");
	}

	@Override
	public VoidAction parse(String text) throws RefusedException {
		String[] parts = text.trim().split("\\s+", 2);
		String rest = parts.length > 1 ? parts[1] : "";

		return switch (parts[0].toLowerCase(Locale.ROOT)) {
			case LIST -> this.alone(text, rest, new VoidAction.ShowPages());
			case DEPOSIT -> this.alone(text, rest, new VoidAction.Deposit());
			case SEARCH -> {
				if (rest.isBlank()) {
					throw this.refuse(text);
				}

				yield new VoidAction.Search(rest);
			}
			case RENAME -> {
				String[] pageAndName = rest.split("\\s+", 2);
				yield new VoidAction.Rename(this.page(pageAndName[0], text), pageAndName.length > 1 ? Names.check(pageAndName[1]) : "");
			}
			case ICON -> {
				String[] pageAndItem = rest.split("\\s+", 2);
				yield new VoidAction.SetIcon(this.page(pageAndItem[0], text), pageAndItem.length > 1 ? RegistryType.ITEM.parse(pageAndItem[1]) : null);
			}
			default -> this.alone(text, rest, new VoidAction.Open(this.page(parts[0], text)));
		};
	}

	private VoidAction alone(String text, String rest, VoidAction action) throws RefusedException {
		if (!rest.isEmpty()) {
			throw this.refuse(text);
		}

		return action;
	}

	private int page(String number, String text) throws RefusedException {
		if (!number.matches("\\d{1,4}")) {
			throw this.refuse(text);
		}

		return Integer.parseInt(number);
	}

	@Override
	public String format(VoidAction value) {
		return switch (value) {
			case VoidAction.Open open -> String.valueOf(open.page());
			case VoidAction.ShowPages pages -> LIST;
			case VoidAction.Deposit deposit -> DEPOSIT;
			case VoidAction.Search search -> SEARCH + " " + search.text();
			case VoidAction.Rename rename -> (RENAME + " " + rename.page() + " " + rename.name()).trim();
			case VoidAction.SetIcon icon -> ICON + " " + icon.page() + (icon.icon() == null ? "" : " " + RegistryType.ITEM.format(icon.icon()));
		};
	}

	@Override
	public Component describe() {
		return Text.tr("type.void_action", "a page number, list, deposit, search <item>, rename <page> <name>, or icon <page> <item>");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return suggest(builder, VoidChest.MOST_PAGES);
	}

	static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, int pages) {
		String typed = builder.getRemainingLowerCase();
		List<String> numbers = IntStream.rangeClosed(1, pages).mapToObj(String::valueOf).toList();
		int space = typed.indexOf(' ');

		if (space < 0) {
			return SharedSuggestionProvider.suggest(Stream.concat(Stream.of(DEPOSIT, ICON, LIST, RENAME, SEARCH), numbers.stream()), builder);
		}

		String word = typed.substring(0, space);
		int second = typed.indexOf(' ', space + 1);

		if (word.equals(SEARCH)) {
			return RegistryType.ITEM.suggest(builder.createOffset(builder.getStart() + space + 1));
		} else if ((word.equals(RENAME) || word.equals(ICON)) && second < 0) {
			return SharedSuggestionProvider.suggest(numbers, builder.createOffset(builder.getStart() + space + 1));
		} else if (word.equals(ICON)) {
			return RegistryType.ITEM.suggest(builder.createOffset(builder.getStart() + second + 1));
		}

		return builder.buildFuture();
	}
}
