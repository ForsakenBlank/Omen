package com.forsakenblank.omen.features.dummy;

import com.forsakenblank.omen.bot.Bot;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.hearts.MaxHearts;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.moderation.FreezeService;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** One test dummy, with what admins changed about it. When it has no health left, it is back at once with all of it. */
public final class Dummy implements Bot.Life {
	/** What it can wear and hold, in the order of the UI. */
	public static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
		EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND);
	private static final int HEALTH_PER_HEART = 2;
	private static final int FULL_FOOD = 20;
	private static final int TICKS_PER_SECOND = 20;
	private static final double REACH = 3;
	private static final double FOLLOW_DISTANCE = 3;
	private static final double RUN_DISTANCE = 7;
	/** Further away than this it teleports. */
	private static final double LOST_DISTANCE = 24;

	private final OmenServer omen;
	private final String name;
	private final ServerLevel homeWorld;
	private final Vec3 home;
	private final float homeYaw;
	private Bot bot;
	private double hitsPerSecond;
	private long nextHit;
	private @Nullable UUID following;
	private String followedName = "";

	Dummy(OmenServer omen, String name, ServerLevel homeWorld, Vec3 home, float homeYaw) {
		this.omen = omen;
		this.name = name;
		this.homeWorld = homeWorld;
		this.home = home;
		this.homeYaw = homeYaw;
	}

	void setBot(Bot bot) {
		this.bot = bot;
	}

	Bot bot() {
		return this.bot;
	}

	public ServerPlayer body() {
		return this.bot.body();
	}

	public String name() {
		return this.name;
	}

	/** In whole hearts, without what Max hearts takes off. */
	public int hearts() {
		return (int) Math.round(this.body().getAttributeBaseValue(Attributes.MAX_HEALTH) / HEALTH_PER_HEART);
	}

	void setHearts(int hearts) {
		this.body().getAttribute(Attributes.MAX_HEALTH).setBaseValue(hearts * HEALTH_PER_HEART);
		MaxHearts.refresh(this.body());
		this.body().setHealth(this.body().getMaxHealth());
	}

	/** 0 when it never hits back. */
	public double hitsPerSecond() {
		return this.hitsPerSecond;
	}

	void setHitsPerSecond(double hits) {
		this.hitsPerSecond = hits;
	}

	/** Who it walks behind, or empty. */
	public String followedName() {
		return this.followedName;
	}

	/** @param player null to stay where it is */
	void follow(@Nullable ServerPlayer player) {
		this.following = player == null ? null : player.getUUID();
		this.followedName = player == null ? "" : player.getGameProfile().name();
	}

	/** Its items never break, and nothing of them ever drops. */
	void equip(EquipmentSlot slot, ItemStack item) {
		ItemStack own = item.copy();

		if (own.isDamageableItem()) {
			own.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
		}

		this.body().setItemSlot(slot, own);
	}

	void copyGear(LivingEntity from) {
		SLOTS.forEach(slot -> this.equip(slot, from.getItemBySlot(slot)));
	}

	@Override
	public void tick(Bot bot) {
		ServerPlayer body = bot.body();
		body.getFoodData().setFoodLevel(FULL_FOOD);

		if (FreezeService.isFrozen(body)) {
			bot.walker().stand(false);
			return;
		}

		if (this.hitBack(bot, body)) {
			return;
		}

		ServerPlayer followed = this.following == null ? null : this.omen.server.getPlayerList().getPlayer(this.following);

		// It stays where it is while they are hidden, because it would tell where they are.
		if (followed == null || !followed.isAlive() || followed.isSpectator() || IdentityService.isHidden(followed)) {
			bot.walker().stand(false);
			return;
		}

		if (followed.level() != body.level() || followed.distanceToSqr(body) > LOST_DISTANCE * LOST_DISTANCE) {
			if (followed.onGround()) {
				this.moveTo(followed.level(), followed.position(), followed.getYRot());
			}

			return;
		}

		if (!bot.walker().walkTo(followed.position(), FOLLOW_DISTANCE, followed.distanceTo(body) > RUN_DISTANCE)) {
			bot.walker().face(followed.getEyePosition());
		}
	}

	/** Turns to whoever hit it last, and hits when they are close enough. Minecraft forgets who that was after 5 seconds. */
	private boolean hitBack(Bot bot, ServerPlayer body) {
		LivingEntity target = body.getLastHurtByMob();

		if (this.hitsPerSecond <= 0 || target == null || !target.isAlive() || target.level() != body.level() || IdentityService.isHidden(target) || this.omen.smoke.isBetween(body, target)
			|| target.distanceTo(body) > REACH + 2) {
			return false;
		}

		bot.walker().stand(false);
		bot.walker().face(target.getEyePosition());
		long now = this.omen.scheduler.now();

		if (now >= this.nextHit && body.distanceTo(target) <= REACH && body.hasLineOfSight(target)) {
			this.nextHit = now + Math.max(1, Math.round(TICKS_PER_SECOND / this.hitsPerSecond));
			body.attack(target);
			body.swing(InteractionHand.MAIN_HAND);
		}

		return true;
	}

	private void moveTo(ServerLevel level, Vec3 place, float yaw) {
		this.body().stopRiding();
		this.body().teleportTo(level, place.x, place.y, place.z, Set.of(), yaw, 0, true);
		this.body().setDeltaMovement(Vec3.ZERO);
		this.body().resetFallDistance();
	}

	@Override
	public void outOfHealth(Bot bot, DamageSource source) {
		ServerPlayer body = bot.body();

		// Like for a player, so that names in death messages can be tried out.
		if (body.level().getGameRules().get(GameRules.SHOW_DEATH_MESSAGES)) {
			Component message = body.getCombatTracker().getDeathMessage();
			this.omen.server.getPlayerList().broadcastSystemMessage(message, false);
		}

		Quiet.asNobody(() -> body.level().sendParticles(ParticleTypes.POOF, body.getX(), body.getY() + 1, body.getZ(), 20, 0.25, 0.5, 0.25, 0.04));
		// Only forgets the fight while there is no health left.
		body.getCombatTracker().recheckStatus();
		body.setHealth(body.getMaxHealth());
		body.removeAllEffects();
		body.clearFire();
		body.setTicksFrozen(0);
		body.setLastHurtByMob(null);

		// Someone who follows stays there, unless there is no way back up.
		boolean goesHome = this.following == null || source.is(DamageTypes.FELL_OUT_OF_WORLD);

		// After this hit is over, because it still pushes the body away.
		this.omen.scheduler.after(1, () -> {
			if (goesHome && !body.isRemoved()) {
				this.moveTo(this.homeWorld, this.home, this.homeYaw);
			}
		});
	}

	@Override
	public void gone(Bot bot) {
		this.omen.dummies.forget(this);
	}
}
