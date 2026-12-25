package com.forsakenblank.omen.event;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** A question with answers. Only {@link Polls} changes it. */
public final class Poll {
	private final int number;
	private final String question;
	private final List<String> answers;
	/** Who may vote, as it is typed. */
	private final String audience;
	private final String by;
	/** When it ends in milliseconds, or 0 when someone has to end it. */
	private final long until;
	boolean open = true;
	/** The number of the answer that each player picked, starting at 0. */
	final Map<UUID, Integer> votes = new HashMap<>();

	Poll(int number, String question, List<String> answers, String audience, String by, long until) {
		this.number = number;
		this.question = question;
		this.answers = List.copyOf(answers);
		this.audience = audience;
		this.by = by;
		this.until = until;
	}

	public int number() {
		return this.number;
	}

	public String question() {
		return this.question;
	}

	public List<String> answers() {
		return this.answers;
	}

	public String audience() {
		return this.audience;
	}

	public String by() {
		return this.by;
	}

	public long until() {
		return this.until;
	}

	public boolean isOpen() {
		return this.open;
	}

	public Map<UUID, Integer> votes() {
		return Collections.unmodifiableMap(this.votes);
	}

	public int votesFor(int answer) {
		return (int) this.votes.values().stream().filter(vote -> vote == answer).count();
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("number", this.number);
		json.addProperty("question", this.question);
		JsonArray answerJson = new JsonArray();
		this.answers.forEach(answerJson::add);
		json.add("answers", answerJson);
		json.addProperty("audience", this.audience);
		json.addProperty("by", this.by);
		json.addProperty("until", this.until);
		json.addProperty("open", this.open);
		JsonObject voteJson = new JsonObject();
		this.votes.forEach((player, answer) -> voteJson.addProperty(player.toString(), answer));
		json.add("votes", voteJson);
		return json;
	}

	static Poll read(JsonObject json) {
		Poll poll = new Poll(json.get("number").getAsInt(), json.get("question").getAsString(),
			json.getAsJsonArray("answers").asList().stream().map(answer -> answer.getAsString()).toList(),
			json.get("audience").getAsString(), json.get("by").getAsString(), json.get("until").getAsLong());
		poll.open = json.get("open").getAsBoolean();
		json.getAsJsonObject("votes").entrySet().forEach(entry -> poll.votes.put(UUID.fromString(entry.getKey()), entry.getValue().getAsInt()));
		return poll;
	}
}
