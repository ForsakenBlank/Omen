package com.forsakenblank.omen.event;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Loadout;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** EVT-06: gives secret roles to random players. Only they and the host are told. */
public final class RoleDraw implements Savable {
	public static final int MOST_PLAYERS = 1000;
	public static final int MOST_LETTERS = 100;
	private static final int MOST_ROLES = 20;
	/** All of them have to be taken back later, and only so many are remembered. */
	private static final int MOST_LOADOUTS = 80;
	private static final int FADE = 10;

	private final OmenServer omen;
	private final JsonFile file;
	private final SecureRandom random = new SecureRandom();
	private final Map<String, DrawRole> roles = new LinkedHashMap<>();
	private final Map<UUID, Drawn> drawn = new LinkedHashMap<>();

	/**
	 * What someone got. Stays like this when the role is changed later.
	 *
	 * @param loadout the number for taking back what came with it, or 0
	 */
	public record Drawn(String player, DrawRole role, int loadout) {
	}

	/** @param problems what did not work, for the host */
	public record Result(int players, List<Component> problems) {
	}

	public RoleDraw(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("draw.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("roles")) {
					DrawRole role = DrawRole.read(element.getAsJsonObject());
					this.roles.put(role.id(), role);
				}

				for (JsonElement element : json.getAsJsonArray("drawn")) {
					JsonObject one = element.getAsJsonObject();
					this.drawn.put(UUID.fromString(one.get("id").getAsString()),
						new Drawn(one.get("player").getAsString(), DrawRole.read(one.getAsJsonObject("role")), one.get("given").getAsInt()));
				}
			} catch (RefusedException | RuntimeException e) {
				this.roles.clear();
				this.drawn.clear();
				this.file.keepBroken();
			}
		}
	}

	public Collection<DrawRole> roles() {
		return Collections.unmodifiableCollection(this.roles.values());
	}

	/** Who got what, by name. */
	public Map<UUID, Drawn> drawn() {
		return Collections.unmodifiableMap(this.drawn);
	}

	public DrawRole require(String id) throws RefusedException {
		DrawRole role = this.roles.get(id);

		if (role == null) {
			throw new RefusedException(Text.tr("draw.unknown", "There is no role called %s in the draw.", id));
		}

		return role;
	}

	// The list of roles

	/** @param count 0 for everyone who gets nothing else */
	public DrawRole add(Actor actor, String name, int count) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLE_DRAW);
		String clean = Names.check(name);
		String id = Names.id(clean);

		if (this.roles.containsKey(id)) {
			throw new RefusedException(Text.tr("draw.exists", "There already is a role called %s in the draw.", id));
		}

		if (this.roles.size() >= MOST_ROLES) {
			throw new RefusedException(Text.tr("draw.too_many", "There can be at most %s roles in the draw.", MOST_ROLES));
		}

		this.requireOneRest(count, id);
		DrawRole role = new DrawRole(id, clean, count, count == 0 ? LifeColour.GREEN : LifeColour.RED, "", "");
		this.roles.put(id, role);
		this.changed(actor, "draw role add", id, "", clean + " x " + count);
		return role;
	}

	private void requireOneRest(int count, String id) throws RefusedException {
		if (count == 0 && this.roles.values().stream().anyMatch(role -> role.count() == 0 && !role.id().equals(id))) {
			throw new RefusedException(Text.tr("draw.two_rests", "Only one role can be for everyone else."));
		}
	}

	public void remove(Actor actor, DrawRole role) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLE_DRAW);
		this.roles.remove(role.id());
		this.changed(actor, "draw role remove", role.id(), role.name(), "");
	}

	public void count(Actor actor, DrawRole role, int count) throws RefusedException {
		this.requireOneRest(count, role.id());
		this.change(actor, role, "count", String.valueOf(role.count()), String.valueOf(count), old -> old.withCount(count));
	}

	public void colour(Actor actor, DrawRole role, LifeColour colour) throws RefusedException {
		this.change(actor, role, "colour", role.colour().id(), colour.id(), old -> old.withColour(colour));
	}

	public void task(Actor actor, DrawRole role, String task) throws RefusedException {
		if (task.length() > MOST_LETTERS) {
			throw new RefusedException(Text.tr("show.length", "The text must have 1 to %s letters.", MOST_LETTERS));
		}

		this.change(actor, role, "text", role.task(), task.trim(), old -> old.withTask(task.trim()));
	}

	/** @param loadout null for none */
	public void loadout(Actor actor, DrawRole role, @Nullable Loadout loadout) throws RefusedException {
		String id = loadout == null ? "" : loadout.id();
		this.change(actor, role, "loadout", role.loadout(), id, old -> old.withLoadout(id));
	}

	private void change(Actor actor, DrawRole role, String what, String before, String after, UnaryOperator<DrawRole> change) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLE_DRAW);
		this.roles.put(role.id(), change.apply(role));
		this.changed(actor, "draw role " + what, role.id(), before, after);
	}

	private void changed(Actor actor, String action, String target, String before, String after) {
		this.omen.audit.record(actor, action, target, before, after);
		this.saved();
	}

	private void saved() {
		this.omen.saves.changed(this);
		this.omen.views.changed();
	}

	// Drawing

	public Result start(Actor actor, Audience audience) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLE_DRAW);

		if (this.roles.isEmpty()) {
			throw new RefusedException(Text.tr("draw.no_roles", "Add a role first, with %s.", Text.value("/omen draw add <count> <name>")));
		}

		List<ServerPlayer> players = new ArrayList<>(audience.players(this.omen).stream()
			.filter(player -> !this.omen.lives.isOut(player.getUUID()))
			.filter(player -> !actor.is(player.getUUID()) || this.omen.settings.get(EventSettings.DRAW_HOST))
			// The host sees who got what, so someone hidden from them cannot take part.
			.filter(player -> this.omen.identity.mayKnow(actor.player(), player))
			.toList());
		int needed = this.roles.values().stream().mapToInt(DrawRole::count).sum();

		if (players.size() < Math.max(1, needed)) {
			throw new RefusedException(Text.tr("draw.too_few", "The draw needs %s players, but only %s can take part.", Math.max(1, needed), players.size()));
		}

		Collections.shuffle(players, this.random);
		Map<ServerPlayer, DrawRole> chosen = new LinkedHashMap<>();
		int next = 0;
		DrawRole rest = null;

		for (DrawRole role : this.roles.values()) {
			if (role.count() == 0) {
				rest = role;
			}

			for (int i = 0; i < role.count(); i++) {
				chosen.put(players.get(next++), role);
			}
		}

		while (rest != null && next < players.size()) {
			chosen.put(players.get(next++), rest);
		}

		this.requireLoadouts(actor, chosen);
		List<Component> problems = new ArrayList<>(this.takeBack(actor));
		this.drawn.clear();
		// Not in the order they were drawn in, so that the list itself tells nothing.
		players.sort((one, two) -> one.getGameProfile().name().compareToIgnoreCase(two.getGameProfile().name()));

		for (ServerPlayer player : players) {
			DrawRole role = chosen.get(player);

			if (role != null) {
				this.drawn.put(player.getUUID(), new Drawn(player.getGameProfile().name(), role, this.giveLoadout(actor, player, role, problems)));
			}

			// Everyone gets a title at the same moment, so nobody can tell from it who has a role.
			this.tell(player, role);
		}

		// Without the names of who got what, because other admins may play along.
		this.omen.audit.record(actor, "role draw", audience.text(), "", players.size() + " players: "
			+ String.join(", ", this.roles.values().stream().map(role -> role.name() + " x " + (role.count() == 0 ? "rest" : role.count())).toList()));
		this.saved();
		return new Result(players.size(), problems);
	}

	/** Before anything is drawn, so that it either works for everyone or for nobody. */
	private void requireLoadouts(Actor actor, Map<ServerPlayer, DrawRole> chosen) throws RefusedException {
		long count = chosen.values().stream().filter(role -> !role.loadout().isEmpty()).count();

		if (count == 0) {
			return;
		}

		this.omen.permissions.require(actor, AdminTool.LOADOUTS);
		this.omen.permissions.require(actor, AdminTool.ACCESS);

		if (count > MOST_LOADOUTS) {
			throw new RefusedException(Text.tr("draw.too_many_loadouts", "At most %s players can get a loadout in one draw.", MOST_LOADOUTS));
		}

		for (DrawRole role : chosen.values()) {
			if (!role.loadout().isEmpty()) {
				this.omen.loadouts.require(role.loadout());
			}
		}
	}

	private int giveLoadout(Actor actor, ServerPlayer player, DrawRole role, List<Component> problems) {
		if (role.loadout().isEmpty()) {
			return 0;
		}

		try {
			return this.omen.loadouts.applyToPlayer(actor, this.omen.loadouts.require(role.loadout()), player.nameAndId()).number();
		} catch (RefusedException e) {
			// Such as the owner, who has everything already.
			problems.add(Text.tr("draw.no_loadout", "%s did not get the loadout: %s", player.getGameProfile().name(), e.reason()));
			return 0;
		}
	}

	private void tell(ServerPlayer player, @Nullable DrawRole role) {
		Component title = role == null ? Text.tr("draw.nothing", "No special role").withStyle(ChatFormatting.GRAY) : role.displayName();
		Component under = role == null || role.task().isEmpty() ? Text.tr("draw.secret", "Only you can see this") : Component.literal(role.task());
		Announcements.title(List.of(player), title, under, FADE, MovementService.ticks(this.omen.settings.get(EventSettings.TITLE_TIME)),
			this.omen.settings.get(EventSettings.TITLE_SOUND).sound(), 1);
		player.sendSystemMessage(this.describe(role));
	}

	private Component describe(@Nullable DrawRole role) {
		if (role == null) {
			return Text.tr("draw.you_nothing", "You did not get a special role.");
		}

		Component text = Text.tr("draw.you", "Your secret role: %s", role.displayName());
		return role.task().isEmpty() ? text : Component.empty().append(text).append(". ").append(Component.literal(role.task()));
	}

	/** What a player can look up about themselves. */
	public Component own(ServerPlayer player) {
		Drawn own = this.drawn.get(player.getUUID());
		return this.describe(own == null ? null : own.role());
	}

	/** Ends the roles, and takes back the loadouts that came with them. Gives what did not work. */
	public List<Component> clear(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLE_DRAW);

		if (this.drawn.isEmpty()) {
			throw new RefusedException(Text.tr("draw.nobody", "Nobody has a role from a draw."));
		}

		if (this.drawn.values().stream().anyMatch(one -> one.loadout() != 0)) {
			this.omen.permissions.require(actor, AdminTool.LOADOUTS);
			this.omen.permissions.require(actor, AdminTool.ACCESS);
		}

		int count = this.drawn.size();
		List<Component> problems = this.takeBack(actor);
		this.drawn.clear();
		this.omen.audit.record(actor, "role draw clear", "", count + " players", "");
		this.saved();
		return problems;
	}

	private List<Component> takeBack(Actor actor) {
		List<Component> problems = new ArrayList<>();

		for (Drawn one : this.drawn.values()) {
			if (one.loadout() == 0) {
				continue;
			}

			try {
				int skipped = this.omen.loadouts.undo(actor, one.loadout());

				if (skipped > 0) {
					problems.add(Text.tr("draw.kept", "%s keeps a part of the loadout, because someone changed it since.", one.player()));
				}
			} catch (RefusedException e) {
				problems.add(Text.tr("draw.not_taken", "The loadout of %s was not taken back: %s", one.player(), e.reason()));
			}
		}

		return problems;
	}

	/** Someone who left before the title was gone may have missed it. */
	public void joined(ServerPlayer player) {
		if (this.drawn.containsKey(player.getUUID())) {
			player.sendSystemMessage(this.own(player));
		}
	}

	@Override
	public void save() {
		JsonArray roleJson = new JsonArray();
		this.roles.values().forEach(role -> roleJson.add(role.write()));
		JsonArray drawnJson = new JsonArray();
		this.drawn.forEach((id, one) -> {
			JsonObject json = new JsonObject();
			json.addProperty("id", id.toString());
			json.addProperty("player", one.player());
			json.add("role", one.role().write());
			json.addProperty("given", one.loadout());
			drawnJson.add(json);
		});
		JsonObject json = new JsonObject();
		json.add("roles", roleJson);
		json.add("drawn", drawnJson);
		this.file.save(json);
	}
}
