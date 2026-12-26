package com.forsakenblank.omen.features.mimic;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.combat.LastHits;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.elements.Element;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/**
 * Lends one trait of the last player that was hit, for a while. The other player keeps it, and nothing that was saved or
 * may be used changes. A test dummy has the traits that the user may have, so that it can be tried alone.
 */
public final class Mimic extends Ability {
	private static final FeatureOption<String> TRAIT = new FeatureOption<>("mimic_trait", "Trait", TraitNameType.INSTANCE, false);

	private final List<Setting<Long>> times = List.of(this.time(1, 30), this.time(2, 60), this.time(3, 120));
	private final Setting<MimicPick> pick = this.setting(Setting.of("pick", new ChoiceType<>(MimicPick.class), MimicPick.RANDOM)
		.name("Which trait")
		.describe("Random picks one by chance. With a list, the player picks from the traits that the other one has."));
	private final Setting<Long> window = this.setting(Setting.of("hit_window", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(60))
		.name("Time since the hit")
		.describe("How long after hitting a player a trait of theirs can still be copied."));

	/** What the last check found, by the user. */
	private final Map<UUID, Offer> chosen = new HashMap<>();

	/** @param element only for Elemental Affinity */
	private record Offer(Trait trait, int level, @Nullable Element element) {
	}

	public Mimic() {
		super(FeatureInfo.of("mimic", "Mimic", Items.AMETHYST_SHARD)
			.describe("Copy a trait of the last player you hit, for a while. Higher levels last longer and copy higher levels.")
			.levels(3, 3)
			.command("mimic")
			.option(TRAIT), true);
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Copy time at level " + level)
			.describe("How long the copied trait stays."));
	}

	@Override
	protected long ownTime(Activation activation) {
		return activation.setting(this.times.get(activation.level() - 1));
	}

	/** The player that was hit last, when a trait of theirs can be copied. */
	private @Nullable ServerPlayer source(OmenServer omen, ServerPlayer player) {
		LastHits.Hit hit = omen.lastHits.of(player.getUUID(), omen.settings.get(this.window, player.getUUID()));

		if (hit == null) {
			return null;
		}

		ServerPlayer online = omen.server.getPlayerList().getPlayer(hit.victim());
		ServerPlayer source = online != null ? online : omen.bots.body(hit.victim());

		// Someone hidden or disguised as a mob is no player as far as others know.
		return source == null || online != null && !omen.identity.looksLikePlayer(player, source) ? null : source;
	}

	/** The traits of the source that the user can get, at the level they would get them. */
	private static List<Offer> offers(OmenServer omen, ServerPlayer player, ServerPlayer source, int mimicLevel) {
		List<Offer> offers = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			if (!(feature instanceof Trait trait)) {
				continue;
			}

			boolean dummy = BotService.isBot(source);
			int theirs = dummy ? Levels.highest(omen.permissions.levels(player.getUUID(), trait)) : omen.features.ownTraitLevel(source, trait);
			int level = Math.min(theirs, mimicLevel);

			if (level <= 0 || omen.features.traitLevel(player, trait) >= level || omen.arenas.blocks(player, trait)
				|| trait.needsClient() && !omen.handshake.hasOmen(player.getUUID())) {
				continue;
			}

			Element element = null;

			// Without their element there would be nothing to copy.
			if (trait == Features.ELEMENTAL_AFFINITY) {
				element = Features.ELEMENTAL_AFFINITY.elementOf(omen, dummy ? player : source);

				if (element == Element.NONE) {
					continue;
				}
			}

			offers.add(new Offer(trait, level, element));
		}

		return offers;
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		ServerPlayer source = this.source(omen, player);

		if (source == null) {
			throw new RefusedException(Text.tr("mimic.nobody", "You have not hit a player in the last %s.", DurationType.secondsLeft(activation.setting(this.window))));
		}

		List<Offer> offers = offers(omen, player, source, activation.level());

		if (offers.isEmpty()) {
			throw new RefusedException(Text.tr("mimic.nothing", "%s has nothing that you can copy.", omen.identity.seenName(player, source)));
		}

		String wanted = activation.options().get(TRAIT);
		Offer offer;

		if (activation.setting(this.pick) == MimicPick.RANDOM) {
			if (wanted != null) {
				throw new RefusedException(Text.tr("mimic.random", "Mimic picks a trait by chance here, so leave out the name."));
			}

			offer = offers.get(player.getRandom().nextInt(offers.size()));
		} else if (wanted == null) {
			this.showList(activation, source, offers);
			throw new RefusedException(Text.tr("mimic.pick", "Pick one of the traits in the chat."));
		} else {
			offer = offers.stream().filter(found -> found.trait().id().equals(wanted)).findFirst()
				.orElseThrow(() -> new RefusedException(Text.tr("mimic.not_offered", "You cannot copy that trait from them.")));
		}

		this.chosen.put(player.getUUID(), offer);
	}

	private void showList(Activation activation, ServerPlayer source, List<Offer> offers) {
		ServerPlayer player = activation.player();
		MutableComponent message = Text.tr("mimic.list", "Traits of %s:", activation.omen().identity.seenName(player, source));

		for (Offer offer : offers) {
			String command = "/omen use " + this.id() + " " + activation.level() + " " + offer.trait().id();
			Component name = Text.plain("[").append(offer.trait().nameWithLevel(offer.level())).append("]");
			message.append(" ").append(Text.clickable(name, command, Text.plain(command)));
		}

		player.sendSystemMessage(message);
	}

	@Override
	protected CompletableFuture<Suggestions> suggest(OmenServer omen, ServerPlayer player, SuggestionsBuilder builder) {
		ServerPlayer source = this.source(omen, player);
		int level = Levels.highest(omen.permissions.levels(player.getUUID(), this));
		List<String> ids = source == null || level == 0 ? List.of() : offers(omen, player, source, level).stream().map(offer -> offer.trait().id()).toList();
		return SharedSuggestionProvider.suggest(ids, builder);
	}

	@Override
	protected void start(Activation activation) {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();
		Offer offer = this.chosen.get(player.getUUID());

		if (offer == null) {
			return;
		}

		if (offer.element() != null) {
			Features.ELEMENTAL_AFFINITY.lend(player.getUUID(), offer.element());
		}

		omen.features.lend(player, offer.trait(), offer.level());
		player.sendSystemMessage(Text.tr("mimic.copied", "You copied %s.", offer.trait().nameWithLevel(offer.level())));
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		ServerPlayer player = activation.player();
		// First, so that the trait that follows uses their own element again.
		Features.ELEMENTAL_AFFINITY.endLending(player.getUUID());
		activation.omen().features.endLending(player);
	}

	@Override
	protected void forget(UUID player) {
		this.chosen.remove(player);
	}
}
