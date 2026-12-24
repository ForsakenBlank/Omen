package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;

/** Admin tools, each with its own permission. */
public enum AdminTool {
	ROLES("roles", "Manage roles", "Create, change and delete roles, and choose who is in them."),
	ACCESS("access", "Manage access", "Give or take permissions of single players."),
	LOCKDOWN("lockdown", "Lockdown", "Stop a player from using anything in Omen."),
	PANIC("panic", "Panic button", "Turn off every ability for everyone."),
	AUDIT("audit", "Audit log", "Read what admins did."),
	USE_FOR("use_for", "Use for others", "Use a feature as another player.");

	private final String id;
	private final String name;
	private final String description;

	AdminTool(String id, String name, String description) {
		this.id = id;
		this.name = name;
		this.description = description;
	}

	public String node() {
		return Nodes.ADMIN + this.id;
	}

	public Component displayName() {
		return Text.tr("admin." + this.id, this.name);
	}

	public Component description() {
		return Text.tr("admin." + this.id + ".description", this.description);
	}
}
