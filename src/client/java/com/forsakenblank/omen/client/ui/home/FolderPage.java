package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.Folder;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** What is in a folder on Home. Works the same as Home itself. */
public final class FolderPage extends Tab {
	private final Pin pin;
	private final PinGrid grid;
	private final PinBoard board;
	private final UiButton addButton = new UiButton(Text.tr("ui.home.add", "Add"), this::openAddMenu);
	private final UiButton organiseButton;

	/** @param pin the pin on Home that has the name and icon of the folder */
	public FolderPage(Pin pin, Folder folder) {
		super(pin.name(), pin.icon());
		this.pin = pin;
		this.grid = PinGrid.of(folder.pins);
		this.board = this.add(new PinBoard(this.grid, pin, this::refresh));
		this.organiseButton = new UiButton(Text.tr("ui.home.organise", "Auto organise"), () -> {
			this.grid.organise();
			this.refresh();
		});
	}

	private void openAddMenu() {
		Menu.openUnder(this.board.emptyMenu(this.grid.firstFree()),
			new Area(this.addButton.getX(), this.addButton.getY(), this.addButton.getWidth(), this.addButton.getHeight()));
	}

	@Override
	public Component name() {
		return this.pin.name();
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.organiseButton, this.addButton);
	}

	@Override
	public void refresh() {
		this.board.refresh();
		this.board.arrange();
	}

	@Override
	protected void arrange() {
		put(this.board, this.area());
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.renderWidget(graphics, mouseX, mouseY, delta);
		this.board.drawMoving(graphics);
	}
}
