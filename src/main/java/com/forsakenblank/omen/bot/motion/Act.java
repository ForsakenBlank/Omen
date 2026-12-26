package com.forsakenblank.omen.bot.motion;

import com.forsakenblank.omen.bot.motion.Axis.Spot;

import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** Something that happens at one moment of a move, apart from moving and looking. */
public sealed interface Act {
	/** The tick of the move that it belongs to. */
	int at();

	/** The same at another moment, and seen from another direction. */
	Act moved(int at, double angle);

	/** Jumps from the ground. */
	record Jump(int at) implements Act {
		@Override
		public Act moved(int at, double angle) {
			return new Jump(at);
		}
	}

	/** Takes something in its hand. */
	record Hold(int at, Need item) implements Act {
		@Override
		public Act moved(int at, double angle) {
			return new Hold(at, this.item);
		}
	}

	/**
	 * Hits the target.
	 *
	 * @param stabs   with the attack of a spear
	 * @param sprints if it pushes the target further away
	 * @param charge  how far its weapon was ready, from 0 to 1
	 * @param fall    how deep it fell before that. More than 0 is a critical hit
	 */
	record Hit(int at, Need item, boolean stabs, boolean sprints, float charge, float fall) implements Act {
		@Override
		public Act moved(int at, double angle) {
			return new Hit(at, this.item, this.stabs, this.sprints, this.charge, this.fall);
		}
	}

	/**
	 * A right click.
	 *
	 * @param other if it is in the other hand
	 * @param aimed if it is meant for the target. Otherwise only the direction counts
	 * @param yaw   where it looks, like in a {@link Frame}
	 * @param lands where an ender pearl came down, or null
	 */
	record Use(int at, Need item, boolean other, boolean aimed, float yaw, float pitch, @Nullable Spot lands) implements Act {
		@Override
		public Act moved(int at, double angle) {
			return new Use(at, this.item, this.other, this.aimed, Axis.wrap(this.yaw + (float) Math.toDegrees(angle)), this.pitch, this.lands == null ? null : this.lands.turned(angle));
		}
	}

	/** Lets go of the right mouse button. */
	record Release(int at) implements Act {
		@Override
		public Act moved(int at, double angle) {
			return new Release(at);
		}
	}

	/** Opens its elytra in the air. */
	record Glide(int at) implements Act {
		@Override
		public Act moved(int at, double angle) {
			return new Glide(at);
		}
	}

	/** @param on true to put on an elytra, and false for a chestplate */
	record Wings(int at, boolean on) implements Act {
		@Override
		public Act moved(int at, double angle) {
			return new Wings(at, this.on);
		}
	}

	default JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("at", this.at());

		switch (this) {
			case Jump act -> json.addProperty("do", "jump");
			case Hold act -> {
				json.addProperty("do", "hold");
				json.addProperty("item", act.item.id());
			}
			case Hit act -> {
				json.addProperty("do", "hit");
				json.addProperty("item", act.item.id());
				json.addProperty("stabs", act.stabs);
				json.addProperty("sprints", act.sprints);
				json.addProperty("charge", act.charge);
				json.addProperty("fall", act.fall);
			}
			case Use act -> {
				json.addProperty("do", "use");
				json.addProperty("item", act.item.id());
				json.addProperty("other_hand", act.other);
				json.addProperty("aimed", act.aimed);
				json.addProperty("yaw", act.yaw);
				json.addProperty("pitch", act.pitch);

				if (act.lands != null) {
					json.addProperty("lands", act.lands.write());
				}
			}
			case Release act -> json.addProperty("do", "release");
			case Glide act -> json.addProperty("do", "glide");
			case Wings act -> json.addProperty("do", act.on ? "elytra" : "chestplate");
		}

		return json;
	}

	/** Refuses with any exception what is not possible. Gives null for something that this version of Omen does not know. */
	static @Nullable Act read(JsonObject json) {
		int at = json.get("at").getAsInt();

		return switch (json.get("do").getAsString()) {
			case "jump" -> new Jump(at);
			case "hold" -> new Hold(at, item(json));
			case "hit" -> new Hit(at, item(json), json.get("stabs").getAsBoolean(), json.get("sprints").getAsBoolean(), Frame.limit(json.get("charge").getAsDouble(), 1),
				(float) Math.max(0, Frame.limit(json.get("fall").getAsDouble(), 10_000)));
			case "use" -> new Use(at, item(json), json.get("other_hand").getAsBoolean(), json.get("aimed").getAsBoolean(), Frame.limit(json.get("yaw").getAsDouble(), 360),
				Frame.limit(json.get("pitch").getAsDouble(), 90), json.has("lands") ? Spot.read(json.get("lands").getAsString().split(" "), 0) : null);
			case "release" -> new Release(at);
			case "glide" -> new Glide(at);
			case "elytra" -> new Wings(at, true);
			case "chestplate" -> new Wings(at, false);
			default -> null;
		};
	}

	private static Need item(JsonObject json) {
		String id = json.get("item").getAsString();
		Need need = Need.read(id);

		if (need == null) {
			throw new IllegalArgumentException("There is no item called " + id);
		}

		return need;
	}
}
