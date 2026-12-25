package com.forsakenblank.omen.client.ui.setting;

import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.page.RecipesPage;
import com.forsakenblank.omen.client.ui.pick.Entries;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.NumberField;
import com.forsakenblank.omen.client.ui.widget.Suggester;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Debuff;
import com.forsakenblank.omen.feature.DebuffType;
import com.forsakenblank.omen.items.AbilityType;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Choice;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.ColourType;
import com.forsakenblank.omen.setting.LinesType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.RecipeIdType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.SettingType;
import com.forsakenblank.omen.setting.TextType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Makes the widget that belongs to the type of a setting. It always shows what is on the server, and asks for a change when it is used. */
final class SettingEditors {
	private static final int MAX_LENGTH = 200;

	private SettingEditors() {
	}

	/** @param refresh has to run after the value changed */
	record Editor(AbstractWidget widget, Runnable refresh) {
		private Editor(AbstractWidget widget) {
			this(widget, () -> { });
		}
	}

	/** @param suggestions what can be typed, for a text whose type does not know that. Null for what the type suggests */
	@SuppressWarnings("unchecked")
	static <T> Editor create(SettingType<T> type, Component label, Supplier<T> value, Consumer<T> onChange, Suggester.@Nullable Source suggestions) {
		return switch (type) {
			case BooleanType bool -> new Editor(new Toggle(label, (() -> (Boolean) value.get()), on -> onChange.accept((T) on)));
			case ChoiceType<?> choice -> new Editor(dropdown((List<T>) choice.choices, label, value, onChange));
			case WholeType whole -> new Editor(new NumberField(label, whole, (Supplier<Integer>) value, (Consumer<Integer>) onChange));
			case ColourType colour -> new Editor(new ColourField(label, (Supplier<Integer>) value, (Consumer<Integer>) onChange));
			case RegistryType<T> registry -> pickButton(registry, label, value, onChange);
			case AbilityType ability -> pickButton(type, label, value, onChange);
			case ListType<?> list when list.entry == DebuffType.INSTANCE -> {
				DebuffEditor editor = new DebuffEditor((Supplier<List<Debuff>>) value, (Consumer<List<Debuff>>) onChange);
				yield new Editor(editor, editor::refresh);
			}
			case ListType<?> list when list.entry == RecipeIdType.INSTANCE -> recipesButton((Supplier<List<Object>>) value);
			case ListType<?> list -> listButton((ListType<Object>) list, label, (Supplier<List<Object>>) value, (Consumer<List<Object>>) onChange);
			default -> new Editor(textField(type, label, value, onChange, suggestions));
		};
	}

	private static <T> AbstractWidget dropdown(List<T> choices, Component label, Supplier<T> value, Consumer<T> onChange) {
		return new Dropdown<>(label, choices, value.get(), choice -> ((Choice) choice).displayName(), onChange).follow(value);
	}

	private static <T> AbstractWidget textField(SettingType<T> type, Component label, Supplier<T> value, Consumer<T> onChange, Suggester.@Nullable Source suggestions) {
		int length = type instanceof TextType text ? text.maxLength : type instanceof LinesType lines ? lines.longest() : MAX_LENGTH;
		return new ValueField(label, length, () -> type.format(value.get()), typed -> onChange.accept(type.parse(typed)))
			.suggest(suggestions != null ? suggestions : (text, cursor) -> type.suggest(new SuggestionsBuilder(text.substring(0, cursor), 0)), suggestions != null);
	}

	/** A button with what is picked now. */
	private static <T> Editor pickButton(SettingType<T> type, Component label, Supplier<T> value, Consumer<T> onChange) {
		UiButton button = new UiButton(Component.empty(), () -> Entries.pick(type, label, onChange));
		Runnable refresh = () -> {
			button.setMessage(Entries.name(type, value.get()));
			button.picture(Entries.picture(value.get()));
		};
		refresh.run();
		return new Editor(button, refresh);
	}

	/** There are far too many for a popup, so they have a page of their own. */
	private static Editor recipesButton(Supplier<List<Object>> value) {
		UiButton button = new UiButton(Component.empty(), () -> Actions.open(new RecipesPage()));
		Runnable refresh = () -> button.setMessage(Text.tr("ui.recipe.count", "%s switched off...", value.get().size()));
		refresh.run();
		return new Editor(button, refresh);
	}

	private static <E> Editor listButton(ListType<E> type, Component label, Supplier<List<E>> value, Consumer<List<E>> onChange) {
		UiButton button = new UiButton(Component.empty(), () -> UiScreen.show(new ListPopup<>(label, type, value.get(), onChange)));
		Runnable refresh = () -> {
			List<E> now = value.get();
			button.setMessage(switch (now.size()) {
				case 0 -> Text.tr("ui.list.nothing", "Empty. Change...");
				case 1 -> Component.empty().append(Entries.name(type.entry, now.getFirst())).append("...");
				default -> Text.tr("ui.list.count", "%s entries...", now.size());
			});
		};
		refresh.run();
		return new Editor(button, refresh);
	}
}
