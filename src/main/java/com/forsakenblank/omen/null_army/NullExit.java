package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.portal.Portal;
import com.forsakenblank.omen.portal.PortalField;
import com.forsakenblank.omen.portal.PortalSpot;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** NUL-12: null members that leave through portals. They walk there with their own brain, see {@link NullMember#leaveTo}. */
final class NullExit {
	private static final int MOST_PORTALS = 30;
	private static final int OPEN_PER_TICK = 2;
	/** Whoever found no room for a portal tries again after this, in ticks. */
	private static final int TRY_EVERY = 10;
	/** How far away from who opens it a portal can be. The first ones are tried first. */
	private static final double[] FURTHEST = {8, 14, 22};
	private static final double NEAREST = 3.5;
	private static final int UNEVEN = 4;
	/** Someone still has to fit through. */
	private static final double SMALLEST = 0.65;
	/** Whoever finds no room for their own portal goes to another one that is not further away than this. */
	private static final double SHARES_WITHIN = 32;
	/** So close to the middle of a portal they are in it. */
	private static final double INSIDE = 1.25;
	private static final double SAME_HEIGHT = 2;
	/** How much longer than the time to get there a portal stays when something goes wrong. */
	private static final int SPARE = 40;
	/** For how long a portal stays after the last one went in, in ticks. */
	private static final int LINGERS = 12;

	private final OmenServer omen;
	private final NullArmy army;
	/** Everyone who is leaving. */
	private final Map<NullMember, Way> leaving = new LinkedHashMap<>();
	/** The portals of now. */
	private final Set<Gate> gates = new LinkedHashSet<>();
	/** How many go to one portal. Counted when the order was given. */
	private int share = 1;

	private static final class Gate {
		private final Portal portal;
		/** How many are on their way to it. */
		private int users;
		/** When it closes, while nobody needs it. */
		private long closesAt;

		private Gate(Portal portal) {
			this.portal = portal;
		}
	}

	private static final class Way {
		/** When it leaves anyway. */
		private final long until;
		private long triesAt;
		private @Nullable Gate gate;

		private Way(long until) {
			this.until = until;
		}
	}

	NullExit(OmenServer omen, NullArmy army) {
		this.omen = omen;
		this.army = army;
	}

	/** They stop everything else, and go. Nothing brings them back. Whoever is not in the world right now is gone at once. */
	void start(Collection<NullMember> members) {
		long until = this.omen.scheduler.now() + MovementService.ticks(this.omen.settings.get(NullSettings.LEAVE_TIME));

		for (NullMember member : List.copyOf(members)) {
			ServerPlayer body = member.body();

			if (body == null || !body.isAlive()) {
				this.army.leave(member);
			} else if (this.leaving.putIfAbsent(member, new Way(until)) == null) {
				member.leaveTo(body.position());
			}
		}

		this.share = Math.max(this.omen.settings.get(NullSettings.LEAVE_SHARE), Mth.positiveCeilDiv(Math.max(1, this.leaving.size()), MOST_PORTALS));
		this.omen.views.changed();
	}

	void tick() {
		if (this.leaving.isEmpty() && this.gates.isEmpty()) {
			return;
		}

		long now = this.omen.scheduler.now();
		int opened = 0;
		this.gates.removeIf(gate -> {
			boolean done = gate.users <= 0 && now >= gate.closesAt;

			if (done) {
				this.omen.portals.close(gate.portal);
			}

			return done;
		});

		for (Map.Entry<NullMember, Way> entry : List.copyOf(this.leaving.entrySet())) {
			NullMember member = entry.getKey();
			Way way = entry.getValue();
			ServerPlayer body = member.body();

			// It dies on the way, and is taken care of like always.
			if (body == null || !body.isAlive()) {
				continue;
			}

			// A ceasefire takes the portals away too.
			if (now >= way.until || way.gate != null && way.gate.portal.isGone()) {
				vanish(body);
				this.army.leave(member);
			} else if (way.gate == null) {
				if (now >= way.triesAt && opened < OPEN_PER_TICK) {
					opened++;
					way.triesAt = now + TRY_EVERY;
					this.choose(member, body, way, (int) (way.until - now));
				}
			} else if (way.gate.portal.isOpen() && isInside(body, way.gate.portal)) {
				goThrough(body);
				this.army.leave(member);
			}
		}
	}

	private static boolean isInside(ServerPlayer body, Portal portal) {
		Vec3 left = portal.spot().threshold().subtract(body.position());
		return body.level() == portal.level() && left.horizontalDistanceSqr() < INSIDE * INSIDE && Math.abs(left.y) < SAME_HEIGHT;
	}

	// Portals

	/** One that has a free place, a new one, or the closest one there is when there is no room for more. */
	private void choose(NullMember member, ServerPlayer body, Way way, int left) {
		Gate gate = this.closest(body, this.share);

		if (gate == null && this.gates.size() < MOST_PORTALS) {
			gate = this.open(body, left);
		}

		if (gate == null) {
			gate = this.closest(body, Integer.MAX_VALUE);
		}

		if (gate != null) {
			gate.users++;
			way.gate = gate;
			member.leaveTo(gate.portal.spot().threshold());
		}
	}

	/** @param most only ones with fewer users than this */
	private @Nullable Gate closest(ServerPlayer body, int most) {
		return this.gates.stream()
			.filter(gate -> gate.users < most && !gate.portal.isGone() && gate.portal.level() == body.level() && gate.portal.spot().centre().closerThan(body.position(), SHARES_WITHIN))
			.min(Comparator.comparingDouble(gate -> gate.portal.spot().centre().distanceToSqr(body.position())))
			.orElse(null);
	}

	private @Nullable Gate open(ServerPlayer body, int left) {
		ServerLevel level = body.level();

		for (double furthest : FURTHEST) {
			// It looks at who opens it, so that they walk in from the front.
			PortalSpot spot = this.omen.portals.find(level, new PortalField(body.position(), NEAREST, furthest, 0, UNEVEN, 0, SMALLEST), level.getRandom());

			if (spot != null) {
				Gate gate = new Gate(this.omen.portals.open(level, spot, left + SPARE));
				this.gates.add(gate);
				return gate;
			}
		}

		return null;
	}

	// Going

	private static void goThrough(ServerPlayer body) {
		ServerLevel level = body.level();
		level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.6F);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, body.getX(), body.getY() + 1, body.getZ(), 40, 0.25, 0.6, 0.25, 0.08);
	}

	private static void vanish(ServerPlayer body) {
		ServerLevel level = body.level();
		level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.6F, 0.5F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, body.getX(), body.getY() + 1, body.getZ(), 40, 0.35, 0.6, 0.35, 0.02);
	}

	/** It is not here anymore, whatever happened to it. A portal that nobody needs anymore closes soon. */
	void forget(NullMember member) {
		Way way = this.leaving.remove(member);

		if (way != null && way.gate != null) {
			way.gate.users--;
			way.gate.closesAt = this.omen.scheduler.now() + LINGERS;
		}
	}

	/** The world closes. */
	void close() {
		this.gates.forEach(gate -> this.omen.portals.close(gate.portal));
		this.gates.clear();
		this.leaving.clear();
	}
}
