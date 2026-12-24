package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.console.ConsoleLog;
import com.forsakenblank.omen.client.ui.console.ConsolePanel;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.List;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.world.item.Items;

/** Runs any command, and shows what they answered. */
public final class ConsoleTab extends Tab {
	private final ConsolePanel console = this.add(new ConsolePanel(() -> { }));
	private final UiButton clear = new UiButton(Text.tr("ui.console.clear", "Clear"), ConsoleLog::clear);

	public ConsoleTab() {
		super(Text.tr("ui.tab.console", "Console"), Items.COMMAND_BLOCK);
	}

	@Override
	public boolean showsConsole() {
		return true;
	}

	@Override
	public void fill(String command) {
		this.console.input().fill(command);
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.clear);
	}

	@Override
	protected void arrange() {
		put(this.console, this.area());
	}

	@Override
	public List<GuiEventListener> startFocus() {
		return List.of(this, this.console, this.console.input());
	}
}
