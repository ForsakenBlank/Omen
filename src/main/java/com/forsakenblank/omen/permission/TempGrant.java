package com.forsakenblank.omen.permission;

import com.google.gson.JsonObject;

/**
 * A role or a feature that someone has for a set time. While it runs, {@code endsAt} is the moment it ends on the clock of
 * the computer. While it is paused, {@code endsAt} is 0 and {@code left} says how long is still to go.
 */
public final class TempGrant {
	public enum Kind {
		ROLE("role"),
		FEATURE("feature");

		private final String id;

		Kind(String id) {
			this.id = id;
		}

		public String id() {
			return this.id;
		}
	}

	private final Kind kind;
	/** The ID of the role or feature. */
	private final String target;
	/** The levels of a feature. Not used for roles. */
	private final int levels;
	private final boolean edit;
	private long endsAt;
	private long left;

	TempGrant(Kind kind, String target, int levels, boolean edit, long endsAt, long left) {
		this.kind = kind;
		this.target = target;
		this.levels = levels;
		this.edit = edit;
		this.endsAt = endsAt;
		this.left = left;
	}

	public Kind kind() {
		return this.kind;
	}

	public String target() {
		return this.target;
	}

	public int levels() {
		return this.levels;
	}

	public boolean edit() {
		return this.edit;
	}

	public boolean isPaused() {
		return this.endsAt == 0;
	}

	/** Milliseconds still to go, or 0 when it is over. */
	public long left(long now) {
		return Math.max(0, this.isPaused() ? this.left : this.endsAt - now);
	}

	public boolean isActive(long now) {
		return this.left(now) > 0;
	}

	boolean pause(long now) {
		if (this.isPaused()) {
			return false;
		}

		this.left = this.left(now);
		this.endsAt = 0;
		return true;
	}

	boolean resume(long now) {
		if (!this.isPaused()) {
			return false;
		}

		this.endsAt = now + this.left;
		this.left = 0;
		return true;
	}

	/** If this is about the same role or the same levels of a feature, so that a new one replaces it. */
	boolean isSame(Kind kind, String target, int levels) {
		return this.kind == kind && this.target.equals(target) && (kind == Kind.ROLE || this.levels == levels);
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("kind", this.kind.id);
		json.addProperty("target", this.target);
		json.add("levels", Levels.write(this.levels));
		json.addProperty("edit", this.edit);
		json.addProperty("endsAt", this.endsAt);
		json.addProperty("left", this.left);
		return json;
	}

	public static TempGrant read(JsonObject json) {
		Kind kind = json.get("kind").getAsString().equals(Kind.ROLE.id) ? Kind.ROLE : Kind.FEATURE;
		return new TempGrant(kind, json.get("target").getAsString(), Levels.read(json.get("levels")), json.get("edit").getAsBoolean(),
			json.get("endsAt").getAsLong(), json.get("left").getAsLong());
	}
}
