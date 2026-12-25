package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.KeyBind;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/** One pin on Home. A click runs it, dragging moves it and a right click opens its menu. */
final class PinWidget extends AbstractWidget {
	/** How far the mouse has to move before it counts as dragging. */
	private static final double DRAG_START = 4;
	/** How many names are shown when pointing at a folder. */
	private static final int MOST_NAMES = 8;

	private final PinBoard board;
	private final Pin pin;
	private double pressedX;
	private double pressedY;

	PinWidget(PinBoard board, Pin pin) {
		super(0, 0, 0, 0, pin.name());
		this.board = board;
		this.pin = pin;
	}

	Pin pin() {
		return this.pin;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		this.pressedX = event.x();
		this.pressedY = event.y();
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double byX, double byY) {
		if (!this.board.isMoving(this) && Math.hypot(event.x() - this.pressedX, event.y() - this.pressedY) >= DRAG_START) {
			this.board.startMoving(this, this.pressedX - this.getX(), this.pressedY - this.getY());
		}

		if (this.board.isMoving(this)) {
			this.board.moveTo(event.x(), event.y());
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		if (this.board.isMoving(this)) {
			this.board.drop();
		} else if (this.isMouseOver(event.x(), event.y())) {
			this.run();
		}
	}

	private void run() {
		playButtonClickSound(Minecraft.getInstance().getSoundManager());
		Actions.run(this.pin);
	}

	/** The sound comes when it runs, and not when it is picked up. */
	@Override
	public void playDownSound(SoundManager sounds) {
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isSelection()) {
			this.run();
			return true;
		}

		if (event.key() == GLFW.GLFW_KEY_MENU || event.key() == GLFW.GLFW_KEY_F10 && event.hasShiftDown()) {
			this.board.openMenu(this.pin, this.getX() + this.getWidth() / 2.0, this.getY() + this.getHeight() / 2.0);
			return true;
		}

		return false;
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());

		if (this.board.isMoving(this)) {
			graphics.renderOutline(area.x(), area.y(), area.width(), area.height(), Theme.line());
			return;
		}

		this.drawTile(graphics, area, this.isHovered());

		if (this.isHovered() && !this.board.isMoving()) {
			this.handleCursor(graphics);
			graphics.setComponentTooltipForNextFrame(Draw.font(), this.describe(), mouseX, mouseY);
		}
	}

	void drawTile(GuiGraphics graphics, Area area, boolean pointed) {
		Feature feature = this.pin.target instanceof PinTarget.OfFeature target ? target.feature() : null;
		ClientState.Status status = feature == null ? null : ClientState.status(feature);
		MacroRunner.Run run = this.pin.target instanceof PinTarget.OfMacro of && of.macro() != null ? MacroRunner.runOf(of.macro()) : null;
		boolean on = status != null && status.on() || run != null;
		Draw.box(graphics, area, pointed ? Theme.hover() : Theme.panel(), Draw.showsFocus(this) ? Theme.text() : on ? Theme.accent() : Theme.line());

		if (on) {
			graphics.fill(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, Theme.accentSoft());
		}

		int iconX = area.x() + (area.width() - Draw.ICON_SIZE) / 2;
		int iconY = area.y() + 6;
		Draw.icon(graphics, this.pin.icon(), iconX, iconY);

		boolean available = this.pin.target.available();
		boolean waiting = status != null && status.cooldownLeft() > 0;

		if (!available || waiting) {
			graphics.fill(iconX, iconY, iconX + Draw.ICON_SIZE, iconY + Draw.ICON_SIZE, Theme.unavailable());
		}

		if (waiting) {
			Draw.centredText(graphics, Text.plain(Times.brief(status.cooldownLeft())), area.x() + area.width() / 2, iconY + 4, area.width() - 4, Theme.text());
		}

		String mark = this.pin.target instanceof PinTarget.OfFolder of ? String.valueOf(of.folder().pins.size()) : run != null ? run.progress() : "";
		Draw.rightText(graphics, Text.plain(mark), area.right() - 3, area.y() + 3, area.width() / 2, run != null ? Theme.accent() : Theme.textMuted());

		if (this.pin.target instanceof PinTarget.OfFeature target && target.ask()) {
			Draw.rightText(graphics, Component.literal("?"), area.right() - 3, area.y() + 3, 8, Theme.textMuted());
		}

		Draw.centredText(graphics, this.pin.name(), area.x() + area.width() / 2, area.bottom() - Draw.TEXT_HEIGHT - 4, area.width() - 4,
			available ? Theme.text() : Theme.textDisabled());
	}

	private List<Component> describe() {
		List<Component> lines = new ArrayList<>();
		lines.add(this.pin.name());
		lines.add(Text.muted(this.pin.customName.isEmpty()
			? this.pin.target.kind()
			: Component.empty().append(this.pin.target.kind()).append(": ").append(this.pin.target.name())));

		KeyBind bind = ClientData.keyOf(this.pin.target);

		if (bind != null) {
			lines.add(Text.muted(Text.tr("ui.pin.has_key", "Key: %s", bind.keys.displayName())));
		}

		if (this.pin.target instanceof PinTarget.OfFolder of) {
			of.folder().pins.stream().limit(MOST_NAMES).forEach(inside -> lines.add(Text.muted(Component.literal("- ").append(inside.name()))));

			if (of.folder().pins.size() > MOST_NAMES) {
				lines.add(Text.muted(Text.tr("ui.folder.more", "and %s more", of.folder().pins.size() - MOST_NAMES)));
			}
		}

		if (!this.pin.target.available()) {
			lines.add(Text.bad(Text.tr("ui.pin.unavailable", "You cannot use this here.")));
		}

		return lines;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
