package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.SettingType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** A fighting style and how many have it, typed as "diver 2". The count is 1 when it is left out. Basic soldiers are counted somewhere else. */
public final class StyleAmountType extends SettingType<StyleAmountType.StyleAmount> {
	private static final WholeType COUNT = new WholeType(0, NullSettings.MOST);
	public static final StyleAmountType INSTANCE = new StyleAmountType();
	public static final ListType<StyleAmount> LIST = new ListType<>("null_style_amounts", INSTANCE, NullStyle.SPECIAL.size(), StyleAmount::style);

	public record StyleAmount(NullStyle style, int count) {
	}

	private StyleAmountType() {
		super("null_style_amount");
	}

	@Override
	public StyleAmount parse(String text) throws RefusedException {
		String[] parts = text.trim().split("\\s+");

		for (NullStyle style : NullStyle.SPECIAL) {
			if (parts.length <= 2 && style.id().equalsIgnoreCase(parts[0])) {
				return new StyleAmount(style, parts.length == 2 ? COUNT.parse(parts[1]) : 1);
			}
		}

		throw this.refuse(text);
	}

	@Override
	public String format(StyleAmount value) {
		return value.style().id() + " " + value.count();
	}

	@Override
	public Component describe() {
		return Text.tr("type.null_style_amount", "a fighting style and how many, such as diver 2. The styles are: %s", NullStyle.SPECIAL.stream().map(NullStyle::id).collect(Collectors.joining(", ")));
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		String typed = builder.getRemaining();
		int space = typed.lastIndexOf(' ');
		return space < 0
			? SharedSuggestionProvider.suggest(NullStyle.SPECIAL.stream().map(NullStyle::id), builder)
			: SharedSuggestionProvider.suggest(List.of("1", "2", "5"), builder.createOffset(builder.getStart() + space + 1));
	}
}
