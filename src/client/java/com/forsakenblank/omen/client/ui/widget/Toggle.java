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

/** A switch that is on or off. It shows the real state, and asks for the other one when pressed. */
public class Toggle extends AbstractButton {
	public static final int WIDTH = 24;
	private static final int TRACK_HEIGHT = 12;

	private final BooleanSupplier state;
	private final Consumer<Boolean> onChange;

	public Toggle(Component label, BooleanSupplier state, Consumer<Boolean> onChange) {
		super(0, 0, WIDTH, UiButton.HEIGHT, label);
		this.state = state;
		this.onChange = onChange;
	}

	public Toggle hint(Component hint) {
		this.setTooltip(Tooltip.create(hint));
		return this;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		this.onChange.accept(!this.state.getAsBoolean());
	}

	@Override
	protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		boolean on = this.state.getAsBoolean();
		Area track = new Area(this.getX(), this.getY() + (this.getHeight() - TRACK_HEIGHT) / 2, WIDTH, TRACK_HEIGHT);
		int border = Draw.showsFocus(this) ? Theme.text() : on ? Theme.accent() : Theme.line();
		Draw.box(graphics, track, on ? Theme.accentSoft() : this.isHovered() ? Theme.hover() : Theme.button(), border);

		Area knob = new Area(on ? track.right() - TRACK_HEIGHT + 2 : track.x() + 2, track.y() + 2, TRACK_HEIGHT - 4, TRACK_HEIGHT - 4);
		int colour = !this.active ? Theme.textDisabled() : on ? Theme.accent() : Theme.textMuted();
		graphics.fill(knob.x(), knob.y(), knob.right(), knob.bottom(), colour);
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
