package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.core.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A small box that can be ticked, with a short text next to it. Shows the real state, and asks for the other one when pressed. */
public final class TickBox extends AbstractButton {
	private static final int BOX = 10;
	private static final int GAP = 3;

	private final BooleanSupplier state;
	private final Consumer<Boolean> onChange;

	public TickBox(Component label, BooleanSupplier state, Consumer<Boolean> onChange) {
		super(0, 0, BOX + GAP + Draw.font().width(label) + 2, UiButton.HEIGHT, label);
		this.state = state;
		this.onChange = onChange;
	}

	public TickBox hint(Component hint) {
		this.setTooltip(Tooltip.create(hint));
		return this;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		this.onChange.accept(!this.state.getAsBoolean());
	}

	@Override
	protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		boolean ticked = this.state.getAsBoolean();
		Area box = new Area(this.getX(), this.getY() + (this.getHeight() - BOX) / 2, BOX, BOX);
		int border = Draw.showsFocus(this) ? Theme.text() : ticked ? Theme.accent() : Theme.textMuted();
		Draw.box(graphics, box, this.active && this.isHovered() ? Theme.hover() : Theme.field(), border);

		if (ticked) {
			Area mark = box.inset(2);
			graphics.fill(mark.x(), mark.y(), mark.right(), mark.bottom(), this.active ? Theme.accent() : Theme.textDisabled());
		}

		Draw.text(graphics, this.getMessage(), box.right() + GAP, this.getY() + (this.getHeight() - Draw.TEXT_HEIGHT) / 2, this.getWidth(),
			this.active ? Theme.text() : Theme.textDisabled());
	}

	@Override
	protected MutableComponent createNarrationMessage() {
		return Component.empty().append(this.getMessage()).append(": ")
			.append(this.state.getAsBoolean() ? Text.tr("ui.on", "On") : Text.tr("ui.off", "Off"));
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
