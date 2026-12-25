package com.forsakenblank.omen.client.ui;

/** A rectangle on the screen. */
public record Area(int x, int y, int width, int height) {
	public static final Area NOTHING = new Area(0, 0, 0, 0);

	public int right() {
		return this.x + this.width;
	}

	public int bottom() {
		return this.y + this.height;
	}

	public boolean contains(double pointX, double pointY) {
		return pointX >= this.x && pointY >= this.y && pointX < this.right() && pointY < this.bottom();
	}

	public boolean overlaps(Area other) {
		return this.x < other.right() && other.x < this.right() && this.y < other.bottom() && other.y < this.bottom();
	}

	/** Takes this much off every side. */
	public Area inset(int amount) {
		return new Area(this.x + amount, this.y + amount, Math.max(0, this.width - 2 * amount), Math.max(0, this.height - 2 * amount));
	}

	public Area cutTop(int amount) {
		return new Area(this.x, this.y + amount, this.width, Math.max(0, this.height - amount));
	}

	public Area cutBottom(int amount) {
		return new Area(this.x, this.y, this.width, Math.max(0, this.height - amount));
	}

	public Area cutLeft(int amount) {
		return new Area(this.x + amount, this.y, Math.max(0, this.width - amount), this.height);
	}

	public Area cutRight(int amount) {
		return new Area(this.x, this.y, Math.max(0, this.width - amount), this.height);
	}

	public Area withHeight(int height) {
		return new Area(this.x, this.y, this.width, height);
	}

	/** An area in the middle of a screen, never larger than the screen. */
	public static Area centred(int screenWidth, int screenHeight, int width, int height, int margin) {
		int fittingWidth = Math.min(width, screenWidth - 2 * margin);
		int fittingHeight = Math.min(height, screenHeight - 2 * margin);
		return new Area((screenWidth - fittingWidth) / 2, (screenHeight - fittingHeight) / 2, fittingWidth, fittingHeight);
	}
}
