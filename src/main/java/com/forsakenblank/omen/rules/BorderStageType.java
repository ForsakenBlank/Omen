package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.SettingType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** A stage of the world border, typed as "10m 500 5m": the wait, the size, and how long it takes. */
public final class BorderStageType extends SettingType<BorderStage> {
	public static final BorderStageType INSTANCE = new BorderStageType();
	/** The largest border that Minecraft has. */
	public static final WholeType SIZE = new WholeType(1, 59999968);
	public static final DurationType TIME = DurationType.upToDays(365);

	private BorderStageType() {
		super("border_stage");
	}

	@Override
	public BorderStage parse(String text) throws RefusedException {
		String[] parts = text.trim().split("\\s+");

		if (parts.length != 3) {
			throw this.refuse(text);
		}

		return new BorderStage(TIME.parse(parts[0]), SIZE.parse(parts[1]), TIME.parse(parts[2]));
	}

	@Override
	public String format(BorderStage value) {
		return DurationType.text(value.delay()) + " " + value.size() + " " + DurationType.text(value.time());
	}

	@Override
	public Component describe() {
		return Text.tr("type.border_stage", "a wait, a size in blocks and a time, such as 10m 500 5m");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(List.of("10m 1000 5m", "5m 500 5m", "2m 50 3m"), builder);
	}
}
