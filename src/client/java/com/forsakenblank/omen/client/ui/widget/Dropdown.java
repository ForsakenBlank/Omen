package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import org.jspecify.annotations.Nullable;

/** Shows one choice, and all of them when pressed. */
public class Dropdown<T> extends AbstractButton {
	private static final int PADDING = 5;
	private static final int ARROW_WIDTH = 7;

	private final List<T> choices;
	private final Function<T, Component> name;
	private final Consumer<T> onChange;
	private @Nullable Supplier<T> source;
	private T value;

	public Dropdown(Component label, List<T> choices, T value, Function<T, Component> name, Consumer<T> onChange) {
		super(0, 0, 0, UiButton.HEIGHT, label);
		this.choices = List.copyOf(choices);
		this.value = value;
		this.name = name;
		this.onChange = onChange;
	}

	/** Always shows this value, instead of what was picked last. */
	public Dropdown<T> follow(Supplier<T> source) {
		this.source = source;
		return this;
	}

	private T value() {
		return this.source == null ? this.value : this.source.get();
	}

	@Override
	public void onPress(InputWithModifiers input) {
		Menu.openUnder(
			this.choices.stream().map(choice -> MenuItem.choice(this.name.apply(choice), choice.equals(this.value()), () -> this.pick(choice))).toList(),
			new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight()));
	}

	private void pick(T choice) {
		this.value = choice;
		this.onChange.accept(choice);
	}

	@Override
	protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
		Draw.box(graphics, area, this.active && this.isHovered() ? Theme.hover() : Theme.button(), Draw.showsFocus(this) ? Theme.text() : Theme.line());
		int textY = area.y() + (area.height() - Draw.TEXT_HEIGHT) / 2;
		Draw.text(graphics, this.name.apply(this.value()), area.x() + PADDING, textY, area.width() - 3 * PADDING - ARROW_WIDTH, this.active ? Theme.text() : Theme.textDisabled());

		int arrowX = area.right() - PADDING - ARROW_WIDTH;
		int arrowY = area.y() + area.height() / 2 - 2;

		for (int row = 0; row < 4; row++) {
			graphics.fill(arrowX + row, arrowY + row, arrowX + ARROW_WIDTH - row, arrowY + row + 1, Theme.textMuted());
		}
	}

	@Override
	protected MutableComponent createNarrationMessage() {
		return Component.empty().append(this.getMessage()).append(": ").append(this.name.apply(this.value()));
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
