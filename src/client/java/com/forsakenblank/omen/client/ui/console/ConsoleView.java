package com.forsakenblank.omen.client.ui.console;

import com.forsakenblank.omen.client.console.ConsoleLog;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.Scroller;

import java.util.List;

import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Style;

import org.jspecify.annotations.Nullable;

/** What the console answered, newest at the bottom. Text that can be clicked in chat can be clicked here too. */
public final class ConsoleView extends AbstractWidget {
	private final Scroller scroller = new Scroller();
	private List<ConsoleLines.Line> lines = List.of();
	private int shownRevision = -1;
	private int shownWidth;

	public ConsoleView() {
		super(0, 0, 0, 0, CommonComponents.EMPTY);
	}

	private void refresh() {
		int width = this.getWidth() - Scroller.BAR_WIDTH;
		boolean changed = this.shownRevision != ConsoleLog.revision() || this.shownWidth != width;
		boolean follow = this.scroller.atEnd();

		if (changed) {
			this.shownRevision = ConsoleLog.revision();
			this.shownWidth = width;
			this.lines = ConsoleLines.cut(width);
		}

		this.scroller.resize(new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight()), this.lines.size() * Draw.LINE_HEIGHT);

		if (follow) {
			this.scroller.toEnd();
		}
	}

	private void draw(ActiveTextCollector text) {
		int bottom = this.getBottom();
		int height = this.lines.size() * Draw.LINE_HEIGHT;
		// A few lines stay at the bottom, next to where the next command is typed.
		int top = height < this.getHeight() ? bottom - height : this.getY() - this.scroller.offset();

		for (int i = 0; i < this.lines.size(); i++) {
			int y = top + i * Draw.LINE_HEIGHT;

			if (y + Draw.LINE_HEIGHT > this.getY() && y < bottom) {
				ConsoleLines.Line line = this.lines.get(i);
				text.accept(this.getX() + line.indent(), y + 1, line.text());
			}
		}
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.refresh();
		graphics.enableScissor(this.getX(), this.getY(), this.getRight(), this.getBottom());
		// The text looks at the real mouse, also when something lies on top of this.
		this.draw(graphics.textRenderer(this.isHovered() ? GuiGraphics.HoveredTextEffects.TOOLTIP_AND_CURSOR : GuiGraphics.HoveredTextEffects.NONE));
		graphics.disableScissor();
		this.scroller.draw(graphics);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (this.scroller.press(event.x(), event.y())) {
			return;
		}

		ActiveTextCollector.ClickableStyleFinder finder = new ActiveTextCollector.ClickableStyleFinder(Draw.font(), (int) event.x(), (int) event.y());
		this.draw(finder);
		Style style = finder.result();

		UiScreen screen = UiScreen.current();

		if (screen != null && style != null && style.getClickEvent() != null) {
			screen.clickText(style.getClickEvent());
		}
	}

	/** There is nothing to do here with the keyboard. */
	@Override
	public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double byX, double byY) {
		if (this.scroller.held()) {
			this.scroller.drag(event.y());
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		this.scroller.release();
	}

	@Override
	public boolean mouseScrolled(double x, double y, double byX, double byY) {
		return this.scroller.wheel(byY);
	}

	/** Scrolls by most of what can be seen, up or down. */
	void page(int direction) {
		this.scroller.moveBy(direction * Math.max(Draw.LINE_HEIGHT, this.getHeight() - Draw.LINE_HEIGHT));
	}

	void toEnd() {
		this.scroller.toEnd();
	}

	@Override
	public void playDownSound(SoundManager sounds) {
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
