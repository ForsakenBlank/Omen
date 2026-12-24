package com.forsakenblank.omen.client.ui.console;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Side;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;

/** The mini command line, on Home and while typing on the game screen. Right click it to move it. */
public final class MiniConsole extends ConsolePanel {
	private static final int PADDING = 3;

	private final Runnable onSettings;

	/** @param onSettings what to do after its settings changed */
	public MiniConsole(Runnable afterRun, Runnable onSettings) {
		super(afterRun);
		this.onSettings = onSettings;
	}

	/** The height it wants with the number of lines the player chose. */
	public static int wantedHeight() {
		return heightFor(ClientData.consoleLines) + 2 * PADDING;
	}

	@Override
	protected Area content() {
		return this.area().inset(PADDING);
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Draw.box(graphics, this.area(), Theme.popup(), Theme.line());
		super.drawBack(graphics, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 1) {
			Menu.open(menu(this.onSettings), event.x(), event.y());
			return true;
		}

		return super.mouseClicked(event, doubleClick);
	}

	/** Where it goes and its settings. */
	public static List<MenuItem> menu(Runnable onChange) {
		List<MenuItem> items = new ArrayList<>(Arrays.stream(Side.values())
			.map(side -> MenuItem.choice(side.displayName(), ClientData.consoleSide == side, () -> {
				ClientData.consoleSide = side;
				ClientData.changed();
				onChange.run();
			}))
			.toList());
		items.add(MenuItem.of(Text.tr("ui.mini.more", "Settings..."), () -> UiScreen.show(new MiniConsolePopup(onChange))));
		return items;
	}
}
