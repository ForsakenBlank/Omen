package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.bot.brain.BrainService;
import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.SkinService;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.properties.Property;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Every null member that is here: who leads them, who they fight, and how they come and go. They are never saved. */
public final class NullArmy {
	/** The side of those that nobody leads. */
	static final Object NOBODY = new Object();
	/** More than this at once are one message. */
	private static final int MOST_MESSAGES = 5;
	/** Making a player is a lot of work, so not all of them come in the same tick. */
	private static final int ARRIVE_PER_TICK = 2;
	private static final int CHECK_EVERY = 20;
	/** Their health is in the UI. */
	private static final int SHOW_EVERY = 10;
	/** They go away when their leader has been offline for this long, in ticks. */
	private static final int LEAVES_AFTER = 30 * 20;
	/** The same for a leader who is here but cannot be reached, such as someone who flies very high. */
	private static final int LOST_AFTER = 2 * 60 * 20;
	/** They let go of someone who is this far from their leader... */
	private static final double GIVES_UP = 64;
	/** ...or after this, when their leader does not attack them again, in ticks. */
	private static final int FORGETS = 3 * 60 * 20;
	private static final double NEAREST = 2.5;
	private static final double FURTHEST = 6;

	private final OmenServer omen;
	public final NullGear gear;
	private final Map<UUID, NullMember> members = new LinkedHashMap<>();
	private final Deque<Arrival> arrivals = new ArrayDeque<>();
	/** Who every leader attacked last. */
	private final Map<UUID, Quarrel> quarrels = new HashMap<>();
	/** For how long leaders have been away, in ticks. */
	private final Map<UUID, Integer> away = new HashMap<>();
	private final List<String> joined = new ArrayList<>();
	private final List<String> left = new ArrayList<>();

	/** @param tells if it has a message of its own */
	private record Arrival(NullMember member, Vec3 centre, boolean tells) {
	}

	private record Quarrel(LivingEntity target, long since) {
	}

	/** How many come, which can be fewer than wanted. */
	public record Called(int soldiers, int commanders) {
	}

	public NullArmy(OmenServer omen) {
		this.omen = omen;
		this.gear = new NullGear(omen);
		// Looks the skin up before anyone needs it.
		omen.scheduler.after(1, this::skinChanged);
	}

	/** Call this while the game starts, after everything that can refuse a hit. */
	public static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			OmenServer omen = player instanceof ServerPlayer ? OmenServer.ifOnThread() : null;
			Entity target = entity instanceof EnderDragonPart part ? part.parentMob : entity;

			if (omen != null && target instanceof LivingEntity victim) {
				omen.army.attacked((ServerPlayer) player, victim);
			}

			return InteractionResult.PASS;
		});
	}

	OmenServer omen() {
		return this.omen;
	}

	public Collection<NullMember> members() {
		return Collections.unmodifiableCollection(this.members.values());
	}

	/** The null member with this body, or null. */
	private static @Nullable NullMember of(@Nullable Entity entity) {
		return BotService.life(entity) instanceof NullMember member ? member : null;
	}

	/** The body of a null member with this name, or null. */
	public @Nullable ServerPlayer body(String name) {
		for (NullMember member : this.members.values()) {
			if (member.body() != null && member.name().equalsIgnoreCase(name)) {
				return member.body();
			}
		}

		return null;
	}

	/** @param nameOrId commanders can have the same name, so their ID works too */
	public NullMember require(String nameOrId) throws RefusedException {
		for (NullMember member : this.members.values()) {
			if (member.name().equals(nameOrId) || member.id().toString().equals(nameOrId)) {
				return member;
			}
		}

		throw new RefusedException(Text.tr("null.unknown", "There is no null member called %s.", nameOrId));
	}

	// Who leads whom

	/** The one place that decides who leads a null member. Ask again every time, because it can change at any moment. Null for nobody. */
	public @Nullable UUID leaderIdOf(NullMember member) {
		return member.caller();
	}

	/** Its leader, or null while they are offline and when it has none. */
	public @Nullable ServerPlayer leaderOf(NullMember member) {
		UUID leader = this.leaderIdOf(member);
		return leader == null ? null : this.omen.server.getPlayerList().getPlayer(leader);
	}

	private boolean leadsAnyone(UUID player) {
		return this.members.values().stream().anyMatch(member -> player.equals(this.leaderIdOf(member)));
	}

	/** Whose rules count when this player hurts someone or gets hurt: their own, or those of who leads them. */
	public ServerPlayer behind(ServerPlayer player) {
		NullMember member = of(player);
		ServerPlayer leader = member == null ? null : this.leaderOf(member);
		return leader == null ? player : leader;
	}

	// Who they fight

	/** A player attacked someone. Whoever they lead fights the same one from now on. */
	public void attacked(ServerPlayer leader, LivingEntity victim) {
		if (this.members.isEmpty() || victim == leader || BotService.isBot(leader) || !this.leadsAnyone(leader.getUUID()) || this.spares(leader.getUUID(), victim)) {
			return;
		}

		this.quarrels.put(leader.getUUID(), new Quarrel(victim, this.omen.scheduler.now()));
	}

	/** Who this one should fight, apart from whoever attacks itself. */
	List<LivingEntity> enemiesOf(NullMember member) {
		UUID leader = this.leaderIdOf(member);
		Quarrel quarrel = leader == null ? null : this.quarrels.get(leader);
		return quarrel == null ? List.of() : List.of(quarrel.target);
	}

	/** If the ones on this side never hurt someone: their leader, what belongs to their leader, and each other. */
	boolean spares(@Nullable UUID leader, LivingEntity other) {
		NullMember member = of(other);

		if (member != null) {
			UUID theirs = this.leaderIdOf(member);
			return leader == null ? theirs == null : leader.equals(theirs);
		}

		if (leader == null) {
			return false;
		}

		ServerPlayer owner = Attacks.playerBehind(other);
		return owner != null && owner.getUUID().equals(leader) || this.omen.decoys.isOf(other, leader);
	}

	/** Why the orders of null members do not let one player hurt someone, or null when they do. */
	public @Nullable Component refusal(ServerPlayer attacker, LivingEntity victim) {
		if (this.members.isEmpty()) {
			return null;
		}

		NullMember member = of(attacker);

		if (member != null) {
			return this.spares(this.leaderIdOf(member), victim) ? Text.tr("null.same_side", "Null members do not hurt their own side.") : null;
		}

		NullMember hurt = of(victim);
		return hurt != null && attacker.getUUID().equals(this.leaderIdOf(hurt))
			? Text.tr("null.yours", "This null member fights for you. To fight against one, spawn it without a leader.")
			: null;
	}

	private void checkQuarrels() {
		long now = this.omen.scheduler.now();
		this.quarrels.entrySet().removeIf(entry -> {
			LivingEntity target = entry.getValue().target;
			ServerPlayer leader = this.omen.server.getPlayerList().getPlayer(entry.getKey());
			// Someone who hides is forgotten, and not only out of sight. Otherwise they would run to them as soon as they are back.
			return leader == null || !target.isAlive() || IdentityService.isHidden(target) || target.level() != leader.level() || !target.closerThan(leader, GIVES_UP)
				|| now - entry.getValue().since > FORGETS;
		});
	}

	// Coming

	/** An admin makes null members, without a horn. */
	public Called spawn(Actor actor, int soldiers, int commanders, @Nullable ServerPlayer leader, ServerLevel level, Vec3 centre) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		return this.call(soldiers, commanders, leader, level, centre);
	}

	/** How many commanders come along when nobody says how many. */
	public int commandersFor(int soldiers) {
		int each = this.omen.settings.get(NullSettings.SOLDIERS_PER_COMMANDER);
		return each == 0 ? 0 : soldiers / each;
	}

	/**
	 * Calls null members to a place. Commanders come first when there is not enough room for all.
	 *
	 * @param leader who they follow, or null when they stay and only fight whoever attacks them
	 */
	public Called call(int soldiers, int commanders, @Nullable ServerPlayer leader, ServerLevel level, Vec3 centre) throws RefusedException {
		BotService.requireAvailable();
		int most = this.omen.settings.get(NullSettings.MOST_AT_ONCE);
		int room = most - this.members.size();

		if (soldiers + commanders <= 0) {
			throw new RefusedException(Text.tr("null.none_asked", "Say how many should come."));
		}

		if (room <= 0) {
			throw new RefusedException(Text.tr("null.full", "There are %s null members already, and there cannot be more at once.", this.members.size()));
		}

		int leading = Math.min(commanders, room);
		int following = Math.min(soldiers, room - leading);
		boolean tells = leading + following <= MOST_MESSAGES;

		for (int i = 0; i < leading + following; i++) {
			NullRank rank = i < leading ? NullRank.COMMANDER : NullRank.SOLDIER;
			String name = NullNames.make(this.omen, rank, taken -> this.members.values().stream().anyMatch(other -> other.name().equalsIgnoreCase(taken)));
			NullMember member = new NullMember(this, rank, name, leader == null ? null : leader.getUUID(), level, centre);
			this.members.put(member.id(), member);
			this.arrivals.add(new Arrival(member, centre, tells));
		}

		if (!tells) {
			this.tellAll(Text.tr("null.joined_many", "%s null members joined the game", leading + following));
		}

		this.omen.views.changed();
		return new Called(following, leading);
	}

	private void arrive() {
		for (int i = 0; i < ARRIVE_PER_TICK && !this.arrivals.isEmpty(); i++) {
			Arrival arrival = this.arrivals.poll();

			// It can be sent away before it is there.
			if (this.members.containsKey(arrival.member.id()) && this.enter(arrival.member, arrival.member.level(), arrival.centre) && arrival.tells) {
				this.joined.add(arrival.member.name());
			}
		}
	}

	/** Puts one in the world, close to its leader when they are far away by now. */
	private boolean enter(NullMember member, ServerLevel level, Vec3 centre) {
		LivingEntity leader = member.leader();
		boolean follows = leader != null && (leader.level() != level || leader.position().distanceToSqr(centre) > GIVES_UP * GIVES_UP / 4);
		ServerLevel world = follows ? (ServerLevel) leader.level() : level;
		Vec3 middle = follows ? leader.position() : centre;
		Vec3 place = BrainService.findPlace(world, middle, NEAREST, FURTHEST);

		try {
			member.arrive(world, place == null ? middle : place);
			return true;
		} catch (RefusedException e) {
			Omen.LOGGER.warn("A null member could not come: {}", e.reason().getString());
			this.members.remove(member.id());
			this.omen.views.changed();
			return false;
		}
	}

	// Going

	/** Sends one away. */
	public void remove(Actor actor, NullMember member) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		this.leave(member);
	}

	/** Sends everyone away, and gives how many that were. */
	public int removeAll(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		List<NullMember> all = List.copyOf(this.members.values());
		all.forEach(this::leave);
		return all.size();
	}

	private void leave(NullMember member) {
		if (this.members.remove(member.id()) != null) {
			member.takeAway();
			this.left.add(member.name());
			this.omen.views.changed();
		}
	}

	/** Something else took it out of the world, or it died before. */
	void gone(NullMember member) {
		if (this.members.remove(member.id()) != null) {
			this.left.add(member.name());
			this.omen.views.changed();
		}
	}

	void died(ServerPlayer body) {
		if (body.level().getGameRules().get(GameRules.SHOW_DEATH_MESSAGES)) {
			Component message = body.getCombatTracker().getDeathMessage();

			if (this.omen.messages.changesDeath(body)) {
				this.omen.messages.death(body, message, reader -> true);
			} else {
				this.omen.server.getPlayerList().broadcastSystemMessage(message, false);
			}
		}

		body.stopUsingItem();
		body.level().playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.PLAYER_DEATH, SoundSource.PLAYERS, 1, 1);
	}

	/** Nobody leads them anymore, or they cannot get there. */
	private void checkLeaders() {
		Set<UUID> leaders = new HashSet<>();

		for (NullMember member : List.copyOf(this.members.values())) {
			UUID leader = this.leaderIdOf(member);

			if (leader == null) {
				continue;
			}

			leaders.add(leader);

			if (this.away.getOrDefault(leader, 0) >= LEAVES_AFTER || member.lostFor() >= LOST_AFTER) {
				this.leave(member);
			}
		}

		this.away.keySet().retainAll(leaders);
		leaders.forEach(leader -> {
			if (this.omen.server.getPlayerList().getPlayer(leader) == null) {
				this.away.merge(leader, CHECK_EVERY, Integer::sum);
			} else {
				this.away.remove(leader);
			}
		});
	}

	// Messages

	private void tellAll(Component message) {
		if (this.omen.settings.get(NullSettings.ARRIVALS)) {
			this.omen.messages.crowd(message.copy().withStyle(ChatFormatting.YELLOW));
		}
	}

	private void tellNames() {
		if (this.omen.settings.get(NullSettings.ARRIVALS)) {
			this.joined.forEach(name -> this.omen.messages.arrivalOf(name, false));

			if (this.left.size() > MOST_MESSAGES) {
				this.tellAll(Text.tr("null.left_many", "%s null members left the game", this.left.size()));
			} else {
				this.left.forEach(name -> this.omen.messages.arrivalOf(name, true));
			}
		}

		this.joined.clear();
		this.left.clear();
	}

	// How they look

	/** The skin for games without Omen, or null while there is none. */
	@Nullable Property skin() {
		String account = this.omen.settings.get(NullSettings.SKIN_ACCOUNT);
		SkinService.Skin skin = account.isEmpty() ? null : this.omen.identity.skins.find(account);
		return skin == null ? null : skin.textures();
	}

	void skinChanged() {
		this.skin();
	}

	/** What players without Omen see, in words. */
	public Component describeSkin() {
		String account = this.omen.settings.get(NullSettings.SKIN_ACCOUNT);

		if (account.isEmpty()) {
			return Text.tr("null.skin_none", "Players without Omen see a normal skin. Put the name of an account with a black skin in the settings to change that.");
		} else if (this.skin() != null) {
			return Text.tr("null.skin_found", "Players without Omen see the skin of %s.", account);
		}

		return this.omen.identity.skins.isMissing(account)
			? Text.tr("null.skin_missing", "The skin of %s could not be found, so players without Omen see a normal skin.", account)
			: Text.tr("null.skin_loading", "Looking for the skin of %s...", account);
	}

	/** Those who are here get it at once. */
	void gearChanged(NullRank rank) {
		for (NullMember member : this.members.values()) {
			ServerPlayer body = member.body();

			if (member.rank() == rank && body != null && body.isAlive()) {
				this.gear.dress(body, rank);
			}
		}
	}

	// Ticking

	/** Comes before the bots do something. */
	public void tick() {
		if (!this.joined.isEmpty() || !this.left.isEmpty()) {
			this.tellNames();
		}

		if (this.members.isEmpty()) {
			return;
		}

		long now = this.omen.scheduler.now();
		this.arrive();
		this.checkQuarrels();

		for (NullMember member : List.copyOf(this.members.values())) {
			if (member.isDue()) {
				this.enter(member, member.level(), member.post());
			}
		}

		if (now % CHECK_EVERY == 0) {
			this.checkLeaders();
			this.members.values().forEach(NullMember::refresh);
		}

		if (now % SHOW_EVERY == 0) {
			this.omen.views.changed();
		}
	}

	/** The world closes. */
	public void close() {
		this.members.values().forEach(NullMember::takeAway);
		this.members.clear();
		this.arrivals.clear();
		this.quarrels.clear();
	}
}
