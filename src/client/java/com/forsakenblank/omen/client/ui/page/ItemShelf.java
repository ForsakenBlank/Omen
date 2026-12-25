package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

/** A file with saved items on the server: who can change it, how to ask for it, and its command. */
enum ItemShelf {
	ITEMS(AdminTool.ITEMS, WatchPayload.Kind.ITEMS, "item"),
	WEAPONS(AdminTool.WEAPONS, WatchPayload.Kind.WEAPONS, "weapon");

	final AdminTool tool;
	private final WatchPayload.Kind kind;
	private final String command;

	ItemShelf(AdminTool tool, WatchPayload.Kind kind, String command) {
		this.tool = tool;
		this.kind = kind;
		this.command = command;
	}

	boolean visible() {
		return ClientState.has(this.tool.node());
	}

	void watch() {
		Watching.watch(this.kind, "", 1);
	}

	/** @param what the command without its first words, such as {@code delete nuke_shot} */
	void run(String what) {
		Console.run("/omen " + this.command + " " + what);
	}
}
