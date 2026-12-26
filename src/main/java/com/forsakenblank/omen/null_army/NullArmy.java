package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.bot.brain.BrainService;
import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.SkinService;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.weapon.CartDrop;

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
import java.util.function.Predicate;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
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
	/** They go away when they cannot reach a leader who is here for this long, such as someone who flies very high. In ticks. */
	private static final int LOST_AFTER = 2 * 60 * 20;
	/** They let go of someone who is this far from their leader... */
	private static final double GIVES_UP = 64;
	/** ...or after this, when their leader does not attack them again, in ticks. */
	private static final int FORGETS = 3 * 60 * 20;
	private static final double NEAREST = 2.5;
	private static final double FURTHEST = 6;
	/** Who comes this far away from their leader stays there, see {@link NullMember#isPosted}. */
	private static final double FAR = 40;
	/** How many of those who attacked or were attacked by a leader are remembered. Only the newest one counts, until that one is gone. */
	private static final int MOST_QUARRELS = 5;
	/** Pearls of a raid start this high above the ground. */
	private static final double PEARL_HEIGHT = 40;
	/** Whoever is in a pearl that did not land after this comes anyway, in ticks. */
	private static final int LONGEST_FALL = 500;

	private final OmenServer omen;
	public final NullGear gear;
	public final NullTotem totem;
	public final NullOrders orders;
	final NullRewards rewards;
	/** Those who leave through portals. */
	final NullExit exit;
	private final Map<UUID, NullMember> members = new LinkedHashMap<>();
	private final Deque<Arrival> arrivals = new ArrayDeque<>();
	/** Who comes with a pearl that is still in the air. */
	private final Map<NullMember, NullPearl> falling = new LinkedHashMap<>();
	/** Uses of horns and rods whose null members come soon. */
	private final Set<NullSalvo> expected = new HashSet<>();
	/** Who every leader fights, the newest one first. */
	private final Map<UUID, Deque<Quarrel>> quarrels = new HashMap<>();
	private @Nullable NullRaid raid;
	/** The one that is here now, by itself or in a raid. */
	private @Nullable NullBoss boss;
	/** For how long leaders have been away, in ticks. */
	private final Map<UUID, Integer> away = new HashMap<>();
	private final List<String> joined = new ArrayList<>();
	private final List<String> left = new ArrayList<>();

	private record Arrival(NullMember member, ServerLevel level, Vec3 centre, double nearest, double furthest, boolean smokes) {
	}

	private record Quarrel(LivingEntity target, long since) {
	}

	/**
	 * How many come, which can be fewer than wanted.
	 *
	 * @param soldiers of every style
	 */
	public record Called(int soldiers, int commanders) {
	}

	public NullArmy(OmenServer omen) {
		this.omen = omen;
		this.gear = new NullGear(omen);
		this.totem = new NullTotem(omen, this, this.gear);
		this.orders = new NullOrders(omen, this);
		this.rewards = new NullRewards(omen);
		this.exit = new NullExit(omen, this);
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

	/**
	 * The one place that decides who leads a null member: whoever carries the newest Totem of Null, otherwise whoever called it,
	 * and nobody during a raid. Ask again every time, because it can change at any moment. Null for nobody.
	 */
	public @Nullable UUID leaderIdOf(NullMember member) {
		UUID carrier = this.obeysTotem(member) ? this.totem.leader() : null;
		return carrier != null ? carrier : member.raid() != null ? null : member.call().caller();
	}

	/** If the Totem of Null means anything to this one. Never to a boss, and to whoever came with it. */
	private boolean obeysTotem(NullMember member) {
		return member.boss() == null && member.call().boss() == null && (member.raid() == null || this.omen.settings.get(NullSettings.RAID_TOTEM));
	}

	/** Its leader, or null while they are offline and when it has none. */
	public @Nullable ServerPlayer leaderOf(NullMember member) {
		UUID leader = this.leaderIdOf(member);
		return leader == null ? null : this.omen.server.getPlayerList().getPlayer(leader);
	}

	/**
	 * Who leads it, as far as someone may know. Carrying the totem would tell that someone hidden is here, so then it looks as if
	 * nobody had it.
	 *
	 * @param viewer null for the console, which knows everything
	 */
	public @Nullable UUID shownLeader(@Nullable ServerPlayer viewer, NullMember member) {
		UUID leader = this.leaderIdOf(member);
		ServerPlayer player = leader == null || leader.equals(member.call().caller()) ? null : this.omen.server.getPlayerList().getPlayer(leader);
		return player == null || this.omen.identity.mayKnow(viewer, player) ? leader : member.call().caller();
	}

	private boolean leadsAnyone(UUID player) {
		return this.members.values().stream().anyMatch(member -> player.equals(this.leaderIdOf(member)));
	}

	/** Without those who are leaving already. */
	public int countLedBy(UUID player) {
		return (int) this.members.values().stream().filter(member -> !member.isLeaving() && player.equals(this.leaderIdOf(member))).count();
	}

	/** Someone else has the Totem of Null now. */
	void taken(ServerPlayer carrier) {
		int count = this.countLedBy(carrier.getUUID());

		if (count > 0) {
			carrier.displayClientMessage(Text.tr("null.totem.leads", "You carry the Totem of Null. %s null members obey you now.", count), true);
		}

		this.omen.views.changed();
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
		if (this.members.isEmpty() || victim == leader || BotService.isBot(leader)) {
			return;
		}

		// Someone who only looks like one of them gave themselves away.
		if (of(victim) != null || victim instanceof ServerPlayer player && this.leadsAnyone(player.getUUID())) {
			Features.NULL_DISGUISE.provoke(leader);
		}

		this.quarrel(leader, victim);
	}

	/** Someone attacked a player. Whoever that player leads fights them from now on. */
	public void hurt(ServerPlayer leader, LivingEntity attacker) {
		if (!this.members.isEmpty() && attacker != leader && !BotService.isBot(leader)) {
			this.quarrel(leader, attacker);
		}
	}

	private void quarrel(ServerPlayer leader, LivingEntity other) {
		UUID id = leader.getUUID();

		// They never tell where someone hidden is.
		if (!this.leadsAnyone(id) || this.isOwn(leader, other) || IdentityService.isHidden(other) || this.orders.of(id).order() == NullOrder.STOP) {
			return;
		}

		Deque<Quarrel> all = this.quarrels.computeIfAbsent(id, key -> new ArrayDeque<>());
		all.removeIf(quarrel -> quarrel.target == other);
		all.addFirst(new Quarrel(other, this.omen.scheduler.now()));

		if (all.size() > MOST_QUARRELS) {
			all.removeLast();
		}

		// Newer than who they were sent to attack.
		this.members.values().stream().filter(member -> !member.isPosted() && id.equals(this.leaderIdOf(member))).forEach(member -> member.hunt(null));
	}

	/** Who this one should fight because of its leader: the newest one that it is meant to fight at all. Null for nobody. */
	@Nullable LivingEntity quarrelOf(NullMember member) {
		UUID leader = this.leaderIdOf(member);

		if (leader != null) {
			for (Quarrel quarrel : this.quarrels.getOrDefault(leader, new ArrayDeque<>())) {
				if (member.isFor(quarrel.target) && !this.spares(member, quarrel.target)) {
					return quarrel.target;
				}
			}
		}

		return null;
	}

	/** If this one is on the side of a player: their null members, pets and decoys, and themselves. */
	boolean isOwn(ServerPlayer leader, LivingEntity other) {
		NullMember member = of(other);
		return member != null ? leader.getUUID().equals(this.leaderIdOf(member)) : this.belongsTo(leader.getUUID(), other);
	}

	private boolean belongsTo(UUID leader, LivingEntity other) {
		ServerPlayer owner = Attacks.playerBehind(other);
		return owner != null && owner.getUUID().equals(leader) || this.omen.decoys.isOf(other, leader);
	}

	/** If two can never hurt each other: a null member, and its leader, what belongs to its leader, or others with the same leader. */
	private boolean isSameSide(NullMember member, LivingEntity other) {
		UUID leader = this.leaderIdOf(member);
		NullMember fellow = of(other);

		if (fellow != null) {
			UUID theirs = this.leaderIdOf(fellow);
			// Those without a leader have nothing against each other, also not the ones of a raid.
			return leader == null ? theirs == null : leader.equals(theirs);
		}

		return leader != null && this.belongsTo(leader, other);
	}

	/** If this one never attacks someone. */
	boolean spares(NullMember member, LivingEntity other) {
		return this.helps(member, other) || Features.NULL_DISGUISE.isTakenForOne(this.omen, other);
	}

	/** If someone is on the side of this one: other null members, its leader, and the team of its leader unless it fights them. */
	private boolean helps(NullMember member, LivingEntity other) {
		if (this.isSameSide(member, other)) {
			return true;
		}

		UUID leader = this.leaderIdOf(member);
		return leader != null && !member.call().team() && other instanceof ServerPlayer player && this.omen.teams.areTogether(leader, this.behind(player).getUUID());
	}

	/** Everyone in its world who it would heal, without itself. */
	List<LivingEntity> friendsOf(NullMember member) {
		ServerPlayer body = member.body();
		return body == null ? List.of() : body.level().players().stream()
			.filter(player -> player != body && player.isAlive() && !player.isSpectator() && this.helps(member, player))
			.map(player -> (LivingEntity) player).toList();
	}

	/** A splash potion breaks. The ones of healers only work on their own side, so that they never heal an enemy or hurt someone who should be healed. */
	public List<LivingEntity> reached(@Nullable Entity thrower, List<LivingEntity> victims) {
		NullMember member = this.members.isEmpty() ? null : of(thrower);
		return member == null ? victims : victims.stream().filter(victim -> this.helps(member, victim) && !victim.isInvertedHealAndHarm()).toList();
	}

	/** One of them puts down a TNT minecart, see {@link CartDrop}. It counts for whoever leads it. */
	boolean placeCart(NullMember member, Vec3 place) {
		ServerPlayer body = member.body();

		if (body == null) {
			return false;
		}

		ServerPlayer behind = this.behind(body);
		LifeEntry.Person person = behind == body ? LifeEntry.Person.plain("", member.name()) : this.omen.identity.person(behind);
		CartDrop.Plan plan = new CartDrop.Plan(NullStyleSettings.ticks(this.omen.settings.get(NullStyleSettings.CART_FUSE)), this.omen.settings.get(NullStyleSettings.CART_POWER).floatValue(),
			this.omen.settings.get(NullStyleSettings.CART_DAMAGE).floatValue(), this.omen.settings.get(NullStyleSettings.CART_FIRE), this.omen.settings.get(NullStyleSettings.CART_BREAKS));
		return CartDrop.place(this.omen, body, person, place, plan, victim -> victim instanceof LivingEntity other && this.helps(member, other));
	}

	/** Why the orders of null members do not let one player hurt someone, or null when they do. */
	public @Nullable Component refusal(ServerPlayer attacker, LivingEntity victim) {
		if (this.members.isEmpty()) {
			return null;
		}

		NullMember member = of(attacker);

		if (member != null) {
			return this.isSameSide(member, victim) ? Text.tr("null.same_side", "Null members do not hurt their own side.") : null;
		}

		NullMember hurt = of(victim);
		return hurt != null && attacker.getUUID().equals(this.leaderIdOf(hurt))
			? Text.tr("null.yours", "This null member fights for you. To fight against one, spawn it without a leader.")
			: null;
	}

	private void checkQuarrels() {
		long now = this.omen.scheduler.now();
		this.quarrels.entrySet().removeIf(entry -> {
			ServerPlayer leader = this.omen.server.getPlayerList().getPlayer(entry.getKey());
			// Someone who hides is forgotten, and not only out of sight. Otherwise they would run to them as soon as they are back.
			entry.getValue().removeIf(quarrel -> leader == null || !quarrel.target.isAlive() || IdentityService.isHidden(quarrel.target) || quarrel.target.level() != leader.level()
				|| !quarrel.target.closerThan(leader, GIVES_UP) || now - quarrel.since > FORGETS);
			return entry.getValue().isEmpty();
		});
	}

	// Orders

	/** A side got a new order. */
	void ordered(Object side, NullOrders.Given order) {
		if (order.order() == NullOrder.STOP && side instanceof UUID leader) {
			this.quarrels.remove(leader);
		}

		for (NullMember member : this.members.values()) {
			if (member.side().equals(side)) {
				member.ordered(order.order());
			}
		}
	}

	/** Which place in a formation this one has, and how many there are. Commanders are the first. */
	int[] placeOf(NullMember member) {
		Object side = member.side();
		int count = 0;
		int before = 0;
		boolean passed = false;

		for (NullMember other : this.members.values()) {
			if (other.body() == null || other.isLeaving() || !other.side().equals(side)) {
				continue;
			}

			count++;
			passed |= other == member;

			if (other != member && (other.rank() == member.rank() ? !passed : other.rank() == NullRank.COMMANDER)) {
				before++;
			}
		}

		return new int[] {before, count};
	}

	// Coming

	/** An admin makes null members, without a horn. */
	public Called spawn(Actor actor, NullForce force, @Nullable ServerPlayer leader, ServerLevel level, Vec3 centre) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		return this.call(force, leader, level, centre);
	}

	/** How many commanders come along when nobody says how many. */
	public int commandersFor(int soldiers) {
		int each = this.omen.settings.get(NullSettings.SOLDIERS_PER_COMMANDER);
		return each == 0 ? 0 : soldiers / each;
	}

	/** How many more there can be. */
	int room() {
		int most = this.omen.settings.get(NullSettings.MOST_AT_ONCE);
		return Math.max(0, most - this.members.size() - this.expected.stream().mapToInt(NullSalvo::expected).sum());
	}

	private void requireRoom(int wanted) throws RefusedException {
		BotService.requireAvailable();

		if (wanted <= 0) {
			throw new RefusedException(Text.tr("null.none_asked", "Say how many should come."));
		}

		if (this.room() == 0) {
			throw new RefusedException(Text.tr("null.full", "There are %s null members already, and there cannot be more at once.", this.omen.settings.get(NullSettings.MOST_AT_ONCE)));
		}
	}

	/** If someone can use a horn or rod now. */
	void requireCanCall(ServerPlayer player, int wanted) throws RefusedException {
		if (this.omen.settings.get(NullSettings.CALL_NEEDS_TOTEM) && this.totem.carrier() != player) {
			throw new RefusedException(Text.tr("null.needs_totem", "Only whoever carries the Totem of Null can call null members."));
		}

		this.requireRoom(wanted);
	}

	/** Keeps places for null members that come soon. */
	void expect(NullSalvo salvo) {
		this.expected.add(salvo);
	}

	void expectNoMore(NullSalvo salvo) {
		this.expected.remove(salvo);
	}

	/** If someone that this horn or rod called is still here, or comes soon. */
	boolean isCalledBy(UUID item) {
		return this.expected.stream().anyMatch(salvo -> item.equals(salvo.call.item())) || this.members.values().stream().anyMatch(member -> item.equals(member.call().item()));
	}

	/** @param leader who they follow, or null when they stay and only fight whoever attacks them */
	private Called call(NullForce force, @Nullable ServerPlayer leader, ServerLevel level, Vec3 centre) throws RefusedException {
		this.requireRoom(force.size());
		List<NullMember> all = this.muster(NullCall.by(leader), force, level, centre);
		all.forEach(member -> this.arrivals.add(new Arrival(member, level, centre, NEAREST, FURTHEST, false)));
		int leading = (int) all.stream().filter(member -> member.rank() == NullRank.COMMANDER).count();
		return new Called(all.size() - leading, leading);
	}

	/** They appear around a place, as many as there is room for. */
	void summon(NullCall call, NullForce force, ServerLevel level, Vec3 centre, double distance, boolean smokes) {
		this.muster(call, force, level, centre).forEach(member -> this.arrivals.add(around(member, level, centre, distance, smokes)));
	}

	private static Arrival around(NullMember member, ServerLevel level, Vec3 centre, double distance, boolean smokes) {
		return new Arrival(member, level, centre, distance * 0.6, distance * 1.2, smokes);
	}

	/**
	 * Makes null members that are not in the world yet, as many as there is room for. Commanders come first when there is not
	 * enough room for all, and then those with a style of their own. Whoever calls this has to send them somewhere.
	 */
	List<NullMember> muster(NullCall call, NullForce force, ServerLevel level, Vec3 centre) {
		int room = BotService.available() ? this.room() : 0;
		int leading = Math.min(force.commanders(), room);
		List<NullStyle> soldiers = force.line(room - leading);
		int count = leading + soldiers.size();
		boolean tells = count <= MOST_MESSAGES;
		List<NullMember> all = new ArrayList<>();

		for (int i = 0; i < count; i++) {
			NullRank rank = i < leading ? NullRank.COMMANDER : NullRank.SOLDIER;
			NullStyle style = i < leading ? this.omen.settings.get(NullSettings.COMMANDER_STYLE) : soldiers.get(i - leading);
			NullMember member = new NullMember(this, rank, style, this.newName(rank), call, null, tells, level, centre);
			this.members.put(member.id(), member);
			all.add(member);
		}

		if (!tells) {
			this.tellAll(Text.tr("null.joined_many", "%s null members joined the game", count));
		}

		this.omen.views.changed();
		return all;
	}

	/** A name that nobody has or had. Also for someone who only wants to look like one of them. */
	public String newName(NullRank rank) {
		return NullNames.make(this.omen, rank, this::isTaken);
	}

	private boolean isTaken(String name) {
		return this.members.values().stream().anyMatch(other -> other.name().equalsIgnoreCase(name)) || this.omen.identity.isShownName(name);
	}

	/** Sends one of a raid to its target. */
	void send(NullMember member, ServerLevel level, Vec3 target, int distance, NullArrival how) {
		RandomSource random = level.getRandom();
		double angle = random.nextDouble() * Mth.TWO_PI;
		double away = distance * Math.sqrt(random.nextDouble());
		double x = target.x + Math.cos(angle) * away;
		double z = target.z + Math.sin(angle) * away;
		double ground = level.isLoaded(BlockPos.containing(x, target.y, z)) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) : Double.MAX_VALUE;

		// Under a roof they would only land on top of it.
		if (how == NullArrival.PEARLS && level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(target.x), Mth.floor(target.z)) <= target.y + 1.5 && ground < target.y + PEARL_HEIGHT) {
			level.addFreshEntity(this.pearl(member, level, new Vec3(x, target.y + PEARL_HEIGHT + random.nextInt(20), z)));
		} else {
			this.arrivals.add(around(member, level, target, distance, true));
		}
	}

	/** A pearl that brings one of them. Whoever asks for it has to put it in the world. */
	NullPearl pearl(NullMember member, ServerLevel level, Vec3 start) {
		NullPearl pearl = new NullPearl(level, start, this.omen.scheduler.now() + LONGEST_FALL, place -> this.landed(member, level, place));
		this.falling.put(member, pearl);
		return pearl;
	}

	private void landed(NullMember member, ServerLevel level, Vec3 place) {
		if (this.falling.remove(member) != null && this.isHere(member) && this.enter(member, level, place, 0, 1.5)) {
			level.playSound(null, place.x, place.y, place.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
			level.sendParticles(ParticleTypes.PORTAL, place.x, place.y + 1, place.z, 30, 0.3, 0.6, 0.3, 0.5);
		}
	}

	/** Pearls that fell into the void, or somewhere that is not loaded. */
	private void checkPearls() {
		long now = this.omen.scheduler.now();

		for (Map.Entry<NullMember, NullPearl> entry : List.copyOf(this.falling.entrySet())) {
			if (entry.getValue().isRemoved() || now >= entry.getValue().until()) {
				entry.getValue().discard();
				NullMember member = entry.getKey();
				this.landed(member, member.level(), member.post());
			}
		}
	}

	/** If it was not sent away or killed since. */
	boolean isHere(NullMember member) {
		return this.members.get(member.id()) == member;
	}

	/** It was stopped before it got here. */
	void cancel(NullMember member) {
		if (member.isNew() && this.members.remove(member.id()) != null) {
			this.falling.remove(member);

			// Nobody was told about the others yet.
			if (!member.tells()) {
				this.left.add(member.name());
			}

			this.omen.views.changed();
		}
	}

	private void arrive() {
		for (int i = 0; i < ARRIVE_PER_TICK && !this.arrivals.isEmpty(); i++) {
			Arrival arrival = this.arrivals.poll();

			// It can be sent away before it is there.
			if (!this.isHere(arrival.member) || !this.enter(arrival.member, arrival.level, arrival.centre, arrival.nearest, arrival.furthest) || !arrival.smokes) {
				continue;
			}

			ServerPlayer body = arrival.member.body();

			if (body != null) {
				ServerLevel level = body.level();
				level.sendParticles(ParticleTypes.LARGE_SMOKE, body.getX(), body.getY() + 1, body.getZ(), 40, 0.35, 0.6, 0.35, 0.02);
				level.sendParticles(ParticleTypes.SQUID_INK, body.getX(), body.getY() + 1, body.getZ(), 15, 0.3, 0.6, 0.3, 0.03);
				level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.6F, 0.5F);
			}
		}
	}

	/** Puts one in the world near a place. */
	private boolean enter(NullMember member, ServerLevel level, Vec3 centre, double nearest, double furthest) {
		Vec3 place = BrainService.findPlace(level, centre, nearest, furthest);

		if (place == null && nearest > NEAREST) {
			// Such as in a small room.
			place = BrainService.findPlace(level, centre, 1, nearest);
		}

		boolean isNew = member.isNew();

		try {
			member.arrive(level, place == null ? centre : place);
		} catch (RefusedException e) {
			Omen.LOGGER.warn("A null member could not come: {}", e.reason().getString());
			this.members.remove(member.id());
			this.omen.views.changed();
			return false;
		}

		if (isNew) {
			ServerPlayer leader = this.leaderOf(member);
			member.setPosted(leader != null && (leader.level() != level || !leader.position().closerThan(member.post(), FAR)));

			if (member.tells()) {
				this.joined.add(member.name());
			}
		}

		return true;
	}

	/** From stasis or death. Close to its leader when they are far away by now. */
	private void bringBack(NullMember member) {
		LivingEntity leader = member.leader();
		boolean follows = leader != null && (member.wasKilled() || leader.level() != member.level() || leader.position().distanceToSqr(member.post()) > GIVES_UP * GIVES_UP / 4);
		this.enter(member, follows ? (ServerLevel) leader.level() : member.level(), follows ? leader.position() : member.post(), NEAREST, FURTHEST);
	}

	// Raids

	public @Nullable NullRaid raid() {
		return this.raid;
	}

	/** Only one at a time, so that everyone knows what the bar at the top is about. */
	public void startRaid(Actor actor, NullRaid.Goal goal, NullRaid.Plan plan) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);

		if (this.raid != null) {
			throw new RefusedException(Text.tr("null.raid.running", "There is a raid already. Stop it first."));
		}

		this.requireRoom(plan.size());
		NullRaid next = new NullRaid(this.omen, this, goal, plan);

		if (goal.group() != null && !next.hasTargets()) {
			throw new RefusedException(Text.tr("items.nobody", "Nobody of them is online."));
		}

		this.raid = next;
		next.announceStart();
		this.omen.audit.record(actor, "null raid start", goal.group() == null ? "a place" : goal.group().describe().getString(), "",
			plan.waves() + " waves of " + plan.force().note() + (plan.boss() ? ", with the boss" : ""));
		this.omen.views.changed();
	}

	public void stopRaid(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);

		if (this.raid == null) {
			throw new RefusedException(Text.tr("null.raid.none", "There is no raid right now."));
		}

		this.omen.audit.record(actor, "null raid stop", "everyone", "", "");
		this.raid.stopped();
	}

	/** Everyone who is still in it leaves. */
	void raidOver(NullRaid over) {
		if (this.raid == over) {
			this.raid = null;
		}

		for (NullMember member : List.copyOf(this.members.values())) {
			// Those who are leaving do that by themselves.
			if (member.raid() != over || member.isLeaving()) {
				continue;
			}

			UUID leader = this.leaderIdOf(member);

			if (leader == null) {
				this.leave(member);
			} else {
				member.joinSide(leader);
			}
		}

		this.omen.views.changed();
	}

	// The boss

	public @Nullable NullBoss boss() {
		return this.boss;
	}

	/** If this is the body of a boss, which can have more hearts than anyone else. */
	public static boolean isBoss(@Nullable Entity entity) {
		NullMember member = of(entity);
		return member != null && member.boss() != null;
	}

	/** It comes out of smoke near a place, with everyone who follows it. Only one at a time, like a raid. */
	public void startBoss(Actor actor, NullForce escort, ServerLevel level, Vec3 centre) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);

		if (this.boss != null) {
			throw new RefusedException(Text.tr("null.boss.running", "There is a boss already. Stop that fight first."));
		}

		this.requireRoom(1 + escort.size());
		NullBoss next = new NullBoss(this.omen, this, null);
		NullCall call = NullCall.of(next);
		this.arrivals.add(around(this.makeBoss(next, call, level, centre), level, centre, FURTHEST, true));
		this.summon(call, escort, level, centre, FURTHEST, true);
		this.omen.audit.record(actor, "null boss start", next.describe().getString(), "", escort.size() == 0 ? "alone" : "with " + escort.note());
	}

	public void stopBoss(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);

		if (this.boss == null) {
			throw new RefusedException(Text.tr("null.boss.none", "There is no boss right now."));
		}

		this.omen.audit.record(actor, "null boss stop", this.boss.describe().getString(), "", "");
		this.members.values().stream().filter(member -> member.boss() == this.boss).findFirst().ifPresent(this::leave);
	}

	/** The one for the last wave of a raid. Null when there is one already, or no room for it. Whoever calls this has to send it somewhere. */
	@Nullable NullMember raidBoss(NullRaid raid, ServerLevel level, Vec3 centre) {
		return this.boss != null || this.room() == 0 ? null : this.makeBoss(new NullBoss(this.omen, this, raid), NullCall.of(raid), level, centre);
	}

	private NullMember makeBoss(NullBoss next, NullCall call, ServerLevel level, Vec3 centre) {
		String name = NullNames.boss(this.omen, this::isTaken);
		NullMember member = new NullMember(this, NullRank.COMMANDER, next.style(), name, call, next, true, level, centre);
		this.members.put(member.id(), member);
		this.boss = next;
		next.begins(member);
		this.omen.views.changed();
		return member;
	}

	/** Everyone who came with it leaves too. In a raid the others go on. */
	void bossOver(NullBoss over) {
		if (this.boss == over) {
			this.boss = null;
		}

		// Those who are leaving do that by themselves, and a boss that falls over too.
		this.sendAway(member -> member.call().boss() == over && member.boss() == null && !member.isLeaving());
		this.omen.views.changed();
	}

	/** Someone was hurt. For a boss it is remembered who did it. */
	public void damaged(LivingEntity victim, DamageSource source, float damage) {
		NullMember member = this.boss == null ? null : of(victim);
		ServerPlayer attacker = member == null || member.boss() == null ? null : Attacks.playerBehind(source.getEntity());

		if (attacker != null) {
			ServerPlayer behind = this.behind(attacker);

			if (!BotService.isBot(behind)) {
				member.boss().hit(behind, damage);
			}
		}
	}

	void tellEveryone(Component text) {
		this.omen.server.getPlayerList().broadcastSystemMessage(text, false);
	}

	/** A player dies. Comes before anything is dropped. */
	public void dying(ServerPlayer player) {
		this.totem.dying(player);

		if (this.raid != null) {
			this.raid.died(player);
		}
	}

	public void left(ServerPlayer player) {
		if (this.raid != null) {
			this.raid.left(player);
		}

		if (this.boss != null) {
			this.boss.left(player);
		}
	}

	// The end of the army

	/** The Totem of Null popped, or its carrier dies with it. Everyone stands still, and then all of them die at once. */
	void doom(ServerPlayer carrier) {
		long delay = this.omen.settings.get(NullSettings.TOTEM_DELAY);
		long at = this.omen.scheduler.now() + MovementService.ticks(delay);
		List<NullMember> all = this.members.values().stream().filter(this::obeysTotem).toList();
		all.forEach(member -> member.doom(at));

		if (!all.isEmpty()) {
			carrier.sendSystemMessage(Text.bad(Text.tr("null.totem.doom", "The Totem of Null is broken. All %s null members die in %s.", all.size(), DurationType.text(delay))));
			this.omen.views.changed();
		}
	}

	private void checkDoomed() {
		long now = this.omen.scheduler.now();
		List<NullMember> due = this.members.values().stream().filter(member -> member.isDoomed(now)).toList();

		if (due.isEmpty()) {
			return;
		}

		boolean tells = due.size() <= MOST_MESSAGES;

		for (NullMember member : due) {
			ServerPlayer body = member.body();

			if (body == null) {
				// On the way, or in stasis.
				this.leave(member);
			} else if (member.perish()) {
				this.died(body, tells);
			}
		}

		if (!tells && this.omen.settings.get(NullSettings.DEATH_MESSAGES)) {
			this.omen.server.getPlayerList().broadcastSystemMessage(Text.tr("null.died_many", "%s null members died", due.size()), false);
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
		int count = this.members.size();
		this.sendAllAway();
		return count;
	}

	/** Without asking anyone, such as for the panic button. Also ends a raid. */
	public void sendAllAway() {
		if (this.raid != null) {
			this.raid.stopped();
		}

		this.sendAway(member -> true);
	}

	/** All of them leave through portals. Also ends a raid. Gives how many that are. */
	int leaveAll() {
		List<NullMember> all = this.members.values().stream().filter(member -> !member.isLeaving()).toList();
		this.exit.start(all);

		if (this.raid != null) {
			this.raid.stopped();
		}

		return all.size();
	}

	void sendAway(Predicate<NullMember> which) {
		List.copyOf(this.members.values()).stream().filter(which).forEach(this::leave);
	}

	/** Someone must not use anything anymore. Everyone they called goes away. With the totem they do not lead the others either, see {@link NullTotem#leader}. */
	public void lockedDown(UUID player) {
		this.sendAway(member -> player.equals(member.call().caller()));
	}

	/** Takes one away, with a leave message. */
	void leave(NullMember member) {
		if (this.members.remove(member.id()) != null) {
			this.forgetName(member);
			this.exit.forget(member);
			boolean known = !member.isNew() || !member.tells();
			member.takeAway();
			NullPearl pearl = this.falling.remove(member);

			if (pearl != null) {
				pearl.discard();
			}

			if (known) {
				this.left.add(member.name());
			}

			if (member.boss() != null) {
				member.boss().gone();
			}

			this.omen.views.changed();
		}
	}

	/** Nobody has this name again, apart from the boss. So a move does not have to know it anymore. */
	private void forgetName(NullMember member) {
		if (member.boss() == null && this.members.values().stream().noneMatch(other -> other.name().equals(member.name()))) {
			this.omen.moves.saved.forgetBot(member.name());
		}
	}

	/** Something else took it out of the world, or it died before. */
	void gone(NullMember member) {
		if (this.isHere(member) && member.wasKilled() && !member.isDoomed() && !member.isLeaving() && member.raid() == null && member.boss() == null && member.call().boss() == null
			&& !this.omen.settings.get(NullSettings.KICKED)) {
			member.comeBackLater();
			this.omen.views.changed();
			return;
		}

		if (this.members.remove(member.id()) != null) {
			this.forgetName(member);
			this.exit.forget(member);
			this.left.add(member.name());

			if (member.boss() != null) {
				member.boss().gone();
			}

			this.omen.views.changed();
		}
	}

	/** @param tells if it has a message of its own */
	void died(ServerPlayer body, boolean tells) {
		if (tells && this.omen.settings.get(NullSettings.DEATH_MESSAGES) && body.level().getGameRules().get(GameRules.SHOW_DEATH_MESSAGES)) {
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

	/** Their time is over, nobody leads them anymore, or they cannot get there. */
	private void checkLeaders() {
		Set<UUID> leaders = new HashSet<>();
		int patience = MovementService.ticks(this.omen.settings.get(NullSettings.LEADER_GONE));

		for (NullMember member : List.copyOf(this.members.values())) {
			if (member.isTimeOver()) {
				this.leave(member);
				continue;
			}

			UUID leader = this.leaderIdOf(member);

			if (leader == null) {
				continue;
			}

			leaders.add(leader);

			if (this.away.getOrDefault(leader, 0) >= patience || member.lostFor() >= LOST_AFTER) {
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
	public @Nullable Property skin() {
		String account = this.omen.settings.get(NullSettings.SKIN_ACCOUNT);
		SkinService.Skin skin = account.isEmpty() ? null : this.omen.identity.skins.find(account);
		return skin == null ? null : skin.textures();
	}

	void skinChanged() {
		this.skin();
		this.omen.identity.changed();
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

	/** Dresses another bot like a basic soldier, such as one that shows something. */
	public void dress(ServerPlayer body) {
		this.gear.dress(body, NullKit.SOLDIER, NullStyle.BASIC);
	}

	/** The look of a null member, for another bot. */
	public GameProfile look(String name) {
		return NullLook.profile(name, this.skin());
	}

	/** Those who are here get it at once. */
	void gearChanged(NullKit kit) {
		for (NullMember member : this.members.values()) {
			ServerPlayer body = member.body();

			if (member.kit() == kit && body != null && body.isAlive()) {
				member.dress(body);
			}
		}
	}

	void shieldsChanged() {
		for (NullKit kit : NullKit.values()) {
			this.gearChanged(kit);
		}

		this.omen.views.changed();
	}

	// Ticking

	/** Comes before the bots do something. */
	public void tick() {
		if (!this.joined.isEmpty() || !this.left.isEmpty()) {
			this.tellNames();
		}

		this.totem.tick();
		this.orders.tick();

		if (this.raid != null) {
			this.raid.tick();
		}

		if (this.boss != null) {
			this.boss.tick();
		}

		this.rewards.tick();

		// Also when nobody is here anymore, because the last portal is still open then.
		this.exit.tick();

		if (this.members.isEmpty()) {
			return;
		}

		long now = this.omen.scheduler.now();
		this.arrive();
		this.checkPearls();
		this.checkQuarrels();

		for (NullMember member : List.copyOf(this.members.values())) {
			if (member.isDue()) {
				this.bringBack(member);
			}
		}

		this.checkDoomed();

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
		if (this.raid != null) {
			this.raid.close();
		}

		if (this.boss != null) {
			this.boss.close();
			this.boss = null;
		}

		this.exit.close();
		this.members.values().forEach(NullMember::takeAway);
		this.members.clear();
		this.arrivals.clear();
		this.falling.values().forEach(NullPearl::discard);
		this.falling.clear();
		this.expected.clear();
		this.quarrels.clear();
		this.orders.clear();
	}
}
