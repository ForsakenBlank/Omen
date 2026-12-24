package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.Text;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** An enum that can be picked in a setting. */
public interface Choice {
	/** What is typed and saved. */
	String id();

	/** What is shown. */
	String label();

	/** The label in the language of the player. */
	default Component displayName() {
		Class<?> type = ((Enum<?>) this).getDeclaringClass();
		String name = type.getName().substring(type.getPackageName().length() + 1).replace('$', '.').toLowerCase(Locale.ROOT);
		return Text.tr("choice." + name + "." + this.id(), this.label());
	}
}
