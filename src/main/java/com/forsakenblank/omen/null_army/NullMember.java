package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.Bot;
import com.forsakenblank.omen.bot.brain.Brain;
import com.forsakenblank.omen.bot.brain.BrainService;
import com.forsakenblank.omen.bot.brain.Cause;
import com.forsakenblank.omen.bot.brain.Ground;
import com.forsakenblank.omen.bot.motion.Routine;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.mixin.bot.LivingEntityInvoker;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.weapon.Explosive;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** NUL-01: one null member. How it walks and fights is in its {@link Brain}, and who leads it is always asked at {@link NullArmy}. */
public final class NullMember implements Bot.Life, Cause {
	private static final int EVERY_LAYER = 0x7F;
	/** The right hand, and a skin with all of its layers. */
	private static final ClientInformation LOOKS = new ClientInformation("en_us", 2, ChatVisiblity.FULL, true, EVERY_LAYER, HumanoidArm.RIGHT, false, false, ParticleStatus.ALL);
	private static final int FULL_FOOD = 20;
	/** Ends by itself after two seconds, and is never saved. */
	private static final TicketType TICKET = TicketType.ENDER_PEARL;
	private static final int TICKET_EVERY = 20;
	private static final int TICKET_IN_FLIGHT = 4;
	/** Only the chunk it is in ticks, and the ones around it are there. */
	private static final int TICKET_RADIUS = 2;
	private static final int SEARCH_EVERY = 10;
	/** Further away from their leader than this, the target of an order is fought without staying near the leader. */
	private static final double STAYS_WITHIN = 40;
	/** Whoever is this close to their leader stays right there when they should hold. */
	private static final double HOLDS_WITHIN = 10;
	/** From its post it only fights for its leader within this distance. */
	private static final double GUARDS = 24;
	/** Who came down far away follows their leader from this distance on. */
	private static final double JOINS_WITHIN = 24;
	/** It lets go of who it was sent to attack when they are this far away. */
	private static final double HUNTS_WITHIN = 96;
	/** How far down there can be ground below someone who flies. */
	private static final int DEEPEST = 64;

	private final OmenServer omen;
	private final NullArmy army;
	private final UUID id = UUID.randomUUID();
	private final NullRank rank;
	/** Only the boss changes it. */
	private NullStyle style;
	private final String name;
	private NullCall call;
	/** The fight that this one is the boss of, or null. */
	private final @Nullable NullBoss boss;
	/** If its arrival has a message of its own. */
	private final boolean tells;
	private @Nullable Bot bot;
	private @Nullable Brain brain;
	/** Where it was last, or where it will arrive. */
	private ServerLevel level;
	private Vec3 post;
	/** Its totem popped, and what comes of that has to wait until the hit is over. */
	private boolean popped;
	private int stasisLeft;
	/** A phase of the boss is over, which has to wait for the same reason. */
	private boolean phaseOver;
	/** When it comes back from stasis, or -1. */
	private long backAt = -1;
	/** What it had when it vanished, by slot of the inventory. */
	private List<ItemStack> kept = List.of();
	/** It never was in the world. */
	private boolean isNew = true;
	/** When it leaves by itself, or -1 for never. */
	private long leavesAt = -1;
	/** It died, and may come back. */
	private boolean killed;
	/** When it dies because of the Totem of Null, or -1. */
	private long diesAt = -1;
	/** It stays where it is although it has a leader, because that one is far away. */
	private boolean posted;
	/** Who it was sent to attack, before anything else. */
	private @Nullable LivingEntity prey;
	/** Where it goes to leave through a portal, or null. It listens to nobody anymore. */
	private @Nullable Vec3 exit;
	private List<LivingEntity> near = List.of();
	private long searchedAt = -SEARCH_EVERY;

	NullMember(NullArmy army, NullRank rank, NullStyle style, String name, NullCall call, @Nullable NullBoss boss, boolean tells, ServerLevel level, Vec3 post) {
		this.army = army;
		this.omen = army.omen();
		this.rank = rank;
		this.style = style;
		this.name = name;
		this.call = call;
		this.boss = boss;
		this.tells = tells;
		this.level = level;
		this.post = post;
		// The boss has its phases instead.
		this.stasisLeft = rank == NullRank.COMMANDER && boss == null && this.omen.settings.get(NullSettings.STASIS) ? this.omen.settings.get(NullSettings.STASIS_USES) : 0;
	}

	// About it

	public UUID id() {
		return this.id;
	}

	public NullRank rank() {
		return this.rank;
	}

	public NullStyle style() {
		return this.style;
	}

	public boolean isBoss() {
		return this.boss != null;
	}

	/** What it wears and carries. */
	NullKit kit() {
		return this.boss != null ? NullKit.BOSS : this.rank == NullRank.COMMANDER ? NullKit.COMMANDER : NullKit.of(this.style);
	}

	/** Its rank and style in words. */
	public Component kind() {
		if (this.rank == NullRank.SOLDIER) {
			return this.style == NullStyle.BASIC ? this.rank.displayName() : this.style.displayName();
		}

		Component rank = this.boss != null ? NullKit.BOSS.displayName() : this.rank.displayName();
		return this.style == NullStyle.BASIC ? rank : Text.tr("null.kind", "%s (%s)", rank, this.style.displayName());
	}

	/** The fight that this one is the boss of, or null. */
	@Nullable NullBoss boss() {
		return this.boss;
	}

	public String name() {
		return this.name;
	}

	NullCall call() {
		return this.call;
	}

	/** The raid it belongs to, or null. */
	@Nullable NullRaid raid() {
		return this.call.raid();
	}

	/** Its raid is over, and it stays with whoever took it over. */
	void joinSide(UUID leader) {
		this.call = new NullCall(leader, null, 0, true, true, false, null, null);
	}

	boolean tells() {
		return this.tells;
	}

	boolean isNew() {
		return this.isNew;
	}

	/** It died before, and is not back yet. */
	boolean wasKilled() {
		return this.killed;
	}

	boolean isTimeOver() {
		return this.leavesAt >= 0 && this.omen.scheduler.now() >= this.leavesAt;
	}

	/** Null before it arrived, and while it is in stasis. */
	public @Nullable ServerPlayer body() {
		return this.bot == null ? null : this.bot.body();
	}

	/** What it does now, for the page. */
	public Component doing() {
		ServerPlayer body = this.body();

		if (this.backAt >= 0) {
			long seconds = this.secondsAway();
			return this.killed ? Text.tr("null.comes_back", "dead, back in %s seconds", seconds) : Text.tr("null.in_stasis", "in stasis, back in %s seconds", seconds);
		} else if (body == null) {
			return Text.tr("null.arrives", "on the way");
		} else if (!body.isAlive()) {
			return Text.tr("null.dies", "dead");
		} else if (this.isDoomed()) {
			return Text.tr("null.doomed", "dies soon");
		} else if (this.isLeaving()) {
			return Text.tr("null.leaves", "leaves through a portal");
		} else if (FreezeService.isFrozen(body)) {
			return Text.tr("null.frozen", "frozen");
		} else if (this.brain != null && this.brain.isHealing()) {
			return Text.tr("null.heals", "heals");
		} else if (this.brain != null && this.brain.isFighting()) {
			return Text.tr("null.fights", "fights");
		}

		NullOrder order = this.order().order();
		return order == NullOrder.HOLD || order == NullOrder.FORMATION || order == NullOrder.STOP ? order.displayName()
			: this.leader() == null ? Text.tr("null.waits", "waits")
			: this.isInRaid() ? Text.tr("null.hunts", "looks for its target")
			: Text.tr("null.follows", "follows");
	}

	/** How long it takes until it comes back from stasis or death, in seconds. 0 while it is here. */
	long secondsAway() {
		return this.backAt < 0 ? 0 : Math.max(1, (this.backAt - this.omen.scheduler.now() + 19) / 20);
	}

	/** For how long it could not get to its leader, in ticks. */
	int lostFor() {
		return this.brain == null ? 0 : this.brain.lostFor();
	}

	// What it fights for

	/** If it attacks the targets of a raid, and was not taken over by the Totem of Null. */
	private boolean isInRaid() {
		return this.raid() != null && this.army.leaderIdOf(this) == null;
	}

	/** If it is a boss without a raid, or came with one. Those attack everyone who is near. */
	private boolean isInBossFight() {
		return this.call.boss() != null;
	}

	private NullOrders.Given order() {
		return this.army.orders.of(this.side());
	}

	/**
	 * If it stays in its place, although it has a leader who it could follow: because of an order, or because it came down far away
	 * from them.
	 */
	boolean isPosted() {
		return this.posted || this.order().order() == NullOrder.HOLD;
	}

	void setPosted(boolean posted) {
		this.posted = posted;
	}

	/** Its side got a new order. */
	void ordered(NullOrder order) {
		if (this.isLeaving()) {
			return;
		}

		this.posted = false;
		this.prey = null;
		ServerPlayer body = this.body();
		ServerPlayer leader = this.army.leaderOf(this);

		if (order == NullOrder.HOLD && body != null) {
			// Whoever ran off comes back to where their leader is now, and the others stay where they are.
			Vec3 place = leader == null || leader.level() != body.level() || body.closerThan(leader, HOLDS_WITHIN) || IdentityService.isHidden(leader) ? null
				: BrainService.findPlace(leader.level(), leader.position(), 1.5, HOLDS_WITHIN / 2);
			this.post = place == null ? body.position() : place;
		}
	}

	/** Attacks someone as soon as it is there. */
	void hunt(@Nullable LivingEntity prey) {
		this.prey = prey;
	}

	private @Nullable LivingEntity prey() {
		ServerPlayer body = this.body();

		if (this.prey != null && (!this.prey.isAlive() || this.prey.isRemoved() || this.prey.isSpectator() || IdentityService.isHidden(this.prey) || this.army.spares(this, this.prey)
			|| body != null && (this.prey.level() != body.level() || !this.prey.closerThan(body, HUNTS_WITHIN)))) {
			this.prey = null;
		}

		return this.prey;
	}

	/** Following someone who is hidden, or who only watches, would tell where they are. In a raid, it goes after its target like after a leader. */
	@Override
	public @Nullable LivingEntity leader() {
		if (this.isLeaving()) {
			return null;
		}

		if (this.isInRaid()) {
			return this.order().order() == NullOrder.HOLD ? null : this.raid().prey(this);
		}

		if (this.isInBossFight()) {
			return this.order().order() == NullOrder.HOLD || this.boss != null ? null : this.call.boss().body();
		}

		if (this.isPosted()) {
			return null;
		}

		ServerPlayer leader = this.army.leaderOf(this);

		if (leader == null || !leader.isAlive() || leader.isSpectator() || IdentityService.isHidden(leader)) {
			return null;
		}

		LivingEntity target = this.order().target();
		// Otherwise it would come back before it gets there.
		return target != null && (target.level() != leader.level() || !target.closerThan(leader, STAYS_WITHIN)) ? null : leader;
	}

	@Override
	public Vec3 post() {
		return this.exit == null ? this.post : this.exit;
	}

	/** It goes here from now on, and does nothing else until {@link NullExit} takes it out of the world. */
	void leaveTo(Vec3 place) {
		this.exit = place;
		this.prey = null;
	}

	boolean isLeaving() {
		return this.exit != null;
	}

	/** If it is meant to fight this kind of enemy for its leader. */
	boolean isFor(LivingEntity target) {
		return target instanceof Player ? this.call.players() : this.call.mobs();
	}

	@Override
	public List<LivingEntity> enemies() {
		NullOrders.Given order = this.order();
		LivingEntity prey = this.prey();

		if (order.order() == NullOrder.STOP || this.isLeaving()) {
			return List.of();
		} else if (order.order() == NullOrder.ATTACK && order.target() != null) {
			return List.of(order.target());
		} else if (order.order() == NullOrder.EVERYONE) {
			return this.everyoneNear(order);
		} else if (this.isInRaid()) {
			return this.raid().enemies(this);
		} else if (this.isInBossFight()) {
			return this.call.boss().enemies(this);
		} else if (prey != null) {
			return List.of(prey);
		}

		LivingEntity quarrel = this.army.quarrelOf(this);
		return quarrel == null || this.isPosted() && !quarrel.position().closerThan(this.post, GUARDS) ? List.of() : List.of(quarrel);
	}

	/** Around its leader, or around itself when it has none. The closest to itself comes first. */
	private List<LivingEntity> everyoneNear(NullOrders.Given order) {
		LivingEntity leader = this.leader();
		ServerPlayer body = this.body();

		if (body == null) {
			return List.of();
		}

		List<LivingEntity> all;

		if (leader != null) {
			all = this.army.orders.near(order, leader);
		} else {
			long now = this.omen.scheduler.now();

			if (now - this.searchedAt >= SEARCH_EVERY) {
				this.searchedAt = now;
				this.near = this.army.orders.around(body);
			}

			all = this.near;
		}

		return all.stream().filter(other -> this.isFor(other) && !this.army.spares(this, other)).sorted(Comparator.comparingDouble(other -> other.distanceToSqr(body))).toList();
	}

	/** Whoever stops fighting does not even hit back. */
	@Override
	public boolean spares(LivingEntity other) {
		return this.order().order() == NullOrder.STOP || this.isDoomed() || this.isLeaving() || this.army.spares(this, other);
	}

	@Override
	public Object side() {
		UUID leader = this.army.leaderIdOf(this);
		return leader != null ? leader : this.raid() != null ? this.raid() : this.isInBossFight() ? this.call.boss() : NullArmy.NOBODY;
	}

	@Override
	public List<LivingEntity> friends() {
		return this.army.friendsOf(this);
	}

	@Override
	public boolean placeCart(Vec3 place) {
		return this.army.placeCart(this, place);
	}

	@Override
	public boolean isHarmless(Entity explosive) {
		ServerPlayer body = this.body();
		return body != null && explosive instanceof Explosive one && one.spares(body);
	}

	/** NUL-17: every move that it may use. If it has the items for one, and if it fits, is up to its brain. */
	@Override
	public List<Routine> routines() {
		return this.omen.moves.routinesOf(this);
	}

	@Override
	public @Nullable Vec3 spot() {
		LivingEntity leader = this.order().order() == NullOrder.FORMATION && !this.isInRaid() ? this.leader() : null;

		if (leader == null) {
			return null;
		}

		int[] place = this.army.placeOf(this);
		return this.order().shape().place(leader.position(), leader.getYRot(), place[0], place[1]);
	}

	// The end

	/** Stands still from now on, and dies at this tick. */
	void doom(long at) {
		if (this.diesAt < 0) {
			this.diesAt = at;
		}
	}

	boolean isDoomed() {
		return this.diesAt >= 0;
	}

	boolean isDoomed(long now) {
		return this.isDoomed() && now >= this.diesAt;
	}

	/** Falls over and leaves. Gives false when it is dead already. */
	boolean perish() {
		ServerPlayer body = this.body();

		if (body == null || !body.isAlive()) {
			return false;
		}

		this.forgetBrain();
		body.setHealth(0);
		return true;
	}

	/** It died, but its time is not over. */
	void comeBackLater() {
		this.kept = List.of();
		this.backAt = this.omen.scheduler.now() + MovementService.ticks(this.omen.settings.get(NullSettings.RESPAWN_TIME));
	}

	// Coming and going

	/** Puts it in the world. */
	void arrive(ServerLevel level, Vec3 place) throws RefusedException {
		this.level = level;
		this.post = place;
		this.backAt = -1;
		this.popped = false;
		this.phaseOver = false;
		this.killed = false;

		if (this.isNew) {
			this.isNew = false;
			this.leavesAt = this.call.stays() == 0 ? -1 : this.omen.scheduler.now() + this.call.stays();
		}

		this.bot = this.omen.bots.spawn(NullLook.profile(this.name, this.army.skin()), LOOKS, level, place, level.getRandom().nextInt(360) - 180, this);
		ServerPlayer body = this.bot.body();

		if (this.kept.isEmpty()) {
			this.army.gear.pack(body, this.kit(), this.style);
			this.omen.moves.supply(this, body);
		} else {
			for (int slot = 0; slot < this.kept.size(); slot++) {
				body.getInventory().setItem(slot, this.kept.get(slot));
			}

			this.dress(body);
			this.kept = List.of();
		}

		if (this.boss != null) {
			this.boss.prepare(body);
		}

		body.setHealth(body.getMaxHealth());
		this.brain = this.omen.brains.add(this.bot, this, this.omen.settings.get(NullSettings.of(this.kit()).skill).skill(), this.style.tricks(this.rank));
		this.brain.setHabits(NullStyleSettings.habits(this.omen));
	}

	/** Gives it the gear of now, and leaves everything else that it has. */
	void dress(ServerPlayer body) {
		this.army.gear.dress(body, this.kit(), this.style);
	}

	/** Takes it out of the world, without a word about it. */
	void takeAway() {
		this.forgetBrain();
		Bot bot = this.bot;
		this.bot = null;
		this.backAt = -1;

		if (bot != null) {
			this.omen.bots.remove(bot);
			this.omen.freeze.botGone(bot.body().getUUID());
		}
	}

	private void forgetBrain() {
		if (this.brain != null) {
			this.omen.brains.remove(this.brain);
			this.brain = null;
		}
	}

	/** Settings can change while it is here. */
	void refresh() {
		if (this.brain != null) {
			this.brain.setSkill(this.omen.settings.get(NullSettings.of(this.kit()).skill).skill());
			this.brain.setHabits(NullStyleSettings.habits(this.omen));
		}
	}

	boolean isDue() {
		return this.backAt >= 0 && this.omen.scheduler.now() >= this.backAt;
	}

	ServerLevel level() {
		return this.level;
	}

	/**
	 * Like with the pearl of a stasis chamber that somebody else sets off.
	 *
	 * @param time  until it comes back, in milliseconds
	 * @param keeps if it has the same items when it is back, and not all of them again
	 */
	private void vanish(ServerPlayer body, long time, boolean keeps) {
		if (this.brain != null) {
			// In the middle of a move, it does not wear everything that belongs on it.
			this.brain.rest();
		}

		this.level = body.level();
		// Whoever flew comes back on the ground, and who fell into the void where they came from.
		Vec3 ground = body.onGround() ? body.position() : Ground.find(this.level, body.getX(), body.getY(), body.getZ(), 1, DEEPEST, true);
		this.post = ground != null ? ground : body.getY() < this.level.getMinY() ? this.post : body.position();
		Inventory inventory = body.getInventory();
		List<ItemStack> items = new ArrayList<>();

		for (int slot = 0; keeps && slot < Inventory.INVENTORY_SIZE; slot++) {
			items.add(inventory.getItem(slot).copy());
		}

		this.level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
		this.level.sendParticles(ParticleTypes.PORTAL, body.getX(), body.getY() + 1, body.getZ(), 40, 0.3, 0.5, 0.3, 0.5);
		this.takeAway();
		this.kept = items;
		this.backAt = this.omen.scheduler.now() + MovementService.ticks(time);
	}

	// Being a bot

	@Override
	public boolean isListed() {
		return this.omen.settings.get(NullSettings.LISTED);
	}

	@Override
	public boolean loadsChunks() {
		return false;
	}

	@Override
	public void tick(Bot bot) {
		ServerPlayer body = bot.body();

		// It falls over first, like a player. Minecraft takes it away after that.
		if (!body.isAlive()) {
			return;
		}

		if (this.popped) {
			this.popped = false;

			if (!this.isDoomed() && !this.isLeaving() && this.stasisLeft > 0 && this.omen.settings.get(NullSettings.STASIS)) {
				this.stasisLeft--;
				this.vanish(body, this.omen.settings.get(NullSettings.STASIS_TIME), true);
				return;
			}
		}

		if (this.phaseOver) {
			this.phaseOver = false;

			if (this.boss != null && !this.isDoomed() && !this.isLeaving()) {
				this.style = this.boss.next(body);
				this.vanish(body, this.omen.settings.get(NullBossSettings.PAUSE), false);
				return;
			}
		}

		// Whoever flies is in the next chunk much sooner.
		if (body.tickCount % (body.isFallFlying() ? TICKET_IN_FLIGHT : TICKET_EVERY) == 0) {
			body.level().getChunkSource().addTicketWithRadius(TICKET, body.chunkPosition(), TICKET_RADIUS);
		}

		body.getFoodData().setFoodLevel(FULL_FOOD);
		body.stopRiding();

		if (this.brain == null) {
			return;
		}

		if (FreezeService.isFrozen(body) || this.isDoomed()) {
			this.brain.rest();
			return;
		}

		this.checkPost(body);

		// When its leader hides, it stays where it is.
		if (this.leader() != null) {
			this.post = body.position();
		}

		this.brain.tick();
	}

	/** Whoever stayed behind follows again when their leader comes to them. */
	private void checkPost(ServerPlayer body) {
		if (this.posted && this.prey() == null && body.tickCount % TICKET_EVERY == 0) {
			ServerPlayer leader = this.army.leaderOf(this);
			this.posted = leader != null && (leader.level() != body.level() || !leader.closerThan(body, JOINS_WITHIN) || IdentityService.isHidden(leader));
		}
	}

	@Override
	public void outOfHealth(Bot bot, DamageSource source) {
		if (((LivingEntityInvoker) bot.body()).omen$useTotem(source)) {
			this.popped = true;
			return;
		}

		if (this.phaseOver || this.boss != null && this.boss.hasNext() && !this.isDoomed() && !this.isLeaving()) {
			bot.body().setHealth(1);
			this.phaseOver = true;
			return;
		}

		this.forgetBrain();
		this.killed = true;
		this.level = bot.body().level();
		this.army.died(bot.body(), true);
	}

	@Override
	public void gone(Bot bot) {
		this.forgetBrain();
		this.bot = null;
		this.omen.freeze.botGone(bot.body().getUUID());
		this.army.gone(this);
	}
}
