package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.state.Cell;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Folder;
import com.forsakenblank.omen.client.state.Layout;
import com.forsakenblank.omen.client.state.Macro;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.console.MiniConsole;
import com.forsakenblank.omen.client.ui.layer.ConfirmPopup;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.ScrollPanel;
import com.forsakenblank.omen.client.ui.widget.Scroller;
import com.forsakenblank.omen.client.ui.widget.UiButton;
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

/** Pins that can be moved around: those on Home, or those in a folder. */
final class PinBoard extends ScrollPanel {
	private static final int CELL_WIDTH = 62;
	private static final int CELL_HEIGHT = 46;
	private static final int GAP = 4;
	/** Holding a pin this close to the top or bottom scrolls. */
	private static final int SCROLL_EDGE = 12;
	private static final int SCROLL_SPEED = 6;

	private final PinGrid grid;
	/** The folder that these pins are in, or null on Home. */
	private final @Nullable Pin folder;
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

	/**
	 * @param folder   the pin of the folder that this shows, or null for Home
	 * @param onChange what to do after pins or something about Home itself changed
	 */
	PinBoard(PinGrid grid, @Nullable Pin folder, Runnable onChange) {
		this.grid = grid;
		this.folder = folder;
		this.onChange = onChange;
		this.refresh();
	}

	/** Makes the widgets again after pins were added, changed or removed. */
	void refresh() {
		this.moving = null;
		this.clear();
		this.pins.clear();

		for (Pin pin : this.grid.pins()) {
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
		this.grid.resize(this.columns, this::isCovered);
		this.cells = this.grid.arrange();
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
		return this.grid.fits(cell) ? cell : null;
	}

	/** The folder that the held pin would go into, or null. */
	private @Nullable Pin targetFolder(@Nullable Cell target) {
		if (target == null || this.moving == null || this.moving.pin().target instanceof PinTarget.OfFolder) {
			return null;
		}

		for (Map.Entry<Pin, Cell> entry : this.cells.entrySet()) {
			if (entry.getValue().equals(target) && entry.getKey().target instanceof PinTarget.OfFolder) {
				return entry.getKey();
			}
		}

		return null;
	}

	/** Lets go of the held pin. On a folder it goes in there, and with any other pin it switches places. */
	void drop() {
		PinWidget held = this.moving;
		Cell target = this.target();
		Pin into = this.targetFolder(target);
		this.moving = null;

		if (held == null || target == null) {
			return;
		}

		if (into != null && into.target instanceof PinTarget.OfFolder of) {
			this.moveTo(held.pin(), of.folder().pins);
			Actions.notice(Text.tr("ui.folder.moved", "%s is now in %s.", held.pin().name(), into.name()));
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

	/** Takes a pin away from here and puts it with others. */
	private void moveTo(Pin pin, List<Pin> others) {
		this.grid.pins().remove(pin);
		PinGrid.of(others).add(pin);
		this.onChange.run();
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

			Component text = this.folder == null
				? Text.tr("ui.home.empty", "Nothing is pinned yet. Right click here to create a command or to pin something.")
				: Text.tr("ui.folder.empty", "This folder is empty. Right click here to add something, or drag pins onto the folder on Home.");

			for (FormattedCharSequence line : Draw.font().split(text, Math.max(1, this.getWidth() - 20))) {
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
			int x = this.getX() + place.x();
			int y = this.getY() + place.y() - this.scroller.offset();
			graphics.renderOutline(x, y, place.width(), place.height(), Theme.accent());

			if (this.targetFolder(target) != null) {
				graphics.fill(x, y, x + place.width(), y + place.height(), Theme.accentSoft());
			}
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
			Menu.open(this.emptyMenu(this.grid.isFree(cell) ? cell : this.grid.firstFree()), event.x(), event.y());
		}

		return true;
	}

	void openMenu(Pin pin, double x, double y) {
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.of(this.runLabel(pin), () -> Actions.run(pin)));
		items.add(MenuItem.of(Text.tr("ui.pin.settings", "Settings"), () -> this.openSettings(pin)));

		if (!(pin.target instanceof PinTarget.OfFolder)) {
			items.addAll(menuFor(pin.target));
		}

		List<MenuItem> places = this.placesFor(pin);

		if (!places.isEmpty()) {
			items.add(MenuItem.more(Text.tr("ui.pin.move", "Move to"), places));
		}

		items.add(MenuItem.of(this.folder == null ? Text.tr("ui.pin.remove", "Remove from Home") : Text.tr("ui.folder.remove_pin", "Remove from folder"), () -> this.askRemove(pin)));
		Menu.open(items, x, y);
	}

	/** What can be done with anything that can be used, also when it is not a pin: a key and a star. */
	static List<MenuItem> menuFor(PinTarget target) {
		return List.of(
			MenuItem.of(Text.tr("ui.pin.key", "Key..."), () -> UiScreen.show(BindPopup.of(target))),
			MenuItem.of(Quick.isFavourite(target) ? Text.tr("ui.star.remove", "Take the star away") : Text.tr("ui.star.add", "Give a star"), () -> Actions.star(target)));
	}

	private Component runLabel(Pin pin) {
		return switch (pin.target) {
			case PinTarget.OfFeature target -> Text.tr("ui.use", "Use");
			case PinTarget.OfCommand target -> Text.tr("ui.pin.run", "Run");
			case PinTarget.OfPage target -> Text.tr("ui.open", "Open");
			case PinTarget.OfTool target -> Text.tr("ui.open", "Open");
			case PinTarget.OfFolder target -> Text.tr("ui.open", "Open");
			case PinTarget.OfMacro target -> target.macro() != null && MacroRunner.runOf(target.macro()) != null ? Text.tr("ui.macro.stop", "Stop") : Text.tr("ui.pin.run", "Run");
		};
	}

	private void openSettings(Pin pin) {
		if (pin.target instanceof PinTarget.OfMacro of && of.macro() != null) {
			UiScreen.show(MacroPopup.of(of.macro(), this.onChange));
		} else {
			UiScreen.show(new PinPopup(pin, null, this.onChange));
		}
	}

	/** Every folder and layout that a pin can go to. */
	private List<MenuItem> placesFor(Pin pin) {
		List<MenuItem> places = new ArrayList<>();

		if (this.folder != null) {
			places.add(MenuItem.of(Text.tr("ui.folder.take_out", "Out of this folder"), () -> this.moveTo(pin, ClientData.layout().pins)));
		}

		if (!(pin.target instanceof PinTarget.OfFolder)) {
			for (Pin other : ClientData.layout().pins) {
				if (other != this.folder && other.target instanceof PinTarget.OfFolder of) {
					places.add(MenuItem.of(Text.tr("ui.folder.place", "Folder: %s", other.name()), () -> this.moveTo(pin, of.folder().pins)));
				}
			}
		}

		for (Layout layout : ClientData.layouts()) {
			if (layout != ClientData.layout()) {
				places.add(MenuItem.of(Text.tr("ui.layout.place", "Layout: %s", layout.name), () -> this.moveTo(pin, layout.pins)));
			}
		}

		return places;
	}

	private void askRemove(Pin pin) {
		if (!(pin.target instanceof PinTarget.OfFolder of) || of.folder().pins.isEmpty()) {
			this.remove(pin);
			return;
		}

		UiScreen.show(new ConfirmPopup(Text.tr("ui.folder.remove", "Remove folder"),
			Text.tr("ui.folder.ask_remove", "There are %s pins in %s. Remove them too, or put them on Home?", of.folder().pins.size(), pin.name()))
			.choice(Text.tr("ui.folder.keep_pins", "Put on Home"), UiButton.Look.PRIMARY, () -> {
				this.grid.pins().remove(pin);
				of.folder().pins.forEach(this.grid::add);
				ClientData.changed();
				this.onChange.run();
			})
			.choice(Text.tr("ui.folder.remove_all", "Remove all"), UiButton.Look.DANGER, () -> this.remove(pin)));
	}

	private void remove(Pin pin) {
		this.grid.pins().remove(pin);
		ClientData.changed();
		this.onChange.run();
	}

	/** The menu of an empty place. What is made goes in this cell. */
	List<MenuItem> emptyMenu(Cell cell) {
		List<MenuItem> create = new ArrayList<>();
		create.add(MenuItem.of(Text.tr("ui.kind.command", "Command"), () ->
			UiScreen.show(new PinPopup(new Pin(new PinTarget.OfCommand(""), cell), this.grid, this.onChange))));
		create.add(MenuItem.of(Text.tr("ui.kind.macro", "Macro"), () -> {
			Macro macro = new Macro();
			UiScreen.show(MacroPopup.ofNew(macro, () -> this.put(new PinTarget.OfMacro(macro.id()), cell)));
		}));

		if (this.folder == null) {
			create.add(MenuItem.of(Text.tr("ui.kind.folder", "Folder"), () ->
				UiScreen.show(new PinPopup(new Pin(new PinTarget.OfFolder(new Folder()), cell), this.grid, this.onChange))));
		}

		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.more(Text.tr("ui.home.create", "Create new"), create));
		items.add(MenuItem.of(Text.tr("ui.home.pin", "Pin something..."), () ->
			UiScreen.show(new AddPopup(Text.tr("ui.add.title", "What do you want to pin?"), target -> this.put(target, cell)))));

		if (this.folder == null) {
			items.add(MenuItem.more(Text.tr("ui.layout.title", "Layouts"), Layouts.menu(this.onChange)));
			items.add(MenuItem.more(Text.tr("ui.mini.title", "Mini command line"), MiniConsole.menu(this.onChange)));
		}

		items.add(MenuItem.of(Text.tr("ui.home.organise", "Auto organise"), () -> {
			this.grid.organise();
			this.onChange.run();
		}));
		return items;
	}

	private void put(PinTarget target, Cell cell) {
		this.grid.pins().add(new Pin(target, cell));
		ClientData.changed();
		this.onChange.run();
	}
}
