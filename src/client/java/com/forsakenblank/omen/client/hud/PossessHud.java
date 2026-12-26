package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.movement.MobSteering;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.possess.power.PowerKind;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/** The health of the mob that the player is inside of, the time that is left, and what the buttons do. In the place of the hotbar. */
final class PossessHud {
	private static final int WIDTH = 182;
	private static final int BAR = 11;
	private static final int THIN = 2;
	private static final int BOTTOM = 4;
	private static final int GAP = 3;
	/** The same as on the server. */
	private static final int SNEAK_TICKS = 20;
	/** From here on the time is red. */
	private static final long SOON = 5000;

	private PossessHud() {
	}

	static void draw(GuiGraphics graphics) {
		Mob mob = MobSteering.mob();

		if (mob == null) {
			return;
		}

		int middle = graphics.guiWidth() / 2;
		int left = middle - WIDTH / 2;
		int y = graphics.guiHeight() - BOTTOM - Draw.TEXT_HEIGHT;
		float sneaked = MobSteering.sneaked(SNEAK_TICKS);
		Draw.centredText(graphics, Text.tr("possess.hud.leave", "Hold sneak to get out"), middle, y, graphics.guiWidth(), sneaked > 0 ? Theme.accent() : Theme.textMuted());
		y -= GAP + THIN;
		line(graphics, left, y, sneaked, Theme.accent());
		PowerKind power = PowerKind.of(mob);

		if (power != null) {
			y -= Draw.LINE_HEIGHT;
			float wait = MobSteering.powerWait();
			Draw.centredText(graphics, Text.tr("possess.hud.power", "Right click: %s", power.displayName()), middle, y, graphics.guiWidth(), wait > 0 ? Theme.textDisabled() : Theme.text());
			y -= GAP;
			line(graphics, left, y, wait, Theme.textMuted());
		}

		if (PowerKind.canHit(mob) && (power == null || !power.isAttack())) {
			y -= Draw.LINE_HEIGHT;
			Draw.centredText(graphics, Text.tr("possess.hud.attack", "Left click: attack"), middle, y, graphics.guiWidth(), MobSteering.canAttack() ? Theme.text() : Theme.textDisabled());
		}

		y -= GAP + BAR;
		health(graphics, mob, new Area(left, y, WIDTH, BAR));
		y -= Draw.LINE_HEIGHT;
		Draw.text(graphics, mob.getType().getDescription(), left, y, WIDTH, Theme.text());
		long time = ClientState.ownStatus(Features.POSSESS).timeLeft();

		if (time >= 0) {
			Draw.rightText(graphics, Component.literal(Times.brief(time)), left + WIDTH, y, WIDTH, time < SOON ? Theme.bad() : Theme.text());
		}
	}

	/** Nothing at all for 0. */
	private static void line(GuiGraphics graphics, int x, int y, float part, int colour) {
		if (part > 0) {
			int width = Mth.ceil(WIDTH * part);
			graphics.fill(x + (WIDTH - width) / 2, y, x + (WIDTH + width) / 2, y + THIN, colour);
		}
	}

	private static void health(GuiGraphics graphics, Mob mob, Area area) {
		float most = Math.max(1, mob.getMaxHealth());
		float part = Mth.clamp(mob.getHealth() / most, 0, 1);
		Draw.box(graphics, area, Theme.hud(), Theme.line());
		graphics.fill(area.x() + 1, area.y() + 1, area.x() + 1 + Math.round((area.width() - 2) * part), area.bottom() - 1, part > 0.35F ? Theme.good() : Theme.bad());
		Component text = Component.literal(Mth.ceil(mob.getHealth()) + " / " + Mth.ceil(most));
		Draw.centredText(graphics, text, area.x() + area.width() / 2, area.y() + 2, area.width(), Theme.text());
	}
}
