package com.forsakenblank.omen.features.hearts;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;

/**
 * More or fewer hearts, always on. {@link MaxHearts} takes off what is above the limit of the server.
 *
 * <p>The hearts are not saved with the player, so nothing is left behind without Omen. That is why their health has to be
 * filled again after joining, because Minecraft cuts it off at the normal hearts while loading.
 */
public final class Health extends Trait {
	private static final Identifier MODIFIER = Omen.id("health_trait");
	private static final int HEALTH_PER_HEART = 2;
	private static final int NORMAL_HEARTS = 10;

	private final Setting<Integer> hearts = this.setting(Setting.of("hearts", new WholeType(1 - NORMAL_HEARTS, MaxHearts.MOST - NORMAL_HEARTS), 5)
		.name("Extra hearts")
		.describe("How many hearts the player has more than normal, or fewer with a number below 0. Never goes above Max hearts."));
	/** The health players had when they were saved. */
	private final Map<UUID, Float> saved = new ConcurrentHashMap<>();

	public Health() {
		super(FeatureInfo.of("health", "Health", Items.GOLDEN_APPLE)
			.describe("Have more or fewer hearts than others.")
			.neverUsed());
	}

	@Override
	protected void apply(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);

		if (omen == null || attribute == null) {
			return;
		}

		double health = omen.settings.get(this.hearts, player.getUUID()) * HEALTH_PER_HEART;
		AttributeModifier now = attribute.getModifier(MODIFIER);

		if (now == null || now.amount() != health) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, health, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	@Override
	protected void remove(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);

		// The health follows by itself in the next tick.
		if (attribute != null) {
			attribute.removeModifier(MODIFIER);
		}
	}

	/** Minecraft reads the health of a player from their file, before it is cut off. */
	public void loaded(ServerPlayer player, float health) {
		this.saved.put(player.getUUID(), health);
	}

	/** The player is in the world and has their traits. */
	public void joined(ServerPlayer player) {
		Float health = this.saved.remove(player.getUUID());

		// Stays under what the player can have now, whatever was saved.
		if (health != null && health > player.getHealth() && player.isAlive()) {
			player.setHealth(health);
		}
	}

	/** The new body got its health before it had the extra hearts. */
	public void respawned(ServerPlayer old, ServerPlayer player, boolean alive) {
		player.setHealth(alive ? old.getHealth() : player.getMaxHealth());
	}

	@Override
	protected void forget(UUID player) {
		this.saved.remove(player);
	}
}
