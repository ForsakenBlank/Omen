package com.forsakenblank.omen.features.hearts;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.ServerSettings;
import com.forsakenblank.omen.null_army.NullArmy;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Nobody has more hearts than the server allows, wherever they come from. The red hearts are limited with an attribute
 * modifier, so that games without Omen also show the right number. Golden hearts only fill what is left under the limit.
 */
public final class MaxHearts {
	/** The most hearts Minecraft itself allows. */
	public static final int MOST = 512;
	private static final Identifier MODIFIER = Omen.id("max_hearts");
	private static final int HEALTH_PER_HEART = 2;

	private MaxHearts() {
	}

	/** The same for one player. A boss of Null can have more than everyone else. */
	public static float limit(ServerPlayer player) {
		return NullArmy.isBoss(player) ? Float.POSITIVE_INFINITY : limit();
	}

	/** The most health a player can have, in half hearts. Red and golden hearts count together. */
	public static float limit() {
		OmenServer omen = OmenServer.get();
		int hearts = omen == null ? 0 : omen.settings.get(ServerSettings.MAX_HEARTS);
		return hearts == 0 ? Float.POSITIVE_INFINITY : hearts * HEALTH_PER_HEART;
	}

	/** The setting changed. */
	public static void refreshAll(OmenServer omen) {
		omen.server.getPlayerList().getPlayers().forEach(MaxHearts::refresh);
	}

	/** Works out again how much has to be taken off the red hearts. Anything can change them, such as effects and armour. */
	public static void refresh(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);

		if (attribute == null) {
			return;
		}

		double without = valueWithout(attribute);
		double limit = limit(player);

		if (without <= limit) {
			attribute.removeModifier(MODIFIER);
		} else {
			double part = limit / without - 1;
			AttributeModifier now = attribute.getModifier(MODIFIER);

			if (now == null || now.amount() != part) {
				attribute.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, part, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}

		// This also takes away what is above the new limit.
		player.setHealth(player.getHealth());
	}

	/** The value without our own modifier. Works like {@code AttributeInstance#calculateValue}, but without its highest value, because the modifier is applied before that. */
	private static double valueWithout(AttributeInstance attribute) {
		double base = attribute.getBaseValue();
		double added = 0;
		double total = 1;

		for (AttributeModifier modifier : attribute.getModifiers()) {
			if (modifier.is(MODIFIER)) {
				continue;
			}

			switch (modifier.operation()) {
				case ADD_VALUE -> base += modifier.amount();
				case ADD_MULTIPLIED_BASE -> added += modifier.amount();
				case ADD_MULTIPLIED_TOTAL -> total *= 1 + modifier.amount();
			}
		}

		return base * (1 + added) * total;
	}

	/** Takes away golden hearts that no longer fit, such as after healing. */
	public static void trimAbsorption(ServerPlayer player) {
		float allowed = absorption(player, player.getAbsorptionAmount());

		if (allowed < player.getAbsorptionAmount()) {
			player.setAbsorptionAmount(allowed);
		}
	}

	/** How much of this absorption fits under the limit. */
	public static float absorption(ServerPlayer player, float wanted) {
		return Math.min(wanted, Math.max(0, limit(player) - player.getHealth()));
	}
}
