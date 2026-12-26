package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.setting.Setting;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** Turns features on and off. Every use goes through the same steps, and every ability ends through the same way out. */
public final class FeatureService {
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;

	private final OmenServer omen;
	private final LimitService limits;
	/** Abilities that are on, by player and feature ID. */
	private final Map<UUID, Map<String, Activation>> active = new HashMap<>();
	/** The level of each trait that is applied to a player right now. */
	private final Map<UUID, Map<Trait, Integer>> applied = new HashMap<>();
	/** The traits that players are using right now, and for how many ticks they did something. */
	private final Map<UUID, Map<Trait, Integer>> inUse = new HashMap<>();
	/** Traits that a player has for a while without owning them, such as through Mimic. */
	private final Map<UUID, Map<Trait, Integer>> lent = new HashMap<>();
	/** Abilities that began while their player was still joining, until they are really turned on. */
	private final List<Activation> early = new ArrayList<>();

	public FeatureService(OmenServer omen) {
		this.omen = omen;
		this.limits = new LimitService(omen);
	}

	/** Uses a feature. Using something that is already on turns it off, or switches to the new level or options. */
	public void use(ServerPlayer player, Feature feature, int requestedLevel, String optionText) throws RefusedException {
		if (feature instanceof Trait trait) {
			this.switchTrait(player, trait, requestedLevel, optionText);
			return;
		}

		Activation running = this.active(player.getUUID(), feature);

		if (running != null) {
			boolean sameLevel = requestedLevel == 0 || requestedLevel == running.level();
			boolean sameOptions = optionText.isBlank() || optionText.trim().equals(running.options().text());

			if (sameLevel && sameOptions) {
				this.stop(running, StopReason.TURNED_OFF);
				return;
			}
		}

		this.requireNotStopped(player);
		this.requireNotSilenced(player, feature);
		int level = this.chooseLevel(player, feature, requestedLevel);
		Activation activation = new Activation(this.omen, player, feature, level, FeatureOptions.parse(feature, optionText));
		this.requireReady(activation);

		if (running != null) {
			this.stop(running, StopReason.REPLACED);
		}

		this.launch(activation);
	}

	/** What came of using an ability through an item. */
	public enum ItemUse {
		/** It happened, or it is on now. */
		DONE,
		/** It happened, and it is one of the uses that cost nothing. */
		FREE,
		/** It was on already, and is off now. */
		TURNED_OFF
	}

	/** Uses an ability through an item. Using the same item again turns off what it turned on. */
	public ItemUse useItem(ServerPlayer player, Ability ability, int requestedLevel, String optionText, ItemPass pass) throws RefusedException {
		Activation running = this.active(player.getUUID(), ability);

		if (running != null) {
			boolean sameItem = running.pass() != null && running.pass().entry().equals(pass.entry());

			if (sameItem || requestedLevel == running.level() && optionText.trim().equals(running.options().text())) {
				this.stop(running, StopReason.TURNED_OFF);
				return ItemUse.TURNED_OFF;
			}
		}

		this.requireNotStopped(player);
		this.requireNotSilenced(player, ability);
		int level = pass.needsAccess() ? this.chooseLevel(player, ability, requestedLevel) : requireLevel(ability, requestedLevel);
		Activation activation = new Activation(this.omen, player, ability, level, FeatureOptions.parse(ability, optionText), pass);
		this.requireReady(activation);
		boolean free = ability.isFree(activation);

		if (running != null) {
			this.stop(running, StopReason.REPLACED);
		}

		this.launch(activation);
		return free ? ItemUse.FREE : ItemUse.DONE;
	}

	/** An item takes the place of a permission, but not of what takes all permissions away. */
	private boolean mayUseItems(ServerPlayer player) {
		UUID id = player.getUUID();
		return this.omen.permissions.isOwner(id) || !this.omen.lockdown.isLocked(id) && !this.omen.lives.isOut(id);
	}

	/** If something is on, for anyone, that was turned on with this item. */
	public boolean isOnThrough(UUID item) {
		return this.active.keySet().stream().anyMatch(player -> this.isOnThrough(player, item));
	}

	private boolean isOnThrough(UUID player, UUID item) {
		return this.active(player).stream().anyMatch(activation -> activation.pass() != null && activation.pass().item().equals(item));
	}

	/** Lets a trait do its thing. Goes through the same checks as using an ability. */
	public void trigger(ServerPlayer player, Trait trait) throws RefusedException {
		this.requireNotStopped(player);
		int level = this.traitLevel(player, trait);

		if (level == 0) {
			throw noAccess(trait);
		}

		Activation activation = new Activation(this.omen, player, trait, level, FeatureOptions.parse(trait, ""));
		this.requireReady(activation);
		this.launch(activation);
	}

	/** One use of a trait that is over right away, such as healing after a hit. Gives false when it did not happen. */
	public boolean tryOnce(ServerPlayer player, Trait trait) {
		if (!this.tryTrigger(player, trait)) {
			return false;
		}

		this.finish(player, trait);
		return true;
	}

	/** Like {@link #trigger}, for uses the player does not ask for, so that they do not have to hear why it did not happen. */
	public boolean tryTrigger(ServerPlayer player, Trait trait) {
		if (this.traitLevel(player, trait) == 0) {
			return false;
		}

		try {
			this.trigger(player, trait);
			return true;
		} catch (RefusedException e) {
			return false;
		}
	}

	/** If a use of this trait goes on. Always false for traits that are not used. */
	public boolean isInUse(ServerPlayer player, Trait trait) {
		return this.inUse.getOrDefault(player.getUUID(), Map.of()).containsKey(trait);
	}

	/** The use of a trait came to its normal end, such as landing after a jump. Does nothing when there was none. */
	public void finish(ServerPlayer player, Trait trait) {
		if (this.endUse(player, trait)) {
			Debuffs.apply(this.omen, player, trait, Debuff.When.ON_END);
		}
	}

	/** Gives false when it was not in use. */
	private boolean endUse(ServerPlayer player, Trait trait) {
		Map<Trait, Integer> traits = this.inUse.get(player.getUUID());

		if (traits == null || traits.remove(trait) == null) {
			return false;
		}

		if (traits.isEmpty()) {
			this.inUse.remove(player.getUUID());
		}

		return true;
	}

	/** If something that was started a moment ago may still go on. For abilities that wait before they do something. */
	public boolean isStillAllowed(Activation activation) {
		ServerPlayer player = activation.player();

		try {
			this.requireNotStopped(player);
			this.requireNotSilenced(player, activation.feature());
		} catch (RefusedException e) {
			return false;
		}

		return !this.omen.arenas.blocks(player, activation.feature()) && this.hasAccess(activation);
	}

	/**
	 * If something that an ability put in the world may stay there. Does not ask where the player is now, or if they are
	 * silenced. While they are offline, only a lockdown counts.
	 */
	public boolean mayKeep(Activation activation) {
		UUID id = activation.player().getUUID();

		if (this.omen.lockdown.isHeld() || this.omen.lockdown.isLocked(id) && !this.omen.permissions.isOwner(id)) {
			return false;
		}

		return this.omen.server.getPlayerList().getPlayer(id) == null || this.hasAccess(activation);
	}

	private boolean hasAccess(Activation activation) {
		return activation.isWithoutAccess() ? this.mayUseItems(activation.player())
			: Levels.has(this.omen.permissions.levels(activation.player().getUUID(), activation.feature()), activation.level());
	}

	/** Step 1: the panic button, lockdown and freeze. Also for items of Omen that are no ability. */
	public void requireNotStopped(ServerPlayer player) throws RefusedException {
		if (this.omen.lockdown.isHeld()) {
			throw new RefusedException(Text.tr("feature.held", "An admin has turned off all abilities for now."));
		}

		if (this.omen.lockdown.isLocked(player.getUUID()) && !this.omen.permissions.isOwner(player.getUUID())) {
			throw new RefusedException(Text.tr("feature.locked", "You are locked down and cannot use anything in Omen."));
		}

		if (this.omen.freeze.isFrozen(player.getUUID())) {
			throw new RefusedException(FreezeService.message());
		}
	}

	/** Also step 1. Silence stops abilities, also through items, and nothing else. */
	private void requireNotSilenced(ServerPlayer player, Feature feature) throws RefusedException {
		if (feature instanceof Ability) {
			this.omen.silence.requireNotSilenced(player.getUUID());
		}
	}

	/** Step 2: permission for the feature and the level. Gives the level to use. */
	private int chooseLevel(ServerPlayer player, Feature feature, int requested) throws RefusedException {
		int allowed = this.omen.permissions.levels(player.getUUID(), feature);

		if (allowed == Levels.NONE) {
			throw noAccess(feature);
		}

		if (requested == 0) {
			return Levels.has(allowed, feature.defaultLevel()) ? feature.defaultLevel() : Levels.highest(allowed);
		}

		requireLevel(feature, requested);

		if (!Levels.has(allowed, requested)) {
			throw new RefusedException(Text.tr("feature.level_denied", "You cannot use level %s of %s. You can use: %s.", requested, feature.name(), Levels.format(allowed)));
		}

		return requested;
	}

	private static int requireLevel(Feature feature, int level) throws RefusedException {
		if (level < 1 || level > feature.levels()) {
			throw new RefusedException(Text.tr("feature.level_range", "%s has levels 1 to %s.", feature.name(), feature.levels()));
		}

		return level;
	}

	private static RefusedException noAccess(Feature feature) {
		return new RefusedException(Text.tr("feature.denied", "You do not have access to %s.", feature.name()));
	}

	/** Steps 3 to 6: the client part, the rules of arenas, cooldown, charges and cost, and the feature's own check. */
	private void requireReady(Activation activation) throws RefusedException {
		this.requireClient(activation.player(), activation.feature());
		this.omen.arenas.requireWorks(activation.player(), activation.feature());

		if (!activation.feature().isFree(activation)) {
			this.limits.check(activation);
		}

		activation.feature().canActivate(activation);
	}

	private void requireClient(ServerPlayer player, Feature feature) throws RefusedException {
		if (feature.needsClient() && !this.omen.handshake.hasOmen(player.getUUID())) {
			throw new RefusedException(Text.tr("feature.needs_client", "You need Omen on your own game to use %s.", feature.name()));
		}
	}

	/** Step 7: takes the cost, runs it, gives the debuffs and starts the time limit and cooldown. */
	private void launch(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		Feature feature = activation.feature();

		if (feature.isFree(activation)) {
			this.begin(activation);
			return;
		}

		this.limits.pay(activation);
		this.begin(activation);

		if (activation.feature() instanceof Ability ability && ability.sustained()) {
			long limit = activation.setting(Objects.requireNonNull(ability.limits().duration));
			long own = ability.ownTime(activation);

			if (own > 0) {
				limit = limit == 0 ? own : Math.min(limit, own);
			}

			activation.endsAt = limit == 0 ? Activation.NO_END : activation.startedAt + Math.max(1, limit / MILLISECONDS_PER_TICK);
			this.tell(player, Text.tr("feature.on", "%s is on.", feature.nameWithLevel(activation.level())));
		}

		this.limits.used(activation);
		this.applyDebuffs(activation, Debuff.When.ON_USE);
		this.omen.sync.activityChanged(player);
	}

	private void applyDebuffs(Activation activation, Debuff.When when) {
		if (activation.hasExtras()) {
			Debuffs.apply(this.omen, activation.player(), activation.feature(), when);
		}
	}

	/** Runs the feature's own code. A bug in it must never take the server down or leave a player half changed. */
	private void begin(Activation activation) throws RefusedException {
		activation.startedAt = this.omen.scheduler.now();
		ServerPlayer before = Quiet.enter(activation.player());

		try {
			switch (activation.feature()) {
				case Ability ability -> {
					if (ability.sustained()) {
						this.active.computeIfAbsent(activation.player().getUUID(), id -> new LinkedHashMap<>()).put(ability.id(), activation);
					}

					ability.start(activation);
				}
				case Trait trait -> {
					if (trait.used()) {
						this.inUse.computeIfAbsent(activation.player().getUUID(), id -> new LinkedHashMap<>()).putIfAbsent(trait, 0);
					}

					trait.triggered(activation);
				}
				case Tool tool -> tool.use(activation);
			}
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} failed to start for {}", activation.feature().id(), activation.player().getGameProfile().name(), e);

			if (this.isRunning(activation)) {
				this.stop(activation, StopReason.ERROR);
			}

			throw new RefusedException(Text.tr("feature.error", "%s ran into an error. The server log has the details.", activation.feature().name()));
		} finally {
			Quiet.leave(before);
		}
	}

	/** The way out for every ability that is on. Does nothing when it already ended. */
	public void stop(Activation activation, StopReason reason) {
		this.stop(activation, reason, reason.endDebuffs());
	}

	private void stop(Activation activation, StopReason reason, boolean endDebuffs) {
		ServerPlayer player = activation.player();

		if (!this.isRunning(activation)) {
			return;
		}

		Map<String, Activation> abilities = this.active.get(player.getUUID());
		abilities.remove(activation.feature().id());

		if (abilities.isEmpty()) {
			this.active.remove(player.getUUID());
		}

		this.runStop(activation, reason);

		if (endDebuffs) {
			this.applyDebuffs(activation, Debuff.When.ON_END);
		}

		Component message = switch (reason) {
			case TURNED_OFF, BROKEN, PERMISSION_LOST, ERROR -> Text.tr("feature.off", "%s is off.", activation.feature().name());
			case TIME_LIMIT -> Text.tr("feature.ran_out", "%s ran out.", activation.feature().name());
			case USED_UP -> Text.tr("feature.used_up", "%s is used up.", activation.feature().name());
			case ARENA -> Text.tr("feature.arena", "%s does not work in here, so it is off.", activation.feature().name());
			// Panic, lockdown and freeze send one message for everything together.
			case REPLACED, RESPAWNED, DEATH, LOGOUT, SERVER_STOP, PANIC, LOCKDOWN, FROZEN, SILENCED -> null;
		};

		if (message != null) {
			this.tell(player, message);
		}

		if (activation.pass() != null) {
			this.omen.items.ended(player);
		}

		this.omen.sync.activityChanged(player);
	}

	private void runStop(Activation activation, StopReason reason) {
		try {
			((Ability) activation.feature()).stop(activation, reason);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} failed to stop for {}", activation.feature().id(), activation.player().getGameProfile().name(), e);
		}
	}

	/** Turns off everything a player has on. Lockdown takes their traits too. Gives how many abilities were on. */
	public int stopAll(ServerPlayer player, StopReason reason) {
		List<Activation> running = List.copyOf(this.active(player.getUUID()));
		running.forEach(activation -> this.stop(activation, reason));

		for (Trait trait : List.copyOf(this.inUse.getOrDefault(player.getUUID(), Map.of()).keySet())) {
			this.endUse(player, trait);
			trait.interrupted(player);
		}

		if (reason == StopReason.LOCKDOWN) {
			this.removeTraits(player);
		}

		return running.size() + this.takeBack(player, reason);
	}

	/** Ends the abilities that are on, and not the traits. Silence does this when its setting says so. */
	public void silenced(ServerPlayer player) {
		List.copyOf(this.active(player.getUUID())).forEach(activation -> this.stop(activation, StopReason.SILENCED));
		this.takeBack(player, StopReason.SILENCED);
	}

	/** Ends what is still there of abilities that were over right away, such as a decoy. Gives how many had something. */
	private int takeBack(ServerPlayer player, StopReason reason) {
		int count = 0;

		for (Feature feature : FeatureRegistry.all()) {
			if (feature instanceof Ability ability && this.takeBack(player, ability, reason)) {
				count++;
			}
		}

		return count;
	}

	private boolean takeBack(ServerPlayer player, Ability ability, StopReason reason) {
		try {
			return ability.takeBack(this.omen, player, reason);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} failed to end for {}", ability.id(), player.getGameProfile().name(), e);
			return false;
		}
	}

	/** The player went into or out of an arena, or its rules changed. Ends what does not work there, and brings back traits that work again. */
	public void arenaChanged(ServerPlayer player) {
		for (Activation activation : List.copyOf(this.active(player.getUUID()))) {
			if (this.omen.arenas.blocks(player, activation.feature())) {
				this.stop(activation, StopReason.ARENA);
			}
		}

		for (Feature feature : FeatureRegistry.all()) {
			if (feature instanceof Ability ability && this.omen.arenas.blocks(player, ability)) {
				this.takeBack(player, ability, StopReason.ARENA);
			}
		}

		this.refreshTraits(player, false);
	}

	private boolean isRunning(Activation activation) {
		return this.active(activation.player().getUUID(), activation.feature()) == activation;
	}

	/** The abilities a player has on right now. */
	public Collection<Activation> active(UUID player) {
		return this.active.getOrDefault(player, Map.of()).values();
	}

	public @Nullable Activation active(UUID player, Feature feature) {
		return this.active.getOrDefault(player, Map.of()).get(feature.id());
	}

	/** The cooldown and charges a player has left for a feature. */
	public LimitService.Status limits(ServerPlayer player, Feature feature) throws RefusedException {
		Activation running = this.active(player.getUUID(), feature);
		int level = running != null ? running.level() : feature instanceof Trait trait ? this.traitLevel(player, trait) : 0;

		// Also for a trait that is turned off, because its cooldown runs on.
		if (level == 0) {
			level = this.chooseLevel(player, feature, 0);
		}

		return this.limits.status(new Activation(this.omen, player, feature, level, FeatureOptions.NONE));
	}

	// Traits

	/** A player turns a trait off or on for themselves, picks a lower level, or gives it options such as an element. */
	private void switchTrait(ServerPlayer player, Trait trait, int requested, String optionText) throws RefusedException {
		this.requireNotStopped(player);
		FeatureOptions options = FeatureOptions.parse(trait, optionText);
		boolean picks = !options.text().isEmpty();
		int allowed = this.omen.permissions.levels(player.getUUID(), trait);

		if (allowed == Levels.NONE) {
			if (this.lentLevel(player, trait) > 0) {
				throw new RefusedException(Text.tr("feature.lent", "You only have %s for a while, so you cannot change it.", trait.name()));
			}

			throw noAccess(trait);
		}

		this.requireClient(player, trait);
		this.omen.arenas.requireWorks(player, trait);
		int before = this.ownTraitLevel(player, trait);
		boolean turnOff = !picks && requested == 0 && before > 0;
		boolean ends = !trait.used() || this.isInUse(player, trait);
		int picked = requested == 0 ? 0 : this.chooseLevel(player, trait, requested);
		Activation activation = null;

		// Before anything changes, so that a refusal changes nothing at all.
		if (picks) {
			int level = picked > 0 ? picked : before > 0 ? before : Levels.highest(allowed);
			activation = new Activation(this.omen, player, trait, level, options);
			this.requireReady(activation);
		}

		PlayerData data = this.omen.players.get(player.getUUID());

		if (turnOff) {
			data.traits.put(trait.id(), 0);
		} else if (picked > 0) {
			data.traits.put(trait.id(), picked);
		} else if (before == 0) {
			data.traits.remove(trait.id());
		}

		this.omen.players.changed(data);
		this.refreshTraits(player, false);

		if (activation != null) {
			this.launch(activation);
			return;
		}

		if (turnOff) {
			if (ends) {
				Debuffs.apply(this.omen, player, trait, Debuff.When.ON_END);
			}

			this.tell(player, Text.tr("feature.off", "%s is off.", trait.name()));
		} else {
			this.tell(player, Text.tr("feature.on", "%s is on.", trait.nameWithLevel(this.traitLevel(player, trait))));
		}
	}

	/** The level of a trait that counts for a player, or 0 when they do not have it or turned it off. */
	public int traitLevel(ServerPlayer player, Trait trait) {
		return Math.max(this.ownTraitLevel(player, trait), this.lentLevel(player, trait));
	}

	/** Lends a trait to a player until {@link #endLending}. Nothing that the player saved or may use changes. */
	public void lend(ServerPlayer player, Trait trait, int level) {
		this.lent.computeIfAbsent(player.getUUID(), id -> new LinkedHashMap<>()).put(trait, level);
		this.lendingChanged(player);
	}

	public void endLending(ServerPlayer player) {
		if (this.lent.remove(player.getUUID()) != null) {
			this.lendingChanged(player);
		}
	}

	private void lendingChanged(ServerPlayer player) {
		this.omen.sync.accessChanged(player);

		// Someone who is leaving or dead does not need to get anything.
		if (this.omen.server.getPlayerList().getPlayer(player.getUUID()) == player) {
			this.refreshTraits(player, true);
		}
	}

	/** The level of a trait that is lent to a player and works where they are, or 0. */
	public int lentLevel(ServerPlayer player, Trait trait) {
		int level = this.lent.getOrDefault(player.getUUID(), Map.of()).getOrDefault(trait, 0);

		if (level == 0 || trait.needsClient() && !this.omen.handshake.hasOmen(player.getUUID()) || this.omen.arenas.blocks(player, trait)) {
			return 0;
		}

		return level;
	}

	/** Like {@link #traitLevel}, without what is only lent to them. */
	public int ownTraitLevel(ServerPlayer player, Trait trait) {
		if (BotService.isBot(player)) {
			return 0;
		}

		int allowed = this.omen.permissions.levels(player.getUUID(), trait);

		if (allowed == Levels.NONE || trait.needsClient() && !this.omen.handshake.hasOmen(player.getUUID()) || this.omen.arenas.blocks(player, trait)) {
			return 0;
		}

		Integer picked = this.omen.players.get(player.getUUID()).traits.get(trait.id());

		if (picked == null) {
			return Levels.highest(allowed);
		}

		return picked == 0 || Levels.has(allowed, picked) ? picked : Levels.highest(allowed);
	}

	/** @param again if traits that did not change are applied again, because their settings may have changed */
	private void refreshTraits(ServerPlayer player, boolean again) {
		for (Trait trait : FeatureRegistry.traits()) {
			Map<Trait, Integer> levels = this.applied.getOrDefault(player.getUUID(), Map.of());
			int before = levels.getOrDefault(trait, 0);
			int after = this.traitLevel(player, trait);

			if (before == after && (after == 0 || !again)) {
				continue;
			}

			if (after == 0) {
				this.removeTrait(player, trait);
				continue;
			}

			this.applied.computeIfAbsent(player.getUUID(), id -> new LinkedHashMap<>()).put(trait, after);

			try {
				trait.apply(player, after);
			} catch (RuntimeException e) {
				Omen.LOGGER.error("{} failed for {}", trait.id(), player.getGameProfile().name(), e);
			}

			this.omen.sync.activityChanged(player);
		}
	}

	private void removeTraits(ServerPlayer player) {
		List.copyOf(this.applied.getOrDefault(player.getUUID(), Map.of()).keySet()).forEach(trait -> this.removeTrait(player, trait));
	}

	private void removeTrait(ServerPlayer player, Trait trait) {
		Map<Trait, Integer> levels = this.applied.get(player.getUUID());
		levels.remove(trait);
		this.endUse(player, trait);

		if (levels.isEmpty()) {
			this.applied.remove(player.getUUID());
		}

		try {
			trait.remove(player);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} failed to end for {}", trait.id(), player.getGameProfile().name(), e);
		}

		this.omen.sync.activityChanged(player);
	}

	// Events

	/** Only looks at players who have something on. */
	public void tick() {
		if (!this.active.isEmpty()) {
			List<Activation> running = new ArrayList<>();
			this.active.values().forEach(abilities -> running.addAll(abilities.values()));
			running.forEach(this::tick);
		}

		for (UUID id : List.copyOf(this.applied.keySet())) {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);

			if (player != null) {
				// What happened to the players before this one can have taken their traits.
				Map.copyOf(this.applied.getOrDefault(id, Map.of())).forEach((trait, level) -> this.tickTrait(player, trait, level));
			}
		}

		if (!this.applied.isEmpty() && this.omen.scheduler.now() % TICKS_PER_SECOND == 0) {
			for (UUID id : List.copyOf(this.applied.keySet())) {
				ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);

				if (player != null) {
					List.copyOf(this.applied.getOrDefault(id, Map.of()).keySet()).stream()
						.filter(trait -> !trait.used() && trait.busy(player))
						.forEach(trait -> Debuffs.apply(this.omen, player, trait, Debuff.When.EVERY_SECOND));
				}
			}
		}

		for (UUID id : List.copyOf(this.inUse.keySet())) {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);

			if (player != null) {
				List.copyOf(this.inUse.getOrDefault(id, Map.of()).keySet()).forEach(trait -> this.tickUse(player, trait));
			}
		}
	}

	private void tickTrait(ServerPlayer player, Trait trait, int level) {
		ServerPlayer before = Quiet.enter(player);

		try {
			trait.tick(player, level);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} failed for {}", trait.id(), player.getGameProfile().name(), e);
		} finally {
			Quiet.leave(before);
		}
	}

	private void tickUse(ServerPlayer player, Trait trait) {
		Integer ticks = this.inUse.getOrDefault(player.getUUID(), Map.of()).get(trait);

		if (ticks == null || !trait.busy(player)) {
			return;
		}

		this.inUse.get(player.getUUID()).put(trait, ticks + 1);

		if ((ticks + 1) % TICKS_PER_SECOND == 0) {
			Debuffs.apply(this.omen, player, trait, Debuff.When.EVERY_SECOND);
		}
	}

	private void tick(Activation activation) {
		if (!this.isRunning(activation)) {
			return;
		}

		long now = this.omen.scheduler.now();

		if (activation.endsAt != Activation.NO_END && now >= activation.endsAt) {
			this.stop(activation, StopReason.TIME_LIMIT);
			return;
		}

		ServerPlayer before = Quiet.enter(activation.player());

		try {
			((Ability) activation.feature()).tick(activation);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("{} failed for {}", activation.feature().id(), activation.player().getGameProfile().name(), e);
			this.stop(activation, StopReason.ERROR);
			return;
		} finally {
			Quiet.leave(before);
		}

		if (this.isRunning(activation) && now > activation.startedAt && (now - activation.startedAt) % TICKS_PER_SECOND == 0) {
			this.applyDebuffs(activation, Debuff.When.EVERY_SECOND);
		}
	}

	/** Access changed. Ends what is no longer allowed and gives or takes traits. */
	public void recheck(ServerPlayer player) {
		for (Activation activation : List.copyOf(this.active(player.getUUID()))) {
			if (!this.hasAccess(activation)) {
				this.stop(activation, StopReason.PERMISSION_LOST);
			}
		}

		this.refreshTraits(player, true);
	}

	/** A setting changed for someone. Traits are always on, so they have to follow right away. */
	public void settingChanged(Setting<?> setting) {
		if (setting.page().ofFeature() && FeatureRegistry.get(setting.page().id()) instanceof Trait) {
			this.omen.server.getPlayerList().getPlayers().forEach(player -> this.refreshTraits(player, true));
		}
	}

	/** Before anyone is told about a player who joins. Abilities that are on again right away can already hide them. */
	public void joining(ServerPlayer player) {
		this.omen.players.get(player.getUUID()).restore.forEach((id, saved) -> {
			try {
				Activation activation = this.restorable(player, id, saved);

				if (activation != null) {
					this.early.add(activation);
					((Ability) activation.feature()).joining(activation);
				}
			} catch (RefusedException e) {
				// They are told when it would have been turned on.
			} catch (RuntimeException e) {
				Omen.LOGGER.error("{} failed for {} while joining", id, player.getGameProfile().name(), e);
			}
		});
	}

	public void joined(ServerPlayer player) {
		PlayerData data = this.omen.players.get(player.getUUID());

		if (!data.restore.isEmpty()) {
			Map<String, SavedAbility> saved = Map.copyOf(data.restore);
			data.restore.clear();
			this.omen.players.changed(data);
			saved.forEach((id, ability) -> this.restore(player, id, ability));
		}

		// Nothing may stay behind of what did not come back after all.
		for (Activation activation : this.early) {
			if (this.active(activation.player().getUUID(), activation.feature()) == null) {
				this.runStop(activation, StopReason.ERROR);
			}
		}

		this.early.clear();

		this.refreshTraits(player, false);
	}

	/** An ability that was on when the player left, ready to be turned on again. Null when it should stay off. */
	private @Nullable Activation restorable(ServerPlayer player, String id, SavedAbility saved) throws RefusedException {
		if (!(FeatureRegistry.get(id) instanceof Ability ability) || !ability.sustained() || !this.omen.settings.get(ability.limits().restoreOnLogin, player.getUUID())) {
			return null;
		}

		this.requireNotStopped(player);
		ItemPass pass = saved.pass();

		if (pass != null && !this.mayUseItems(player)) {
			return null;
		}

		int level = pass != null && !pass.needsAccess() ? requireLevel(ability, saved.level()) : this.chooseLevel(player, ability, saved.level());
		Activation activation = new Activation(this.omen, player, ability, level, FeatureOptions.parse(ability, saved.options()), pass);
		this.requireClient(player, ability);
		this.omen.arenas.requireWorks(player, ability);
		ability.canActivate(activation);
		return activation;
	}

	/** Turns an ability on again without cost or cooldown, if it is still allowed. */
	private void restore(ServerPlayer player, String id, SavedAbility saved) {
		try {
			Activation activation = this.restorable(player, id, saved);

			if (activation == null) {
				return;
			}

			this.begin(activation);
			activation.endsAt = saved.ticksLeft() == Activation.NO_END ? Activation.NO_END : activation.startedAt + saved.ticksLeft();
			this.tell(player, Text.tr("feature.still_on", "%s is still on.", activation.feature().nameWithLevel(activation.level())));
			this.omen.sync.activityChanged(player);
		} catch (RefusedException e) {
			player.sendSystemMessage(e.reason());
		}
	}

	/** The player leaves or the server stops. Everything ends, and what should come back at the next login is remembered. */
	public void left(ServerPlayer player, boolean serverStops) {
		PlayerData data = this.omen.players.get(player.getUUID());

		for (Activation activation : List.copyOf(this.active(player.getUUID()))) {
			Ability ability = (Ability) activation.feature();
			boolean restore = activation.setting(Objects.requireNonNull(ability.limits().restoreOnLogin));

			if (restore) {
				data.restore.put(ability.id(), new SavedAbility(activation.level(), activation.options().text(), activation.ticksLeft(), activation.pass()));
				this.omen.players.changed(data);
			}

			StopReason reason = serverStops ? StopReason.SERVER_STOP : StopReason.LOGOUT;
			this.stop(activation, reason, reason.endDebuffs() && !restore);
		}

		this.takeBack(player, serverStops ? StopReason.SERVER_STOP : StopReason.LOGOUT);
		this.removeTraits(player);
		FeatureRegistry.all().forEach(feature -> feature.forget(player.getUUID()));
	}

	public void died(ServerPlayer player) {
		this.stopAll(player, StopReason.DEATH);
	}

	/** The player has a new body, after dying or leaving the End. Everything they still have on is put on the new one. */
	public void respawned(ServerPlayer player) {
		for (Activation activation : List.copyOf(this.active(player.getUUID()))) {
			this.runStop(activation, StopReason.RESPAWNED);
			activation.player = player;

			try {
				((Ability) activation.feature()).start(activation);
			} catch (RuntimeException e) {
				Omen.LOGGER.error("{} failed to start again for {}", activation.feature().id(), player.getGameProfile().name(), e);
				this.stop(activation, StopReason.ERROR);
			}
		}

		this.applied.remove(player.getUUID());
		this.inUse.remove(player.getUUID());
		this.refreshTraits(player, false);
	}

	private void tell(ServerPlayer player, Component message) {
		player.displayClientMessage(message, true);
	}
}
