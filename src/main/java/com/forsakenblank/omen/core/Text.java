package com.forsakenblank.omen.core;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/** Builds messages. Every message carries plain fallback text, so players without Omen can read it too. */
public final class Text {
	private Text() {
	}

	public static MutableComponent tr(String key, String fallback, Object... args) {
		return Component.translatableWithFallback("omen." + key, fallback, args);
	}

	public static MutableComponent plain(String text) {
		return Component.literal(text);
	}

	public static MutableComponent title(Component text) {
		return Component.empty().append(text).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
	}

	public static MutableComponent muted(Component text) {
		return Component.empty().append(text).withStyle(ChatFormatting.GRAY);
	}

	public static MutableComponent value(String text) {
		return Component.literal(text).withStyle(ChatFormatting.AQUA);
	}

	public static MutableComponent bad(Component text) {
		return Component.empty().append(text).withStyle(ChatFormatting.RED);
	}

	/**
	 * Text that puts a command in the chat box when clicked. It never runs by itself, because Minecraft asks for
	 * confirmation on every restricted command that a click would run.
	 */
	public static MutableComponent clickable(Component text, String command, Component hover) {
		return Component.empty().append(text).withStyle(style -> style
			.withClickEvent(new ClickEvent.SuggestCommand(command))
			.withHoverEvent(new HoverEvent.ShowText(hover)));
	}

	public static MutableComponent hover(Component text, Component hover) {
		return Component.empty().append(text).withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(hover)));
	}

	public static MutableComponent yesNo(boolean yes) {
		return yes
			? tr("yes", "yes").withStyle(ChatFormatting.GREEN)
			: tr("no", "no").withStyle(ChatFormatting.RED);
	}
}
