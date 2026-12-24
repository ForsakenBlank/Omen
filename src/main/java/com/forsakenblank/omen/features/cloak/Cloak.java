package com.forsakenblank.omen.features.cloak;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.mixin.identity.LivingEntityAccessor;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Setting;

import java.util.function.Supplier;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/**
 * Makes a player invisible. Level 1 is like the potion, level 2 also hides armour, held items and particles, and at level 3
 * nobody is told that the player exists. What others get to know is decided in {@link IdentityService}, and how the world
 * reacts is in the mixins of this package's name.
 *
 * <p>Nothing about a cloak is saved with the player, so they are normal again after a crash.
 */
public final class Cloak extends Ability {
	private final Setting<Boolean> endsWhenAttacked = this.setting(Setting.of("ends_when_attacked", BooleanType.INSTANCE, true)
		.name("Level 2 ends when attacked")
		.describe("A hit from a player or mob ends level 2. Does not count for admins, unless it is set for their role or for them.")
		.forAdmins(false));
	private final Setting<Boolean> untouchable = this.setting(Setting.of("untouchable", BooleanType.INSTANCE, true)
		.name("Level 3 cannot be hit by players")
		.describe("Hits and arrows of other players go through someone with level 3."));
	private final Setting<Boolean> endsWhenHurt = this.setting(Setting.of("ends_when_hurt", BooleanType.INSTANCE, true)
		.name("Level 3 ends when hurt")
		.describe("Other damage, such as lava, dripstone or falling, ends level 3. Does not count for admins, unless it is set for their role or for them.")
		.forAdmins(false));
	private final Setting<Boolean> endsWhenHitting = this.setting(Setting.of("ends_when_hitting", BooleanType.INSTANCE, true)
		.name("Levels 2 and 3 end when hitting a player")
		.describe("Hitting a mob never ends a cloak. Does not count for admins, unless it is set for their role or for them.")
		.forAdmins(false));

	public Cloak() {
		super(FeatureInfo.of("cloak", "Cloak", Items.PHANTOM_MEMBRANE)
			.describe("Become invisible. 1: armour still shows. 2: nothing shows, but the world still reacts. 3: nobody knows you are there.")
			.levels(3, 3)
			.command("cloak"), true);
	}

	@Override
	protected void joining(Activation activation) {
		activation.omen().identity.setCloak(activation.player().getUUID(), activation.level());
		activation.player().setInvisible(true);
	}

	@Override
	protected void start(Activation activation) {
		ServerPlayer player = activation.player();
		boolean hidden = activation.level() >= IdentityService.HIDDEN;

		// Closes the lid of a chest that was opened before, as long as it still counts.
		if (hidden) {
			OpenContainer.uncount(player);
		}

		activation.omen().identity.setCloak(player.getUUID(), activation.level());
		player.setInvisible(true);
		// Someone who tries to place a block here should not find out that there is a player.
		player.blocksBuilding = !hidden;
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		ServerPlayer player = activation.player();
		boolean hidden = activation.level() >= IdentityService.HIDDEN;

		// Otherwise the chest would open and close with a sound while they leave.
		if (hidden && player.hasContainerOpen() && (reason == StopReason.LOGOUT || reason == StopReason.SERVER_STOP)) {
			player.doCloseContainer();
		}

		activation.omen().identity.setCloak(player.getUUID(), 0);
		player.blocksBuilding = true;
		// They stay invisible when a potion makes them.
		((LivingEntityAccessor) player).omen$updateInvisibilityStatus();

		if (hidden) {
			OpenContainer.count(player);
		}
	}

	/** Call this while the game starts. */
	public void registerRules() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !isUntouchable(victim, source::getEntity));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> this.damaged(victim, source, taken > 0));
		// A deadly hit comes after the message about it, so that the message still has the hidden name.
		ServerLivingEntityEvents.AFTER_DEATH.register(this::hit);
	}

	/** If nothing this attacker does can hit the target. The attacker is only looked up when it matters. */
	public static boolean isUntouchable(Entity target, Supplier<@Nullable Entity> attacker) {
		OmenServer omen = IdentityService.isHidden(target) ? OmenServer.get() : null;
		return omen != null && attacker.get() instanceof Player other && other != target && omen.settings.get(Features.CLOAK.untouchable, target.getUUID());
	}

	private void damaged(LivingEntity victim, DamageSource source, boolean hurt) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !(victim instanceof ServerPlayer player)) {
			return;
		}

		Activation cloak = omen.features.active(player.getUUID(), this);

		if (cloak != null) {
			boolean attacked = source.getEntity() != null && source.getEntity() != player;
			boolean ends = switch (cloak.level()) {
				case 2 -> attacked && cloak.setting(this.endsWhenAttacked);
				case 3 -> hurt && cloak.setting(this.endsWhenHurt);
				default -> false;
			};

			if (ends) {
				omen.features.stop(cloak, StopReason.BROKEN);
			}
		}

		this.hit(victim, source);
	}

	/** Someone hit or killed something. */
	private void hit(LivingEntity victim, DamageSource source) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !(victim instanceof Player) || victim == source.getEntity() || !(source.getEntity() instanceof ServerPlayer attacker)) {
			return;
		}

		Activation cloak = omen.features.active(attacker.getUUID(), this);

		if (cloak != null && cloak.level() >= IdentityService.VEILED && cloak.setting(this.endsWhenHitting)) {
			omen.features.stop(cloak, StopReason.BROKEN);
		}
	}
}
