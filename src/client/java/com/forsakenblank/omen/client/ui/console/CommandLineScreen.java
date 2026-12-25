package com.forsakenblank.omen.client.ui.console;

import com.forsakenblank.omen.client.hud.HudConsole;
import com.forsakenblank.omen.client.ui.layer.Layer;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.core.Text;

import net.minecraft.client.gui.GuiGraphics;

/** Types one command over the game, where the mini command line is on the game screen. Closes after Enter. */
public final class CommandLineScreen extends UiScreen {
	private final Base base = new Base();

	public CommandLineScreen() {
		super(Text.tr("ui.mini.title", "Mini command line"));
	}

	@Override
	protected Layer createBase() {
		return this.base;
	}

	@Override
	public boolean showsConsole() {
		return true;
	}

	@Override
	protected void fillConsole(String command) {
		this.base.console.input().fill(command);
		this.base.focusInput();
	}

	/** The game stays visible. */
	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
	}

	private final class Base extends Layer {
		private final MiniConsole console = this.add(new MiniConsole(CommandLineScreen.this::onClose, this::rearrange));

		@Override
		protected void arrange(int width, int height) {
			Group.put(this.console, HudConsole.typingArea(width, height));
		}

		@Override
		protected void opened() {
			this.focusInput();
		}

		private void focusInput() {
			this.focus(this.console, this.console.input());
		}
	}
}
