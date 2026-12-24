package com.forsakenblank.omen.core;

import net.minecraft.network.chat.Component;

/** Something was not allowed or not possible. The reason is shown to the person who asked for it. */
public final class RefusedException extends Exception {
	private final transient Component reason;

	public RefusedException(Component reason) {
		super(reason.getString(), null, false, false);
		this.reason = reason;
	}

	public Component reason() {
		return this.reason;
	}
}
