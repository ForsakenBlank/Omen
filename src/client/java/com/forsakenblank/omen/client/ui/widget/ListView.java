package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import org.jspecify.annotations.Nullable;

/** A scrolling list or grid of things to pick from. Only draws what can be seen, so it can hold thousands. */
public abstract class ListView<T> extends AbstractWidget {
	private final int entryHeight;
	private final Function<T, Component> name;
	private final Consumer<T> onPick;
	private final Scroller scroller = new Scroller();
	private List<T> entries = List.of();
	/** The one the keyboard is on. */
	private int selected;

	protected ListView(int entryHeight, Function<T, Component> name, Consumer<T> onPick) {
		super(0, 0, 0, 0, CommonComponents.EMPTY);
		this.entryHeight = entryHeight;
		this.name = name;
		this.onPick = onPick;
	}

	protected abstract void drawEntry(GuiGraphics graphics, T entry, Area area, boolean pointed);

	/** How many are next to each other. */
	protected int columns() {
		return 1;
	}

	/** Shown while pointing at one. */
	protected @Nullable Component hint(T entry) {
		return null;
	}

	/** Something that is shown but cannot be picked. */
	protected boolean canPick(T entry) {
		return true;
	}

	public final void setEntries(List<T> entries) {
		this.updateEntries(entries);
		this.selected = 0;
		this.scroller.moveTo(0);
	}

	/** Changes the entries without scrolling back to the top. */
	public final void updateEntries(List<T> entries) {
		this.entries = List.copyOf(entries);
		this.selected = Math.max(0, Math.min(this.selected, entries.size() - 1));
	}

	public final int heightFor(int count) {
		return Mth.positiveCeilDiv(count, this.columns()) * this.entryHeight;
	}

	/** Where an entry is, on the screen. */
	protected final Area areaOf(int index) {
		int columns = this.columns();
		int width = (this.getWidth() - Scroller.BAR_WIDTH) / columns;
		return new Area(this.getX() + index % columns * width, this.getY() + index / columns * this.entryHeight - this.scroller.offset(), width, this.entryHeight);
	}

	private int indexAt(double x, double y) {
		if (!this.isMouseOver(x, y)) {
			return -1;
		}

		int columns = this.columns();
		int column = (int) (x - this.getX()) / Math.max(1, (this.getWidth() - Scroller.BAR_WIDTH) / columns);
		int index = (int) (y - this.getY() + this.scroller.offset()) / this.entryHeight * columns + column;
		return column < columns && index < this.entries.size() ? index : -1;
	}

	private void pick(int index) {
		if (index >= 0 && index < this.entries.size() && this.canPick(this.entries.get(index))) {
			this.selected = index;
			this.onPick.accept(this.entries.get(index));
		}
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.scroller.resize(new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight()), this.heightFor(this.entries.size()));
		int pointed = this.isHovered() && !this.scroller.held() ? this.indexAt(mouseX, mouseY) : -1;
		int first = this.scroller.offset() / this.entryHeight * this.columns();
		graphics.enableScissor(this.getX(), this.getY(), this.getRight(), this.getBottom());

		for (int index = first; index < this.entries.size(); index++) {
			Area area = this.areaOf(index);

			if (area.y() >= this.getBottom()) {
				break;
			}

			this.drawEntry(graphics, this.entries.get(index), area, index == pointed || Draw.showsFocus(this) && index == this.selected);
		}

		graphics.disableScissor();
		this.scroller.draw(graphics);

		if (pointed >= 0) {
			Component hint = this.hint(this.entries.get(pointed));

			if (hint != null) {
				graphics.setTooltipForNextFrame(Draw.font(), Draw.font().split(hint, 170), mouseX, mouseY);
			}

			if (this.canPick(this.entries.get(pointed))) {
				this.handleCursor(graphics);
			}
		}
	}

	/** The usual background of an entry. */
	protected static void drawRow(GuiGraphics graphics, Area area, boolean pointed) {
		if (pointed) {
			graphics.fill(area.x(), area.y(), area.right(), area.bottom(), Theme.hover());
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!this.isActive() || event.button() != 0) {
			return false;
		}

		if (this.scroller.press(event.x(), event.y())) {
			return true;
		}

		int index = this.indexAt(event.x(), event.y());

		if (index < 0 || !this.canPick(this.entries.get(index))) {
			return false;
		}

		playButtonClickSound(Minecraft.getInstance().getSoundManager());
		this.pick(index);
		return true;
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

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.entries.isEmpty()) {
			return false;
		}

		if (event.isSelection()) {
			this.pick(this.selected);
			return true;
		}

		int columns = this.columns();
		int step = event.isDown() ? columns : event.isUp() ? -columns : columns > 1 && event.isRight() ? 1 : columns > 1 && event.isLeft() ? -1 : 0;
		int target = this.selected + step;

		// At an end, the arrow keys go on to the next widget.
		if (step == 0 || target < 0 || target >= this.entries.size()) {
			return false;
		}

		this.selected = target;
		int row = target / columns;
		this.scroller.reveal(row * this.entryHeight, (row + 1) * this.entryHeight);
		return true;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		if (this.selected < this.entries.size()) {
			output.add(NarratedElementType.TITLE, this.name.apply(this.entries.get(this.selected)));
		}
	}
}
