package com.forsakenblank.omen.features.decoy;

import com.forsakenblank.omen.bot.Bot;
import com.forsakenblank.omen.bot.Walker;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.movement.MovementService;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Every decoy that is in the world now. */
public final class DecoyService {
	private static final int CHECK_EVERY = 20;
	private static final double STROLL = 7;
	/** Too hungry to heal by itself, and not hungry enough to starve. */
	private static final int FOOD = 17;

	private final OmenServer omen;
	/** The oldest first. */
	private final List<Decoy> decoys = new ArrayList<>();

	public DecoyService(OmenServer omen) {
		this.omen = omen;
	}

	private final class Decoy {
		private final Activation activation;
		private final LivingEntity body;
		private final @Nullable Bot bot;
		private final Runnable life;
		/** 0 without an end. */
		private final long endsAt;

		private Decoy(Activation activation, LivingEntity body, @Nullable Bot bot, Runnable life) {
			long time = activation.setting(Features.DECOY.lasts);
			this.activation = activation;
			this.body = body;
			this.bot = bot;
			this.life = life;
			this.endsAt = time == 0 ? 0 : DecoyService.this.omen.scheduler.now() + MovementService.ticks(time);
		}

		private UUID owner() {
			return this.activation.player().getUUID();
		}
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			OmenServer omen = entity instanceof DecoyBody ? OmenServer.get() : null;
			Decoy decoy = omen == null ? null : omen.decoys.find(entity);

			if (decoy == null) {
				return true;
			}

			omen.decoys.burst(decoy);
			return false;
		});
	}

	private @Nullable Decoy find(@Nullable Entity entity) {
		for (Decoy decoy : this.decoys) {
			if (decoy.body == entity) {
				return decoy;
			}
		}

		return null;
	}

	/** If this is a decoy of anyone. */
	public boolean isDecoy(@Nullable Entity entity) {
		return !this.decoys.isEmpty() && this.find(entity) != null;
	}

	/** If this is a decoy of that player. */
	public boolean isOf(Entity entity, UUID owner) {
		Decoy decoy = this.find(entity);
		return decoy != null && decoy.owner().equals(owner);
	}

	/** The decoys that are not made of a bot. */
	public List<LivingEntity> mannequins() {
		return this.decoys.isEmpty() ? List.of() : this.decoys.stream().filter(decoy -> decoy.bot == null).map(decoy -> decoy.body).toList();
	}

	void add(Activation activation) throws RefusedException {
		ServerPlayer owner = activation.player();
		int most = activation.setting(Features.DECOY.most);
		List<Decoy> own = this.decoys.stream().filter(decoy -> decoy.owner().equals(owner.getUUID())).toList();
		own.stream().limit(Math.max(0, own.size() + 1 - most)).forEach(this::burst);

		Decoy decoy = activation.level() == Features.DECOY.levels() ? this.makeBot(activation) : this.makeMannequin(activation);
		LivingEntity body = decoy.body;
		Costume.copy(owner, body);
		body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(activation.setting(Features.DECOY.health));
		body.setHealth(body.getMaxHealth());
		this.decoys.add(decoy);

		if (body instanceof DecoyBody mannequin) {
			owner.level().addFreshEntity(mannequin);
		}
	}

	private Decoy makeMannequin(Activation activation) {
		ServerPlayer owner = activation.player();
		DecoyBody body = new DecoyBody(this.omen, owner);
		body.snapTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
		body.setYHeadRot(owner.getYHeadRot());
		body.setYBodyRot(owner.getYRot());
		Walker walker = new Walker(body, body::move);
		Vec3 home = owner.position();
		return new Decoy(activation, body, null, activation.level() == 1 ? () -> { } : () -> walker.stroll(home, STROLL));
	}

	private Decoy makeBot(Activation activation) throws RefusedException {
		ServerPlayer owner = activation.player();
		Fighter fighter = new Fighter(this.omen, owner.getUUID(), owner.position(), activation.setting(Features.DECOY.damage).floatValue());
		Bot bot = this.omen.bots.spawn(this.omen.identity.shownProfile(owner), owner.clientInformation(), owner.level(), owner.position(), owner.getYRot(), new Bot.Life() {
			@Override
			public void tick(Bot bot) {
				bot.body().getFoodData().setFoodLevel(FOOD);
				fighter.tick(bot);
			}

			@Override
			public void outOfHealth(Bot bot, DamageSource source) {
				DecoyService.this.burst(Objects.requireNonNull(DecoyService.this.find(bot.body())));
			}

			@Override
			public void gone(Bot bot) {
				DecoyService.this.decoys.removeIf(decoy -> decoy.bot == bot);
			}
		});
		// Bots move by themselves.
		return new Decoy(activation, bot.body(), bot, () -> { });
	}

	/** Turns a decoy into smoke. */
	private void burst(Decoy decoy) {
		if (!this.decoys.remove(decoy)) {
			return;
		}

		LivingEntity body = decoy.body;

		if (body.level() instanceof ServerLevel level && !body.isRemoved()) {
			// Everyone may see and hear this, also when someone hidden did it.
			Quiet.asNobody(() -> {
				double middle = body.getY() + body.getBbHeight() / 2;
				level.sendParticles(ParticleTypes.POOF, body.getX(), middle, body.getZ(), 40, 0.25, 0.5, 0.25, 0.04);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, body.getX(), middle, body.getZ(), 25, 0.25, 0.5, 0.25, 0.02);
				level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1, 1);
			});
		}

		if (decoy.bot != null) {
			this.omen.bots.remove(decoy.bot);
		} else {
			body.discard();
		}
	}

	/** Gives how many there were. */
	int burstAll(UUID owner) {
		List<Decoy> own = this.decoys.stream().filter(decoy -> decoy.owner().equals(owner)).toList();
		own.forEach(this::burst);
		return own.size();
	}

	public void tick() {
		if (this.decoys.isEmpty()) {
			return;
		}

		long now = this.omen.scheduler.now();

		for (Decoy decoy : List.copyOf(this.decoys)) {
			if (decoy.body.isRemoved()) {
				// Its place is not loaded anymore.
				this.burst(decoy);
			} else if (decoy.endsAt != 0 && now >= decoy.endsAt || now % CHECK_EVERY == 0 && !this.omen.features.isStillAllowed(decoy.activation)) {
				this.burst(decoy);
			} else {
				decoy.life.run();
			}
		}
	}

	/** The world closes. */
	public void close() {
		List.copyOf(this.decoys).forEach(this::burst);
	}
}
