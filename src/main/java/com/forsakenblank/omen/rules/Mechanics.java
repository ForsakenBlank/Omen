package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.mixin.identity.LivingEntityAccessor;
import com.forsakenblank.omen.setting.Setting;

import java.util.List;

import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;

/** RUL-04: parts of Minecraft that are switched off. What cannot be done with an event is in the mixins. */
public final class Mechanics {
	/** How long a player's own game does not try again, in ticks. It cannot know that the server says no. */
	private static final int PAUSE = 40;

	private Mechanics() {
	}

	/** Call this while the game starts. */
	public static void register() {
		UseItemCallback.EVENT.register(Mechanics::use);
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer attacker && isOff(RuleSettings.MACE_HITS) && player.getItemInHand(hand).is(Items.MACE)) {
				tell(attacker, RuleSettings.MACE_HITS.name());
				return InteractionResult.FAIL;
			}

			return InteractionResult.PASS;
		});
		EntityElytraEvents.ALLOW.register(entity -> {
			if (entity instanceof ServerPlayer player && isOff(RuleSettings.ELYTRA)) {
				tell(player, RuleSettings.ELYTRA.name());
				return false;
			}

			return true;
		});
	}

	/** On the player's own game this is always false, because only the server decides. */
	public static boolean isOff(Setting<Boolean> mechanic) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen != null && !omen.settings.get(mechanic);
	}

	public static boolean isOff(PotionContents contents) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null || contents.potion().isEmpty()) {
			return false;
		}

		List<Potion> off = omen.settings.get(RuleSettings.POTIONS_OFF);
		return !off.isEmpty() && off.contains(contents.potion().get().value());
	}

	private static InteractionResult use(Player user, Level level, InteractionHand hand) {
		if (!(user instanceof ServerPlayer player)) {
			return InteractionResult.PASS;
		}

		ItemStack stack = player.getItemInHand(hand);

		if (stack.is(Items.ENDER_PEARL) && isOff(RuleSettings.PEARLS)) {
			player.getCooldowns().addCooldown(stack, PAUSE);
			return refuse(player, RuleSettings.PEARLS.name());
		}

		if (stack.has(DataComponents.BLOCKS_ATTACKS) && isOff(RuleSettings.SHIELDS)) {
			player.getCooldowns().addCooldown(stack, PAUSE);
			return refuse(player, RuleSettings.SHIELDS.name());
		}

		PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);

		// Arrows are not used by themselves.
		if (potion != null && !stack.is(Items.TIPPED_ARROW) && isOff(potion)) {
			return refuse(player, stack.getHoverName());
		}

		return InteractionResult.PASS;
	}

	/** The player's own game did it already, so it is told what is really going on. */
	private static InteractionResult refuse(ServerPlayer player, Component what) {
		tell(player, what);
		undo(player);
		return InteractionResult.FAIL;
	}

	public static void undo(ServerPlayer player) {
		// Stops drinking or blocking on their own game.
		player.connection.send(new ClientboundSetEntityDataPacket(player.getId(),
			List.of(SynchedEntityData.DataValue.create(LivingEntityAccessor.omen$flags(), player.getEntityData().get(LivingEntityAccessor.omen$flags())))));
		player.containerMenu.sendAllDataToRemote();
	}

	public static void tell(ServerPlayer player, Component what) {
		player.displayClientMessage(Text.bad(Text.tr("mechanic.off", "%s: this is switched off here.", what)), true);
	}
}
