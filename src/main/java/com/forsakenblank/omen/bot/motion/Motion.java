package com.forsakenblank.omen.bot.motion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.world.item.ProjectileWeaponItem;

import org.jspecify.annotations.Nullable;

/**
 * NUL-17: what somebody did in a move, tick by tick. Everything is seen from the target, so there is no place of the world in
 * it. It never changes.
 */
public final class Motion {
	public static final int TICKS_PER_SECOND = 20;
	/** The longest one there can be, whatever the settings say. */
	public static final int LONGEST = 60 * TICKS_PER_SECOND;
	private static final int MOST_ACTS = LONGEST;
	/** Deeper than this, a mace smashes. */
	public static final float SMASHES_FROM = 1.5F;

	private final List<Frame> frames;
	/** In the order in which they happen. */
	private final List<Act> acts;

	/**
	 * @param frames at least one
	 * @param acts   in the order in which they happen
	 */
	public Motion(List<Frame> frames, List<Act> acts) {
		if (frames.isEmpty() || frames.size() > LONGEST || acts.size() > MOST_ACTS) {
			throw new IllegalArgumentException("This move is empty or too long");
		}

		int last = 0;

		for (Act act : acts) {
			if (act.at() < last || act.at() >= frames.size()) {
				throw new IllegalArgumentException("Something in this move is not in order");
			}

			last = act.at();
		}

		this.frames = List.copyOf(frames);
		this.acts = List.copyOf(acts);
	}

	// What is in it

	/** In ticks. */
	public int length() {
		return this.frames.size();
	}

	public Frame frame(int at) {
		return this.frames.get(Math.clamp(at, 0, this.frames.size() - 1));
	}

	public List<Act> acts() {
		return this.acts;
	}

	public Frame start() {
		return this.frames.getFirst();
	}

	/** How far away from the target it starts, without the height. */
	public double distance() {
		return this.start().spot().away();
	}

	/** How much higher than the target it starts. */
	public double height() {
		return this.start().spot().up();
	}

	/** How many blocks above its start it goes. */
	public double rise() {
		return this.frames.stream().mapToDouble(frame -> frame.spot().up()).max().orElse(0) - this.height();
	}

	public int hits() {
		return (int) this.acts.stream().filter(act -> act instanceof Act.Hit).count();
	}

	/** The first tick at which it hits, or -1. */
	public int firstHit() {
		return this.acts.stream().filter(act -> act instanceof Act.Hit).mapToInt(Act::at).findFirst().orElse(-1);
	}

	public boolean glides() {
		return this.frames.stream().anyMatch(frame -> frame.has(Frame.GLIDES));
	}

	/** Everything that somebody needs to have for it, and how many. What was only held does not count. */
	public Map<Need, Integer> needs() {
		Map<Need, Integer> needs = new LinkedHashMap<>();

		for (Act act : this.acts) {
			switch (act) {
				case Act.Hit hit when !hit.item().isNothing() -> needs.putIfAbsent(hit.item(), 1);
				case Act.Use use when !use.item().isNothing() -> {
					if (use.item().isUsedUp()) {
						needs.merge(use.item(), 1, Integer::sum);
					} else {
						needs.putIfAbsent(use.item(), 1);
					}

					if (use.item().icon() instanceof ProjectileWeaponItem) {
						needs.putIfAbsent(Need.ARROW, 1);
					}
				}
				case Act.Wings wings -> needs.putIfAbsent(Need.WINGS, 1);
				default -> {
				}
			}
		}

		if (this.glides()) {
			needs.putIfAbsent(Need.WINGS, 1);
		}

		return Collections.unmodifiableMap(needs);
	}

	// Cutting it

	/**
	 * Leaves out something at the start and at the end. What is left starts right in front of the target again.
	 *
	 * @param first the first tick that stays
	 * @param last  the first tick after that which does not
	 */
	public Motion cut(int first, int last) {
		int from = Math.clamp(first, 0, this.frames.size() - 1);
		int to = Math.clamp(last, from + 1, this.frames.size());

		if (from == 0 && to == this.frames.size()) {
			return this;
		}

		Axis.Spot start = this.frames.get(from).spot();
		double angle = start.away() < 0.01 ? 0 : Math.atan2(-start.side(), -start.along());
		List<Act> acts = new ArrayList<>();
		Act.Hold held = null;

		for (Act act : this.acts) {
			if (act.at() < from) {
				held = act instanceof Act.Hold hold ? hold : held;
			} else if (act.at() < to) {
				acts.add(act.moved(act.at() - from, angle));
			}
		}

		if (held != null) {
			// What was in the hand already.
			acts.addFirst(held.moved(0, angle));
		}

		return new Motion(this.frames.subList(from, to).stream().map(frame -> frame.turned(angle)).toList(), acts);
	}

	// Saving

	public JsonObject write() {
		JsonArray frames = new JsonArray();
		this.frames.forEach(frame -> frames.add(frame.write()));
		JsonArray acts = new JsonArray();
		this.acts.forEach(act -> acts.add(act.write()));
		JsonObject json = new JsonObject();
		json.add("frames", frames);
		json.add("acts", acts);
		return json;
	}

	/** Refuses with any exception what cannot be a move, because it can come from a file that somebody changed. */
	public static Motion read(JsonObject json) {
		JsonArray frames = json.getAsJsonArray("frames");
		JsonArray acts = json.getAsJsonArray("acts");

		if (frames.size() > LONGEST || acts.size() > MOST_ACTS) {
			throw new IllegalArgumentException("This move is too long");
		}

		List<Frame> all = new ArrayList<>(frames.size());
		frames.forEach(frame -> all.add(Frame.read(frame.getAsString())));
		List<Act> known = new ArrayList<>(acts.size());
		acts.forEach(element -> {
			@Nullable Act act = Act.read(element.getAsJsonObject());

			if (act != null) {
				known.add(act);
			}
		});
		return new Motion(all, known);
	}
}
