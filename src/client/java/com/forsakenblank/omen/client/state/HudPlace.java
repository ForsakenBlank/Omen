package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.client.ui.Area;

import com.google.gson.JsonObject;

import net.minecraft.util.Mth;

/**
 * Where a {@link HudPart} is and how large. The place is kept as a part of the room that is left next to it: 0 is the left
 * or top side of the screen, 1 the right or bottom side. So it stays in view, and in the same place, with every window
 * size and GUI scale, and something at a side grows away from that side.
 */
public final class HudPlace {
	/** In percent. */
	public static final int MIN_SCALE = 50;
	public static final int MAX_SCALE = 300;
	private static final int NORMAL_SCALE = 100;
	private static final int MARGIN = 2;

	private final HudPart part;
	private double x;
	private double y;
	private int scale;
	public boolean shown;

	HudPlace(HudPart part) {
		this.part = part;
		this.reset();
		this.shown = part.shown;
	}

	/** Goes back to its first place and size. If it is shown stays the same. */
	public void reset() {
		this.x = this.part.x;
		this.y = this.part.y;
		this.scale = NORMAL_SCALE;
	}

	public double x() {
		return this.x;
	}

	public double y() {
		return this.y;
	}

	public int scale() {
		return this.scale;
	}

	public void setScale(int scale) {
		this.scale = Mth.clamp(scale, MIN_SCALE, MAX_SCALE);
	}

	/** As a number to multiply with. */
	public float factor() {
		return this.scale / 100F;
	}

	/** Where it is on the screen, for something of this size before scaling. */
	public Area area(int width, int height, int screenWidth, int screenHeight) {
		return this.placeUnscaled(Mth.ceil(width * this.factor()), Mth.ceil(height * this.factor()), screenWidth, screenHeight);
	}

	/** Where something of this size would be, without making it larger or smaller. */
	public Area placeUnscaled(int width, int height, int screenWidth, int screenHeight) {
		return new Area(place(this.x, width, screenWidth), place(this.y, height, screenHeight), width, height);
	}

	/** Puts it with its left and top side here, or as close as it fits. The size is the one after scaling. */
	public void moveTo(double left, double top, Area size, int screenWidth, int screenHeight) {
		this.x = part(left, size.width(), screenWidth, this.x);
		this.y = part(top, size.height(), screenHeight, this.y);
	}

	private static int room(int size, int screen) {
		return Math.max(0, screen - 2 * MARGIN - size);
	}

	private static int place(double part, int size, int screen) {
		return MARGIN + (int) Math.round(part * room(size, screen));
	}

	private static double part(double place, int size, int screen, double before) {
		int room = room(size, screen);
		return room == 0 ? before : Mth.clamp((place - MARGIN) / room, 0, 1);
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("x", this.x);
		json.addProperty("y", this.y);
		json.addProperty("scale", this.scale);
		json.addProperty("shown", this.shown);
		return json;
	}

	/** What is not in there stays as it is. */
	void read(JsonObject json) {
		if (json.has("x") && json.has("y")) {
			this.x = Mth.clamp(json.get("x").getAsDouble(), 0, 1);
			this.y = Mth.clamp(json.get("y").getAsDouble(), 0, 1);
		}

		if (json.has("scale")) {
			this.setScale(json.get("scale").getAsInt());
		}

		if (json.has("shown")) {
			this.shown = json.get("shown").getAsBoolean();
		}
	}
}
