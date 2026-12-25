package com.forsakenblank.omen.event.snapshot;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.event.arena.Arenas;
import com.forsakenblank.omen.storage.ItemSlots;

import java.util.List;

import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The part of a player that a snapshot keeps: inventory, health, hunger, experience, effects and place. */
final class PlayerCopy {
	private static final String ITEMS = "Items";
	private static final String REST = "Rest";
	private static final String SLOT = "Slot";
	private static final String HEALTH = "Health";
	private static final String LEVEL = "Level";
	private static final String PROGRESS = "Progress";
	private static final String TOTAL = "Total";
	private static final String EFFECTS = "Effects";
	private static final String WORLD = "World";
	private static final String PLACE = "Place";
	private static final String YAW = "Yaw";
	private static final String PITCH = "Pitch";

	private PlayerCopy() {
	}

	private static DynamicOps<Tag> ops(OmenServer omen) {
		return omen.server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
	}

	/** Changes nothing about the player. Nothing may lie on their cursor or in a crafting grid. */
	static CompoundTag take(OmenServer omen, ServerPlayer player) {
		Inventory inventory = player.getInventory();
		SimpleContainer items = new SimpleContainer(inventory.getContainerSize());

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			items.items.set(slot, inventory.getItem(slot).copy());
		}

		CompoundTag copy = new CompoundTag();
		copy.put(ITEMS, ItemSlots.write(items, items.getContainerSize(), List.of(), ops(omen)).copy());

		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(player.problemPath(), Omen.LOGGER)) {
			TagValueOutput rest = TagValueOutput.createWithContext(problems, omen.server.registryAccess());
			rest.putInt(SLOT, inventory.getSelectedSlot());
			rest.putFloat(HEALTH, player.getHealth());
			rest.putInt(LEVEL, player.experienceLevel);
			rest.putFloat(PROGRESS, player.experienceProgress);
			rest.putInt(TOTAL, player.totalExperience);
			player.getFoodData().addAdditionalSaveData(rest);
			ValueOutput.TypedOutputList<MobEffectInstance> effects = rest.list(EFFECTS, MobEffectInstance.CODEC);
			player.getActiveEffects().forEach(effects::add);
			rest.store(WORLD, Level.RESOURCE_KEY_CODEC, player.level().dimension());
			rest.store(PLACE, Vec3.CODEC, player.position());
			rest.putFloat(YAW, player.getYRot());
			rest.putFloat(PITCH, player.getXRot());
			copy.put(REST, rest.buildResult().copy());
		}

		return copy;
	}

	/** Reads the items first, so that a copy that is no good changes nothing. Gives how many items could not be read. */
	static int put(OmenServer omen, ServerPlayer player, CompoundTag copy) {
		Inventory inventory = player.getInventory();
		SimpleContainer items = new SimpleContainer(inventory.getContainerSize());
		int unreadable = ItemSlots.read(copy.getListOrEmpty(ITEMS), items, ops(omen), true).size();

		// What is in other slots at the same time goes back to the inventory first, and is then replaced too.
		player.closeContainer();
		player.stopRiding();
		inventory.clearContent();

		for (int slot = 0; slot < items.getContainerSize(); slot++) {
			ItemStack stack = items.getItem(slot);

			if (!stack.isEmpty()) {
				inventory.setItem(slot, stack);
			}
		}

		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(player.problemPath(), Omen.LOGGER)) {
			ValueInput rest = TagValueInput.create(problems, omen.server.registryAccess(), copy.getCompoundOrEmpty(REST));
			inventory.setSelectedSlot(Math.clamp(rest.getIntOr(SLOT, 0), 0, Inventory.SELECTION_SIZE - 1));
			player.connection.send(new ClientboundSetHeldSlotPacket(inventory.getSelectedSlot()));

			// Before the health, because effects can change how much of it there is.
			player.removeAllEffects();
			rest.listOrEmpty(EFFECTS, MobEffectInstance.CODEC).forEach(player::addEffect);
			player.setHealth(Math.clamp(rest.getFloatOr(HEALTH, player.getMaxHealth()), 1, player.getMaxHealth()));
			player.getFoodData().readAdditionalSaveData(rest);
			player.experienceProgress = rest.getFloatOr(PROGRESS, 0);
			player.totalExperience = rest.getIntOr(TOTAL, 0);
			// The player's own game only hears about it when the level changes.
			player.experienceLevel = -1;
			player.setExperienceLevels(rest.getIntOr(LEVEL, 0));
			player.clearFire();
			player.setAirSupply(player.getMaxAirSupply());
			player.setTicksFrozen(0);

			ServerLevel level = rest.read(WORLD, Level.RESOURCE_KEY_CODEC).map(omen.server::getLevel).orElse(null);
			Vec3 place = rest.read(PLACE, Vec3.CODEC).orElse(null);

			if (level != null && place != null) {
				Arenas.letPass(player);
				omen.movement.teleport(player, level, place, rest.getFloatOr(YAW, 0), rest.getFloatOr(PITCH, 0));
			}
		}

		player.inventoryMenu.broadcastFullState();
		// A ghost stays a ghost.
		omen.lives.apply(player);
		return unreadable;
	}
}
