package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.core.Text;

import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** What mobs are known for. Both sides can tell from a mob which one it has. */
public enum PowerKind {
	EXPLODE("light or put out the fuse", 5, false, Fuse::new),
	SHOOT("shoot an arrow", 20, false, () -> Shots::arrow),
	FIRE("throw fire", 15, false, () -> Shots::smallFireball),
	FIREBALL("throw a fireball", 40, true, Fireball::new),
	TELEPORT("teleport to where you look", 40, false, () -> EnderStep::use),
	/** Goes on as long as the button is down, and happens in the player's own game. The server only checks it. */
	CLIMB("hold to climb a wall", 0, false, () -> inside -> {
	}),
	ROAR("roar", 100, false, () -> CloseCombat::roar),
	THROW("throw everything in front into the air", 60, false, () -> CloseCombat::toss),
	GRAZE("eat grass", 45, false, Graze::new),
	POTION("throw a potion", 50, true, () -> Shots::potion),
	SNOWBALL("throw a snowball", 15, true, () -> Shots::snowball),
	SPIT("spit", 30, true, () -> Shots::spit),
	TRIDENT("throw a trident", 40, false, () -> Shots::trident),
	WIND("shoot a wind charge", 30, true, () -> Shots::windCharge),
	FANGS("call fangs out of the ground", 80, true, () -> Fangs::call),
	BULLET("shoot at who you look at", 60, true, ShulkerShot::new),
	SONIC_BOOM("sonic boom at who you look at", 100, false, () -> CloseCombat::boom),
	LASER("beam at who you look at", 20, true, Laser::new),
	EGG("lay an egg", 600, false, () -> SmallPowers::egg),
	PUFF("puff up or get small", 10, false, () -> SmallPowers::puff),
	INK("squirt ink", 60, false, () -> SmallPowers::ink),
	SHELL("roll up or get out", 20, false, () -> SmallPowers::shell);

	private final String label;
	private final int wait;
	private final boolean attack;
	private final Supplier<Power> maker;

	/**
	 * @param wait   ticks until it works again
	 * @param attack if this is how the mob attacks, so that a left click does the same
	 */
	PowerKind(String label, int wait, boolean attack, Supplier<Power> maker) {
		this.label = label;
		this.wait = wait;
		this.attack = attack;
		this.maker = maker;
	}

	/** Null for a mob that is not known for anything. */
	public static @Nullable PowerKind of(Mob mob) {
		return switch (mob) {
			case Creeper creeper -> EXPLODE;
			case Blaze blaze -> FIRE;
			case Ghast ghast -> FIREBALL;
			case EnderMan enderman -> TELEPORT;
			case Spider spider -> CLIMB;
			case Ravager ravager -> ROAR;
			case IronGolem golem -> THROW;
			case Sheep sheep -> GRAZE;
			case Witch witch -> POTION;
			case SnowGolem golem -> SNOWBALL;
			case Llama llama -> SPIT;
			case Drowned drowned when drowned.isHolding(Items.TRIDENT) -> TRIDENT;
			case Breeze breeze -> WIND;
			case Evoker evoker -> FANGS;
			case Shulker shulker -> BULLET;
			case Warden warden -> SONIC_BOOM;
			case Guardian guardian -> LASER;
			case Chicken chicken -> EGG;
			case Pufferfish fish -> PUFF;
			case Squid squid -> INK;
			case Armadillo armadillo -> SHELL;
			// Skeletons, pillagers, piglins and everyone else with one of these.
			default -> mob.isHolding(Items.BOW) || mob.isHolding(Items.CROSSBOW) ? SHOOT : null;
		};
	}

	/** If a mob can hit someone. Creepers have the strength for it, but never do. Bees only have one sting. */
	public static boolean canHit(Mob mob) {
		return !(mob instanceof Creeper) && !(mob instanceof Bee bee && bee.hasStung()) && mob.getAttribute(Attributes.ATTACK_DAMAGE) != null;
	}

	public Component displayName() {
		return Text.tr("possess.power." + this.name().toLowerCase(Locale.ROOT), this.label);
	}

	public int waitTicks() {
		return this.wait;
	}

	public boolean isAttack() {
		return this.attack;
	}

	public Power create() {
		return this.maker.get();
	}
}
