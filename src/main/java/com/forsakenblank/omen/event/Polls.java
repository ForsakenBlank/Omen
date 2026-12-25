package com.forsakenblank.omen.event;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;

/** EVT-08: questions that players answer with a click. Everyone has one vote and can change it until the poll ends. */
public final class Polls implements Savable {
	public static final int MOST_LETTERS = 100;
	public static final int MOST_ANSWERS = 8;
	private static final int FEWEST_ANSWERS = 2;
	private static final int MOST_OPEN = 5;
	private static final int MOST_KEPT = 20;
	private static final int TICKS_PER_SECOND = 20;

	private final OmenServer omen;
	private final JsonFile file;
	/** Newest first. */
	private final List<Poll> polls = new ArrayList<>();
	private final Map<Poll, ServerBossEvent> bars = new HashMap<>();
	private int nextNumber = 1;

	public Polls(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("polls.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.nextNumber = json.get("next").getAsInt();

				for (JsonElement element : json.getAsJsonArray("polls")) {
					this.polls.add(Poll.read(element.getAsJsonObject()));
				}
			} catch (RuntimeException e) {
				this.polls.clear();
				this.nextNumber = 1;
				this.file.keepBroken();
			}
		}
	}

	public List<Poll> all() {
		return Collections.unmodifiableList(this.polls);
	}

	public Poll require(int number) throws RefusedException {
		return this.polls.stream().filter(poll -> poll.number() == number).findFirst()
			.orElseThrow(() -> new RefusedException(Text.tr("poll.unknown", "There is no poll with the number %s.", number)));
	}

	/** If this poll is for a player. False when its team or role is gone. */
	public boolean isFor(Poll poll, ServerPlayer player) {
		try {
			return Audience.parse(this.omen, poll.audience()).has(this.omen, player);
		} catch (RefusedException e) {
			return false;
		}
	}

	private List<ServerPlayer> voters(Poll poll) {
		return this.omen.server.getPlayerList().getPlayers().stream().filter(player -> this.isFor(poll, player)).toList();
	}

	/** If someone may see the votes of a poll now. */
	public boolean showsVotes(Poll poll, Actor actor) {
		return !poll.isOpen() || this.omen.settings.get(EventSettings.POLL_LIVE) || this.omen.permissions.allowed(actor, AdminTool.POLLS.node());
	}

	/**
	 * @param time  in milliseconds, or 0 when it stays open until someone ends it
	 * @param typed the question and the answers, with {@code |} between them
	 */
	public Poll start(Actor actor, Audience audience, long time, String typed) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.POLLS);
		List<String> parts = Arrays.stream(typed.split("\\|")).map(String::trim).filter(part -> !part.isEmpty()).toList();

		if (parts.size() < 1 + FEWEST_ANSWERS || parts.size() > 1 + MOST_ANSWERS) {
			throw new RefusedException(Text.tr("poll.format", "Type a question and %s to %s answers with | between them, such as: Play again? | Yes | No", FEWEST_ANSWERS, MOST_ANSWERS));
		}

		if (parts.stream().anyMatch(part -> part.length() > MOST_LETTERS)) {
			throw new RefusedException(Text.tr("poll.length", "The question and each answer can have at most %s letters.", MOST_LETTERS));
		}

		if (this.polls.stream().filter(Poll::isOpen).count() >= MOST_OPEN) {
			throw new RefusedException(Text.tr("poll.too_many", "There are %s open polls already. End one first.", MOST_OPEN));
		}

		Poll poll = new Poll(this.nextNumber++, parts.getFirst(), parts.subList(1, parts.size()), audience.text(), actor.name(), time == 0 ? 0 : System.currentTimeMillis() + time);
		this.polls.addFirst(poll);

		while (this.polls.size() > MOST_KEPT) {
			// The oldest one that is over. Fewer than this can be open.
			this.polls.remove(this.polls.reversed().stream().filter(old -> !old.isOpen()).findFirst().orElseThrow());
		}

		this.omen.audit.record(actor, "poll start", audience.text(), "", String.join(" | ", parts) + (time == 0 ? "" : ", " + DurationType.text(time)));
		this.saved();

		for (ServerPlayer player : this.voters(poll)) {
			this.ask(player, poll);
			Announcements.play(player, SoundEvents.NOTE_BLOCK_BELL.value(), 1, 1);
		}

		this.showBar(poll);
		return poll;
	}

	/** The question in chat, with answers to click on. */
	public void ask(ServerPlayer player, Poll poll) {
		player.sendSystemMessage(Text.title(Component.literal(poll.question())));
		boolean votes = this.showsVotes(poll, Actor.of(player));
		Integer own = poll.votes.get(player.getUUID());

		for (int i = 0; i < poll.answers().size(); i++) {
			int answer = i + 1;
			MutableComponent line = Component.literal(" [" + answer + "] ").withStyle(ChatFormatting.AQUA).append(Component.literal(poll.answers().get(i)).withStyle(ChatFormatting.WHITE));

			// This command has no requirement, so Minecraft runs it without asking first.
			line.withStyle(style -> style
				.withClickEvent(new ClickEvent.RunCommand("/omen vote " + poll.number() + " " + answer))
				.withHoverEvent(new HoverEvent.ShowText(Text.tr("poll.click", "Click to vote for this"))));

			if (votes && !poll.votes.isEmpty()) {
				line.append(Text.muted(Text.plain("  " + share(poll, i))));
			}

			if (own != null && own == i) {
				line.append(Text.muted(Text.plain("  "))).append(Text.muted(Text.tr("poll.yours", "(your vote)")));
			}

			player.sendSystemMessage(line);
		}

		player.sendSystemMessage(Text.muted(poll.until() == 0
			? Text.tr("poll.hint", "Click on an answer, or type %s.", "/omen vote " + poll.number() + " <answer>")
			: Text.tr("poll.hint_time", "Click on an answer, or type %s. It ends in %s.", "/omen vote " + poll.number() + " <answer>",
				DurationType.secondsLeft(Math.max(0, poll.until() - System.currentTimeMillis())))));
	}

	/** Such as "3 votes, 60%". */
	private static String share(Poll poll, int answer) {
		int votes = poll.votesFor(answer);
		return votes + (poll.votes.isEmpty() ? "" : " (" + Math.round(100.0 * votes / poll.votes.size()) + "%)");
	}

	/** Gives the answer that they voted for. Voting again changes it. */
	public String vote(ServerPlayer player, int number, int answer) throws RefusedException {
		if (this.omen.lockdown.isLocked(player.getUUID()) && !this.omen.permissions.isOwner(player.getUUID())) {
			throw new RefusedException(Text.tr("feature.locked", "You are locked down and cannot use anything in Omen."));
		}

		Poll poll = this.require(number);

		if (!this.isFor(poll, player)) {
			// Nothing about it, not even if it is over.
			throw new RefusedException(Text.tr("poll.not_yours", "That poll is not for you."));
		}

		if (!poll.isOpen()) {
			throw new RefusedException(Text.tr("poll.over", "That poll is over."));
		}

		if (answer < 1 || answer > poll.answers().size()) {
			throw new RefusedException(Text.tr("poll.no_answer", "That poll has the answers 1 to %s.", poll.answers().size()));
		}

		poll.votes.put(player.getUUID(), answer - 1);
		this.saved();
		this.showBar(poll);
		return poll.answers().get(answer - 1);
	}

	public void stop(Actor actor, Poll poll) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.POLLS);

		if (!poll.isOpen()) {
			throw new RefusedException(Text.tr("poll.over", "That poll is over."));
		}

		this.omen.audit.record(actor, "poll end", String.valueOf(poll.number()), poll.votes.size() + " votes", "");
		this.end(poll);
	}

	private void end(Poll poll) {
		poll.open = false;
		this.hideBar(poll);
		this.saved();
		List<Component> results = this.results(poll);

		for (ServerPlayer player : this.voters(poll)) {
			results.forEach(player::sendSystemMessage);
			Announcements.play(player, SoundEvents.PLAYER_LEVELUP, 0.6F, 1);
		}
	}

	/** Every answer with its votes, and who won. */
	public List<Component> results(Poll poll) {
		List<Component> lines = new ArrayList<>();
		lines.add(Text.title(poll.isOpen() ? Text.tr("poll.so_far", "So far: %s", poll.question()) : Text.tr("poll.result", "Result: %s", poll.question())));
		int most = IntStream.range(0, poll.answers().size()).map(poll::votesFor).max().orElse(0);

		for (int i = 0; i < poll.answers().size(); i++) {
			boolean wins = most > 0 && poll.votesFor(i) == most;
			lines.add(Component.literal(" " + poll.answers().get(i)).withStyle(wins ? ChatFormatting.GREEN : ChatFormatting.WHITE).append(Text.muted(Text.plain("  " + share(poll, i)))));
		}

		if (most == 0) {
			lines.add(Text.muted(Text.tr("poll.no_votes", "Nobody voted.")));
		}

		return lines;
	}

	public void tick() {
		if (this.omen.scheduler.now() % TICKS_PER_SECOND != 0) {
			return;
		}

		for (Poll poll : List.copyOf(this.polls)) {
			if (!poll.isOpen()) {
				continue;
			}

			if (poll.until() != 0 && System.currentTimeMillis() >= poll.until()) {
				this.end(poll);
			} else {
				this.showBar(poll);

				if (poll.until() != 0) {
					// The page in the UI counts along.
					this.omen.views.changed();
				}
			}
		}
	}

	private void showBar(Poll poll) {
		if (!this.omen.settings.get(EventSettings.POLL_BAR)) {
			this.hideBar(poll);
			return;
		}

		ServerBossEvent bar = this.bars.computeIfAbsent(poll, any -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS));
		MutableComponent text = Component.literal(poll.question());

		if (this.omen.settings.get(EventSettings.POLL_LIVE)) {
			for (int i = 0; i < poll.answers().size(); i++) {
				text.append(Component.literal("  " + poll.answers().get(i) + " ").withStyle(ChatFormatting.GRAY)).append(Component.literal(String.valueOf(poll.votesFor(i))).withStyle(ChatFormatting.AQUA));
			}
		}

		if (poll.until() != 0) {
			text.append(Component.literal("  " + DurationType.secondsLeft(Math.max(0, poll.until() - System.currentTimeMillis()))).withStyle(ChatFormatting.YELLOW));
		}

		bar.setName(text);
		List<ServerPlayer> voters = this.voters(poll);
		long voted = voters.stream().filter(player -> poll.votes.containsKey(player.getUUID())).count();
		// How many of those who are here have voted.
		bar.setProgress(voters.isEmpty() ? 0 : Math.clamp((float) voted / voters.size(), 0, 1));
		Announcer.showTo(bar, voters);
	}

	private void hideBar(Poll poll) {
		ServerBossEvent bar = this.bars.remove(poll);

		if (bar != null) {
			bar.removeAllPlayers();
		}
	}

	/** Shows what is still open to someone who just came. */
	public void joined(ServerPlayer player) {
		for (Poll poll : this.polls) {
			if (poll.isOpen() && !poll.votes.containsKey(player.getUUID()) && this.isFor(poll, player)) {
				this.ask(player, poll);
			}
		}
	}

	public void left(ServerPlayer player) {
		this.bars.values().forEach(bar -> bar.removePlayer(player));
	}

	private void saved() {
		this.omen.saves.changed(this);
		this.omen.views.changed();
	}

	@Override
	public void save() {
		JsonArray list = new JsonArray();
		this.polls.forEach(poll -> list.add(poll.write()));
		JsonObject json = new JsonObject();
		json.addProperty("next", this.nextNumber);
		json.add("polls", list);
		this.file.save(json);
	}
}
