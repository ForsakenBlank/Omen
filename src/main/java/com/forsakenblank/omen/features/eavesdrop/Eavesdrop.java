package com.forsakenblank.omen.features.eavesdrop;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Puts invisible listeners on blocks. What they hear is worked out in {@link ListenerService}. */
public final class Eavesdrop extends Ability {
	private static final FeatureOption<ListenerAction> ACTION = new FeatureOption<>("listener_action", "Place, remove or clear", new ChoiceType<>(ListenerAction.class), false);

	private final List<Setting<Integer>> ranges = List.of(this.range(1, 8), this.range(2, 16), this.range(3, 32));
	private final List<Setting<Integer>> counts = List.of(this.count(1, 1), this.count(2, 2), this.count(3, 4));
	final Setting<Long> lasts = this.setting(Setting.of("lasts", DurationType.upToDays(1), 0L)
		.name("Lasts")
		.describe("How long a listener stays. 0 is until it is removed, its block is gone, or the player dies or leaves."));
	final Setting<Boolean> hearsChat = this.setting(Setting.of("hears_chat", BooleanType.INSTANCE, true)
		.name("Hears chat")
		.describe("Messages in chat from players near a listener are shown with its number, so it is clear where they are."));

	public Eavesdrop() {
		super(FeatureInfo.of("eavesdrop", "Eavesdrop", Items.CALIBRATED_SCULK_SENSOR)
			.describe("Put an invisible listener on the block you look at, and hear what happens there. Higher levels hear further and have more listeners.")
			.levels(3, 3)
			.command("eavesdrop")
			.option(ACTION), false);
	}

	private Setting<Integer> range(int level, int blocks) {
		return this.setting(Setting.of("range_" + level, new WholeType(1, 64), blocks)
			.name("Range at level " + level)
			.describe("How many blocks around it a listener hears."));
	}

	private Setting<Integer> count(int level, int listeners) {
		return this.setting(Setting.of("listeners_" + level, new WholeType(1, 16), listeners)
			.name("Listeners at level " + level)
			.describe("How many listeners someone can have. The oldest one goes away for a new one."));
	}

	int range(Activation activation) {
		return activation.setting(this.ranges.get(activation.level() - 1));
	}

	/** Call this while the game starts. */
	public void registerRules() {
		ListenerService.register();
	}

	private static ListenerAction action(Activation activation) {
		return Objects.requireNonNullElse(activation.options().get(ACTION), ListenerAction.PLACE);
	}

	@Override
	protected boolean isFree(Activation activation) {
		return action(activation) != ListenerAction.PLACE;
	}

	/** The block that someone looks at and can reach. */
	private static @Nullable BlockPos target(ServerPlayer player) {
		HitResult hit = player.pick(player.blockInteractionRange(), 0, false);
		return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : null;
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		ListenerService listeners = activation.omen().listeners;

		switch (action(activation)) {
			case PLACE -> {
				BlockPos block = target(player);

				if (!player.isAlive() || player.isSpectator()) {
					throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
				}

				if (block == null) {
					throw new RefusedException(Text.tr("eavesdrop.no_block", "Look at a block close to you, and try again."));
				}

				if (listeners.find(player, block) != null) {
					throw new RefusedException(Text.tr("eavesdrop.already", "You already have a listener here. Remove it with %s.", Text.value("/eavesdrop remove")));
				}
			}
			case REMOVE -> {
				if (this.toRemove(activation) == null) {
					throw new RefusedException(Text.tr("eavesdrop.not_here", "Look at a block with one of your listeners, or remove all of them with %s.", Text.value("/eavesdrop clear")));
				}
			}
			case CLEAR -> {
				if (listeners.count(player.getUUID()) == 0) {
					throw new RefusedException(Text.tr("eavesdrop.none", "You have no listeners."));
				}
			}
		}
	}

	/** The one on the block that the player looks at. When there is only one, they do not have to go there. */
	private ListenerService.@Nullable Listener toRemove(Activation activation) {
		ServerPlayer player = activation.player();
		BlockPos block = target(player);
		ListenerService.Listener found = block == null ? null : activation.omen().listeners.find(player, block);
		return found == null ? activation.omen().listeners.only(player.getUUID()) : found;
	}

	@Override
	protected void start(Activation activation) {
		ServerPlayer player = activation.player();
		ListenerService listeners = activation.omen().listeners;

		switch (action(activation)) {
			case PLACE -> {
				BlockPos block = Objects.requireNonNull(target(player));
				int most = activation.setting(this.counts.get(activation.level() - 1));
				int number = listeners.place(activation, block, most);
				Vec3 middle = Vec3.atCenterOf(block);
				player.level().sendParticles(player, ParticleTypes.SCULK_SOUL, true, false, middle.x, middle.y + 0.6, middle.z, 3, 0.2, 0.1, 0.2, 0.01);
				player.sendSystemMessage(Text.tr("eavesdrop.placed", "Listener %s is here. It hears everything within %s blocks.", number, this.range(activation)));
			}
			case REMOVE -> {
				ListenerService.Listener listener = Objects.requireNonNull(this.toRemove(activation));
				listeners.remove(listener);
				player.sendSystemMessage(Text.tr("eavesdrop.removed", "Removed listener %s.", listener.number()));
			}
			case CLEAR -> player.sendSystemMessage(Text.tr("eavesdrop.cleared", "Removed %s listeners.", listeners.clear(player.getUUID())));
		}
	}

	@Override
	protected boolean takeBack(OmenServer omen, ServerPlayer player, StopReason reason) {
		return omen.listeners.clear(player.getUUID()) > 0;
	}
}
