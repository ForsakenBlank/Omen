package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureOption;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import org.jspecify.annotations.Nullable;

/** A field for every option of a feature, such as its target. */
final class OptionFields {
	private static final int MAX_LENGTH = 200;

	private final Feature feature;
	private final List<TextField> fields = new ArrayList<>();

	/** @param typed the options as they are typed after the level */
	OptionFields(Form form, Feature feature, String typed) {
		this.feature = feature;
		List<FeatureOption<?>> options = feature.options();
		String[] parts = typed.isBlank() || options.isEmpty() ? new String[0] : typed.trim().split("\\s+", options.size());

		for (int i = 0; i < options.size(); i++) {
			FeatureOption<?> option = options.get(i);
			TextField field = new TextField(option.displayName(), MAX_LENGTH)
				.suggest((text, cursor) -> option.type().suggest(new SuggestionsBuilder(text.substring(0, cursor), 0)), true);
			field.setQuietly(i < parts.length ? parts[i] : "");
			this.fields.add(form.row(option.displayName(), field));
		}
	}

	/** The field to start in, or null when there are no options. */
	@Nullable TextField first() {
		return this.fields.isEmpty() ? null : this.fields.getFirst();
	}

	/** Puts them behind each other, the way they are typed. */
	String read(boolean needsRequired) throws RefusedException {
		List<FeatureOption<?>> options = this.feature.options();
		List<String> values = this.fields.stream().map(field -> field.getValue().trim()).toList();
		int last = -1;

		for (int i = 0; i < values.size(); i++) {
			if (!values.get(i).isEmpty()) {
				options.get(i).type().parse(values.get(i));
				last = i;
			} else if (needsRequired && options.get(i).required()) {
				throw this.missing(options.get(i));
			}
		}

		// They are told apart by their place, so none can be skipped.
		for (int i = 0; i < last; i++) {
			if (values.get(i).isEmpty()) {
				throw this.missing(options.get(i));
			}
		}

		return String.join(" ", values.subList(0, last + 1));
	}

	private RefusedException missing(FeatureOption<?> option) {
		return new RefusedException(Text.tr("feature.missing_option", "%s also needs: %s.", this.feature.name(), option.displayName()));
	}
}
