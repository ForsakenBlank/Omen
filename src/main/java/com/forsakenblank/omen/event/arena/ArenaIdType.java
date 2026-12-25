package com.forsakenblank.omen.event.arena;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;
import com.forsakenblank.omen.weapon.WeaponSettings;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** An arena, typed as its ID. One that was deleted meanwhile is kept and does nothing. */
public final class ArenaIdType extends SettingType<String> {
	public static final ArenaIdType INSTANCE = new ArenaIdType();
	private static final String ID = "[a-z0-9_]{1,64}";

	private ArenaIdType() {
		super("arena");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String id = text.trim().toLowerCase(Locale.ROOT);

		if (!id.matches(ID)) {
			throw this.refuse(text);
		}

		OmenServer omen = OmenServer.ifOnThread();

		// One that is in the list already can always be typed, so that it can be taken out after the arena is gone.
		if (omen != null && omen.arenas.get(id) == null && !omen.settings.get(WeaponSettings.BANNED_ARENAS).contains(id)) {
			throw this.refuse(text);
		}

		return id;
	}

	@Override
	public String format(String value) {
		return value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.arena", "the ID of an arena, such as main_arena");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null ? builder.buildFuture() : SharedSuggestionProvider.suggest(omen.arenas.all().stream().map(Arena::id), builder);
	}
}
