package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/** Something a player can use: an {@link Ability}, a {@link Trait} or a {@link Tool}. */
public abstract sealed class Feature permits Ability, Trait, Tool {
	private static final int MAX_DEBUFFS = 16;

	private final FeatureInfo info;
	private final SettingPage page;
	private final @Nullable FeatureLimits limits;
	private final @Nullable Setting<List<Debuff>> debuffs;

	protected Feature(FeatureInfo info, boolean hasLimits, boolean sustained) {
		this.info = info;
		this.page = SettingPage.feature(info.id, info.name);
		// Made first, so that the feature's own settings are at the top of the page.
		this.page.group("general", "General");
		this.limits = hasLimits && info.used ? new FeatureLimits(this.page, sustained, info.cooldowns) : null;
		this.debuffs = this.limits != null
			? this.page.group("debuffs", "Debuffs").add(Setting.of("debuffs", new ListType<>("debuff_list", DebuffType.INSTANCE, MAX_DEBUFFS, debuff -> debuff), List.<Debuff>of())
				.name("Debuffs")
				.describe("What using this costs the player afterwards. Each one happens on use, every second while active, or when it ends."))
			: null;
	}

	/** Adds a setting to the page of this feature. Call it from the constructor. */
	protected final <T> Setting<T> setting(Setting.Builder<T> setting) {
		return this.page.group("general", "General").add(setting);
	}

	public final String id() {
		return this.info.id;
	}

	public final Component name() {
		return Text.tr("feature." + this.info.id, this.info.name);
	}

	public final Component description() {
		return Text.tr("feature." + this.info.id + ".description", this.info.description);
	}

	/** The name, with the level when there is more than one. */
	public final Component nameWithLevel(int level) {
		return this.levels() == 1 ? this.name() : Text.tr("feature.with_level", "%s %s", this.name(), level);
	}

	public final Item icon() {
		return this.info.icon;
	}

	public final int levels() {
		return this.info.levels;
	}

	/** If a number after the name is the level. Without a choice of levels, it belongs to the options. */
	public final boolean takesLevel() {
		return this.info.levels > 1 || this.info.options.isEmpty();
	}

	public final int defaultLevel() {
		return this.info.defaultLevel;
	}

	public final boolean needsClient() {
		return this.info.needsClient;
	}

	/** If everyone has this who is not denied it. */
	public final boolean isForEveryone() {
		return this.info.forEveryone;
	}

	/** If players who are out of lives have this when they are not denied it. */
	public final boolean isWithoutLives() {
		return this.info.withoutLives;
	}

	public final @Nullable String command() {
		return this.info.command;
	}

	public final List<FeatureOption<?>> options() {
		return List.copyOf(this.info.options);
	}

	public final SettingPage page() {
		return this.page;
	}

	/** Cooldown, charges and cost settings. Null for tools, and for what is never activated. */
	public final @Nullable FeatureLimits limits() {
		return this.limits;
	}

	public final @Nullable Setting<List<Debuff>> debuffs() {
		return this.debuffs;
	}

	/** The cooldown in milliseconds. */
	final long cooldown(Activation activation) {
		return this.limits == null ? 0 : activation.setting(this.limits.cooldown(activation.level()));
	}

	/** Suggestions for the options while a player types a command. Override this when they depend on the player. */
	protected CompletableFuture<Suggestions> suggest(OmenServer omen, ServerPlayer player, SuggestionsBuilder builder) {
		return FeatureOptions.suggest(this, builder);
	}

	/** Suggestions for the options. The player is null when it is not known who is going to use it. */
	public final CompletableFuture<Suggestions> suggestOptions(OmenServer omen, @Nullable ServerPlayer player, SuggestionsBuilder builder) {
		return player == null ? FeatureOptions.suggest(this, builder) : this.suggest(omen, player, builder);
	}

	/** Refuses options that this cannot be used with. */
	public final void checkOptions(String text) throws RefusedException {
		FeatureOptions.parse(this, text);
	}

	/** The last check before anything is paid. Refuse here when it cannot work right now. */
	protected void canActivate(Activation activation) throws RefusedException {
	}

	/** If this use costs nothing and starts no cooldown, such as taking back something that was put somewhere before. */
	protected boolean isFree(Activation activation) {
		return false;
	}

	/** Called when a player leaves, after everything is off. Forget anything that is remembered about them. */
	protected void forget(UUID player) {
	}
}
