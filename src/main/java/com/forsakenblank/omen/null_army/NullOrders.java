package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import org.jspecify.annotations.Nullable;

/**
 * NUL-07: the order that every side of null members has now. An order belongs to who leads them. So when the Totem of Null goes
 * to someone else, their own orders count.
 */
public final class NullOrders {
	/** How far away someone can be who is looked at for an attack. */
	private static final double ATTACK_RANGE = 64;
	/** Further away from their leader than this, they let go of who they should attack. */
	private static final double GIVES_UP = 128;
	/** How long someone has to be looked at when the order came before, in ticks. So that nobody is attacked by accident. */
	private static final int LOOKS = 10;
	private static final int LOOK_EVERY = 2;
	private static final int SEARCH_EVERY = 10;
	private static final int CLEAN_EVERY = 20;
	private static final Given NOTHING = new Given(NullOrder.FOLLOW, NullShape.CIRCLE);

	private final OmenServer omen;
	private final NullArmy army;
	private final Map<Object, Given> given = new HashMap<>();

	NullOrders(OmenServer omen, NullArmy army) {
		this.omen = omen;
		this.army = army;
	}

	/** One order, and what comes of it. */
	static final class Given {
		private final NullOrder order;
		private final NullShape shape;
		/** Who to attack, or null while their leader still has to look at someone. */
		private @Nullable LivingEntity target;
		private @Nullable LivingEntity lookedAt;
		private int looked;
		private List<LivingEntity> near = List.of();
		private long searchedAt = -SEARCH_EVERY;

		private Given(NullOrder order, NullShape shape) {
			this.order = order;
			this.shape = shape;
		}

		NullOrder order() {
			return this.order;
		}

		NullShape shape() {
			return this.shape;
		}

		@Nullable LivingEntity target() {
			return this.target;
		}
	}

	/** The order that a side has now. */
	Given of(Object side) {
		return this.given.getOrDefault(side, NOTHING);
	}

	public NullOrder orderOf(ServerPlayer leader) {
		return this.of(leader.getUUID()).order;
	}

	public NullShape shapeOf(ServerPlayer leader) {
		return this.of(leader.getUUID()).shape;
	}

	/** If this player may use the order to attack everyone. */
	public boolean mayAttackEveryone(ServerPlayer leader) {
		return this.omen.permissions.allowed(Actor.of(leader), AdminTool.NULL_EVERYONE.node());
	}

	/**
	 * An order from whoever leads them.
	 *
	 * @param shape for a formation, or null for the one from last time
	 * @return what to tell the leader
	 */
	public Component give(ServerPlayer leader, NullOrder order, @Nullable NullShape shape) throws RefusedException {
		int count = this.army.countLedBy(leader.getUUID());

		if (count == 0) {
			throw new RefusedException(Text.tr("null.leads_nobody", "You do not lead any null members."));
		}

		if (order == NullOrder.AWAY) {
			this.army.sendAway(member -> leader.getUUID().equals(this.army.leaderIdOf(member)));
			return Text.tr("null.removed_all", "Sent away %s null members.", count);
		}

		if (order == NullOrder.LEAVE) {
			this.army.exit.start(this.army.members().stream().filter(member -> leader.getUUID().equals(this.army.leaderIdOf(member))).toList());
			return Text.tr("null.leaving", "%s null members leave through portals.", count);
		}

		if (order == NullOrder.EVERYONE && !this.mayAttackEveryone(leader)) {
			throw new RefusedException(Text.tr("null.everyone_denied", "You do not have the permission to let them attack everyone."));
		}

		Given next = new Given(order, shape == null ? this.shapeOf(leader) : shape);

		if (order == NullOrder.ATTACK) {
			next.target = NullSight.anyone(leader, ATTACK_RANGE);
		}

		this.set(leader.getUUID(), next);
		return this.describe(leader, next);
	}

	/** Sneaking with a horn or rod goes through all orders. Sending them away is not one of them, because that has a click of its own, and neither is leaving through portals, because it cannot be taken back. */
	Component next(ServerPlayer leader) throws RefusedException {
		List<Given> all = new ArrayList<>(List.of(NOTHING, new Given(NullOrder.ATTACK, NullShape.CIRCLE)));

		if (this.mayAttackEveryone(leader)) {
			all.add(new Given(NullOrder.EVERYONE, NullShape.CIRCLE));
		}

		all.add(new Given(NullOrder.HOLD, NullShape.CIRCLE));

		for (NullShape shape : NullShape.values()) {
			all.add(new Given(NullOrder.FORMATION, shape));
		}

		all.add(new Given(NullOrder.STOP, NullShape.CIRCLE));
		Given now = this.of(leader.getUUID());
		int place = 0;

		for (int i = 0; i < all.size(); i++) {
			if (all.get(i).order == now.order && (now.order != NullOrder.FORMATION || all.get(i).shape == now.shape)) {
				place = i;
			}
		}

		Given next = all.get((place + 1) % all.size());

		if (next.order != NullOrder.ATTACK) {
			return this.give(leader, next.order, next.order == NullOrder.FORMATION ? next.shape : null);
		}

		if (this.army.countLedBy(leader.getUUID()) == 0) {
			throw new RefusedException(Text.tr("null.leads_nobody", "You do not lead any null members."));
		}

		// Only on the way to another order, so whoever is looked at right now is not attacked yet.
		this.set(leader.getUUID(), new Given(NullOrder.ATTACK, now.shape));
		return this.describe(leader, this.of(leader.getUUID()));
	}

	/**
	 * An admin gives an order to every null member there is.
	 *
	 * @param target who to attack, for that order
	 * @return how many heard it
	 */
	public int giveAll(Actor actor, NullOrder order, @Nullable NullShape shape, @Nullable LivingEntity target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);

		if (order == NullOrder.AWAY) {
			return this.army.removeAll(actor);
		}

		if (order == NullOrder.LEAVE) {
			if (this.army.members().isEmpty() && this.army.raid() == null) {
				throw new RefusedException(Text.tr("null.none_here", "There are no null members."));
			}

			return this.army.leaveAll();
		}

		if (order == NullOrder.ATTACK && target == null) {
			throw new RefusedException(Text.tr("null.who", "Say who they should attack."));
		}

		Set<Object> sides = new HashSet<>();
		this.army.members().forEach(member -> sides.add(member.side()));

		if (sides.isEmpty()) {
			throw new RefusedException(Text.tr("null.none_here", "There are no null members."));
		}

		for (Object side : sides) {
			Given next = new Given(order, shape == null ? this.of(side).shape : shape);
			next.target = order == NullOrder.ATTACK ? target : null;
			this.set(side, next);
		}

		return this.army.members().size();
	}

	private void set(Object side, Given next) {
		if (next.order == NullOrder.FOLLOW) {
			this.given.remove(side);
		} else {
			this.given.put(side, next);
		}

		this.army.ordered(side, next);
		this.omen.views.changed();
	}

	/** What they do now, for their leader. */
	private Component describe(ServerPlayer leader, Given now) {
		return switch (now.order) {
			case ATTACK -> now.target == null
				? Text.tr("null.order.look", "Attack: look at someone")
				: Text.tr("null.order.attack", "Attack: %s", this.omen.identity.seenName(leader, now.target));
			case FORMATION -> Text.tr("null.order.formation", "Formation: %s", now.shape.displayName());
			default -> now.order.displayName();
		};
	}

	/** Everyone near a leader who can be attacked, the closest first. */
	List<LivingEntity> near(Given now, LivingEntity centre) {
		long time = this.omen.scheduler.now();

		if (time - now.searchedAt >= SEARCH_EVERY) {
			now.searchedAt = time;
			now.near = this.around(centre);
		}

		return now.near;
	}

	/** Players, and mobs that are hostile. */
	List<LivingEntity> around(LivingEntity centre) {
		double range = this.omen.settings.get(NullSettings.EVERYONE_RANGE);
		return centre.level().getEntitiesOfClass(LivingEntity.class, centre.getBoundingBox().inflate(range), other -> other.isAlive()
				&& (other instanceof Player || other instanceof Enemy) && other.closerThan(centre, range) && !IdentityService.isHidden(other)).stream()
			.sorted(Comparator.comparingDouble(other -> other.distanceToSqr(centre)))
			.toList();
	}

	void tick() {
		if (this.given.isEmpty()) {
			return;
		}

		long now = this.omen.scheduler.now();

		if (now % CLEAN_EVERY == 0) {
			Set<Object> sides = new HashSet<>();
			this.army.members().forEach(member -> sides.add(member.side()));
			this.given.keySet().retainAll(sides);
		}

		for (Map.Entry<Object, Given> entry : List.copyOf(this.given.entrySet())) {
			Given order = entry.getValue();
			ServerPlayer leader = entry.getKey() instanceof UUID id ? this.omen.server.getPlayerList().getPlayer(id) : null;

			if (order.order != NullOrder.ATTACK) {
				continue;
			}

			if (order.target != null) {
				if (this.isOver(order.target, leader)) {
					this.set(entry.getKey(), NOTHING);
				}
			} else if (leader != null && now % LOOK_EVERY == 0) {
				this.look(leader, order);
			}
		}
	}

	/** Someone who hides is let go of, like everywhere else. */
	private boolean isOver(LivingEntity target, @Nullable ServerPlayer leader) {
		return !target.isAlive() || target.isRemoved() || target.isSpectator() || IdentityService.isHidden(target)
			|| leader != null && (target.level() != leader.level() || !target.closerThan(leader, GIVES_UP));
	}

	private void look(ServerPlayer leader, Given order) {
		LivingEntity at = NullSight.anyone(leader, ATTACK_RANGE);
		order.looked = at != null && at == order.lookedAt ? order.looked + LOOK_EVERY : 0;
		order.lookedAt = at;

		if (at != null && order.looked >= LOOKS) {
			order.target = at;
			leader.displayClientMessage(this.describe(leader, order), true);
			this.omen.views.changed();
		}
	}

	void clear() {
		this.given.clear();
	}
}
