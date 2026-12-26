package com.forsakenblank.omen.features.lucky;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.LimitService;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.rules.EnchantmentCaps;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

/**
 * Vanilla luck, sometimes one more roll in a loot chest that is opened for the first time, and sometimes a better offer at
 * an enchanting table. An extra roll or a better enchantment is one use.
 */
public final class Lucky extends Trait {
	private static final Identifier MODIFIER = Omen.id("lucky");
	private static final int PERCENT = 100;
	/** Keeps the chance of the table apart from what the seed decides elsewhere. */
	private static final long SALT = 0x4C75636B79L;

	private final List<Setting<Double>> luck = List.of(this.luck(1, 1), this.luck(2, 2), this.luck(3, 3));
	private final List<Setting<Integer>> chests = List.of(this.chest(1, 10), this.chest(2, 20), this.chest(3, 35));
	private final List<Setting<Integer>> tables = List.of(this.table(1, 15), this.table(2, 30), this.table(3, 50));

	/** If the next pool of a loot table gets one more roll. */
	private boolean extraRoll;

	public Lucky() {
		super(FeatureInfo.of("lucky", "Lucky", Items.RABBIT_FOOT)
			.describe("Better fishing and loot chests, and sometimes a better enchantment at an enchanting table.")
			.levels(3, 3), true);
	}

	private Setting<Double> luck(int level, double points) {
		return this.setting(Setting.of("luck_" + level, new DecimalType(0, 1024), points)
			.name("Luck at level " + level)
			.describe("Points of Minecraft's own luck, which make fishing and loot chests better."));
	}

	private Setting<Integer> chest(int level, int percent) {
		return this.setting(Setting.of("chest_" + level, new WholeType(0, PERCENT), percent)
			.name("Extra loot at level " + level)
			.describe("How often a loot chest that is opened for the first time gets one more roll, as a percentage."));
	}

	private Setting<Integer> table(int level, int percent) {
		return this.setting(Setting.of("enchant_" + level, new WholeType(0, PERCENT), percent)
			.name("Better enchantment at level " + level)
			.describe("How often the best offer of an enchanting table gets one more enchantment or one level more, as a percentage."));
	}

	@Override
	protected void apply(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();
		AttributeInstance attribute = player.getAttribute(Attributes.LUCK);

		if (omen == null || attribute == null) {
			return;
		}

		double points = omen.settings.get(this.luck.get(level - 1), player.getUUID());
		AttributeModifier now = attribute.getModifier(MODIFIER);

		if (now == null || now.amount() != points) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, points, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	@Override
	protected void remove(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.LUCK);

		if (attribute != null) {
			attribute.removeModifier(MODIFIER);
		}
	}

	// Loot chests

	/** A player opens a chest for the first time. Decides if it gets one more roll, which {@link #takeExtraRoll} hands out. */
	public void opening(ServerPlayer player) {
		OmenServer omen = OmenServer.get();
		int level = omen == null ? 0 : omen.features.traitLevel(player, this);

		this.extraRoll = level > 0 && player.getRandom().nextInt(PERCENT) < omen.settings.get(this.chests.get(level - 1), player.getUUID())
			&& omen.features.tryOnce(player, this);
	}

	/** The chest is full. */
	public void opened() {
		this.extraRoll = false;
	}

	/** 1 for the first pool of the loot table that is being filled, when there is an extra roll, and 0 otherwise. */
	public int takeExtraRoll() {
		if (!this.extraRoll) {
			return 0;
		}

		this.extraRoll = false;
		return 1;
	}

	// Enchanting tables

	/**
	 * The offer of a table, made better when the chance says so. The seed decides, so that what the table shows is what the
	 * player gets.
	 *
	 * @return the same list when nothing changes
	 */
	public List<EnchantmentInstance> improve(ServerPlayer player, RegistryAccess registries, ItemStack item, long seed, int cost, List<EnchantmentInstance> offer) {
		OmenServer omen = OmenServer.get();
		int level = omen == null ? 0 : omen.features.traitLevel(player, this);

		if (level == 0 || offer.isEmpty() || !this.isReady(omen, player)) {
			return offer;
		}

		RandomSource random = RandomSource.create(seed ^ SALT);

		if (random.nextInt(PERCENT) >= omen.settings.get(this.tables.get(level - 1), player.getUUID())) {
			return offer;
		}

		List<Integer> higher = new ArrayList<>();

		for (int i = 0; i < offer.size(); i++) {
			EnchantmentInstance entry = offer.get(i);

			if (entry.level() < most(entry.enchantment())) {
				higher.add(i);
			}
		}

		var tag = registries.lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.IN_ENCHANTING_TABLE);
		List<EnchantmentInstance> more = tag.isEmpty() ? new ArrayList<>()
			: EnchantmentHelper.getAvailableEnchantmentResults(cost, item, (Stream<Holder<Enchantment>>) tag.get().stream());
		offer.forEach(entry -> EnchantmentHelper.filterCompatibleEnchantments(more, entry));
		more.removeIf(entry -> EnchantmentCaps.isBanned(entry.enchantment()));
		boolean adds = !more.isEmpty() && (higher.isEmpty() || random.nextBoolean());

		if (!adds && higher.isEmpty()) {
			return offer;
		}

		List<EnchantmentInstance> better = new ArrayList<>(offer);

		if (adds) {
			better.add(more.get(random.nextInt(more.size())));
		} else {
			int index = higher.get(random.nextInt(higher.size()));
			EnchantmentInstance entry = better.get(index);
			better.set(index, new EnchantmentInstance(entry.enchantment(), entry.level() + 1));
		}

		return EnchantmentCaps.limit(better);
	}

	/** Never above what Minecraft or the server allows. */
	private static int most(Holder<Enchantment> enchantment) {
		int normal = enchantment.value().getMaxLevel();
		return Math.min(normal, EnchantmentCaps.most(enchantment.value(), normal));
	}

	/** If a use would be possible now, without one of them being used. */
	private boolean isReady(OmenServer omen, ServerPlayer player) {
		try {
			LimitService.Status status = omen.features.limits(player, this);
			return status.cooldownLeft() == 0 && (status.maxCharges() == 0 || status.chargesLeft() > 0);
		} catch (RefusedException e) {
			return false;
		}
	}

	/** The player took a better offer. */
	public void enchanted(ServerPlayer player) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.features.tryOnce(player, this);
		}
	}
}
