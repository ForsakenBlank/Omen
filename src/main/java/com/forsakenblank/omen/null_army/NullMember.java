package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.Bot;
import com.forsakenblank.omen.bot.brain.Brain;
import com.forsakenblank.omen.bot.brain.Cause;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.mixin.bot.LivingEntityInvoker;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.movement.MovementService;

import java.util.ArrayList;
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
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Inventory;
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
	/** Only the chunk it is in ticks, and the ones around it are there. */
	private static final int TICKET_RADIUS = 2;

	private final OmenServer omen;
	private final NullArmy army;
	private final UUID id = UUID.randomUUID();
	private final NullRank rank;
	private final String name;
	private final @Nullable UUID caller;
	private @Nullable Bot bot;
	private @Nullable Brain brain;
	/** Where it was last, or where it will arrive. */
	private ServerLevel level;
	private Vec3 post;
	/** Its totem popped, and what comes of that has to wait until the hit is over. */
	private boolean popped;
	private int stasisLeft;
	/** When it comes back from stasis, or -1. */
	private long backAt = -1;
	/** What it had when it vanished, by slot of the inventory. */
	private List<ItemStack> kept = List.of();

	/** @param caller who called it, or null when nobody leads it */
	NullMember(NullArmy army, NullRank rank, String name, @Nullable UUID caller, ServerLevel level, Vec3 post) {
		this.army = army;
		this.omen = army.omen();
		this.rank = rank;
		this.name = name;
		this.caller = caller;
		this.level = level;
		this.post = post;
		this.stasisLeft = rank == NullRank.COMMANDER && this.omen.settings.get(NullSettings.STASIS) ? this.omen.settings.get(NullSettings.STASIS_USES) : 0;
	}

	// About it

	public UUID id() {
		return this.id;
	}

	public NullRank rank() {
		return this.rank;
	}

	public String name() {
		return this.name;
	}

	/** Who called it. Only {@link NullArmy#leaderIdOf} decides if they lead it. */
	@Nullable UUID caller() {
		return this.caller;
	}

	/** Null before it arrived, and while it is in stasis. */
	public @Nullable ServerPlayer body() {
		return this.bot == null ? null : this.bot.body();
	}

	/** What it does now, for the page. */
	public Component doing() {
		ServerPlayer body = this.body();

		if (this.backAt >= 0) {
			return Text.tr("null.in_stasis", "in stasis, back in %s seconds", Math.max(1, (this.backAt - this.omen.scheduler.now() + 19) / 20));
		} else if (body == null) {
			return Text.tr("null.arrives", "on the way");
		} else if (!body.isAlive()) {
			return Text.tr("null.dies", "dead");
		} else if (FreezeService.isFrozen(body)) {
			return Text.tr("null.frozen", "frozen");
		} else if (this.brain != null && this.brain.isHealing()) {
			return Text.tr("null.heals", "heals");
		} else if (this.brain != null && this.brain.isFighting()) {
			return Text.tr("null.fights", "fights");
		}

		return this.leader() == null ? Text.tr("null.waits", "waits") : Text.tr("null.follows", "follows");
	}

	/** For how long it could not get to its leader, in ticks. */
	int lostFor() {
		return this.brain == null ? 0 : this.brain.lostFor();
	}

	// What it fights for

	/** Following someone who is hidden, or who only watches, would tell where they are. */
	@Override
	public @Nullable LivingEntity leader() {
		ServerPlayer leader = this.army.leaderOf(this);
		return leader == null || !leader.isAlive() || leader.isSpectator() || IdentityService.isHidden(leader) ? null : leader;
	}

	@Override
	public Vec3 post() {
		return this.post;
	}

	@Override
	public List<LivingEntity> enemies() {
		return this.army.enemiesOf(this);
	}

	@Override
	public boolean spares(LivingEntity other) {
		return this.army.spares(this.army.leaderIdOf(this), other);
	}

	@Override
	public Object side() {
		UUID leader = this.army.leaderIdOf(this);
		return leader == null ? NullArmy.NOBODY : leader;
	}

	// Coming and going

	/** Puts it in the world. */
	void arrive(ServerLevel level, Vec3 place) throws RefusedException {
		this.level = level;
		this.post = place;
		this.backAt = -1;
		this.popped = false;
		this.bot = this.omen.bots.spawn(NullLook.profile(this.name, this.army.skin()), LOOKS, level, place, level.getRandom().nextInt(360) - 180, this);
		ServerPlayer body = this.bot.body();

		if (this.kept.isEmpty()) {
			this.army.gear.pack(body, this.rank);
		} else {
			for (int slot = 0; slot < this.kept.size(); slot++) {
				body.getInventory().setItem(slot, this.kept.get(slot));
			}

			this.army.gear.dress(body, this.rank);
			this.kept = List.of();
		}

		body.setHealth(body.getMaxHealth());
		this.brain = this.omen.brains.add(this.bot, this, this.omen.settings.get(NullSettings.of(this.rank).skill).skill(), this.rank.tricks());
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
			this.brain.setSkill(this.omen.settings.get(NullSettings.of(this.rank).skill).skill());
		}
	}

	boolean isDue() {
		return this.backAt >= 0 && this.omen.scheduler.now() >= this.backAt;
	}

	ServerLevel level() {
		return this.level;
	}

	/** Like with the pearl of a stasis chamber that somebody else sets off. */
	private void vanish(ServerPlayer body) {
		this.stasisLeft--;
		this.level = body.level();
		this.post = body.position();
		Inventory inventory = body.getInventory();
		List<ItemStack> items = new ArrayList<>();

		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			items.add(inventory.getItem(slot).copy());
		}

		this.level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
		this.level.sendParticles(ParticleTypes.PORTAL, body.getX(), body.getY() + 1, body.getZ(), 40, 0.3, 0.5, 0.3, 0.5);
		this.takeAway();
		this.kept = items;
		this.backAt = this.omen.scheduler.now() + MovementService.ticks(this.omen.settings.get(NullSettings.STASIS_TIME));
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

			if (this.stasisLeft > 0 && this.omen.settings.get(NullSettings.STASIS)) {
				this.vanish(body);
				return;
			}
		}

		if (body.tickCount % TICKET_EVERY == 0) {
			body.level().getChunkSource().addTicketWithRadius(TICKET, body.chunkPosition(), TICKET_RADIUS);
		}

		body.getFoodData().setFoodLevel(FULL_FOOD);
		body.stopRiding();

		if (this.brain == null) {
			return;
		}

		if (FreezeService.isFrozen(body)) {
			this.brain.rest();
			return;
		}

		// When its leader hides, it stays where it is.
		if (this.leader() != null) {
			this.post = body.position();
		}

		this.brain.tick();
	}

	@Override
	public void outOfHealth(Bot bot, DamageSource source) {
		if (((LivingEntityInvoker) bot.body()).omen$useTotem(source)) {
			this.popped = true;
			return;
		}

		this.forgetBrain();
		this.army.died(bot.body());
	}

	@Override
	public void gone(Bot bot) {
		this.forgetBrain();
		this.bot = null;
		this.omen.freeze.botGone(bot.body().getUUID());
		this.army.gone(this);
	}
}
