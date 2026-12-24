package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.mixin.identity.LivingEntityAccessor;
import com.forsakenblank.omen.mixin.identity.MobInvoker;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.mojang.datafixers.util.Pair;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** The looks of a mob, for a player who is disguised as one. The mob they come from is never in the world. */
public final class MobShape {
	private final Mob mob;
	private final List<SynchedEntityData.DataValue<?>> data = new ArrayList<>();
	private final List<Pair<EquipmentSlot, ItemStack>> equipment = new ArrayList<>();

	private MobShape(Mob mob) {
		this.mob = mob;

		// Everything up to here is the same for players and mobs, and comes from the player.
		for (SynchedEntityData.DataValue<?> value : Objects.requireNonNullElse(mob.getEntityData().getNonDefaultValues(), List.<SynchedEntityData.DataValue<?>>of())) {
			if (value.id() > sharedData()) {
				this.data.add(value);
			}
		}

		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			ItemStack stack = mob.getItemBySlot(slot);

			if (!stack.isEmpty()) {
				this.equipment.add(Pair.of(slot, stack.copy()));
			}
		}
	}

	/** Gives null when this is no mob, or one that is switched off in this world. */
	public static @Nullable MobShape create(ServerPlayer player, EntityType<?> type) {
		ServerLevel level = player.level();

		if (!(type.create(level, EntitySpawnReason.COMMAND) instanceof Mob mob)) {
			return null;
		}

		mob.setPos(player.position());
		// The things it usually has, such as the bow of a skeleton.
		((MobInvoker) mob).omen$populateDefaultEquipmentSlots(level.getRandom(), level.getCurrentDifficultyAt(player.blockPosition()));
		return new MobShape(mob);
	}

	/** The last number of the entity data that players and mobs share. */
	static int sharedData() {
		return LivingEntityAccessor.omen$sleepingPos().id();
	}

	UUID id() {
		return this.mob.getUUID();
	}

	public EntityType<?> type() {
		return this.mob.getType();
	}

	/** How it is called in chat, the same as a real one. */
	Component displayName() {
		return this.mob.getDisplayName();
	}

	List<SynchedEntityData.DataValue<?>> data() {
		return this.data;
	}

	List<Pair<EquipmentSlot, ItemStack>> equipment() {
		return this.equipment;
	}

	@SuppressWarnings("unchecked")
	boolean hasAttribute(Holder<Attribute> attribute) {
		return DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) this.type()).hasAttribute(attribute);
	}

	public @Nullable SoundEvent hurtSound(DamageSource source) {
		return ((LivingEntityAccessor) this.mob).omen$getHurtSound(source);
	}

	public @Nullable SoundEvent deathSound() {
		return ((LivingEntityAccessor) this.mob).omen$getDeathSound();
	}
}
