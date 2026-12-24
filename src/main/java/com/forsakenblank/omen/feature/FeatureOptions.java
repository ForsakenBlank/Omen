package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import org.jspecify.annotations.Nullable;

/** The options someone gave when using a feature. Typed with spaces in between, and the last one may contain spaces. */
public final class FeatureOptions {
	static final FeatureOptions NONE = new FeatureOptions("");

	private final Map<FeatureOption<?>, Object> values = new HashMap<>();
	private final String text;

	private FeatureOptions(String text) {
		this.text = text;
	}

	static FeatureOptions parse(Feature feature, String text) throws RefusedException {
		FeatureOptions result = new FeatureOptions(text.trim());
		List<FeatureOption<?>> options = feature.options();

		if (options.isEmpty()) {
			if (!result.text.isEmpty()) {
				throw new RefusedException(Text.tr("feature.no_options", "%s has no options. Remove: %s", feature.name(), result.text));
			}

			return result;
		}

		String[] parts = result.text.isEmpty() ? new String[0] : result.text.split("\\s+", options.size());

		for (int i = 0; i < options.size(); i++) {
			FeatureOption<?> option = options.get(i);

			if (i < parts.length) {
				result.values.put(option, option.type().parse(parts[i]));
			} else if (option.required()) {
				throw new RefusedException(Text.tr("feature.missing_option", "%s also needs: %s.", feature.name(), option.displayName()));
			}
		}

		return result;
	}

	public static CompletableFuture<Suggestions> suggest(Feature feature, SuggestionsBuilder builder) {
		List<FeatureOption<?>> options = feature.options();

		if (options.isEmpty()) {
			return builder.buildFuture();
		}

		String typed = builder.getRemaining();
		int index = 0;
		int start = 0;

		while (index < options.size() - 1) {
			int space = typed.indexOf(' ', start);

			if (space < 0) {
				break;
			}

			start = space + 1;
			index++;
		}

		return options.get(index).type().suggest(builder.createOffset(builder.getStart() + start));
	}

	@SuppressWarnings("unchecked")
	public <T> @Nullable T get(FeatureOption<T> option) {
		return (T) this.values.get(option);
	}

	/** What was typed, so that it can be used again. */
	public String text() {
		return this.text;
	}
}
