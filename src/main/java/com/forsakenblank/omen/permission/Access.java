package com.forsakenblank.omen.permission;

import net.minecraft.network.chat.Component;

/** The outcome of a permission check, and what decided it. */
public record Access(boolean allowed, int levels, boolean edit, Component source) {
	static Access from(Grant grant, Component source) {
		return new Access(grant.allow(), grant.levels(), grant.edit(), source);
	}
}
