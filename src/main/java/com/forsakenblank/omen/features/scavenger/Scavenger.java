package com.forsakenblank.omen.features.scavenger;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.UUID;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * A chance that a mob or ore drops everything twice. Only what the loot table of the mob or ore gives counts. What a mob
 * wears, holds or picked up, and what is in a container, comes from somewhere else in Minecraft and is never doubled.
 */
public final class Scavenger extends Trait {
	private static final int PERCENT = 100;
	private static final int MAX_IGNORED = 256;

	private final List<Setting<Integer>> chances = List.of(this.chance(1, 10), this.chance(2, 20), this.chance(3, 35));
	private final Setting<Boolean> mobs = this.setting(Setting.of("mobs", BooleanType.INSTANCE, true)
		.name("Drops from mobs")
		.describe("Mobs that the player kills can drop more. What they wear, hold or picked up never counts."));
	private final Setting<Boolean> ores = this.setting(Setting.of("ores", BooleanType.INSTANCE, true)
		.name("Drops from ores")
		.describe("Ores that the player mines can drop more. Ores that were placed or pushed by a piston never count."));
	private final Setting<List<Item>> ignored = this.setting(Setting.of("ignored", ListType.items(MAX_IGNORED), List.<Item>of())
		.name("Items that never count")
		.describe("These items are never dropped twice."));

	/** The ore that is broken right now, until its drops are known. */
	private @Nullable Mined mined;

	private record Mined(ServerPlayer player, BlockPos pos) {
	}

	public Scavenger() {
		super(FeatureInfo.of("scavenger", "Scavenger", Items.IRON_PICKAXE)
			.describe("A chance of double drops from mobs and ores. Higher levels have a better chance.")
			.levels(3, 3), true);
	}

	private Setting<Integer> chance(int level, int percent) {
		return this.setting(Setting.of("chance_" + level, new WholeType(0, PERCENT), percent)
			.name("Chance at level " + level)
			.describe("How often there are extra drops, as a percentage."));
	}

	/** Call this while the game starts. */
	public void registerRules() {
		PlacedOres.register();
		// The block is gone by the time it drops something, so this is the last moment to see where it came from.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			this.mined = player instanceof ServerPlayer miner && PlacedOres.isOre(state) && !PlacedOres.isPlaced(level, pos)
				? new Mined(miner, pos.immutable())
				: null;
			return true;
		});
		LootTableEvents.MODIFY_DROPS.register(this::drops);
	}

	private void drops(Holder<LootTable> table, LootContext context, List<ItemStack> drops) {
		OmenServer omen = OmenServer.get();

		if (omen == null || drops.isEmpty()) {
			return;
		}

		ServerPlayer player = this.finder(omen, table, context);
		int level = player == null ? 0 : omen.features.traitLevel(player, this);

		if (level == 0 || player.getRandom().nextInt(PERCENT) >= omen.settings.get(this.chances.get(level - 1), player.getUUID())) {
			return;
		}

		List<Item> never = omen.settings.get(this.ignored, player.getUUID());
		List<ItemStack> extra = drops.stream().filter(stack -> !stack.isEmpty() && !never.contains(stack.getItem())).map(ItemStack::copy).toList();

		if (!extra.isEmpty() && omen.features.tryOnce(player, this)) {
			drops.addAll(extra);
		}
	}

	/** The player who gets these drops, when they are from a mob or ore that counts. */
	private @Nullable ServerPlayer finder(OmenServer omen, Holder<LootTable> table, LootContext context) {
		BlockState state = context.getOptionalParameter(LootContextParams.BLOCK_STATE);

		if (state != null) {
			return this.miner(omen, table, context, state);
		}

		Entity entity = context.getOptionalParameter(LootContextParams.THIS_ENTITY);
		DamageSource source = context.getOptionalParameter(LootContextParams.DAMAGE_SOURCE);

		if (source == null || !(entity instanceof Mob mob) || !mob.isDeadOrDying() || !isFrom(table, mob.getLootTable().orElse(null))) {
			return null;
		}

		// When something else finished it off, it counts for the player who hit it last, like in Minecraft.
		Player killer = source.getEntity() instanceof Player direct ? direct : context.getOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER);
		return killer instanceof ServerPlayer player && omen.settings.get(this.mobs, player.getUUID()) ? player : null;
	}

	private @Nullable ServerPlayer miner(OmenServer omen, Holder<LootTable> table, LootContext context, BlockState state) {
		Mined now = this.mined;
		Vec3 origin = context.getOptionalParameter(LootContextParams.ORIGIN);

		if (now == null || origin == null || !PlacedOres.isOre(state) || !BlockPos.containing(origin).equals(now.pos)
			|| context.getOptionalParameter(LootContextParams.THIS_ENTITY) != now.player || !isFrom(table, state.getBlock().getLootTable().orElse(null))) {
			return null;
		}

		this.mined = null;
		return omen.settings.get(this.ores, now.player.getUUID()) ? now.player : null;
	}

	/** Loot tables can use others inside, which come through here on their own first. */
	private static boolean isFrom(Holder<LootTable> table, @Nullable ResourceKey<LootTable> wanted) {
		return wanted != null && table.is(wanted);
	}

	@Override
	protected void forget(UUID player) {
		this.mined = null;
	}
}
