package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.Announcer;
import com.forsakenblank.omen.event.Audience;
import com.forsakenblank.omen.event.DrawRole;
import com.forsakenblank.omen.event.EventBoard;
import com.forsakenblank.omen.event.Poll;
import com.forsakenblank.omen.event.Polls;
import com.forsakenblank.omen.event.RoleDraw;
import com.forsakenblank.omen.event.snapshot.Snapshot;
import com.forsakenblank.omen.event.snapshot.Snapshots;
import com.forsakenblank.omen.event.team.EventTeam;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Loadout;
import com.forsakenblank.omen.setting.DurationType;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.players.NameAndId;

/** Titles, the scoreboard and timer, role draws, snapshots and polls. */
final class EventCommands {
	private static final String GROUP = "group";
	private static final String TEXT = "text";
	private static final String TIME = "time";
	private static final String NUMBER = "number";
	private static final String SOUND = "sound";
	private static final String PITCH = "pitch";
	private static final String WHO = "who";
	private static final String POINTS = "points";
	private static final String ROLE = "role";
	private static final String COLOUR = "colour";
	private static final String LOADOUT = "loadout";
	private static final String SNAPSHOT = "snapshot";
	private static final String PLAYER = "player";
	private static final String TEAM = "team.";
	private static final String STAY = "stay";
	private static final String NONE = "none";
	private static final DurationType TIMES = new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(30));

	private EventCommands() {
	}

	/** Everyone, a team, a role, an arena or a player. */
	private static RequiredArgumentBuilder<CommandSourceStack, String> group() {
		return CommandTools.word(GROUP, call -> Stream.concat(Audience.groups(call.omen()).map(Audience::text), CommandTools.onlineNames(call)));
	}

	private static Audience audience(CommandCall call) throws RefusedException {
		return Audience.parse(call.omen(), call.text(GROUP));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> time(String... more) {
		return CommandTools.word(TIME, call -> Stream.concat(Stream.of(more), Stream.of("10s", "30s", "1m", "5m", "15m")));
	}

	/** Gives 0 for a word that means that it does not end by itself. */
	private static long readTime(CommandCall call) throws RefusedException {
		return call.id(TIME).equals(STAY) ? 0 : TIMES.parse(call.text(TIME));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Integer> number() {
		return Commands.argument(NUMBER, IntegerArgumentType.integer(1));
	}

	// Titles, boss bars, countdowns and sounds

	static LiteralArgumentBuilder<CommandSourceStack> show() {
		return Commands.literal("show").requires(CommandTools.has(AdminTool.TITLES))
			.executes(CommandTools.admin(EventCommands::listShows))
			.then(Commands.literal("title").then(group().then(CommandTools.rest(TEXT).executes(CommandTools.admin(call ->
				call.reply(Text.tr("show.title_sent", "%s players got the title.", call.omen().announcer.title(call.actor(), audience(call), call.text(TEXT)))))))))
			.then(Commands.literal("bar").then(group().then(time(STAY).then(CommandTools.rest(TEXT).executes(CommandTools.admin(call -> {
				Announcer.Show show = call.omen().announcer.bar(call.actor(), audience(call), readTime(call), call.text(TEXT));
				call.reply(Text.tr("show.bar_on", "The boss bar is there. Take it away with %s.", Text.value("/omen show stop " + show.number())));
			}))))))
			.then(Commands.literal("countdown").then(group().then(time()
				.executes(CommandTools.admin(call -> countdown(call, "")))
				.then(CommandTools.rest(TEXT).executes(CommandTools.admin(call -> countdown(call, call.text(TEXT))))))))
			.then(Commands.literal("sound").then(group().then(Commands.argument(SOUND, IdentifierArgument.id()).suggests(SuggestionProviders.cast(SuggestionProviders.AVAILABLE_SOUNDS))
				.executes(CommandTools.admin(call -> sound(call, 1)))
				.then(Commands.argument(PITCH, FloatArgumentType.floatArg(0.5F, 2)).executes(CommandTools.admin(call -> sound(call, FloatArgumentType.getFloat(call.context(), PITCH))))))))
			.then(Commands.literal("stop")
				.executes(CommandTools.admin(call -> stopShow(call, 0)))
				.then(number().executes(CommandTools.admin(call -> stopShow(call, call.number(NUMBER))))));
	}

	private static void countdown(CommandCall call, String text) throws RefusedException {
		Announcer.Show show = call.omen().announcer.countdown(call.actor(), audience(call), TIMES.parse(call.text(TIME)), text);
		call.reply(Text.tr("show.countdown_on", "The countdown runs. Stop it with %s.", Text.value("/omen show stop " + show.number())));
	}

	private static void sound(CommandCall call, float pitch) throws RefusedException {
		Identifier id = IdentifierArgument.getId(call.context(), SOUND);
		var sound = BuiltInRegistries.SOUND_EVENT.get(id);

		if (sound.isEmpty()) {
			throw new RefusedException(Text.tr("show.no_sound", "Minecraft has no sound called %s.", id.toString()));
		}

		call.reply(Text.tr("show.sound_sent", "%s players heard it.", call.omen().announcer.sound(call.actor(), audience(call), sound.get(), pitch)));
	}

	private static void stopShow(CommandCall call, int number) throws RefusedException {
		int stopped = call.omen().announcer.stop(call.actor(), number);
		call.reply(Text.tr("show.stopped", "Stopped %s.", stopped));
	}

	private static void listShows(CommandCall call) {
		if (call.omen().announcer.shows().isEmpty()) {
			call.reply(Text.tr("show.none", "No boss bar or countdown is running."));
		}

		call.omen().announcer.shows().forEach(show -> call.reply(Component.literal("#" + show.number() + " ").append(Text.value(show.text()))
			.append(Text.muted(Component.literal(", ").append(show.audience().describe()).append(show.left() < 0 ? "" : ", " + DurationType.secondsLeft(show.left()))))));
	}

	// Scoreboard and timer

	static LiteralArgumentBuilder<CommandSourceStack> score() {
		return Commands.literal("score").requires(CommandTools.has(AdminTool.SCOREBOARD))
			.executes(CommandTools.admin(EventCommands::listScores))
			.then(Commands.literal("on").executes(CommandTools.admin(call -> switchBoard(call, true))))
			.then(Commands.literal("off").executes(CommandTools.admin(call -> switchBoard(call, false))))
			.then(Commands.literal("add").then(points(1, true)))
			.then(Commands.literal("take").then(points(-1, true)))
			.then(Commands.literal("set").then(points(1, false)))
			.then(Commands.literal("out").then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
				NameAndId target = call.player(PLAYER);
				call.omen().board.out(call.actor(), target, true);
				call.reply(Text.tr("board.out", "%s is out and keeps their place.", target.name()));
			}))))
			.then(Commands.literal("in").then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
				NameAndId target = call.player(PLAYER);
				call.omen().board.out(call.actor(), target, false);
				call.reply(Text.tr("board.in", "%s is in it again.", target.name()));
			}))))
			.then(Commands.literal("remove").then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
				NameAndId target = call.player(PLAYER);
				call.omen().board.remove(call.actor(), target);
				call.reply(Text.tr("board.removed", "%s is no longer in the list. While the sidebar is on, players who are here come back with 0 points.", target.name()));
			}))))
			.then(Commands.literal("reset").executes(CommandTools.admin(call -> {
				call.omen().board.reset(call.actor());
				call.reply(Text.tr("board.reset", "Everyone starts at 0 points again."));
			})));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> points(int sign, boolean add) {
		return CommandTools.word(WHO, call -> Stream.concat(CommandTools.onlineNames(call), call.omen().teams.all().stream().map(team -> TEAM + team.id())))
			.then(Commands.argument(POINTS, IntegerArgumentType.integer(add ? 1 : -EventBoard.MOST_POINTS, EventBoard.MOST_POINTS)).executes(CommandTools.admin(call -> {
				String who = call.text(WHO);
				int points = sign * call.number(POINTS);
				int now;
				String name;

				if (who.toLowerCase(Locale.ROOT).startsWith(TEAM)) {
					EventTeam team = call.omen().teams.require(call.id(WHO).substring(TEAM.length()));
					now = call.omen().board.points(call.actor(), team, points, add);
					name = team.name();
				} else {
					NameAndId target = call.player(WHO);
					now = call.omen().board.points(call.actor(), target, points, add);
					name = target.name();
				}

				call.reply(Text.tr("board.points", "%s has %s points now.", name, now));
			})));
	}

	private static void switchBoard(CommandCall call, boolean on) throws RefusedException {
		call.omen().board.switchOn(call.actor(), on);
		call.reply(on
			? Text.tr("board.on", "Everyone sees the sidebar now.")
			: Text.tr("board.off", "The sidebar is off. The points are kept."));
	}

	private static void listScores(CommandCall call) {
		List<EventBoard.Place> places = call.omen().board.places();
		boolean real = call.omen().identity.seesThrough(call.actor());
		call.reply(Text.title(Text.tr("board.title", "Scoreboard")));

		if (call.omen().board.timeLeft() > 0) {
			call.reply(CommandTools.line(Text.tr("board.time", "Time left"), Text.value(EventBoard.clock(call.omen().board.timeLeft()))));
		}

		if (places.isEmpty()) {
			call.reply(Text.muted(Text.tr("board.empty", "Nobody is in the list yet. Switch it on with %s.", Text.value("/omen score on"))));
		}

		for (int i = 0; i < places.size(); i++) {
			EventBoard.Place place = places.get(i);
			Component line = Component.literal(EventBoard.ordinal(i + 1) + " ").append(real ? place.name() : place.shown()).append(": ")
				.append(Text.tr("board.entry", "%s points", place.points()));
			call.reply(place.isOut() ? Text.muted(line) : line);
		}
	}

	static LiteralArgumentBuilder<CommandSourceStack> timer() {
		return Commands.literal("timer").requires(CommandTools.has(AdminTool.SCOREBOARD))
			.executes(CommandTools.admin(EventCommands::showTimer))
			.then(Commands.literal("start").then(time().executes(CommandTools.admin(call -> {
				call.omen().board.startTimer(call.actor(), TIMES.parse(call.text(TIME)));
				showTimer(call);

				if (!call.omen().board.isOn()) {
					call.reply(Text.muted(Text.tr("timer.hidden", "Players see it when the sidebar is on: %s", Text.value("/omen score on"))));
				}
			}))))
			.then(Commands.literal("add").then(time().executes(CommandTools.admin(call -> {
				call.omen().board.addTime(call.actor(), TIMES.parse(call.text(TIME)));
				showTimer(call);
			}))))
			.then(Commands.literal("take").then(time().executes(CommandTools.admin(call -> {
				call.omen().board.addTime(call.actor(), -TIMES.parse(call.text(TIME)));
				showTimer(call);
			}))))
			.then(Commands.literal("pause").executes(CommandTools.admin(call -> {
				call.omen().board.pauseTimer(call.actor(), true);
				showTimer(call);
			})))
			.then(Commands.literal("resume").executes(CommandTools.admin(call -> {
				call.omen().board.pauseTimer(call.actor(), false);
				showTimer(call);
			})))
			.then(Commands.literal("stop").executes(CommandTools.admin(call -> {
				call.omen().board.stopTimer(call.actor());
				call.reply(Text.tr("timer.stopped", "The timer is gone."));
			})));
	}

	private static void showTimer(CommandCall call) {
		EventBoard board = call.omen().board;
		call.reply(board.timeLeft() == 0 ? Text.tr("timer.nothing", "There is no timer.")
			: board.isPaused() ? Text.tr("timer.paused", "The timer is paused at %s.", EventBoard.clock(board.timeLeft()))
			: Text.tr("timer.left", "The timer ends in %s.", EventBoard.clock(board.timeLeft())));
	}

	// Role draw

	static LiteralArgumentBuilder<CommandSourceStack> draw() {
		return Commands.literal("draw").requires(CommandTools.has(AdminTool.ROLE_DRAW))
			.executes(CommandTools.admin(EventCommands::listRoles))
			.then(Commands.literal("add").then(count().then(CommandTools.rest(TEXT).executes(CommandTools.admin(call -> {
				DrawRole role = call.omen().draw.add(call.actor(), call.text(TEXT), readCount(call));
				call.reply(Text.tr("draw.added", "%s is in the draw. Tell them what to do with %s.", role.displayName(), Text.value("/omen draw text " + role.id() + " <text>")));
			})))))
			.then(Commands.literal("remove").then(drawRole().executes(CommandTools.admin(call -> {
				DrawRole role = findRole(call);
				call.omen().draw.remove(call.actor(), role);
				call.reply(Text.tr("draw.removed", "%s is no longer in the draw.", role.displayName()));
			}))))
			.then(Commands.literal("count").then(drawRole().then(count().executes(CommandTools.admin(call -> {
				call.omen().draw.count(call.actor(), findRole(call), readCount(call));
				changedRole(call);
			})))))
			.then(Commands.literal("colour").then(drawRole().then(CommandTools.word(COLOUR, call -> Arrays.stream(LifeColour.values()).map(LifeColour::id)).executes(CommandTools.admin(call -> {
				call.omen().draw.colour(call.actor(), findRole(call), TeamCommands.COLOURS.parse(call.id(COLOUR)));
				changedRole(call);
			})))))
			.then(Commands.literal("text").then(drawRole()
				.executes(CommandTools.admin(call -> {
					call.omen().draw.task(call.actor(), findRole(call), "");
					changedRole(call);
				}))
				.then(CommandTools.rest(TEXT).executes(CommandTools.admin(call -> {
					call.omen().draw.task(call.actor(), findRole(call), call.text(TEXT));
					changedRole(call);
				})))))
			.then(Commands.literal("loadout").then(drawRole().then(CommandTools.word(LOADOUT, call -> Stream.concat(Stream.of(NONE), call.omen().loadouts.all().stream().map(Loadout::id)))
				.executes(CommandTools.admin(call -> {
					String id = call.id(LOADOUT);
					call.omen().draw.loadout(call.actor(), findRole(call), id.equals(NONE) ? null : call.omen().loadouts.require(id));
					changedRole(call);
				})))))
			.then(Commands.literal("start")
				.executes(CommandTools.admin(call -> startDraw(call, Audience.EVERYONE)))
				.then(group().executes(CommandTools.admin(call -> startDraw(call, audience(call))))))
			.then(Commands.literal("who").executes(CommandTools.admin(EventCommands::listDrawn)))
			.then(Commands.literal("clear").executes(CommandTools.admin(call -> {
				List<Component> problems = call.omen().draw.clear(call.actor());
				call.reply(Text.tr("draw.cleared", "The secret roles are over."));
				problems.forEach(problem -> call.reply(Text.bad(problem)));
			})));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> count() {
		return CommandTools.word(NUMBER, call -> Stream.of("1", "2", "3", "rest"));
	}

	private static int readCount(CommandCall call) throws RefusedException {
		String typed = call.id(NUMBER);

		if (typed.equals("rest")) {
			return 0;
		}

		if (!typed.matches("\\d{1,4}") || Integer.parseInt(typed) < 1 || Integer.parseInt(typed) > RoleDraw.MOST_PLAYERS) {
			throw new RefusedException(Text.tr("draw.bad_count", "Type how many players get it, from 1 to %s, or rest for everyone else.", RoleDraw.MOST_PLAYERS));
		}

		return Integer.parseInt(typed);
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> drawRole() {
		return CommandTools.word(ROLE, call -> call.omen().draw.roles().stream().map(DrawRole::id));
	}

	private static DrawRole findRole(CommandCall call) throws RefusedException {
		return call.omen().draw.require(call.id(ROLE));
	}

	private static void changedRole(CommandCall call) throws RefusedException {
		call.reply(Text.tr("draw.changed", "Changed %s.", findRole(call).displayName()));
	}

	private static Component describeCount(DrawRole role) {
		return role.count() == 0 ? Text.tr("draw.rest", "everyone else") : Component.literal(String.valueOf(role.count()));
	}

	private static void listRoles(CommandCall call) {
		if (call.omen().draw.roles().isEmpty()) {
			call.reply(Text.tr("draw.no_roles", "Add a role first, with %s.", Text.value("/omen draw add <count> <name>")));
			return;
		}

		call.reply(Text.title(Text.tr("draw.title", "Roles in the draw")));

		for (DrawRole role : call.omen().draw.roles()) {
			call.reply(Component.literal("- ").append(role.displayName()).append(Text.muted(Component.literal(" x ").append(describeCount(role))))
				.append(role.task().isEmpty() ? "" : ": " + role.task())
				.append(role.loadout().isEmpty() ? Component.empty() : Text.muted(Component.literal(" ").append(Text.tr("draw.with_loadout", "(with the loadout %s)", role.loadout())))));
		}
	}

	private static void startDraw(CommandCall call, Audience audience) throws RefusedException {
		RoleDraw.Result result = call.omen().draw.start(call.actor(), audience);
		call.reply(Text.tr("draw.started", "%s players were told their role. See who got what with %s.", result.players(), Text.value("/omen draw who")));
		result.problems().forEach(problem -> call.reply(Text.bad(problem)));
	}

	private static void listDrawn(CommandCall call) throws RefusedException {
		Map<UUID, RoleDraw.Drawn> drawn = call.omen().draw.drawn();

		if (drawn.isEmpty()) {
			throw new RefusedException(Text.tr("draw.nobody", "Nobody has a role from a draw."));
		}

		call.reply(Text.title(Text.tr("draw.who", "Who got what")));
		drawn.values().forEach(one -> call.reply(CommandTools.line(Text.plain(one.player()), one.role().displayName())));
	}

	/** For everyone, about themselves. */
	static LiteralArgumentBuilder<CommandSourceStack> myRole() {
		return Commands.literal("myrole").executes(CommandTools.run(call -> call.reply(call.omen().draw.own(call.actor().requirePlayer()))));
	}

	// Snapshots

	static LiteralArgumentBuilder<CommandSourceStack> snapshot() {
		return Commands.literal("snapshot").requires(CommandTools.has(AdminTool.SNAPSHOTS))
			.executes(CommandTools.admin(EventCommands::listSnapshots))
			.then(Commands.literal("list").executes(CommandTools.admin(EventCommands::listSnapshots)))
			.then(Commands.literal("save").then(group()
				.executes(CommandTools.admin(call -> takeSnapshot(call, "")))
				.then(CommandTools.rest(TEXT).executes(CommandTools.admin(call -> takeSnapshot(call, call.text(TEXT)))))))
			.then(Commands.literal("restore").then(snapshots()
				.executes(CommandTools.admin(call -> given(call, call.omen().snapshots.giveBack(call.actor(), findSnapshot(call)))))
				.then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> given(call, call.omen().snapshots.giveBack(call.actor(), findSnapshot(call), call.player(PLAYER))))))))
			.then(Commands.literal("cancel").then(snapshots().executes(CommandTools.admin(call -> {
				call.omen().snapshots.stopWaiting(call.actor(), findSnapshot(call));
				call.reply(Text.tr("snapshot.not_waiting", "Players who are not here no longer get their things back when they join. You can still restore them later."));
			}))))
			.then(Commands.literal("delete").then(snapshots()
				.executes(CommandTools.admin(call -> deleteSnapshot(call, false)))
				.then(Commands.literal("confirm").executes(CommandTools.admin(call -> deleteSnapshot(call, true))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> snapshots() {
		return CommandTools.word(SNAPSHOT, call -> call.omen().snapshots.all().stream().map(Snapshot::id));
	}

	private static Snapshot findSnapshot(CommandCall call) throws RefusedException {
		return call.omen().snapshots.require(call.id(SNAPSHOT));
	}

	private static void takeSnapshot(CommandCall call, String name) throws RefusedException {
		CommandTools.whenRead(call, call.omen().snapshots.take(call.actor(), audience(call), name),
			Text.tr("snapshot.failed", "The snapshot could not be saved, so there is none. The server log has the details."), taken -> {
				call.reply(Text.tr("snapshot.saved", "Saved %s players. Give everything back with %s.", taken.snapshot().players().size(),
					Text.value("/omen snapshot restore " + taken.snapshot().id())));

				if (!taken.skipped().isEmpty()) {
					call.reply(Text.bad(Text.tr("snapshot.skipped", "Not saved, because they are dead right now: %s", String.join(", ", taken.skipped()))));
				}
			});
	}

	private static void given(CommandCall call, Snapshots.Given given) {
		call.reply(Text.tr("snapshot.given", "%s players have their things back.", given.now()));

		if (given.later() > 0) {
			call.reply(Text.tr("snapshot.later", "%s more get them when they join or respawn.", given.later()));
		}

		if (given.before() > 0) {
			call.reply(Text.muted(Text.tr("snapshot.before", "%s had them back already.", given.before())));
		}
	}

	private static void deleteSnapshot(CommandCall call, boolean sure) throws RefusedException {
		Snapshot snapshot = findSnapshot(call);
		call.omen().snapshots.delete(call.actor(), snapshot, sure);
		call.reply(Text.tr("snapshot.deleted", "Deleted the snapshot %s.", Text.value(snapshot.name())));
	}

	private static void listSnapshots(CommandCall call) {
		if (call.omen().snapshots.all().isEmpty()) {
			call.reply(Text.tr("snapshot.none", "There are no snapshots yet. Make one with %s.", Text.value("/omen snapshot save all")));
			return;
		}

		call.reply(Text.title(Text.tr("snapshot.list", "Snapshots")));
		call.omen().snapshots.all().forEach(snapshot -> call.reply(Component.literal("- ")
			.append(Text.clickable(Text.value(snapshot.name()), "/omen snapshot restore " + snapshot.id(), Text.tr("click.type", "Click to type this command")))
			.append(Text.muted(Component.literal(" (" + snapshot.id() + ", " + CommandTimes.show(Instant.ofEpochMilli(snapshot.time())) + "), ")
				.append(Text.tr("snapshot.entry", "%s of %s have their things back", snapshot.given().size(), snapshot.players().size()))))));
	}

	// Polls

	static LiteralArgumentBuilder<CommandSourceStack> poll() {
		return Commands.literal("poll").requires(CommandTools.has(AdminTool.POLLS))
			.executes(CommandTools.admin(EventCommands::listPolls))
			.then(Commands.literal("start").then(group().then(time(STAY).then(CommandTools.rest(TEXT)
				.suggests(CommandTools.suggest(call -> Stream.of("Play again? | Yes | No")))
				.executes(CommandTools.admin(call -> {
					Poll poll = call.omen().polls.start(call.actor(), audience(call), readTime(call), call.text(TEXT));
					call.reply(Text.tr("poll.started", "The poll is open. End it with %s.", Text.value("/omen poll end " + poll.number())));
				}))))))
			.then(Commands.literal("results").then(number().executes(CommandTools.admin(call -> {
				Polls polls = call.omen().polls;
				polls.results(polls.require(call.number(NUMBER))).forEach(call::reply);
			}))))
			.then(Commands.literal("end").then(number().executes(CommandTools.admin(call -> {
				Polls polls = call.omen().polls;
				Poll poll = polls.require(call.number(NUMBER));
				polls.stop(call.actor(), poll);
				call.reply(Text.tr("poll.ended", "The poll is over: %s", poll.question()));
			}))));
	}

	private static void listPolls(CommandCall call) {
		if (call.omen().polls.all().isEmpty()) {
			call.reply(Text.tr("poll.nothing", "There were no polls yet. Start one with %s.", Text.value("/omen poll start all 1m Play again? | Yes | No")));
			return;
		}

		call.omen().polls.all().forEach(poll -> call.reply(Component.literal("#" + poll.number() + " ").append(Text.value(poll.question()))
			.append(Text.muted(Component.literal(", ").append(poll.isOpen() ? Text.tr("poll.open", "open") : Text.tr("poll.closed", "over"))
				.append(", ").append(Text.tr("poll.votes", "%s votes", poll.votes().size()))))));
	}

	/** Has no requirement at all, because Minecraft would ask before every click otherwise. The poll itself knows who may vote. */
	static LiteralArgumentBuilder<CommandSourceStack> vote() {
		return Commands.literal("vote").then(number().then(Commands.argument("answer", IntegerArgumentType.integer(1)).executes(CommandTools.run(call -> {
			Polls polls = call.omen().polls;
			int number = call.number(NUMBER);
			String answer = polls.vote(call.actor().requirePlayer(), number, call.number("answer"));
			call.reply(Text.tr("poll.voted", "You voted for %s.", Text.value(answer)));

			if (polls.showsVotes(polls.require(number), call.actor())) {
				polls.results(polls.require(number)).forEach(call::reply);
			}
		}))));
	}
}
