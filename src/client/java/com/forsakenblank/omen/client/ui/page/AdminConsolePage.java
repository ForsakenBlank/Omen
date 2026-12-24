package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.console.ConsolePanel;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

import net.minecraft.client.gui.components.events.GuiEventListener;

/** What admins do while it happens, with a console under it. */
public final class AdminConsolePage extends ViewPage<View.Audit> {
	private static final int GAP = 5;

	private final AuditList list = this.add(new AuditList());
	private final ConsolePanel console = this.add(new ConsolePanel(() -> { }));

	public AdminConsolePage() {
		super(AdminTool.CONSOLE.displayName(), AdminTool.CONSOLE.icon(), View.Audit.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.CONSOLE.node());
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.CONSOLE, "", 1);
	}

	@Override
	protected void show(View.Audit view) {
		this.list.updateEntries(view.entries());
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
	public List<GuiEventListener> startFocus() {
		return List.of(this, this.console, this.console.input());
	}

	@Override
	protected void arrangeBody(Area area) {
		int height = area.height() / 2;
		put(this.list, new Area(area.x(), area.y(), area.width(), height - GAP));
		put(this.console, area.cutTop(height));
	}
}
