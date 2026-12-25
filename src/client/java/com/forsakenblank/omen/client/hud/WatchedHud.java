package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.state.SpectateView;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.SpectatePayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The hearts, hunger, armour and hotbar of the player who is watched, in the same places and with the same pictures as
 * one's own. Their abilities are in {@link IconPanel}.
 */
final class WatchedHud {
	private static final int HALF = 91;
	private static final int SLOT = 20;
	private static final int ICON = 9;
	private static final int ICON_STEP = 8;
	private static final int PER_ROW = 10;
	private static final int BARS_UP = 39;
	private static final int ROW = 10;
	/** Over the messages that Minecraft shows above the hotbar. */
	private static final int TITLE_UP = 80;
	/** Rows of hearts are pushed together when there are many. */
	private static final int LEAST_ROW = 3;
	private static final int MOST_HEARTS = 100;

	private static final Identifier HOTBAR = hud("hotbar");
	private static final Identifier SELECTION = hud("hotbar_selection");
	private static final Identifier OFFHAND_LEFT = hud("hotbar_offhand_left");
	private static final Identifier OFFHAND_RIGHT = hud("hotbar_offhand_right");
	private static final Identifier CONTAINER = hud("heart/container");
	private static final Identifier GOLDEN_FULL = hud("heart/absorbing_full");
	private static final Identifier GOLDEN_HALF = hud("heart/absorbing_half");
	private static final Identifier ARMOUR_EMPTY = hud("armor_empty");
	private static final Identifier ARMOUR_HALF = hud("armor_half");
	private static final Identifier ARMOUR_FULL = hud("armor_full");

	private WatchedHud() {
	}

	private static Identifier hud(String name) {
		return Identifier.withDefaultNamespace("hud/" + name);
	}

	static void draw(GuiGraphics graphics) {
		SpectatePayload.Watched watched = SpectateView.watched();

		if (watched == null) {
			return;
		}

		int middle = graphics.guiWidth() / 2;

		if (watched.note().isPresent()) {
			Draw.centredText(graphics, watched.note().get(), middle, graphics.guiHeight() - BARS_UP, graphics.guiWidth(), Theme.text());
			return;
		}

		SpectatePayload.Stats stats = watched.stats();

		// Minecraft's own menu for spectators uses the same place.
		if (!Minecraft.getInstance().gui.getSpectatorGui().isMenuActive()) {
			hotbar(graphics, stats.hotbar(), middle);
		}

		int top = hearts(graphics, stats.health(), middle - HALF);

		if (stats.armour() > 0) {
			top -= ROW;
			armour(graphics, stats.armour(), middle - HALF, top);
		}

		food(graphics, stats.food(), middle + HALF);
		int titleY = Math.min(top - Draw.LINE_HEIGHT - 2, graphics.guiHeight() - TITLE_UP);
		Draw.centredText(graphics, title(watched), middle, titleY, graphics.guiWidth(), Theme.text());
	}

	private static Component title(SpectatePayload.Watched watched) {
		MutableComponent text = Component.literal(watched.name());
		int lives = watched.stats().lives();

		if (lives != SpectatePayload.NO_LIVES) {
			text.append(Text.muted(Component.literal("  ").append(Text.tr("ui.player.lives", "Lives left: %s", lives))));
		}

		return text;
	}

	private static void sprite(GuiGraphics graphics, Identifier sprite, int x, int y, int width, int height) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
	}

	private static void icon(GuiGraphics graphics, Identifier sprite, int x, int y) {
		sprite(graphics, sprite, x, y, ICON, ICON);
	}

	private static void hotbar(GuiGraphics graphics, SpectatePayload.Hotbar hotbar, int middle) {
		int bottom = graphics.guiHeight();
		sprite(graphics, HOTBAR, middle - HALF, bottom - 22, 182, 22);
		sprite(graphics, SELECTION, middle - HALF - 1 + hotbar.selected() * SLOT, bottom - 23, 24, 23);

		for (int slot = 0; slot < hotbar.items().size(); slot++) {
			item(graphics, hotbar.items().get(slot), middle - HALF + 3 + slot * SLOT, bottom - 19);
		}

		if (hotbar.offhand().isEmpty()) {
			return;
		}

		if (hotbar.rightHanded()) {
			sprite(graphics, OFFHAND_LEFT, middle - HALF - 29, bottom - 23, 29, 24);
			item(graphics, hotbar.offhand(), middle - HALF - 26, bottom - 19);
		} else {
			sprite(graphics, OFFHAND_RIGHT, middle + HALF, bottom - 23, 29, 24);
			item(graphics, hotbar.offhand(), middle + HALF + 10, bottom - 19);
		}
	}

	private static void item(GuiGraphics graphics, ItemStack item, int x, int y) {
		if (!item.isEmpty()) {
			graphics.renderItem(item, x, y);
			graphics.renderItemDecorations(Draw.font(), item, x, y);
		}
	}

	/** Gives where the highest row is. */
	private static int hearts(GuiGraphics graphics, SpectatePayload.Health health, int x) {
		int now = Mth.ceil(health.now());
		int golden = Mth.ceil(health.golden());
		int red = Math.min(MOST_HEARTS, Mth.positiveCeilDiv(Mth.ceil(Math.max(health.most(), health.now())), 2));
		int all = Math.min(MOST_HEARTS, red + Mth.positiveCeilDiv(golden, 2));
		int rows = Math.max(1, Mth.positiveCeilDiv(all, PER_ROW));
		int step = Math.max(ROW - (rows - 2), LEAST_ROW);
		int bottom = graphics.guiHeight() - BARS_UP;
		String look = switch (health.look()) {
			case NORMAL -> "";
			case POISONED -> "poisoned_";
			case WITHERED -> "withered_";
			case FROZEN -> "frozen_";
		};

		// From the last to the first, so that lower rows lie over higher ones.
		for (int heart = all - 1; heart >= 0; heart--) {
			int heartX = x + heart % PER_ROW * ICON_STEP;
			int heartY = bottom - heart / PER_ROW * step;
			icon(graphics, CONTAINER, heartX, heartY);

			if (heart >= red) {
				half(graphics, golden - (heart - red) * 2, GOLDEN_FULL, GOLDEN_HALF, heartX, heartY);
			} else {
				half(graphics, now - heart * 2, hud("heart/" + look + "full"), hud("heart/" + look + "half"), heartX, heartY);
			}
		}

		return bottom - (rows - 1) * step;
	}

	/** @param left how many halves there are from here on */
	private static void half(GuiGraphics graphics, int left, Identifier full, Identifier half, int x, int y) {
		if (left > 0) {
			icon(graphics, left == 1 ? half : full, x, y);
		}
	}

	private static void armour(GuiGraphics graphics, int armour, int x, int y) {
		for (int i = 0; i < PER_ROW; i++) {
			int left = armour - i * 2;
			icon(graphics, left <= 0 ? ARMOUR_EMPTY : left == 1 ? ARMOUR_HALF : ARMOUR_FULL, x + i * ICON_STEP, y);
		}
	}

	/** Goes from the right to the left. */
	private static void food(GuiGraphics graphics, SpectatePayload.Food food, int right) {
		String look = food.sick() ? "_hunger" : "";
		int y = graphics.guiHeight() - BARS_UP;

		for (int i = 0; i < PER_ROW; i++) {
			int x = right - i * ICON_STEP - ICON;
			icon(graphics, hud("food_empty" + look), x, y);
			half(graphics, food.level() - i * 2, hud("food_full" + look), hud("food_half" + look), x, y);
		}
	}
}
