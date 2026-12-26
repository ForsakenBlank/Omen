package com.forsakenblank.omen.features.ironstomach;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

import org.jspecify.annotations.Nullable;

/** Better with food. Every meal that it changes is one use. */
public final class IronStomach extends Trait {
	private static final int FULL = 20;
	private static final int FILLS_MORE = 2;
	private static final int GIVES_EFFECT = 3;
	private static final double PERCENT = 100;
	private static final int CAKE_FOOD = 2;
	private static final float CAKE_SATURATION = 0.4F;

	private final Setting<Integer> more = this.setting(Setting.of("more_food", new WholeType(0, 500), 50)
		.name("Food fills more at level 2")
		.describe("How much more food fills from level 2 on, as a percentage."));
	private final Setting<MobEffect> effect = this.setting(Setting.of("effect", RegistryType.EFFECT,
			BuiltInRegistries.MOB_EFFECT.getValue(Identifier.withDefaultNamespace("regeneration")))
		.name("Effect at level 3")
		.describe("The effect that food gives at level 3."));
	private final Setting<Integer> strength = this.setting(Setting.of("effect_strength", new WholeType(1, 10), 1)
		.name("Effect strength at level 3")
		.describe("The level of that effect."));
	private final Setting<Long> time = this.setting(Setting.of("effect_time", new DurationType(0, TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(5))
		.name("Effect time at level 3")
		.describe("How long that effect lasts. 0 is no effect."));

	/** Who is eating right now, and must not get anything bad out of it. */
	private @Nullable LivingEntity eating;

	public IronStomach() {
		super(FeatureInfo.of("iron_stomach", "Iron Stomach", Items.ROTTEN_FLESH)
			.describe("1: no food is bad for you. 2: food fills more. 3: food also gives a small effect. An enchanted golden apple fills you completely.")
			.levels(3, 3), true);
	}

	/** If this effect of the food that is being eaten must not reach the player. */
	public boolean stops(LivingEntity entity, MobEffectInstance instance) {
		return entity == this.eating && instance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
	}

	/** A player finishes eating something. {@code original} does what Minecraft would do. */
	public ItemStack eat(ServerPlayer player, ItemStack stack, Consumable consumable, Supplier<ItemStack> original) {
		OmenServer omen = OmenServer.get();
		FoodProperties food = stack.get(DataComponents.FOOD);

		if (omen == null || food == null) {
			return original.get();
		}

		int level = omen.features.traitLevel(player, this);
		boolean apple = stack.is(Items.ENCHANTED_GOLDEN_APPLE);

		if (level == 0 || level < FILLS_MORE && !apple && !mayBeBad(stack, consumable) || !omen.features.tryOnce(player, this)) {
			return original.get();
		}

		ItemStack result;
		this.eating = player;

		try {
			result = original.get();
		} finally {
			this.eating = null;
		}

		this.afterMeal(omen, player, level, food.nutrition(), food.saturation());

		if (apple) {
			player.getFoodData().setFoodLevel(FULL);
			player.getFoodData().setSaturation(FULL);
		}

		return result;
	}

	/** A slice of cake is food too. */
	public void cake(ServerPlayer player, Runnable original) {
		OmenServer omen = OmenServer.get();
		int level = omen == null ? 0 : omen.features.traitLevel(player, this);
		boolean changes = level >= FILLS_MORE && omen.features.tryOnce(player, this);
		original.run();

		if (changes) {
			this.afterMeal(omen, player, level, CAKE_FOOD, CAKE_SATURATION);
		}
	}

	private void afterMeal(OmenServer omen, ServerPlayer player, int level, int nutrition, float saturation) {
		if (level >= FILLS_MORE) {
			double part = omen.settings.get(this.more, player.getUUID()) / PERCENT;
			FoodData data = player.getFoodData();
			data.eat(new FoodProperties((int) Math.round(nutrition * part), (float) (saturation * part), true));
		}

		long lasts = omen.settings.get(this.time, player.getUUID());

		if (level >= GIVES_EFFECT && lasts > 0) {
			var given = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(omen.settings.get(this.effect, player.getUUID()));
			player.addEffect(new MobEffectInstance(given, MovementService.ticks(lasts), omen.settings.get(this.strength, player.getUUID()) - 1));
		}
	}

	private static boolean mayBeBad(ItemStack stack, Consumable consumable) {
		return stack.has(DataComponents.SUSPICIOUS_STEW_EFFECTS) || consumable.onConsumeEffects().stream()
			.anyMatch(consume -> consume instanceof ApplyStatusEffectsConsumeEffect applied && applied.effects().stream()
				.anyMatch(instance -> instance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL));
	}
}
