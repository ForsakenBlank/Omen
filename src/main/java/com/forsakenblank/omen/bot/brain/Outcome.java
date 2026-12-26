package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;

/** What came of a move that a bot should play: it plays it, why it could not start, or how it ended. */
public enum Outcome {
	PLAYS("plays", "it goes on"),
	DONE("done", "it was played to the end"),

	// It never started
	BUSY("busy", "the bot is doing something else"),
	WRONG_DISTANCE("wrong_distance", "the target is not as far away as in the recording"),
	WRONG_HEIGHT("wrong_height", "the bot is higher or lower than in the recording"),
	WRONG_STATE("wrong_state", "it starts in the air, in water or on the ground, and the bot is somewhere else"),
	NO_ROOM("no_room", "there is no room for the whole way"),
	TOO_WEAK("too_weak", "the bot does not have enough health"),
	SWITCHED_OFF("switched_off", "a rule of the server does not allow an elytra or a mace"),

	// Both
	MISSING_ITEM("missing_item", "an item was missing"),

	// It stopped
	TARGET_GONE("target_gone", "the target was gone, or cannot be fought"),
	OUT_OF_REACH("out_of_reach", "the target was out of reach for a hit"),
	MISSED("missed", "it came down next to the target"),
	OFF_COURSE("off_course", "it got too far away from the recorded way"),
	TOO_SLOW("too_slow", "it was too slow to follow the recorded way"),
	NO_WAY("no_way", "something was in the way, or it would have fallen down"),
	NEVER_FLEW("never_flew", "it could not open its elytra"),
	HURT("hurt", "it was too badly hurt to go on"),
	STOPPED("stopped", "something else stopped it");

	private final String id;
	private final String text;

	Outcome(String id, String text) {
		this.id = id;
		this.text = text;
	}

	/** For the end of a sentence. */
	public Component describe() {
		return Text.tr("move.outcome." + this.id, this.text);
	}
}
