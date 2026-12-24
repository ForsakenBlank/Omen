package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;

import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** A button with text, and an icon if it has one. */
public class UiButton extends AbstractButton {
	public static final int HEIGHT = 16;
	private static final int PADDING = 5;
	private static final int ICON_GAP = 3;

	private final Runnable action;
	private Look look = Look.NORMAL;
	private BooleanSupplier selected = () -> false;
	private @Nullable Picture picture;

	public UiButton(Component label, Runnable action) {
		super(0, 0, 0, HEIGHT, label);
		this.action = action;
	}

	public enum Look {
		NORMAL,
		/** The main thing to do. */
		PRIMARY,
		/** Something that takes things away. */
		DANGER
	}

	public UiButton look(Look look) {
		this.look = look;
		return this;
	}

	/** Shows it as chosen or on while this is true. */
	public UiButton selected(BooleanSupplier selected) {
		this.selected = selected;
		return this;
	}

	public UiButton picture(@Nullable Picture picture) {
		this.picture = picture;
		return this;
	}

	public UiButton hint(Component hint) {
		this.setTooltip(Tooltip.create(hint));
		return this;
	}

	/** The width that fits its text. */
	public int preferredWidth() {
		int icon = this.picture == null ? 0 : Draw.ICON_SIZE + ICON_GAP;
		return Draw.font().width(this.getMessage()) + 2 * PADDING + icon;
	}

	/** Clicking it does not take the keyboard away from where the player is typing. */
	@Override
	public boolean shouldTakeFocusAfterInteraction() {
		return false;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		this.action.run();
	}

	@Override
	protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		boolean chosen = this.selected.getAsBoolean();
		boolean pointed = this.active && this.isHovered();
		int fill = switch (this.look) {
			case NORMAL, PRIMARY -> pointed ? Theme.hover() : Theme.button();
			case DANGER -> pointed ? Theme.dangerHover() : Theme.danger();
		};
		int border = Draw.showsFocus(this) ? Theme.text() : chosen || this.active && this.look == Look.PRIMARY ? Theme.accent() : Theme.line();
		Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
		Draw.box(graphics, area, fill, border);

		if (chosen) {
			graphics.fill(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, Theme.accentSoft());
		}

		int colour = this.active ? Theme.text() : Theme.textDisabled();
		int textY = area.y() + (area.height() - Draw.TEXT_HEIGHT) / 2;

		if (this.picture == null) {
			Draw.centredText(graphics, this.getMessage(), area.x() + area.width() / 2, textY, area.width() - 4, colour);
		} else {
			this.picture.draw(graphics, area.x() + PADDING, area.y() + (area.height() - Draw.ICON_SIZE) / 2);
			int textX = area.x() + PADDING + Draw.ICON_SIZE + ICON_GAP;
			Draw.text(graphics, this.getMessage(), textX, textY, area.right() - 2 - textX, colour);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
