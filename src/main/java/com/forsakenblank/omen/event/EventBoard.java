package com.forsakenblank.omen.event;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.event.team.EventTeam;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.FixedFormat;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import org.jspecify.annotations.Nullable;

/**
 * EVT-05: a sidebar with points, lives and the time that is left. It is only sent to players and never is in the scoreboard
 * of the world, so every player can see something else, and nothing of it stays behind.
 */
public final class EventBoard implements Savable {
	private static final Scoreboard NOWHERE = new Scoreboard();
	private static final String OBJECTIVE = "omen_event";
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	/** How often the time that is left is saved, in ticks. */
	private static final int SAVE_INTERVAL = 600;
	public static final int MOST_POINTS = 1_000_000;

	private final OmenServer omen;
	private final JsonFile file;
	private final Map<UUID, Entry> entries = new LinkedHashMap<>();
	/** Points that were given to a team itself, by its ID. */
	private final Map<String, Integer> teamPoints = new TreeMap<>();
	private boolean on;
	/** In ticks. 0 when there is no timer. */
	private long left;
	private boolean paused;
	/** Goes up whenever someone is out, to know who was out first. */
	private long outs;
	private boolean changed = true;
	/** What everyone's game shows right now. */
	private final Map<UUID, Sidebar> told = new HashMap<>();

	/** One player in the list. They stay in it when they leave. */
	private static final class Entry {
		private final UUID id;
		private String name;
		/** How everyone else knows them. */
		private String shown;
		private int points;
		/** When they were out, as a number that goes up. 0 while they are not. */
		private long out;
		/** An admin said that they are out, so their lives do not matter. */
		private boolean byHand;

		private Entry(UUID id, String name) {
			this.id = id;
			this.name = name;
			this.shown = name;
		}
	}

	/** One line on the left with something on the right. */
	private record Line(Component text, Component value) {
	}

	private record Sidebar(Component title, List<Line> lines) {
	}

	/**
	 * One place of the list.
	 *
	 * @param id     the UUID of the player or the ID of the team
	 * @param lives  -1 when lives are off
	 * @param colour of the team, or null
	 * @param out    when they were out, or 0
	 */
	public record Place(String id, String name, String shown, int points, int lives, @Nullable ChatFormatting colour, long out) {
		public boolean isOut() {
			return this.out > 0;
		}
	}

	public EventBoard(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("scoreboard.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.read(json);
			} catch (RuntimeException e) {
				this.entries.clear();
				this.teamPoints.clear();
				this.on = false;
				this.left = 0;
				this.file.keepBroken();
			}
		}
	}

	private void read(JsonObject json) {
		this.on = json.get("on").getAsBoolean();
		this.left = json.get("left").getAsLong();
		this.paused = json.get("paused").getAsBoolean();
		this.outs = json.get("outs").getAsLong();
		json.getAsJsonObject("teams").entrySet().forEach(entry -> this.teamPoints.put(entry.getKey(), entry.getValue().getAsInt()));

		for (JsonElement element : json.getAsJsonArray("players")) {
			JsonObject player = element.getAsJsonObject();
			Entry entry = new Entry(UUID.fromString(player.get("id").getAsString()), player.get("name").getAsString());
			entry.shown = player.get("shown").getAsString();
			entry.points = player.get("points").getAsInt();
			entry.out = player.get("out").getAsLong();
			entry.byHand = player.get("byHand").getAsBoolean();
			this.entries.put(entry.id, entry);
		}
	}

	public boolean isOn() {
		return this.on;
	}

	/** In milliseconds, or 0 without a timer. */
	public long timeLeft() {
		return this.left * MILLISECONDS_PER_TICK;
	}

	public boolean isPaused() {
		return this.paused;
	}

	/** Something that can be in the sidebar changed. */
	public void changed() {
		this.changed = true;
		this.omen.views.changed();
	}

	private void saved() {
		this.omen.saves.changed(this);
		this.changed();
	}

	// The list

	/** From the first place to the last. Whoever is out keeps their place, until someone gets more points. */
	public List<Place> places() {
		List<Place> places = new ArrayList<>();
		boolean lives = this.omen.lives.enabled();

		if (this.omen.settings.get(EventSettings.BOARD_LISTS) == BoardList.TEAMS) {
			for (EventTeam team : this.omen.teams.all()) {
				List<Entry> members = this.entries.values().stream().filter(entry -> team.members().containsKey(entry.id)).toList();
				int points = this.teamPoints.getOrDefault(team.id(), 0) + members.stream().mapToInt(entry -> entry.points).sum();
				int left = lives ? members.stream().mapToInt(entry -> entry.out > 0 ? 0 : this.omen.lives.lives(entry.id)).sum() : -1;
				// A team is out when its last player is.
				boolean out = !members.isEmpty() && members.stream().allMatch(entry -> entry.out > 0);
				places.add(new Place(team.id(), team.name(), team.name(), points, left, team.colour().formatting(),
					out ? members.stream().mapToLong(entry -> entry.out).max().orElse(0) : 0));
			}
		} else {
			for (Entry entry : this.entries.values()) {
				EventTeam team = this.omen.teams.of(entry.id);
				places.add(new Place(entry.id.toString(), entry.name, entry.shown, entry.points, lives ? this.omen.lives.lives(entry.id) : -1,
					team == null ? null : team.colour().formatting(), entry.out));
			}
		}

		// With the same points, whoever is still in it comes first, and then whoever was out last.
		places.sort(Comparator.comparingInt((Place place) -> -place.points)
			.thenComparingLong(place -> place.isOut() ? -place.out : Long.MIN_VALUE)
			.thenComparing(Place::name, String.CASE_INSENSITIVE_ORDER));
		return places;
	}

	/** Adds players who are new, and follows names and lives. Gives if anything is different. */
	private boolean follow() {
		boolean different = false;

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			Entry entry = this.entries.get(player.getUUID());
			boolean unseen = this.omen.identity.isUnseen(player);

			if (entry == null) {
				// A new line would tell that someone hidden is here, which is only known a moment after they joined. Hosts who only
				// watch are not a part of it.
				if (unseen || player.tickCount < TICKS_PER_SECOND || player.isSpectator() && !this.omen.lives.isOut(player.getUUID())) {
					continue;
				}

				entry = new Entry(player.getUUID(), player.getGameProfile().name());
				this.entries.put(entry.id, entry);
				different = true;
			}

			String name = player.getGameProfile().name();
			String shown = unseen ? entry.shown : this.omen.identity.ownShownName(player);

			if (!name.equals(entry.name) || !shown.equals(entry.shown)) {
				entry.name = name;
				entry.shown = shown;
				different = true;
			}
		}

		for (Entry entry : this.entries.values()) {
			boolean out = entry.byHand || this.omen.lives.isOut(entry.id);

			if (out != entry.out > 0) {
				entry.out = out ? ++this.outs : 0;
				different = true;
			}
		}

		return different;
	}

	// Changes by admins

	public void switchOn(Actor actor, boolean on) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);

		if (this.on != on) {
			this.omen.audit.record(actor, "scoreboard", "everyone", this.on ? "on" : "off", on ? "on" : "off");
			this.on = on;
			this.follow();
			this.saved();
		}
	}

	private Entry entry(NameAndId target) {
		Entry entry = this.entries.get(target.id());

		if (entry == null) {
			entry = new Entry(target.id(), target.name());
			this.entries.put(entry.id, entry);
		}

		return entry;
	}

	/**
	 * Gives the new number.
	 *
	 * @param add if the points come on top of what they have
	 */
	public int points(Actor actor, NameAndId target, int points, boolean add) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);
		Entry entry = this.entry(target);
		int before = entry.points;
		entry.points = limited(add ? (long) before + points : points);
		this.omen.audit.record(actor, "points", target.name(), String.valueOf(before), String.valueOf(entry.points));
		this.saved();
		return entry.points;
	}

	/** The points of a team itself, next to those of its players. */
	public int points(Actor actor, EventTeam team, int points, boolean add) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);
		int before = this.teamPoints.getOrDefault(team.id(), 0);
		int after = limited(add ? (long) before + points : points);
		this.teamPoints.put(team.id(), after);
		this.omen.audit.record(actor, "team points", team.id(), String.valueOf(before), String.valueOf(after));
		this.saved();
		return after;
	}

	private static int limited(long points) {
		return Math.clamp(points, -MOST_POINTS, MOST_POINTS);
	}

	/** Says that someone is out, or in again. With lives on, running out of them does the same by itself. */
	public void out(Actor actor, NameAndId target, boolean out) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);
		Entry entry = this.entry(target);

		if (!out && !entry.byHand && this.omen.lives.isOut(entry.id)) {
			throw new RefusedException(Text.tr("board.no_lives", "%s has no lives. Give them one instead.", target.name()));
		}

		this.omen.audit.record(actor, "scoreboard out", target.name(), entry.out > 0 ? "out" : "in", out ? "out" : "in");
		entry.byHand = out;
		this.follow();
		this.saved();
	}

	public void remove(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);
		Entry entry = this.entries.remove(target.id());

		if (entry == null) {
			throw new RefusedException(Text.tr("board.not_in", "%s is not in the list.", target.name()));
		}

		this.omen.audit.record(actor, "scoreboard remove", target.name(), entry.points + " points", "");
		this.saved();
	}

	/** Everyone starts with nothing again. */
	public void reset(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);
		this.omen.audit.record(actor, "scoreboard reset", "everyone", this.entries.size() + " players", "");
		this.entries.clear();
		this.teamPoints.clear();
		this.outs = 0;
		this.follow();
		this.saved();
	}

	// The timer

	public void startTimer(Actor actor, long time) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);
		this.omen.audit.record(actor, "timer start", "everyone", this.left > 0 ? DurationType.secondsLeft(this.timeLeft()) + " left" : "", DurationType.text(time));
		this.left = MovementService.ticks(time);
		this.paused = false;
		this.saved();
	}

	/** @param more can be less than 0 */
	public void addTime(Actor actor, long more) throws RefusedException {
		this.requireTimer(actor);
		long after = this.left + more / MILLISECONDS_PER_TICK;

		if (after <= 0) {
			throw new RefusedException(Text.tr("timer.too_much", "There is only %s left.", DurationType.secondsLeft(this.timeLeft())));
		}

		this.omen.audit.record(actor, "timer change", "everyone", DurationType.secondsLeft(this.timeLeft()), DurationType.secondsLeft(after * MILLISECONDS_PER_TICK));
		this.left = after;
		this.saved();
	}

	public void pauseTimer(Actor actor, boolean paused) throws RefusedException {
		this.requireTimer(actor);
		this.omen.audit.record(actor, paused ? "timer pause" : "timer go on", "everyone", "", DurationType.secondsLeft(this.timeLeft()) + " left");
		this.paused = paused;
		this.saved();
	}

	public void stopTimer(Actor actor) throws RefusedException {
		this.requireTimer(actor);
		this.omen.audit.record(actor, "timer stop", "everyone", DurationType.secondsLeft(this.timeLeft()) + " left", "");
		this.left = 0;
		this.saved();
	}

	private void requireTimer(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.SCOREBOARD);

		if (this.left <= 0) {
			throw new RefusedException(Text.tr("timer.none", "There is no timer. Start one with %s.", Text.value("/omen timer start <time>")));
		}
	}

	public void tick() {
		if (this.left > 0 && !this.paused) {
			this.left--;

			if (this.left == 0) {
				Announcements.title(this.omen, Component.literal(this.omen.settings.get(EventSettings.TIMER_END)).withStyle(ChatFormatting.RED), Component.empty(),
					SoundEvents.RAID_HORN.value(), 1);
				this.saved();
			} else if (this.left % TICKS_PER_SECOND == 0) {
				this.changed();
			}

			if (this.left % SAVE_INTERVAL == 0) {
				this.omen.saves.changed(this);
			}
		}

		if (this.omen.scheduler.now() % TICKS_PER_SECOND == 0 && this.on && this.follow()) {
			this.saved();
		}

		// Lives, bodies and names can change at any time, and what did not change is not sent again.
		if (this.changed || this.omen.scheduler.now() % TICKS_PER_SECOND == 0) {
			this.changed = false;
			this.show();
		}
	}

	// Showing it

	private void show() {
		if (!this.on && this.told.isEmpty()) {
			return;
		}

		List<Place> places = this.on ? this.places() : List.of();
		Component title = Component.literal(this.omen.settings.get(EventSettings.BOARD_TITLE)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);

		for (ServerPlayer viewer : this.omen.server.getPlayerList().getPlayers()) {
			if (this.on && this.omen.settings.get(EventSettings.BOARD_SHOWN, viewer.getUUID())) {
				this.show(viewer, new Sidebar(title, this.lines(viewer, places)));
			} else {
				this.hide(viewer);
			}
		}
	}

	private List<Line> lines(ServerPlayer viewer, List<Place> places) {
		List<Line> lines = new ArrayList<>();

		if (this.left > 0) {
			lines.add(new Line(this.paused ? Text.tr("board.paused", "Time left (paused)") : Text.tr("board.time", "Time left"),
				Component.literal(clock(this.timeLeft())).withStyle(this.timeLeft() <= 10_000 ? ChatFormatting.RED : ChatFormatting.YELLOW)));
			lines.add(new Line(Component.empty(), Component.empty()));
		}

		boolean real = this.omen.identity.seesThrough(viewer);
		int own = -1;
		EventTeam team = this.omen.teams.of(viewer.getUUID());

		for (int i = 0; i < places.size(); i++) {
			String id = places.get(i).id;

			// The ID of a team never looks like the one of a player.
			if (id.equals(viewer.getUUID().toString()) || team != null && id.equals(team.id())) {
				own = i;
			}
		}

		int most = this.omen.settings.get(EventSettings.BOARD_LINES);

		for (int i = 0; i < Math.min(most, places.size()); i++) {
			// Someone who is further down than what fits sees their own place at the end.
			int shown = i == most - 1 && own > i ? own : i;
			lines.add(this.line(places.get(shown), shown + 1, real || shown == own, shown == own));
		}

		return lines;
	}

	private Line line(Place place, int number, boolean real, boolean own) {
		MutableComponent name = Component.literal(real ? place.name : place.shown);
		MutableComponent value = Component.empty();

		if (this.omen.settings.get(EventSettings.BOARD_LIVES) && place.lives >= 0) {
			value.append(Component.literal(" " + place.lives + "\u2764").withStyle(place.isOut() ? ChatFormatting.GRAY : ChatFormatting.RED));
		}

		if (this.omen.settings.get(EventSettings.BOARD_POINTS)) {
			value.append(Component.literal(" " + place.points).withStyle(place.isOut() ? ChatFormatting.GRAY : ChatFormatting.GOLD));
		}

		name.withStyle(place.isOut() ? ChatFormatting.GRAY : place.colour != null ? place.colour : ChatFormatting.WHITE);

		if (own) {
			name.withStyle(ChatFormatting.BOLD);
		}

		return new Line(Component.literal(ordinal(number) + " ").withStyle(ChatFormatting.GRAY).append(name), value);
	}

	/** Such as 1st, 2nd and 3rd. */
	public static String ordinal(int number) {
		int last = number % 10;
		boolean teen = number / 10 % 10 == 1;
		return number + (teen ? "th" : last == 1 ? "st" : last == 2 ? "nd" : last == 3 ? "rd" : "th");
	}

	/** Such as 4:05 or 1:04:05. */
	public static String clock(long milliseconds) {
		long seconds = Math.ceilDiv(milliseconds, 1000L);
		long minutes = seconds / 60;
		return minutes < 60
			? String.format("%d:%02d", minutes, seconds % 60)
			: String.format("%d:%02d:%02d", minutes / 60, minutes % 60, seconds % 60);
	}

	private void show(ServerPlayer viewer, Sidebar now) {
		Sidebar before = this.told.get(viewer.getUUID());
		// First, because it also decides which other sidebars get through.
		this.told.put(viewer.getUUID(), now);

		if (before == null) {
			viewer.connection.send(new ClientboundSetObjectivePacket(objective(now.title), ClientboundSetObjectivePacket.METHOD_ADD));
			viewer.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, objective(now.title)));
		} else if (!before.title.equals(now.title)) {
			viewer.connection.send(new ClientboundSetObjectivePacket(objective(now.title), ClientboundSetObjectivePacket.METHOD_CHANGE));
		}

		int old = before == null ? 0 : before.lines.size();

		// The number decides the order, and with another number of lines all of them are different.
		for (int i = 0; i < now.lines.size(); i++) {
			Line line = now.lines.get(i);

			if (old != now.lines.size() || !line.equals(before.lines.get(i))) {
				viewer.connection.send(new ClientboundSetScorePacket(owner(i), OBJECTIVE, now.lines.size() - i, Optional.of(line.text), Optional.of(new FixedFormat(line.value))));
			}
		}

		for (int i = now.lines.size(); i < old; i++) {
			viewer.connection.send(new ClientboundResetScorePacket(owner(i), OBJECTIVE));
		}
	}

	private void hide(ServerPlayer viewer) {
		Sidebar before = this.told.remove(viewer.getUUID());

		if (before != null) {
			viewer.connection.send(new ClientboundSetObjectivePacket(objective(before.title), ClientboundSetObjectivePacket.METHOD_REMOVE));
			// What Minecraft wanted to show there all along.
			viewer.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, this.omen.server.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR)));
		}
	}

	/** No player can have this name. */
	private static String owner(int line) {
		return "omen event " + line;
	}

	private static Objective objective(Component title) {
		return new Objective(NOWHERE, OBJECTIVE, ObjectiveCriteria.DUMMY, title, ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
	}

	/** If a sidebar of Minecraft must not take the place of this one. It is sent again when this one goes away. */
	public boolean replaces(ServerPlayer viewer, ClientboundSetDisplayObjectivePacket packet) {
		return packet.getSlot() == DisplaySlot.SIDEBAR && this.told.containsKey(viewer.getUUID()) && !OBJECTIVE.equals(packet.getObjectiveName());
	}

	public void left(UUID player) {
		this.told.remove(player);
	}

	/** Keeps the exact time. */
	public void stopping() {
		if (this.left > 0) {
			this.omen.saves.changed(this);
		}
	}

	@Override
	public void save() {
		JsonArray players = new JsonArray();
		this.entries.values().forEach(entry -> {
			JsonObject player = new JsonObject();
			player.addProperty("id", entry.id.toString());
			player.addProperty("name", entry.name);
			player.addProperty("shown", entry.shown);
			player.addProperty("points", entry.points);
			player.addProperty("out", entry.out);
			player.addProperty("byHand", entry.byHand);
			players.add(player);
		});
		JsonObject teams = new JsonObject();
		this.teamPoints.forEach(teams::addProperty);
		JsonObject json = new JsonObject();
		json.addProperty("on", this.on);
		json.addProperty("left", this.left);
		json.addProperty("paused", this.paused);
		json.addProperty("outs", this.outs);
		json.add("teams", teams);
		json.add("players", players);
		this.file.save(json);
	}
}
