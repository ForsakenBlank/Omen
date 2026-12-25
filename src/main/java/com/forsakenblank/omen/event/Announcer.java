package com.forsakenblank.omen.event;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;

/** EVT-04: titles, boss bars, countdowns and sounds for everyone or some players. All of it ends when the server stops. */
public final class Announcer {
	/** Titles do not fit on a screen when they are longer. */
	public static final int MOST_LETTERS = 100;
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	private static final int MOST_SHOWS = 10;
	private static final int FADE = 10;
	/** A number stays a little longer than a second, so that there is no gap before the next one. */
	private static final int NUMBER_STAY = 25;
	private static final int LAST_NUMBERS = 3;

	private final OmenServer omen;
	private final List<Show> shows = new ArrayList<>();
	private int nextNumber = 1;

	/** A boss bar or countdown that goes on. */
	public static final class Show {
		private final int number;
		private final boolean countdown;
		private final Audience audience;
		private final String text;
		private final ServerBossEvent bar;
		/** In ticks. */
		private final long whole;
		private long left;

		private Show(int number, boolean countdown, Audience audience, String text, long whole, BossEvent.BossBarColor colour) {
			this.number = number;
			this.countdown = countdown;
			this.audience = audience;
			this.text = text;
			this.whole = whole;
			this.left = whole;
			this.bar = new ServerBossEvent(Component.empty(), colour, BossEvent.BossBarOverlay.PROGRESS);
		}

		public int number() {
			return this.number;
		}

		public boolean isCountdown() {
			return this.countdown;
		}

		public Audience audience() {
			return this.audience;
		}

		public String text() {
			return this.text;
		}

		/** In milliseconds, or -1 when it stays until someone stops it. */
		public long left() {
			return this.whole == 0 ? -1 : this.left * MILLISECONDS_PER_TICK;
		}
	}

	public Announcer(OmenServer omen) {
		this.omen = omen;
	}

	public List<Show> shows() {
		return Collections.unmodifiableList(this.shows);
	}

	private static String check(String text) throws RefusedException {
		String clean = text.trim();

		if (clean.isEmpty() || clean.length() > MOST_LETTERS) {
			throw new RefusedException(Text.tr("show.length", "The text must have 1 to %s letters.", MOST_LETTERS));
		}

		return clean;
	}

	private ChatFormatting colour() {
		return this.omen.settings.get(EventSettings.TITLE_COLOUR).formatting();
	}

	/** Nobody can find out with this that someone hidden is online, so only players that the actor may know about count. */
	private int requireKnown(Actor actor, List<ServerPlayer> players) throws RefusedException {
		int known = (int) players.stream().filter(player -> this.omen.identity.mayKnow(actor.player(), player)).count();

		if (known == 0) {
			throw new RefusedException(Text.tr("audience.nobody", "Nobody from that group is online."));
		}

		return known;
	}

	/**
	 * Gives how many players got it, as far as the actor may know.
	 *
	 * @param typed the title, and what goes under it after a {@code |}
	 */
	public int title(Actor actor, Audience audience, String typed) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TITLES);
		String[] parts = typed.split("\\|", 2);
		String title = check(parts[0]);
		String under = parts.length == 1 || parts[1].isBlank() ? "" : check(parts[1]);
		List<ServerPlayer> players = audience.players(this.omen);
		int known = this.requireKnown(actor, players);
		int stay = MovementService.ticks(this.omen.settings.get(EventSettings.TITLE_TIME));
		Announcements.title(players, Component.literal(title).withStyle(this.colour()), Component.literal(under), FADE, stay,
			this.omen.settings.get(EventSettings.TITLE_SOUND).sound(), 1);
		this.omen.audit.record(actor, "title", audience.text(), "", under.isEmpty() ? title : title + " | " + under);
		return known;
	}

	/** Gives how many players heard it, as far as the actor may know. */
	public int sound(Actor actor, Audience audience, Holder<SoundEvent> sound, float pitch) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TITLES);
		List<ServerPlayer> players = audience.players(this.omen);
		int known = this.requireKnown(actor, players);
		players.forEach(player -> Announcements.play(player, sound, 1, pitch));
		this.omen.audit.record(actor, "sound", audience.text(), "", sound.getRegisteredName());
		return known;
	}

	/** @param time in milliseconds, or 0 to keep it until someone stops it */
	public Show bar(Actor actor, Audience audience, long time, String text) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TITLES);
		String clean = check(text);
		this.requireRoom();
		Show show = this.add(new Show(this.nextNumber++, false, audience, clean, ticks(time), BossEvent.BossBarColor.BLUE));
		this.omen.audit.record(actor, "boss bar", audience.text(), "", clean + (time == 0 ? "" : ", " + DurationType.text(time)));
		return show;
	}

	/** @param text what it counts down to, or empty */
	public Show countdown(Actor actor, Audience audience, long time, String text) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TITLES);
		String clean = text.isBlank() ? "" : check(text);

		if (time < 1000) {
			throw new RefusedException(Text.tr("show.too_short", "A countdown takes at least one second."));
		}

		this.requireRoom();
		// Whole seconds, so that the numbers come at the right moment.
		Show show = this.add(new Show(this.nextNumber++, true, audience, clean, time / 1000 * TICKS_PER_SECOND, BossEvent.BossBarColor.YELLOW));
		this.showNumber(show);
		this.omen.audit.record(actor, "countdown", audience.text(), "", DurationType.text(time) + (clean.isEmpty() ? "" : ", " + clean));
		return show;
	}

	private static long ticks(long time) {
		return time == 0 ? 0 : MovementService.ticks(time);
	}

	private void requireRoom() throws RefusedException {
		if (this.shows.size() >= MOST_SHOWS) {
			throw new RefusedException(Text.tr("show.too_many", "There are %s boss bars and countdowns already. Stop one first.", MOST_SHOWS));
		}
	}

	private Show add(Show show) {
		this.shows.add(show);
		this.update(show);
		this.omen.views.changed();
		return show;
	}

	/** @param number 0 for all of them */
	public int stop(Actor actor, int number) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TITLES);
		List<Show> found = this.shows.stream().filter(show -> number == 0 || show.number == number).toList();

		if (found.isEmpty()) {
			throw new RefusedException(Text.tr("show.nothing", "There is no boss bar or countdown to stop."));
		}

		found.forEach(this::end);
		this.omen.audit.record(actor, "boss bar stop", number == 0 ? "all" : String.valueOf(number), found.size() + " running", "");
		return found.size();
	}

	private void end(Show show) {
		show.bar.removeAllPlayers();
		this.shows.remove(show);
		this.omen.views.changed();
	}

	public void tick() {
		if (this.shows.isEmpty()) {
			return;
		}

		for (Show show : List.copyOf(this.shows)) {
			if (show.whole > 0) {
				show.left--;

				if (show.left <= 0) {
					if (show.countdown) {
						Announcements.title(show.audience.players(this.omen), Component.literal(this.omen.settings.get(EventSettings.COUNT_END)).withStyle(this.colour()),
							Component.literal(show.text), 0, 2 * TICKS_PER_SECOND, this.omen.settings.get(EventSettings.COUNT_END_SOUND).sound(), 1);
					}

					this.end(show);
					continue;
				}
			}

			if (show.whole == 0 ? this.omen.scheduler.now() % TICKS_PER_SECOND == 0 : show.left % TICKS_PER_SECOND == 0) {
				this.showNumber(show);
				this.update(show);
				// The page in the UI counts along.
				this.omen.views.changed();
			}
		}
	}

	private void showNumber(Show show) {
		long seconds = show.left / TICKS_PER_SECOND;

		if (show.countdown && seconds > 0 && seconds <= this.omen.settings.get(EventSettings.COUNT_FROM)) {
			Announcements.title(show.audience.players(this.omen),
				Component.literal(String.valueOf(seconds)).withStyle(seconds <= LAST_NUMBERS ? ChatFormatting.RED : ChatFormatting.YELLOW),
				Component.literal(show.text), 0, NUMBER_STAY, this.omen.settings.get(EventSettings.COUNT_SOUND).sound(), 1);
		}
	}

	private void update(Show show) {
		boolean visible = !show.countdown || this.omen.settings.get(EventSettings.COUNT_BAR);
		Component text = Component.literal(show.text).withStyle(this.colour());
		show.bar.setName(show.whole == 0 ? text
			: show.text.isEmpty() ? Component.literal(DurationType.secondsLeft(show.left())).withStyle(this.colour())
			: Component.empty().append(text).append(": " + DurationType.secondsLeft(show.left())));
		show.bar.setProgress(show.whole == 0 ? 1 : Math.clamp((float) show.left / show.whole, 0, 1));
		showTo(show.bar, visible ? show.audience.players(this.omen) : List.of());
	}

	/** Shows a boss bar to exactly these players. */
	static void showTo(ServerBossEvent bar, List<ServerPlayer> players) {
		Set<ServerPlayer> wanted = new HashSet<>(players);
		// Someone who died has a new body, and the old one does not get anything anymore.
		List.copyOf(bar.getPlayers()).stream().filter(player -> !wanted.contains(player)).forEach(bar::removePlayer);
		wanted.forEach(bar::addPlayer);
	}

	public void left(ServerPlayer player) {
		this.shows.forEach(show -> show.bar.removePlayer(player));
	}
}
