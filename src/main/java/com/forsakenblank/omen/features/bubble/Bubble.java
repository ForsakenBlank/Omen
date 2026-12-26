package com.forsakenblank.omen.features.bubble;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.movement.MovementService;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** One dome with the strength that it has left. */
final class Bubble extends Area {
	private static final int SHOW_EVERY = 4;
	private static final double SEEN_FROM = 48;
	/** How many points of light there are for each block of its surface, roughly. */
	private static final double DENSITY = 0.32;
	private static final int MOST_POINTS = 300;
	private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));
	private static final int FULL = 0x66E0FF;
	private static final int WEAK = 0xFF5040;
	/** Many hits at once are one sound. */
	private static final int SOUND_EVERY = 3;

	private final double strength;
	private final boolean letsOut;
	private final float heal;
	private final int healEvery;
	private double left;
	private long lastSound = -SOUND_EVERY;
	/** What it caught already and is still there, such as an arrow that fell down. It does nothing to those inside anymore. */
	private final IntSet spent = new IntOpenHashSet();

	Bubble(Activation activation, ServerLevel level, Vec3 centre, double radius, double strength) {
		super(activation, level, centre, radius, 0);
		this.strength = strength;
		this.left = strength;
		this.letsOut = activation.setting(Features.BUBBLE_SHIELD.letsOut);
		this.heal = activation.setting(Features.BUBBLE_SHIELD.heal).floatValue();
		this.healEvery = MovementService.ticks(activation.setting(Features.BUBBLE_SHIELD.healEvery));
	}

	/** If those inside can hurt someone outside. */
	boolean letsOut() {
		return this.letsOut;
	}

	/** Remembers something that it caught. Gives false when it did already. */
	boolean spend(Entity entity) {
		return this.spent.add(entity.getId());
	}

	boolean isSpent(Entity entity) {
		return this.spent.contains(entity.getId());
	}

	/** Where a way from one place to another first goes in, from 0 to 1, or -1 when it does not. Only for a start outside. */
	double entry(Vec3 from, Vec3 to) {
		return this.crossing(from, to, -1);
	}

	/** The same for going out, for a start inside. */
	double exit(Vec3 from, Vec3 to) {
		return this.crossing(from, to, 1);
	}

	private double crossing(Vec3 from, Vec3 to, int side) {
		Vec3 way = to.subtract(from);
		Vec3 start = from.subtract(this.centre());
		double a = way.lengthSqr();

		if (a < 1.0E-10) {
			return -1;
		}

		double b = 2 * start.dot(way);
		double root = b * b - 4 * a * (start.lengthSqr() - this.radius() * this.radius());

		if (root < 0) {
			return -1;
		}

		double part = (-b + side * Math.sqrt(root)) / (2 * a);
		return part >= 0 && part <= 1 ? part : -1;
	}

	/** Away from the middle, with the length 1. */
	Vec3 outwards(Vec3 place) {
		Vec3 way = place.subtract(this.centre());
		return way.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : way.normalize();
	}

	/** The point of its surface that is closest to a place. */
	Vec3 edge(Vec3 place) {
		return this.centre().add(this.outwards(place).scale(this.radius()));
	}

	// Being hit

	/**
	 * It stopped something. When its strength is gone it bursts, but this one was still stopped.
	 *
	 * @param damage in half hearts. 0 for something harmless
	 * @param place  where on the dome
	 */
	void hit(double damage, Vec3 place) {
		if (this.isOver()) {
			return;
		}

		// Whoever hides did not stop being hidden, so nobody hears them. But the dome is there for everyone.
		Quiet.asNobody(() -> this.flash(place));

		if (damage <= 0) {
			return;
		}

		this.left -= damage;

		if (this.left <= 0) {
			this.burst();
			return;
		}

		ServerPlayer owner = this.owner();

		if (owner != null) {
			owner.displayClientMessage(Text.tr("bubble.left", "Bubble Shield: %s of %s left", Mth.ceil(this.left), Mth.ceil(this.strength)), true);
		}
	}

	private void flash(Vec3 place) {
		long now = this.omen.scheduler.now();
		this.level().sendParticles(ParticleTypes.ENCHANTED_HIT, true, false, place.x, place.y, place.z, 8, 0.2, 0.2, 0.2, 0.2);

		if (now - this.lastSound >= SOUND_EVERY) {
			this.lastSound = now;
			this.level().playSound(null, place.x, place.y, place.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.4F);
		}
	}

	private void burst() {
		Activation running = this.omen.features.active(this.ownerId(), Features.BUBBLE_SHIELD);

		if (running != null) {
			this.omen.features.stop(running, StopReason.USED_UP);
		}

		// Only when the ability was off already for some reason.
		this.omen.areas.end(this, End.USED_UP);
	}

	void appear() {
		Vec3 centre = this.centre();
		Quiet.asNobody(() -> {
			this.level().playSound(null, centre.x, centre.y, centre.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1, 1.6F);
			this.shine(3);
		});
	}

	@Override
	protected void ended(End reason) {
		Vec3 centre = this.centre();
		Quiet.asNobody(() -> {
			if (reason == End.USED_UP) {
				this.level().playSound(null, centre.x, centre.y, centre.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2, 0.6F);
				this.level().playSound(null, centre.x, centre.y, centre.z, SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1.5F, 0.7F);
				this.level().sendParticles(ParticleTypes.END_ROD, true, false, centre.x, centre.y + this.radius() / 2, centre.z, 80, this.radius() / 2, this.radius() / 3, this.radius() / 2, 0.15);
			} else {
				this.level().playSound(null, centre.x, centre.y, centre.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1, 1.6F);
			}
		});
	}

	// Every tick

	@Override
	protected void tick(long age) {
		if (age % SHOW_EVERY == 0) {
			this.shine(1);
		}

		if (this.heal > 0 && age > 0 && age % this.healEvery == 0) {
			for (ServerPlayer player : List.copyOf(this.level().players())) {
				if (player.isAlive() && !player.isSpectator() && !BotService.isBot(player) && player.getHealth() < player.getMaxHealth() && this.isOwn(player.getUUID()) && this.contains(player)) {
					player.heal(this.heal);
					this.level().sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + player.getBbHeight(), player.getZ(), 1, 0.2, 0.1, 0.2, 0);
				}
			}
		}
	}

	/** Points of light all over the dome, in other places every time. They turn red while it gets weaker. */
	private void shine(double times) {
		double part = Mth.clamp(this.left / this.strength, 0, 1);
		DustParticleOptions dust = new DustParticleOptions(ARGB.srgbLerp((float) part, ARGB.opaque(WEAK), ARGB.opaque(FULL)) & 0xFFFFFF, 1.1F);
		int count = (int) Math.min(MOST_POINTS, Math.ceil(4 * Math.PI * this.radius() * this.radius() * DENSITY * times));
		double turn = this.level().getRandom().nextDouble() * Mth.TWO_PI;
		List<Packet<? super ClientGamePacketListener>> particles = new ArrayList<>();

		for (int i = 0; i < count; i++) {
			// Spread evenly over a ball.
			double height = 1 - 2 * (i + 0.5) / count;
			double around = Math.sqrt(1 - height * height);
			double angle = GOLDEN_ANGLE * i + turn;
			Vec3 place = this.centre().add(new Vec3(Math.cos(angle) * around, height, Math.sin(angle) * around).scale(this.radius()));
			BlockPos block = BlockPos.containing(place);

			// The lower half is mostly in the ground.
			if (this.level().isLoaded(block) && !this.level().getBlockState(block).isSolidRender()) {
				particles.add(new ClientboundLevelParticlesPacket(dust, true, true, place.x, place.y, place.z, 0, 0, 0, 0, 1));
			}
		}

		this.show(particles, SEEN_FROM);
	}
}
