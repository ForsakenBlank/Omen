package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.items.ItemRules;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ItemAmount;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Checks and takes cooldowns, charges and costs. */
public final class LimitService {
	private final OmenServer omen;

	LimitService(OmenServer omen) {
		this.omen = omen;
	}

	/** What is left of the cooldown and charges of a feature. {@code maxCharges} is 0 when they are not limited. */
	public record Status(long cooldownLeft, int chargesLeft, int maxCharges, long nextCharge) {
		private static final Status FREE = new Status(0, 0, 0, 0);

		public boolean isFree() {
			return this.cooldownLeft == 0 && this.maxCharges == 0;
		}
	}

	public Status status(Activation activation) {
		FeatureLimits limits = activation.feature().limits();

		if (limits == null) {
			return Status.FREE;
		}

		int maxCharges = activation.setting(limits.charges);
		LimitState state = this.omen.players.get(activation.player().getUUID()).limit(activation.feature().id());

		if (state == null) {
			return new Status(0, maxCharges, maxCharges, 0);
		}

		long now = System.currentTimeMillis();
		long refillTime = activation.setting(limits.chargeRefill);
		state.refill(now, refillTime);
		long cooldownLeft = Math.max(0, state.lastUsed + activation.feature().cooldown(activation) - now);
		int chargesLeft = Math.max(0, maxCharges - state.chargesUsed);
		long nextCharge = state.chargesUsed == 0 ? 0 : state.refillFrom + refillTime - now;
		return new Status(cooldownLeft, chargesLeft, maxCharges, nextCharge);
	}

	void check(Activation activation) throws RefusedException {
		FeatureLimits limits = activation.feature().limits();

		if (limits == null) {
			return;
		}

		if (activation.usesLimits()) {
			this.checkTime(activation);
		}

		if (activation.hasExtras()) {
			checkCost(activation.player(), activation.feature(), activation.setting(limits.costLevels), activation.setting(limits.costItems), activation.setting(limits.costHunger), 1);
		}
	}

	private void checkTime(Activation activation) throws RefusedException {
		Status status = this.status(activation);

		if (status.cooldownLeft > 0) {
			throw new RefusedException(Text.tr("limit.cooldown", "%s is on cooldown for %s.", activation.feature().name(), DurationType.secondsLeft(status.cooldownLeft)));
		}

		if (status.maxCharges > 0 && status.chargesLeft == 0) {
			throw new RefusedException(Text.tr("limit.charges", "%s has no charges left. The next one is ready in %s.", activation.feature().name(), DurationType.secondsLeft(status.nextCharge)));
		}
	}

	/**
	 * Refuses when a player cannot pay. Also used by the player's own game, for what it does before the server answers.
	 *
	 * @param times how many uses have to be paid for together
	 */
	public static void checkCost(Player player, Feature feature, int levels, List<ItemAmount> items, int hunger, int times) throws RefusedException {
		if (player.hasInfiniteMaterials()) {
			return;
		}

		if (player.experienceLevel < levels * times) {
			throw new RefusedException(Text.tr("limit.levels", "%s costs %s XP levels. You have %s.", feature.name(), levels, player.experienceLevel));
		}

		for (ItemAmount cost : items) {
			int carried = countItems(player, cost.item());

			if (carried < cost.count() * times) {
				throw new RefusedException(Text.tr("limit.items", "%s costs %s x %s. You have %s.", feature.name(), cost.count(), cost.item().getName(), carried));
			}
		}

		if (player.getFoodData().getFoodLevel() < hunger * times) {
			throw new RefusedException(Text.tr("limit.hunger", "%s costs %s hunger points. You have %s.", feature.name(), hunger, player.getFoodData().getFoodLevel()));
		}
	}

	/** Takes the cost. Only call it after {@code check}. */
	void pay(Activation activation) {
		FeatureLimits limits = activation.feature().limits();
		ServerPlayer player = activation.player();

		if (limits == null || !activation.hasExtras() || player.hasInfiniteMaterials()) {
			return;
		}

		player.giveExperienceLevels(-activation.setting(limits.costLevels));

		for (ItemAmount cost : activation.setting(limits.costItems)) {
			takeItems(player, cost.item(), cost.count());
		}

		takeHunger(player, activation.setting(limits.costHunger));
	}

	/** Starts the cooldown and uses up a charge. */
	void used(Activation activation) {
		if (activation.feature().limits() == null || !activation.usesLimits()) {
			return;
		}

		PlayerData data = this.omen.players.get(activation.player().getUUID());
		data.limits.computeIfAbsent(activation.feature().id(), id -> new LimitState()).use(System.currentTimeMillis());
		this.omen.players.changed(data);
	}

	/** How many of an item someone carries that can be a payment. */
	public static int countItems(Player player, Item item) {
		// A limit of 0 only counts and takes nothing.
		return player.getInventory().clearOrCountMatchingItems(stack -> isPayment(stack, item), 0, player.inventoryMenu.getCraftSlots());
	}

	/** Omen items only look like the item they are made of, so they never pay for anything. */
	private static boolean isPayment(ItemStack stack, Item item) {
		return stack.is(item) && !ItemRules.isOmenItem(stack);
	}

	/** Takes up to this many items from everything the player carries. */
	public static void takeItems(ServerPlayer player, Item item, int count) {
		if (count <= 0) {
			return;
		}

		player.getInventory().clearOrCountMatchingItems(stack -> isPayment(stack, item), count, player.inventoryMenu.getCraftSlots());
		player.containerMenu.broadcastChanges();
		player.inventoryMenu.slotsChanged(player.getInventory());
	}

	static void takeHunger(ServerPlayer player, int points) {
		if (points <= 0) {
			return;
		}

		FoodData food = player.getFoodData();
		int left = Math.max(0, food.getFoodLevel() - points);
		food.setFoodLevel(left);
		// Saturation is never above the food level.
		food.setSaturation(Math.min(food.getSaturationLevel(), left));
	}
}
