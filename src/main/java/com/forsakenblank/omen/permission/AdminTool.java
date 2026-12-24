package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Admin tools, each with its own permission. */
public enum AdminTool {
	ROLES("roles", "Manage roles", "Create, change and delete roles, and choose who is in them.", Items.NAME_TAG, "role"),
	ACCESS("access", "Manage access", "Give or take permissions of single players.", Items.TRIPWIRE_HOOK, "access"),
	LOCKDOWN("lockdown", "Lockdown", "Stop a player from using anything in Omen.", Items.IRON_BARS, "lockdown"),
	PANIC("panic", "Panic button", "Turn off every ability for everyone.", Items.BELL, "panic"),
	AUDIT("audit", "Audit log", "Read what admins did.", Items.WRITABLE_BOOK, "audit"),
	USE_FOR("use_for", "Use for others", "Use a feature as another player.", Items.LEAD, "usefor");

	private final String id;
	private final String name;
	private final String description;
	private final Item icon;
	private final String command;

	AdminTool(String id, String name, String description, Item icon, String command) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.icon = icon;
		this.command = command;
	}

	public String id() {
		return this.id;
	}

	public static @Nullable AdminTool find(String id) {
		for (AdminTool tool : values()) {
			if (tool.id.equals(id)) {
				return tool;
			}
		}

		return null;
	}

	public Item icon() {
		return this.icon;
	}

	/** The command of this tool, without a slash. */
	public String command() {
		return "omen " + this.command;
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
