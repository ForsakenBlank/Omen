package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.setting.Choice;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/**
 * Something that happens to a player for using an ability or trait.
 *
 * @param strength hunger points, half hearts, XP levels, number of items, or the level of the effect starting at 1
 * @param duration how long the effect lasts in milliseconds. 0 for everything else.
 * @param item     only for items
 * @param effect   only for effects
 */
public record Debuff(Type type, When when, int strength, long duration, @Nullable Item item, @Nullable MobEffect effect) {
	public enum Type implements Choice {
		HUNGER("hunger", "Hunger points", 20),
		HEALTH("health", "Half hearts", 2048),
		XP("xp", "XP levels", 1000),
		ITEM("item", "Items", 2304),
		EFFECT("effect", "Potion effect", 256);

		private final String id;
		private final String label;
		final int maxStrength;

		Type(String id, String label, int maxStrength) {
			this.id = id;
			this.label = label;
			this.maxStrength = maxStrength;
		}

		@Override
		public String id() {
			return this.id;
		}

		@Override
		public String label() {
			return this.label;
		}
	}

	public enum When implements Choice {
		ON_USE("on_use", "On use"),
		EVERY_SECOND("every_second", "Every second while active"),
		ON_END("on_end", "When it ends");

		private final String id;
		private final String label;

		When(String id, String label) {
			this.id = id;
			this.label = label;
		}

		@Override
		public String id() {
			return this.id;
		}

		@Override
		public String label() {
			return this.label;
		}
	}
}
