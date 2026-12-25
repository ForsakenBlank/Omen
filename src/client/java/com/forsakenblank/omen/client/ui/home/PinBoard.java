package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.Cell;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.console.MiniConsole;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.ScrollPanel;
import com.forsakenblank.omen.client.ui.widget.Scroller;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jspecify.annotations.Nullable;

/** The pins on Home. */
final class PinBoard extends ScrollPanel {
	private static final int CELL_WIDTH = 62;
	private static final int CELL_HEIGHT = 46;
	private static final int GAP = 4;
	/** Holding a pin this close to the top or bottom scrolls. */
	private static final int SCROLL_EDGE = 12;
	private static final int SCROLL_SPEED = 6;

	private final Runnable onChange;
	private final List<PinWidget> pins = new ArrayList<>();
	private Map<Pin, Cell> cells = Map.of();
	/** The part in a corner that lies behind the mini command line. */
	private Area cover = Area.NOTHING;
	private int columns = 1;

	private @Nullable PinWidget moving;
	private double grabX;
	private double grabY;
	private double mouseX;
	private double mouseY;

	/** @param onChange what to do after something about Home itself changed */
	PinBoard(Runnable onChange) {
		this.onChange = onChange;
		this.refresh();
	}

	/** Makes the widgets again after pins were added, changed or removed. */
	void refresh() {
		this.moving = null;
		this.clear();
		this.pins.clear();

		for (Pin pin : ClientData.PINS) {
			this.pins.add(this.add(new PinWidget(this, pin)));
		}
	}

	void setCover(Area cover) {
		this.cover = cover;
	}

	// Cells

	private int left() {
		return (this.getWidth() - Scroller.BAR_WIDTH - this.columns * CELL_WIDTH + GAP) / 2;
	}

	@Override
	protected int arrangeContent(int width) {
		this.columns = Math.max(1, (width + GAP) / CELL_WIDTH);
		HomeLayout.resize(this.columns, this::isCovered);
		this.cells = HomeLayout.arrange();
		int rows = 0;

		for (PinWidget pin : this.pins) {
			Area place = this.placeOf(this.cells.get(pin.pin()));
			this.place(pin, place.x(), place.y(), place.width(), place.height());
			rows = Math.max(rows, this.cells.get(pin.pin()).row() + 1);
		}

		int height = rows * CELL_HEIGHT;
		// Leaves room to scroll the last pins out from behind the mini command line.
		boolean coversEnd = this.cover.height() > 0 && this.cover.bottom() >= this.getBottom() && this.cover.y() > this.getY();
		return height > this.getHeight() && coversEnd ? height + this.cover.height() : height;
	}

	/** Where a cell is, counted from the top left of the content. */
	private Area placeOf(Cell cell) {
		return new Area(this.left() + cell.column() * CELL_WIDTH, cell.row() * CELL_HEIGHT, CELL_WIDTH - GAP, CELL_HEIGHT - GAP);
	}

	private boolean isCovered(Cell cell) {
		Area place = this.placeOf(cell);
		return new Area(this.getX() + place.x(), this.getY() + place.y(), place.width(), place.height()).overlaps(this.cover);
	}

	private Cell cellAt(double x, double y) {
		return new Cell(
			(int) Math.floor((x - this.getX() - this.left()) / CELL_WIDTH),
			(int) Math.floor((y - this.getY() + this.scroller.offset()) / CELL_HEIGHT));
	}

	// Moving

	boolean isMoving() {
		return this.moving != null;
	}

	boolean isMoving(PinWidget pin) {
		return this.moving == pin;
	}

	void startMoving(PinWidget pin, double grabX, double grabY) {
		this.moving = pin;
		this.grabX = grabX;
		this.grabY = grabY;
	}

	void moveTo(double x, double y) {
		this.mouseX = x;
		this.mouseY = y;
	}

	/** Where the held pin would go, or null when it cannot go there. */
	private @Nullable Cell target() {
		if (!this.area().contains(this.mouseX, this.mouseY) || this.cover.contains(this.mouseX, this.mouseY)) {
			return null;
		}

		Cell cell = this.cellAt(this.mouseX, this.mouseY);
		return HomeLayout.fits(cell) ? cell : null;
	}

	/** Lets go of the held pin. When there is one already, they switch places. */
	void drop() {
		PinWidget held = this.moving;
		Cell target = this.target();
		this.moving = null;

		if (held == null || target == null) {
			return;
		}

		Cell from = this.cells.get(held.pin());

		for (Map.Entry<Pin, Cell> entry : this.cells.entrySet()) {
			if (entry.getValue().equals(target)) {
				entry.getKey().cell = from;
			}
		}

		held.pin().cell = target;
		ClientData.changed();
		this.arrange();
	}

	@Override
	public void tick() {
		super.tick();

		if (this.moving != null) {
			if (this.mouseY < this.getY() + SCROLL_EDGE) {
				this.moveBy(-SCROLL_SPEED);
			} else if (this.mouseY > this.getBottom() - SCROLL_EDGE) {
				this.moveBy(SCROLL_SPEED);
			}
		}
	}

	// Drawing

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		if (this.pins.isEmpty()) {
			int y = this.getY() + this.getHeight() / 2 - Draw.LINE_HEIGHT;

			for (FormattedCharSequence line : Draw.font().split(
				Text.tr("ui.home.empty", "Nothing is pinned yet. Right click here to create a command or to pin something."), Math.max(1, this.getWidth() - 20))) {
				graphics.drawCenteredString(Draw.font(), line, this.getX() + this.getWidth() / 2, y, Theme.textMuted());
				y += Draw.LINE_HEIGHT;
			}
		}
	}

	/** Draws the held pin over everything else. */
	void drawMoving(GuiGraphics graphics) {
		if (this.moving == null) {
			return;
		}

		Cell target = this.target();

		if (target != null) {
			Area place = this.placeOf(target);
			graphics.renderOutline(this.getX() + place.x(), this.getY() + place.y() - this.scroller.offset(), place.width(), place.height(), Theme.accent());
		}

		graphics.nextStratum();
		Area area = new Area((int) (this.mouseX - this.grabX), (int) (this.mouseY - this.grabY), CELL_WIDTH - GAP, CELL_HEIGHT - GAP);
		this.moving.drawTile(graphics, area, true);
	}

	// Menus

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		// Nothing on Home can be changed or run in a preview.
		if (ClientState.previewing()) {
			return true;
		}

		if (event.button() != 1) {
			return super.mouseClicked(event, doubleClick);
		}

		Optional<GuiEventListener> clicked = this.getChildAt(event.x(), event.y());

		if (clicked.isPresent() && clicked.get() instanceof PinWidget pin) {
			this.openMenu(pin.pin(), event.x(), event.y());
		} else {
			Cell cell = this.cellAt(event.x(), event.y());
			Menu.open(this.emptyMenu(HomeLayout.isFree(cell) ? cell : HomeLayout.firstFree()), event.x(), event.y());
		}

		return true;
	}

	void openMenu(Pin pin, double x, double y) {
		Component run = switch (pin.target) {
			case PinTarget.OfFeature target -> Text.tr("ui.use", "Use");
			case PinTarget.OfCommand target -> Text.tr("ui.pin.run", "Run");
			case PinTarget.OfPage target -> Text.tr("ui.open", "Open");
			case PinTarget.OfTool target -> Text.tr("ui.open", "Open");
		};
		Menu.open(List.of(
			MenuItem.of(run, () -> Actions.run(pin)),
			MenuItem.of(Text.tr("ui.pin.settings", "Settings"), () -> UiScreen.show(new PinPopup(pin, false, this.onChange))),
			MenuItem.of(Text.tr("ui.pin.remove", "Remove from Home"), () -> {
				ClientData.PINS.remove(pin);
				ClientData.changed();
				this.onChange.run();
			})), x, y);
	}

	/** The menu of an empty place. What is made goes in this cell. */
	List<MenuItem> emptyMenu(Cell cell) {
		return List.of(
			MenuItem.more(Text.tr("ui.home.create", "Create new"), List.of(
				MenuItem.of(Text.tr("ui.kind.command", "Command"), () ->
					UiScreen.show(new PinPopup(new Pin(new PinTarget.OfCommand(""), cell), true, this.onChange))))),
			MenuItem.of(Text.tr("ui.home.pin", "Pin something..."), () -> UiScreen.show(new AddPopup(cell, this.onChange))),
			MenuItem.more(Text.tr("ui.mini.title", "Mini command line"), MiniConsole.menu(this.onChange)),
			MenuItem.of(Text.tr("ui.home.organise", "Auto organise"), () -> {
				HomeLayout.organise();
				this.onChange.run();
			}));
	}
}
