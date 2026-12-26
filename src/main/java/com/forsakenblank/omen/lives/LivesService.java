package com.forsakenblank.omen.lives;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.features.possess.PossessService;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.log.LifeLog;
import com.forsakenblank.omen.setting.DurationType;

import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.portal.TeleportTransition;

import org.jspecify.annotations.Nullable;

/**
 * Lives, and what happens without them. Also keeps the life log, watches max hearts, and takes entries of the log back.
 *
 * <p>What was done to someone without lives is kept in their file as an {@link OutState}, and {@link #apply} brings the player
 * in line with their lives. It can be called at any time.
 */
public final class LivesService {
	/** Bans with this source are the ones Omen made, and the only ones it lifts. */
	private static final String BAN_SOURCE = "Omen lives";
	private static final Identifier HEART_MODIFIER = Omen.id("life_log_hearts");
	/** How long after a command a change of max hearts counts as caused by it. */
	private static final int BLAME_TICKS = 5;

	private final OmenServer omen;
	public final LifeLog log;
	/** Entries that are taken back right now or were, so that two clicks do not do it twice. */
	private final Set<String> undone = new HashSet<>();
	/** New max hearts that were seen once. */
	private final Map<UUID, Double> newHearts = new HashMap<>();
	private @Nullable Actor lastActor;
	private long actedAt;

	/** Someone a life can be given to. {@code shownAs} is set when they were found by the name they show. */
	public record Recipient(UUID id, String name, @Nullable ServerPlayer shownAs) {
	}

	public LivesService(OmenServer omen) {
		this.omen = omen;
		this.log = new LifeLog(omen);
	}

	// Questions

	public boolean enabled() {
		return this.omen.settings.get(LivesSettings.ENABLED);
	}

	public int lives(UUID player) {
		Integer lives = this.omen.players.get(player).lives;
		return lives == null ? this.omen.settings.get(LivesSettings.STARTING, player) : lives;
	}

	/** If something is done to them because they are out of lives. */
	public boolean isOut(UUID player) {
		return this.omen.players.get(player).out != null;
	}

	public boolean isGhost(UUID player) {
		OutState out = this.omen.players.get(player).out;
		return out != null && out.rule() == OutRule.GHOST;
	}

	/** Quick to call from mixins. */
	public static boolean isGhost(@Nullable Entity entity) {
		OmenServer omen = entity instanceof ServerPlayer ? OmenServer.get() : null;
		return omen != null && omen.lives.isGhost(entity.getUUID());
	}

	public boolean coloursOn() {
		return this.enabled() && this.omen.settings.get(LivesSettings.COLOURS_ON);
	}

	/** The colour of a player's name, or null when names are not coloured. */
	public @Nullable ChatFormatting colour(UUID player) {
		// Bots have no lives.
		return this.coloursOn() && this.omen.bots.body(player) == null ? this.colourFor(this.lives(player)) : null;
	}

	/** The colour of the player with this name, for someone who passes for them. */
	public @Nullable ChatFormatting colourByName(String name) {
		if (!this.coloursOn()) {
			return null;
		}

		ServerPlayer online = this.omen.server.getPlayerList().getPlayerByName(name);

		if (online != null) {
			return this.colourFor(this.lives(online.getUUID()));
		}

		return this.omen.players.loaded().stream()
			.filter(data -> data.name.equalsIgnoreCase(name))
			.findFirst()
			.map(data -> this.colourFor(this.lives(data.id)))
			.orElseGet(() -> this.colourFor(this.omen.settings.get(LivesSettings.STARTING)));
	}

	private ChatFormatting colourFor(int lives) {
		return this.omen.settings.get(lives >= 3 ? LivesSettings.COLOUR_MANY
			: lives == 2 ? LivesSettings.COLOUR_TWO
			: lives == 1 ? LivesSettings.COLOUR_ONE
			: LivesSettings.COLOUR_NONE).formatting();
	}

	// Changes by admins

	public void give(Actor actor, NameAndId target, int amount) throws RefusedException {
		this.change(actor, target, LifeEntry.Kind.GIVE, this.lives(target.id()) + amount);
	}

	public void take(Actor actor, NameAndId target, int amount) throws RefusedException {
		this.change(actor, target, LifeEntry.Kind.TAKE, this.lives(target.id()) - amount);
	}

	public void set(Actor actor, NameAndId target, int amount) throws RefusedException {
		this.change(actor, target, LifeEntry.Kind.SET, amount);
	}

	private void change(Actor actor, NameAndId target, LifeEntry.Kind kind, int wanted) throws RefusedException {
		this.requireEnabled();
		this.omen.permissions.requireNotOwner(actor, target.id());
		int before = this.lives(target.id());
		int after = Math.clamp(wanted, 0, LivesSettings.MOST_LIVES);
		LifeEntry.Person cause = this.person(actor);
		this.setLives(target.id(), after);

		if (after != before) {
			this.log.record(false, kind, after - before, this.person(target.id(), target.name()), cause, "");
		}
	}

	/** Back to the starting lives, and takes away what undoing did to their hearts. */
	public void reset(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.requireNotOwner(actor, target.id());
		PlayerData data = this.omen.players.get(target.id());
		int before = this.lives(target.id());
		LifeEntry.Person cause = this.person(actor);

		if (data.heartChange != 0) {
			this.changeHearts(target.id(), -data.heartChange);
		}

		data.lives = null;
		this.changed(data);
		int after = this.lives(target.id());

		if (after != before) {
			this.log.record(false, LifeEntry.Kind.RESET, after - before, this.person(target.id(), target.name()), cause, "");
		}

		this.apply(target.id());
	}

	private void requireEnabled() throws RefusedException {
		if (!this.enabled()) {
			throw new RefusedException(Text.tr("lives.off", "Lives are switched off."));
		}
	}

	private void setLives(UUID player, int lives) {
		PlayerData data = this.omen.players.get(player);
		data.lives = lives;
		this.changed(data);
		this.apply(player);
	}

	private void changed(PlayerData data) {
		this.omen.players.changed(data);
		this.omen.identity.changed();
		this.omen.views.changed();
	}

	// Death and gifts

	/** Before anything else happens, so that nothing of how they looked is gone yet. */
	public void dying(ServerPlayer victim, DamageSource source) {
		if (!this.enabled() || this.lives(victim.getUUID()) <= 0) {
			return;
		}

		LifeEntry.Person target = this.omen.identity.person(victim);
		LifeEntry.Person cause = this.killer(victim, source);
		int left = this.lives(victim.getUUID()) - 1;
		this.log.record(false, LifeEntry.Kind.DEATH, -1, target, cause, "");
		this.setLives(victim.getUUID(), left);

		if (left > 0) {
			this.omen.scheduler.after(1, () -> victim.sendSystemMessage(Text.tr("lives.left", "You have %s lives left.", left)));
		}
	}

	private LifeEntry.Person killer(ServerPlayer victim, DamageSource source) {
		LivingEntity credit = victim.getKillCredit();

		if (source.getEntity() instanceof ServerPlayer player && player != victim) {
			return this.omen.identity.person(player);
		}

		ServerPlayer inside = PossessService.behind(source.getEntity());

		if (inside == null) {
			inside = PossessService.behind(source.getDirectEntity());
		}

		if (inside != null && inside != victim) {
			return this.omen.identity.person(inside);
		}

		if (credit instanceof ServerPlayer player && player != victim) {
			return this.omen.identity.person(player);
		}

		Entity other = source.getEntity() != null ? source.getEntity() : credit;

		if (other == null || other == victim) {
			return LifeEntry.Person.NOBODY;
		}

		return LifeEntry.Person.plain("", other.getName().getString());
	}

	/** Finds who is meant by a name, without telling who is hidden or disguised. */
	public Recipient recipient(ServerPlayer giver, String typed) throws RefusedException {
		ServerPlayer shown = this.omen.identity.byShownName(giver, typed, this.omen.server.getPlayerList().getPlayerByName(typed));

		if (shown != null) {
			return new Recipient(shown.getUUID(), typed, shown);
		}

		NameAndId found = this.omen.players.find(typed);

		if (this.omen.players.get(found.id()).name.isEmpty()) {
			throw new RefusedException(Text.tr("lives.never_played", "%s has never played here.", found.name()));
		}

		return new Recipient(found.id(), found.name(), null);
	}

	public void requireCanGift(ServerPlayer giver, Recipient to) throws RefusedException {
		this.requireEnabled();
		UUID id = giver.getUUID();

		if (!this.omen.settings.get(LivesSettings.GIFTING)) {
			throw new RefusedException(Text.tr("lives.gift_off", "Gifting lives is switched off."));
		}

		if (this.omen.lockdown.isLocked(id) && !this.omen.permissions.isOwner(id)) {
			throw new RefusedException(Text.tr("feature.locked", "You are locked down and cannot use anything in Omen."));
		}

		if (to.id().equals(id)) {
			throw new RefusedException(Text.tr("lives.gift_self", "You cannot give a life to yourself."));
		}

		int lives = this.lives(id);

		if (lives <= 0) {
			throw new RefusedException(Text.tr("lives.gift_none", "You have no lives to give."));
		}

		if (lives == 1 && !this.omen.settings.get(LivesSettings.GIFT_LAST)) {
			throw new RefusedException(Text.tr("lives.gift_last", "You cannot give away your last life."));
		}

		if (this.lives(to.id()) >= LivesSettings.MOST_LIVES) {
			throw new RefusedException(Text.tr("lives.gift_full", "%s cannot have more lives.", to.name()));
		}
	}

	public void gift(ServerPlayer giver, Recipient to) throws RefusedException {
		this.requireCanGift(giver, to);
		LifeEntry.Person cause = this.omen.identity.person(giver);
		LifeEntry.Person target = to.shownAs() != null ? this.omen.identity.person(to.shownAs()) : LifeEntry.Person.plain(to.id().toString(), to.name());
		int left = this.lives(giver.getUUID()) - 1;
		this.log.record(false, LifeEntry.Kind.GIFT, 1, target, cause, "");
		Component receiver = to.shownAs() != null ? to.shownAs().getDisplayName() : Component.literal(to.name());
		// Announced before the lives change, so that the colours are the ones from before.
		this.omen.server.getPlayerList().broadcastSystemMessage(Text.tr("lives.gifted", "%s gave a life to %s.", giver.getDisplayName(), receiver).withStyle(ChatFormatting.GOLD), false);
		this.setLives(to.id(), this.lives(to.id()) + 1);
		this.setLives(giver.getUUID(), left);
		giver.sendSystemMessage(Text.tr("lives.left", "You have %s lives left.", left));
	}

	// Undo

	public void undo(Actor actor, LifeLog.Line line) throws RefusedException {
		LifeEntry entry = line.entry();

		if (entry.kind() == LifeEntry.Kind.UNDO) {
			throw new RefusedException(Text.tr("lives.undo_undo", "An undo cannot be undone. Give or take lives instead."));
		}

		if (line.undone() || this.undone.contains(entry.id())) {
			throw new RefusedException(Text.tr("lives.undone_already", "That was undone already."));
		}

		UUID target = UUID.fromString(entry.target().uuid());
		this.omen.permissions.requireNotOwner(actor, target);
		boolean gift = entry.kind() == LifeEntry.Kind.GIFT;
		UUID giver = gift ? UUID.fromString(entry.cause().uuid()) : null;

		if (giver != null) {
			this.omen.permissions.requireNotOwner(actor, giver);
		}

		if (!entry.hearts()) {
			this.requireEnabled();
		}

		this.undone.add(entry.id());
		this.log.record(entry.hearts(), LifeEntry.Kind.UNDO, -entry.amount(), entry.target(), this.person(actor), entry.id());

		if (entry.hearts()) {
			this.changeHearts(target, -entry.amount());
		} else {
			this.setLives(target, Math.clamp(this.lives(target) - entry.amount(), 0, LivesSettings.MOST_LIVES));

			if (giver != null) {
				this.setLives(giver, Math.clamp(this.lives(giver) + entry.amount(), 0, LivesSettings.MOST_LIVES));
			}
		}
	}

	private LifeEntry.Person person(Actor actor) {
		ServerPlayer player = actor.player();
		return player == null ? LifeEntry.Person.plain("", actor.name()) : this.omen.identity.person(player);
	}

	/** Someone an admin names, with their real name. */
	private LifeEntry.Person person(UUID id, String name) {
		return LifeEntry.Person.plain(id.toString(), name);
	}

	// Out of lives

	/** Brings an online or offline player in line with their lives. */
	public void apply(UUID player) {
		ServerPlayer online = this.omen.server.getPlayerList().getPlayer(player);

		if (online != null) {
			this.apply(online);
		} else {
			this.applyOffline(player);
		}
	}

	public void apply(ServerPlayer player) {
		UUID id = player.getUUID();
		PlayerData data = this.omen.players.get(id);

		if (!this.enabled() || this.lives(id) > 0) {
			if (data.out != null) {
				this.release(player, data);
			}

			return;
		}

		OutRule rule = this.rule(id);

		if (data.out != null && data.out.rule() != rule) {
			this.release(player, data);
		}

		if (data.out == null) {
			// Whoever watches someone is put back first, so that the right game mode is remembered.
			this.omen.spectate.stop(player, null);
			long until = rule == OutRule.BAN ? System.currentTimeMillis() + this.omen.settings.get(LivesSettings.BAN_TIME, id) : 0;
			data.out = new OutState(rule, until, this.omen.spectate.modeOf(player).getName());
			this.changed(data);
			this.omen.permissions.accessChanged();
			player.sendSystemMessage(Text.bad(Text.tr("lives.out", "You are out of lives.")));

			if (rule == OutRule.GHOST) {
				player.stopRiding();
				player.closeContainer();
			}
		}

		this.enforce(player, data.out);
	}

	private OutRule rule(UUID player) {
		OutRule rule = this.omen.settings.get(LivesSettings.OUT_RULE, player);
		// The owner is never kept away, and closing the world of its host would lock them out of it.
		boolean away = rule == OutRule.KICK || rule == OutRule.BAN;
		return away && this.omen.permissions.isOwner(player) ? OutRule.SPECTATOR : rule;
	}

	private void enforce(ServerPlayer player, OutState out) {
		switch (out.rule()) {
			case SPECTATOR -> {
				if (player.isAlive() && player.gameMode() != GameType.SPECTATOR) {
					player.setGameMode(GameType.SPECTATOR);
				}
			}
			case GHOST -> {
				if (!player.isAlive()) {
					return;
				}

				// A ghost who watches someone is a spectator until they stop.
				if (player.gameMode() != GameType.ADVENTURE && !SpectateService.isWatching(player)) {
					player.setGameMode(GameType.ADVENTURE);
				}

				if (this.omen.settings.get(LivesSettings.GHOST_INVISIBLE, player.getUUID())) {
					player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
				} else {
					player.removeEffect(MobEffects.INVISIBILITY);
				}
			}
			case KICK -> this.disconnectLater(player, Text.tr("lives.kicked", "You are out of lives."));
			case BAN -> {
				this.ban(player.getUUID(), player.getGameProfile().name(), out.until());
				this.disconnectLater(player, Text.tr("lives.banned", "You are out of lives. You can come back in %s.",
					DurationType.secondsLeft(Math.max(0, out.until() - System.currentTimeMillis()))));
			}
		}
	}

	private void disconnectLater(ServerPlayer player, Component reason) {
		this.omen.scheduler.after(1, () -> {
			if (this.omen.server.getPlayerList().getPlayer(player.getUUID()) == player) {
				player.connection.disconnect(reason);
			}
		});
	}

	private void release(ServerPlayer player, PlayerData data) {
		OutState out = data.out;

		if (out == null) {
			return;
		}

		// While they are still out of lives, because this gives back how they were then.
		this.omen.spectate.stop(player, null);
		data.out = null;
		this.changed(data);
		this.omen.permissions.accessChanged();

		switch (out.rule()) {
			case BAN -> this.unban(player.getUUID(), player.getGameProfile().name());
			case KICK -> {
			}
			case SPECTATOR, GHOST -> {
				if (out.rule() == OutRule.GHOST) {
					player.removeEffect(MobEffects.INVISIBILITY);
				}

				GameType before = out.mode().isEmpty() ? this.omen.server.getDefaultGameType() : GameType.byName(out.mode(), GameType.SURVIVAL);
				player.setGameMode(before);

				// A spectator can be anywhere, such as inside of a wall or above the void.
				if (out.rule() == OutRule.SPECTATOR && before != GameType.SPECTATOR && player.isAlive()) {
					player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
				}
			}
		}

		player.sendSystemMessage(Text.tr("lives.back", "You have lives again."));
	}

	/** For someone who is not online. Bans start and end right away, the rest happens when they join. */
	private void applyOffline(UUID player) {
		PlayerData data = this.omen.players.get(player);
		boolean out = this.enabled() && this.lives(player) <= 0;

		if (out && data.out == null && this.rule(player) == OutRule.BAN) {
			data.out = new OutState(OutRule.BAN, System.currentTimeMillis() + this.omen.settings.get(LivesSettings.BAN_TIME, player), "");
			this.changed(data);
			this.ban(player, this.omen.players.name(player), data.out.until());
		} else if (!out && data.out != null && data.out.rule() == OutRule.BAN) {
			this.unban(player, this.omen.players.name(player));
			data.out = null;
			this.changed(data);
		}
	}

	/** If this is a ban for being out of lives, and not one of an admin. */
	public static boolean isOwnBan(UserBanListEntry entry) {
		return BAN_SOURCE.equals(entry.getSource());
	}

	private void ban(UUID id, String name, long until) {
		NameAndId who = new NameAndId(id, name);

		// The ban of an admin stays as it is. When it ends, this one comes back at the next join.
		if (this.omen.punishments.ban(who) != null) {
			return;
		}

		this.omen.server.getPlayerList().getBans().add(new UserBanListEntry(who, new Date(), BAN_SOURCE, new Date(until), "Out of lives"));
	}

	private void unban(UUID id, String name) {
		UserBanList bans = this.omen.server.getPlayerList().getBans();
		NameAndId who = new NameAndId(id, name);
		UserBanListEntry entry = bans.get(who);

		if (entry != null && BAN_SOURCE.equals(entry.getSource())) {
			bans.remove(who);
		}
	}

	/** The settings of lives changed. */
	public void settingsChanged() {
		this.omen.scheduler.after(1, () -> {
			if (!this.enabled()) {
				// Also for players whose file was not needed yet.
				UserBanList bans = this.omen.server.getPlayerList().getBans();
				List.copyOf(bans.getEntries()).stream()
					.filter(entry -> BAN_SOURCE.equals(entry.getSource()))
					.forEach(entry -> bans.remove(entry));
			}

			this.omen.server.getPlayerList().getPlayers().forEach(this::apply);
			List.copyOf(this.omen.players.loaded()).stream()
				.filter(data -> data.out != null && this.omen.server.getPlayerList().getPlayer(data.id) == null)
				.forEach(data -> this.applyOffline(data.id));
			this.coloursChanged();
		});
	}

	public void coloursChanged() {
		this.omen.identity.changed();
		this.omen.views.changed();
	}

	// Coming and going

	public void joined(ServerPlayer player) {
		UUID id = player.getUUID();
		PlayerData data = this.omen.players.get(id);

		if (this.enabled() && data.out != null && data.out.rule() == OutRule.BAN && this.lives(id) <= 0 && System.currentTimeMillis() >= data.out.until()) {
			int lives = this.omen.settings.get(LivesSettings.AFTER_BAN, id);
			this.log.record(false, LifeEntry.Kind.BAN_OVER, lives - this.lives(id), this.person(id, player.getGameProfile().name()), LifeEntry.Person.NOBODY, "");
			data.lives = lives;
			this.changed(data);
		}

		this.applyHearts(player, data);
		this.apply(player);
	}

	public void respawned(ServerPlayer player) {
		this.applyHearts(player, this.omen.players.get(player.getUUID()));
		this.apply(player);
	}

	// Max hearts

	/** Someone ran a command. What changes max hearts right after is because of them. */
	public void actedBy(Actor actor) {
		this.lastActor = actor;
		this.actedAt = this.omen.scheduler.now();
	}

	private void applyHearts(ServerPlayer player, PlayerData data) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);

		if (attribute == null) {
			return;
		}

		AttributeModifier now = attribute.getModifier(HEART_MODIFIER);

		if (data.heartChange == 0) {
			if (now != null) {
				attribute.removeModifier(HEART_MODIFIER);
			}
		} else if (now == null || now.amount() != data.heartChange) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(HEART_MODIFIER, data.heartChange, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	/**
	 * The hearts of a player changed for something that goes away by itself, such as their size. It does not go in the log,
	 * because undoing it there would give or take hearts for good.
	 */
	public void expectHearts(ServerPlayer player) {
		PlayerData data = this.omen.players.get(player.getUUID());
		this.newHearts.remove(player.getUUID());

		if (data.maxHealth > 0 && data.maxHealth != player.getMaxHealth()) {
			data.maxHealth = player.getMaxHealth();
			this.omen.players.changed(data);
		}
	}

	private void changeHearts(UUID player, double amount) {
		PlayerData data = this.omen.players.get(player);
		data.heartChange += amount;
		ServerPlayer online = this.omen.server.getPlayerList().getPlayer(player);

		if (online != null) {
			this.applyHearts(online, data);
			data.maxHealth = online.getMaxHealth();
		} else if (data.maxHealth > 0) {
			// Already in the log, so it is not noticed again when they join.
			data.maxHealth += amount;
		}

		this.omen.players.changed(data);
	}

	/** Every tick, after everything that can change them. */
	public void tick() {
		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			if (!player.isAlive()) {
				continue;
			}

			PlayerData data = this.omen.players.get(player.getUUID());
			this.applyHearts(player, data);
			double max = player.getMaxHealth();

			if (data.maxHealth == max) {
				this.newHearts.remove(player.getUUID());
				continue;
			}

			// Only once it stays, because the limit of the server is applied a moment after what goes over it.
			Double seen = this.newHearts.put(player.getUUID(), max);

			if (seen == null || seen != max) {
				continue;
			}

			this.newHearts.remove(player.getUUID());

			int change = (int) Math.round(max - data.maxHealth);

			if (data.maxHealth > 0 && change != 0) {
				LifeEntry.Person cause = this.lastActor != null && this.omen.scheduler.now() - this.actedAt <= BLAME_TICKS
					? this.person(this.lastActor)
					: LifeEntry.Person.NOBODY;
				this.log.record(true, LifeEntry.Kind.CHANGE, change, this.omen.identity.person(player), cause, "");
			}

			data.maxHealth = max;
			this.omen.players.changed(data);
		}
	}
}
