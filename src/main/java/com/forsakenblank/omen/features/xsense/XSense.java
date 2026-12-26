package com.forsakenblank.omen.features.xsense;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.sense.Seen;
import com.forsakenblank.omen.net.XSensePayload;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ColourType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/**
 * Outlines players through walls. The server picks who, and the player's own game only draws it. Someone who is hidden by
 * Cloak is left out, unless a setting says otherwise. Then only their place is sent, because the game does not have them.
 */
public final class XSense extends Ability {
	private static final int LOOK_EVERY = 4;
	private static final float GREEN = 1 / 3F;

	private final List<Setting<Integer>> ranges = List.of(this.range(1, 16), this.range(2, 32), this.range(3, 64));
	private final Setting<Integer> colour = this.setting(Setting.of("colour", ColourType.INSTANCE, 0x55FFFF)
		.name("Outline colour")
		.describe("The colour of the outlines at levels 1 and 2. Level 3 goes from green to red with the health of the player."));
	private final Setting<Boolean> showsHidden = this.setting(Setting.of("shows_hidden", BooleanType.INSTANCE, false)
		.name("Finds Cloak 3")
		.describe("Shows a box around players with Cloak 3, who otherwise stay hidden."));

	private final Map<UUID, XSensePayload> sent = new HashMap<>();

	public XSense() {
		super(FeatureInfo.of("x_sense", "X-Sense", Items.GLOW_INK_SAC)
			.describe("See the outlines of players through walls. 1: only who sprints. 2: everyone who does not crouch. 3: everyone, coloured by health.")
			.levels(3, 3)
			.needsClient()
			.command("xsense"), true);
	}

	private Setting<Integer> range(int level, int blocks) {
		return this.setting(Setting.of("range_" + level, new WholeType(1, 128), blocks)
			.name("Range at level " + level)
			.describe("How many blocks away players can be."));
	}

	@Override
	protected void start(Activation activation) {
		this.look(activation);
	}

	@Override
	protected void tick(Activation activation) {
		if (activation.omen().scheduler.now() % LOOK_EVERY == 0) {
			this.look(activation);
		}
	}

	private void look(Activation activation) {
		OmenServer omen = activation.omen();
		ServerPlayer viewer = activation.player();
		int range = activation.setting(this.ranges.get(activation.level() - 1));
		List<XSensePayload.Mark> marks = new ArrayList<>();
		List<XSensePayload.Hidden> hidden = new ArrayList<>();

		for (LivingEntity target : Seen.by(omen, viewer)) {
			if (this.isFound(activation, target, range)) {
				marks.add(new XSensePayload.Mark(target.getId(), this.colour(activation, target)));
			}
		}

		if (activation.setting(this.showsHidden)) {
			List<ServerPlayer> all = omen.server.getPlayerList().getPlayers();

			for (int i = 0; i < all.size(); i++) {
				ServerPlayer target = all.get(i);

				if (target != viewer && !target.isSpectator() && !omen.identity.mayKnow(viewer, target) && this.isFound(activation, target, range)) {
					hidden.add(new XSensePayload.Hidden(i, target.position(), target.getBbWidth(), target.getBbHeight(), this.colour(activation, target)));
				}
			}
		}

		this.send(viewer, new XSensePayload(marks, hidden));
	}

	private boolean isFound(Activation activation, LivingEntity target, int range) {
		if (!target.isAlive() || target.level() != activation.player().level() || !target.closerThan(activation.player(), range)) {
			return false;
		}

		if (activation.omen().smoke.conceals(activation.player(), target)) {
			return false;
		}

		return switch (activation.level()) {
			case 1 -> target.isSprinting();
			case 2 -> !target.isCrouching();
			default -> true;
		};
	}

	private int colour(Activation activation, LivingEntity target) {
		if (activation.level() < this.levels()) {
			return activation.setting(this.colour);
		}

		float health = Mth.clamp(target.getHealth() / target.getMaxHealth(), 0, 1);
		return Mth.hsvToRgb(health * GREEN, 0.85F, 1) & 0xFFFFFF;
	}

	private void send(ServerPlayer viewer, XSensePayload payload) {
		XSensePayload before = this.sent.getOrDefault(viewer.getUUID(), XSensePayload.NOTHING);

		if (payload.equals(before)) {
			return;
		}

		if (payload.equals(XSensePayload.NOTHING)) {
			this.sent.remove(viewer.getUUID());
		} else {
			this.sent.put(viewer.getUUID(), payload);
		}

		if (!viewer.hasDisconnected()) {
			ServerPlayNetworking.send(viewer, payload);
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		this.send(activation.player(), XSensePayload.NOTHING);
	}

	@Override
	protected void forget(UUID player) {
		this.sent.remove(player);
	}
}
