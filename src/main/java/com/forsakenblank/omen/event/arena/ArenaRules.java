package com.forsakenblank.omen.event.arena;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

/** Protects the blocks of arenas where building is not allowed, and lets admins choose corners by clicking. Also see the mixins. */
public final class ArenaRules {
	/** Holding the button down sends many clicks. */
	private static final int CLICK_TICKS = 6;
	private static final Map<UUID, Long> CLICKED = new HashMap<>();

	private ArenaRules() {
	}

	/** Call this while the game starts, before everything else that a click does. */
	public static void register() {
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (!(player instanceof ServerPlayer admin) || !isSelecting(admin)) {
				return InteractionResult.PASS;
			}

			select(admin, pos, false);
			return InteractionResult.FAIL;
		});
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!(player instanceof ServerPlayer admin) || !isSelecting(admin)) {
				return InteractionResult.PASS;
			}

			if (hand == InteractionHand.MAIN_HAND) {
				select(admin, hit.getBlockPos(), true);
			}

			admin.containerMenu.sendAllDataToRemote();
			return InteractionResult.FAIL;
		});
		UseItemCallback.EVENT.register((player, world, hand) -> {
			if (!(player instanceof ServerPlayer admin) || !isSelecting(admin)) {
				return InteractionResult.PASS;
			}

			admin.containerMenu.sendAllDataToRemote();
			return InteractionResult.FAIL;
		});
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, block) -> !Arenas.refusesBuilding(player, pos));
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || !(entity instanceof ItemFrame || entity instanceof ArmorStand) || !Arenas.refusesBuilding(player, entity.blockPosition())) {
				return InteractionResult.PASS;
			}

			player.containerMenu.sendAllDataToRemote();
			return InteractionResult.FAIL;
		});
	}

	static void left(UUID player) {
		CLICKED.remove(player);
	}

	private static boolean isSelecting(ServerPlayer player) {
		OmenServer omen = OmenServer.get();
		return omen != null && omen.arenas.isSelecting(player) && !omen.freeze.isFrozen(player.getUUID());
	}

	private static void select(ServerPlayer player, BlockPos pos, boolean second) {
		OmenServer omen = OmenServer.get();
		long now = omen.scheduler.now();
		Long last = CLICKED.put(player.getUUID(), now);

		// The clock starts over with every world.
		if (last != null && now >= last && now - last < CLICK_TICKS) {
			return;
		}

		try {
			omen.arenas.select(player, pos, second);
		} catch (RefusedException e) {
			player.displayClientMessage(Text.bad(e.reason()), true);
		}
	}

	/** Using an item on a block, such as flint and steel, bone meal or an armour stand. Blocks are asked when they are really placed. */
	public static boolean refusesUse(UseOnContext context, Item item) {
		if (!(context.getPlayer() instanceof ServerPlayer player) || item instanceof BlockItem || item instanceof FireworkRocketItem || item instanceof MapItem || item instanceof CompassItem) {
			return false;
		}

		BlockPos pos = context.getClickedPos();

		if (!Arenas.refusesBuilding(player, pos) && !Arenas.refusesBuilding(player, pos.relative(context.getClickedFace()))) {
			return false;
		}

		player.containerMenu.sendAllDataToRemote();
		return true;
	}

	/** Paintings, item frames and armour stands are a part of what was built. */
	public static boolean refusesDamage(Entity entity, DamageSource source) {
		OmenServer omen = entity instanceof BlockAttachedEntity || entity instanceof ArmorStand ? OmenServer.ifOnThread() : null;
		return omen != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && omen.arenas.isProtected(entity.level(), entity.blockPosition())
			&& omen.arenas.isBound(source.getEntity());
	}

	/** Leaves out the blocks that an explosion must not break. */
	public static List<BlockPos> spare(Level level, List<BlockPos> blocks, @Nullable Entity cause) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null || omen.arenas.all().isEmpty() || !omen.arenas.isBound(cause)) {
			return blocks;
		}

		List<BlockPos> kept = new ArrayList<>(blocks);
		kept.removeIf(pos -> omen.arenas.isProtected(level, pos));
		return kept.size() == blocks.size() ? blocks : kept;
	}
}
