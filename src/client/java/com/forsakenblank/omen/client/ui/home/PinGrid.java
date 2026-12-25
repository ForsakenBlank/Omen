package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.Cell;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Pin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Decides in which cell every pin is, on Home or in a folder. A pin that was put where there is no room now, because the
 * window got smaller, is shown in the next free cell. It keeps its own cell for when there is room again.
 */
final class PinGrid {
	private static final int USUAL_COLUMNS = 6;
	/** The layout that is shown. It remembers how Home looked last, for pins that are added from another tab. */
	static final PinGrid HOME = new PinGrid(() -> ClientData.layout().pins);

	private final Supplier<List<Pin>> pins;
	private int columns = USUAL_COLUMNS;
	private Predicate<Cell> covered = cell -> false;

	private PinGrid(Supplier<List<Pin>> pins) {
		this.pins = pins;
	}

	/** For pins that are not on Home now, such as those in a folder. */
	static PinGrid of(List<Pin> pins) {
		PinGrid grid = new PinGrid(() -> pins);
		grid.columns = HOME.columns;
		return grid;
	}

	List<Pin> pins() {
		return this.pins.get();
	}

	/** @param isCovered cells that lie behind the mini command line */
	void resize(int newColumns, Predicate<Cell> isCovered) {
		this.columns = newColumns;
		this.covered = isCovered;
	}

	boolean isFree(Cell cell) {
		return this.fits(cell) && !this.arrange().containsValue(cell);
	}

	/** If a pin can be in this cell at all. */
	boolean fits(Cell cell) {
		return cell.column() >= 0 && cell.column() < this.columns && cell.row() >= 0 && !this.covered.test(cell);
	}

	Map<Pin, Cell> arrange() {
		Map<Pin, Cell> result = new LinkedHashMap<>();
		Set<Cell> taken = new HashSet<>();
		List<Pin> moved = new ArrayList<>();

		for (Pin pin : this.pins()) {
			if (this.fits(pin.cell) && taken.add(pin.cell)) {
				result.put(pin, pin.cell);
			} else {
				moved.add(pin);
			}
		}

		for (Pin pin : moved) {
			Cell cell = this.nextFree(taken, pin.cell.row());
			taken.add(cell);
			result.put(pin, cell);
		}

		return result;
	}

	private Cell nextFree(Set<Cell> taken, int firstRow) {
		for (int row = firstRow; ; row++) {
			for (int column = 0; column < this.columns; column++) {
				Cell cell = new Cell(column, row);

				if (!taken.contains(cell) && !this.covered.test(cell)) {
					return cell;
				}
			}
		}
	}

	/** The first free cell from the top. */
	Cell firstFree() {
		return this.nextFree(new HashSet<>(this.arrange().values()), 0);
	}

	/** Puts a pin in the first free cell. */
	void add(Pin pin) {
		pin.cell = this.firstFree();
		this.pins().add(pin);
		ClientData.changed();
	}

	/** Sorts everything by kind and then by name, without gaps. */
	void organise() {
		List<Pin> sorted = new ArrayList<>(this.pins());
		sorted.sort(Comparator.comparingInt((Pin pin) -> pin.target.order())
			.thenComparing(pin -> pin.name().getString(), String.CASE_INSENSITIVE_ORDER));
		Set<Cell> taken = new HashSet<>();

		for (Pin pin : sorted) {
			pin.cell = this.nextFree(taken, 0);
			taken.add(pin.cell);
		}

		ClientData.changed();
	}
}
