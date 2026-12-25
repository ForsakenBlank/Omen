package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Side;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.console.MiniConsole;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.Optional;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;

/** Everything the player pinned, what was used last, and the mini command line if they want it here. */
public final class HomeTab extends Tab {
	private static final int GAP = 5;
	private static final int MIN_CONSOLE_WIDTH = 120;
	private static final int MAX_CONSOLE_WIDTH = 280;

	private final QuickStrip strip = this.add(new QuickStrip(this::changed));
	private final PinBoard board = this.add(new PinBoard(PinGrid.HOME, null, this::changed));
	private final MiniConsole console = this.add(new MiniConsole(() -> { }, this::changed));
	private final UiButton layoutButton = new UiButton(Component.empty(), this::openLayouts).hint(Text.tr("ui.layout.hint", "Switch to other pins, such as for building or for an event."));
	private final UiButton addButton = new UiButton(Text.tr("ui.home.add", "Add"), this::openAddMenu);
	private final UiButton organiseButton = new UiButton(Text.tr("ui.home.organise", "Auto organise"), () -> {
		PinGrid.HOME.organise();
		this.changed();
	});

	public HomeTab() {
		super(Text.tr("ui.tab.home", "Home"), Items.LODESTONE);
	}

	private void openAddMenu() {
		Menu.openUnder(this.board.emptyMenu(PinGrid.HOME.firstFree()),
			new Area(this.addButton.getX(), this.addButton.getY(), this.addButton.getWidth(), this.addButton.getHeight()));
	}

	private void openLayouts() {
		Menu.openUnder(Layouts.menu(this::changed),
			new Area(this.layoutButton.getX(), this.layoutButton.getY(), this.layoutButton.getWidth(), this.layoutButton.getHeight()));
	}

	/** Something about Home changed. */
	private void changed() {
		this.refresh();
		this.arrange();
		// The button with the name of the layout can need more or less room.
		Actions.rearrange();
	}

	@Override
	public void refresh() {
		this.layoutButton.setMessage(Text.plain(ClientData.layout().name));
		this.strip.follow();
		this.board.refresh();
		this.board.arrange();
	}

	@Override
	public List<UiButton> buttons() {
		return ClientState.previewing() ? List.of() : List.of(this.layoutButton, this.organiseButton, this.addButton);
	}

	@Override
	public boolean showsConsole() {
		return this.console.visible;
	}

	@Override
	public void fill(String command) {
		this.console.input().fill(command);
	}

	@Override
	public List<GuiEventListener> consoleFocus() {
		return List.of(this, this.console, this.console.input());
	}

	@Override
	protected void arrange() {
		boolean strip = ClientData.quickStrip && !ClientState.previewing();
		this.strip.visible = strip;
		put(this.strip, strip ? this.area().withHeight(QuickStrip.HEIGHT) : Area.NOTHING);
		Area area = strip ? this.area().cutTop(QuickStrip.HEIGHT + GAP) : this.area();
		Side side = ClientState.previewing() ? Side.NONE : ClientData.consoleSide;
		int width = Mth.clamp(area.width() * 2 / 5, MIN_CONSOLE_WIDTH, MAX_CONSOLE_WIDTH);
		int height = Math.min(MiniConsole.wantedHeight(), area.height() * 3 / 5);
		// It is this player's own, so it is left out of a preview.
		this.console.visible = side != Side.NONE && !ClientState.previewing();
		Area board = area;
		Area place = Area.NOTHING;

		switch (side) {
			case NONE -> {
			}
			case TOP -> {
				place = new Area(area.x(), area.y(), area.width(), height);
				board = area.cutTop(height + GAP);
			}
			case BOTTOM -> {
				place = new Area(area.x(), area.bottom() - height, area.width(), height);
				board = area.cutBottom(height + GAP);
			}
			case LEFT -> {
				place = new Area(area.x(), area.y(), width, area.height());
				board = area.cutLeft(width + GAP);
			}
			case RIGHT -> {
				place = new Area(area.right() - width, area.y(), width, area.height());
				board = area.cutRight(width + GAP);
			}
			case TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT ->
				place = new Area(side.atRight() ? area.right() - width : area.x(), side.atTop() ? area.y() : area.bottom() - height, width, height);
		}

		put(this.console, place);
		// In a corner, pins go around it.
		this.board.setCover(side.isCorner() ? place : Area.NOTHING);
		put(this.board, board);
	}

	/** In a corner, the mini command line lies over the pins. */
	@Override
	public Optional<GuiEventListener> getChildAt(double x, double y) {
		return this.console.isMouseOver(x, y) ? Optional.of(this.console) : super.getChildAt(x, y);
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.renderWidget(graphics, mouseX, mouseY, delta);
		this.board.drawMoving(graphics);
	}
}
