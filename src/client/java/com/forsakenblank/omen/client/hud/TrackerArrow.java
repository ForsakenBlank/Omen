package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.net.TrackerPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** The arrow of Tracker, over the middle of the hotbar. */
public final class TrackerArrow {
	/** Over the hearts and the text that Minecraft shows above them. */
	private static final int ARROW_UP = 106;
	private static final int TEXT_UP = 92;
	private static final int HEAD = 7;
	private static final int TAIL = 6;
	private static final int TAIL_HALF = 1;
	/** How much of the way to the right direction it turns every tick. */
	private static final float TURN = 0.35F;

	private static TrackerPayload tracked = TrackerPayload.NOTHING;
	private static float yaw;
	private static float lastYaw;

	private TrackerArrow() {
	}

	public static void received(TrackerPayload payload) {
		boolean turns = tracked.state() == TrackerPayload.State.POINTING;
		tracked = payload;

		if (!turns) {
			yaw = payload.yaw();
			lastYaw = yaw;
		}
	}

	public static void clear() {
		tracked = TrackerPayload.NOTHING;
	}

	public static void tick() {
		lastYaw = yaw;

		if (tracked.state() == TrackerPayload.State.POINTING) {
			yaw = Mth.rotLerp(TURN, yaw, tracked.yaw());
		}
	}

	static void draw(GuiGraphics graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();

		if (tracked.state() == TrackerPayload.State.OFF || minecraft.player == null) {
			return;
		}

		int x = graphics.guiWidth() / 2;
		int height = graphics.guiHeight();
		Draw.centredText(graphics, tracked.text(), x, height - TEXT_UP, graphics.guiWidth(), Theme.text());

		if (tracked.state() != TrackerPayload.State.POINTING) {
			return;
		}

		float part = delta.getGameTimeDeltaPartialTick(false);
		float turn = Mth.rotLerp(part, lastYaw, yaw) - minecraft.player.getViewYRot(part);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + 0.5F, height - ARROW_UP);
		graphics.pose().rotate(turn * Mth.DEG_TO_RAD);
		arrow(graphics, 1, Theme.window());
		arrow(graphics, 0, Theme.accent());
		graphics.pose().popMatrix();
	}

	/** Points up. {@code grow} makes it bigger on every side, for the edge around it. */
	private static void arrow(GuiGraphics graphics, int grow, int colour) {
		for (int row = -grow; row < HEAD; row++) {
			int half = Math.max(0, row) + grow;
			graphics.fill(-half, row - HEAD, half + 1, row - HEAD + 1, colour);
		}

		graphics.fill(-TAIL_HALF - grow, 0, TAIL_HALF + grow + 1, TAIL + grow, colour);
	}
}
