package com.forsakenblank.omen.client.ui;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

/** A small picture of 16 by 16. */
@FunctionalInterface
public interface Picture {
	void draw(GuiGraphics graphics, int x, int y);

	static Picture of(Item item) {
		return (graphics, x, y) -> Draw.icon(graphics, item, x, y);
	}

	/** With everything that shows on the item, such as a trim. */
	static Picture of(ItemStack stack) {
		return (graphics, x, y) -> graphics.renderFakeItem(stack, x, y);
	}

	static Picture of(MobEffect effect) {
		return (graphics, x, y) -> graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
			Gui.getMobEffectSprite(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect)), x, y, Draw.ICON_SIZE, Draw.ICON_SIZE);
	}

	/** Its spawn egg, or a name tag when it has none. */
	static Picture of(EntityType<?> entity) {
		SpawnEggItem egg = SpawnEggItem.byId(entity);
		return of(egg != null ? egg : entity == EntityType.PLAYER ? Items.PLAYER_HEAD : Items.NAME_TAG);
	}

	/** The face of a player who is online, or else a plain head. */
	static Picture ofPlayer(UUID player) {
		return (graphics, x, y) -> {
			ClientPacketListener connection = Minecraft.getInstance().getConnection();
			PlayerInfo info = connection == null ? null : connection.getPlayerInfo(player);

			if (info == null) {
				Draw.icon(graphics, Items.PLAYER_HEAD, x, y);
			} else {
				PlayerFaceRenderer.draw(graphics, info.getSkin(), x, y, Draw.ICON_SIZE);
			}
		};
	}
}
