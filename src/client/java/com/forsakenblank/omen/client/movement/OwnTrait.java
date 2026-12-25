package com.forsakenblank.omen.client.movement;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.FeatureLimits;
import com.forsakenblank.omen.feature.LimitService;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/**
 * A trait of the player at this computer. Knows if it can be used now, also while the server has not answered the last uses
 * yet. So with a high ping the server still agrees with what this game did.
 */
final class OwnTrait {
	/** Extra waiting time, because messages do not all take equally long to the server. */
	private static final long SPARE = 100;

	private final Trait trait;
	/** Uses that the server has not answered yet. */
	private final Deque<Use> waiting = new ArrayDeque<>();
	private final Map<Setting<?>, Object> values = new HashMap<>();
	private @Nullable AccessPayload valuesFrom;

	private record Use(int move, long time) {
	}

	OwnTrait(Trait trait) {
		this.trait = trait;
	}

	/** The level that is on, or 0. */
	int level() {
		return ClientState.ownActivity().traits().getOrDefault(this.trait.id(), 0);
	}

	/** The value that counts for this player. Remembered, because it is needed every tick. */
	@SuppressWarnings("unchecked")
	<T> T setting(Setting<T> setting) {
		AccessPayload now = ClientState.ownAccess();

		if (now != this.valuesFrom) {
			this.values.clear();
			this.valuesFrom = now;
		}

		T value = (T) this.values.get(setting);

		if (value == null) {
			AccessPayload.FeatureAccess access = ClientState.ownAccess(this.trait.id());
			value = access == null ? setting.defaultValue() : ClientState.value(access, setting);
			this.values.put(setting, value);
		}

		return value;
	}

	boolean isReady(LocalPlayer player) {
		try {
			this.requireReady(player);
			return true;
		} catch (RefusedException e) {
			return false;
		}
	}

	/** The same checks as on the server: the panic button, cooldown, charges and cost. */
	void requireReady(LocalPlayer player) throws RefusedException {
		if (ClientState.ownActivity().held()) {
			throw new RefusedException(Text.tr("feature.held", "An admin has turned off all abilities for now."));
		}

		int answered = ClientState.ownActivity().lastMove();
		this.waiting.removeIf(use -> use.move <= answered);
		FeatureLimits limits = Objects.requireNonNull(this.trait.limits());
		ClientState.Status status = ClientState.ownStatus(this.trait);
		long cooldown = this.setting(limits.cooldown(Math.max(1, status.level())));
		long wait = status.cooldownLeft();

		if (cooldown > 0 && !this.waiting.isEmpty()) {
			wait = Math.max(wait, this.waiting.getLast().time + cooldown + SPARE - Util.getMillis());
		}

		if (wait > 0) {
			throw new RefusedException(Text.tr("limit.cooldown", "%s is on cooldown for %s.", this.trait.name(), DurationType.secondsLeft(wait)));
		}

		if (this.setting(limits.charges) > 0 && status.maxCharges() > 0 && status.chargesLeft() - this.waiting.size() <= 0) {
			throw new RefusedException(Text.tr("move.no_charges", "%s has no charges left.", this.trait.name()));
		}

		LimitService.checkCost(player, this.trait, this.setting(limits.costLevels), this.setting(limits.costItems), this.setting(limits.costHunger), this.waiting.size() + 1);
	}

	void used(int move) {
		this.waiting.add(new Use(move, Util.getMillis()));
	}

	void clear() {
		this.waiting.clear();
	}
}
