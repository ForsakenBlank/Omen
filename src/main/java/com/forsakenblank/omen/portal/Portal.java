package com.forsakenblank.omen.portal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A nether portal that opens, stays for a while, and breaks apart. See {@link Portals} for how to get one. */
public final class Portal {
	/** Games have to know the closed portal for a moment, or they show it open right away. */
	private static final int SHUT_FOR = 2;
	private static final int OPENS_IN = 8;
	/** Ends by itself after two seconds, and is never saved. */
	private static final TicketType TICKET = TicketType.ENDER_PEARL;
	private static final int TICKET_EVERY = 20;
	private static final int TICKET_RADIUS = 2;
	private static final int SPARKS_EVERY = 4;
	private static final BlockState FRAME = Blocks.OBSIDIAN.defaultBlockState();
	private static final BlockState INSIDE = Blocks.NETHER_PORTAL.defaultBlockState();

	private final ServerLevel level;
	private final PortalSpot spot;
	private final List<PortalPart> parts = new ArrayList<>();
	private final int longest;
	private int age;
	private boolean gone;

	/** @param longest after how many ticks it goes away, also when nobody closes it */
	Portal(ServerLevel level, PortalSpot spot, int longest) {
		this.level = level;
		this.spot = spot;
		this.longest = longest;
		// Before the parts are in the world, so that everyone near hears of them.
		this.keepActive();

		for (int x = 0; x < PortalSpot.WIDTH; x++) {
			for (int y = 0; y < PortalSpot.HEIGHT; y++) {
				boolean inside = x > 0 && x < PortalSpot.WIDTH - 1 && y > 0 && y < PortalSpot.HEIGHT - 1;
				PortalPart part = new PortalPart(level, spot, inside ? INSIDE : FRAME, x - PortalSpot.WIDTH / 2.0, y - PortalSpot.HEIGHT / 2.0, -0.5, inside);

				if (level.addFreshEntity(part)) {
					this.parts.add(part);
				}
			}
		}

		Vec3 centre = spot.centre();
		level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.2F, 0.5F + level.random.nextFloat() * 0.2F);
	}

	public PortalSpot spot() {
		return this.spot;
	}

	public ServerLevel level() {
		return this.level;
	}

	/** If it has its full size, so that something can come out or go in. */
	public boolean isOpen() {
		return !this.gone && this.age >= SHUT_FOR + OPENS_IN;
	}

	/** If it broke apart, whoever wanted that. */
	public boolean isGone() {
		return this.gone;
	}

	void tick() {
		this.age++;

		if (this.age >= this.longest) {
			this.shatter();
			return;
		}

		if (this.age == SHUT_FOR) {
			this.parts.forEach(part -> part.resize(1, OPENS_IN));
		}

		if (this.age % TICKET_EVERY == 0) {
			this.keepActive();
		}

		if (this.isOpen() && this.age % SPARKS_EVERY == 0) {
			Vec3 centre = this.spot.centre();
			double wide = 0.5 * this.spot.scale();
			this.level.sendParticles(ParticleTypes.PORTAL, centre.x, centre.y, centre.z, 4, wide, wide, wide, 0.6);
		}
	}

	private void keepActive() {
		this.level.getChunkSource().addTicketWithRadius(TICKET, new ChunkPos(BlockPos.containing(this.spot.centre())), TICKET_RADIUS);
	}

	/** Breaks apart like when its frame is broken. */
	void shatter() {
		if (this.gone) {
			return;
		}

		this.remove();
		Vec3 centre = this.spot.centre();
		double wide = this.spot.scale();
		this.level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1, 0.6F + this.level.random.nextFloat() * 0.2F);
		this.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, FRAME), centre.x, centre.y, centre.z, 30, wide * 0.8, wide, wide * 0.8, 0.1);
		this.level.sendParticles(ParticleTypes.REVERSE_PORTAL, centre.x, centre.y, centre.z, 25, wide * 0.5, wide * 0.8, wide * 0.5, 0.05);
	}

	/** Without a word. */
	private void remove() {
		this.gone = true;
		this.parts.forEach(Entity::discard);
		this.parts.clear();
	}
}
