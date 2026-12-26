package com.forsakenblank.omen.features.longreach;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.Setting;

import java.util.List;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;

/**
 * Reaches further for blocks, and not for players and mobs. It is an attribute that Minecraft sends to the player's own game,
 * and that the cheat flags read, so both know about it.
 */
public final class LongReach extends Trait {
	private static final Identifier MODIFIER = Omen.id("long_reach");

	private final List<Setting<Double>> extra = List.of(this.extra(1, 1), this.extra(2, 2), this.extra(3, 3));

	public LongReach() {
		super(FeatureInfo.of("long_reach", "Long Reach", Items.STICK)
			.describe("Reach further for blocks. Hits on players and mobs do not reach further.")
			.levels(3, 3));
	}

	private Setting<Double> extra(int level, double blocks) {
		return this.setting(Setting.of("extra_" + level, new DecimalType(0, 32), blocks)
			.name("Extra reach at level " + level)
			.describe("How many blocks further the player can reach for blocks."));
	}

	@Override
	protected void apply(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();
		AttributeInstance attribute = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);

		if (omen == null || attribute == null) {
			return;
		}

		double blocks = omen.settings.get(this.extra.get(level - 1), player.getUUID());
		AttributeModifier now = attribute.getModifier(MODIFIER);

		if (now == null || now.amount() != blocks) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, blocks, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	@Override
	protected void remove(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);

		if (attribute != null) {
			attribute.removeModifier(MODIFIER);
		}
	}
}
