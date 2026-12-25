package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.LivingEntity;

import org.jspecify.annotations.Nullable;

/** EVT-01: who is in which team. The chat is in {@link TeamChat}, and the chest in {@link TeamChests}. */
public final class Teams implements Savable {
	private static final int MOST_TEAMS = 50;
	/** So that a new team looks different from the others without choosing a colour. */
	private static final List<LifeColour> FIRST_COLOURS = List.of(LifeColour.RED, LifeColour.BLUE, LifeColour.GREEN, LifeColour.YELLOW,
		LifeColour.AQUA, LifeColour.LIGHT_PURPLE, LifeColour.GOLD, LifeColour.DARK_GREEN, LifeColour.DARK_PURPLE, LifeColour.WHITE);

	private final OmenServer omen;
	private final JsonFile file;
	private final Map<String, EventTeam> teams = new TreeMap<>();

	public Teams(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("teams.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("teams")) {
					EventTeam team = EventTeam.read(element.getAsJsonObject());
					this.teams.put(team.id(), team);
				}
			} catch (RefusedException | RuntimeException e) {
				this.teams.clear();
				this.file.keepBroken();
			}
		}
	}

	public Collection<EventTeam> all() {
		return Collections.unmodifiableCollection(this.teams.values());
	}

	public EventTeam require(String id) throws RefusedException {
		EventTeam team = this.teams.get(id);

		if (team == null) {
			throw new RefusedException(Text.tr("team.unknown", "There is no team called %s.", id));
		}

		return team;
	}

	/** If this team was not deleted. */
	boolean exists(EventTeam team) {
		return this.teams.get(team.id()) == team;
	}

	/** The team of a player, or null. */
	public @Nullable EventTeam of(UUID player) {
		for (EventTeam team : this.teams.values()) {
			if (team.members.containsKey(player)) {
				return team;
			}
		}

		return null;
	}

	/** The team of the player with this name, for someone who passes for them. */
	private @Nullable EventTeam ofName(String name) {
		return this.teams.values().stream().filter(team -> team.members.values().stream().anyMatch(name::equalsIgnoreCase)).findFirst().orElse(null);
	}

	public boolean areTogether(UUID one, UUID two) {
		EventTeam team = this.of(one);
		return team != null && team.members.containsKey(two);
	}

	// Names

	/** If teams change how names look right now. */
	public boolean changeNames() {
		return !this.teams.isEmpty();
	}

	/**
	 * The team that others see a player in.
	 *
	 * @param borrowed the name of the player they pass for, or null
	 */
	public @Nullable EventTeam shown(UUID player, @Nullable String borrowed) {
		return this.teams.isEmpty() ? null : borrowed == null ? this.of(player) : this.ofName(borrowed);
	}

	/** The colour of a name, when the lives would give it this one. */
	public @Nullable ChatFormatting colour(@Nullable EventTeam team, @Nullable ChatFormatting life) {
		return team != null && (life == null || this.omen.settings.get(EventSettings.TEAM_COLOURS)) ? team.colour().formatting() : life;
	}

	/** What goes before a name, or null for nothing. */
	public @Nullable Component tag(@Nullable EventTeam team) {
		return team != null && this.omen.settings.get(EventSettings.TEAM_TAGS) ? team.tag() : null;
	}

	// Friendly fire

	/** Why one player cannot hurt another, or null when they can. */
	public @Nullable Component refusal(ServerPlayer attacker, LivingEntity victim) {
		EventTeam team = this.teams.isEmpty() || !(victim instanceof ServerPlayer) ? null : this.of(attacker.getUUID());
		return team != null && !team.friendlyFire && team.members.containsKey(victim.getUUID())
			? Text.tr("team.no_friendly_fire", "You cannot hurt your own team.")
			: null;
	}

	// Changes

	public EventTeam create(Actor actor, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		String clean = Names.check(name);
		String id = Names.id(clean);

		if (this.teams.containsKey(id)) {
			throw new RefusedException(Text.tr("team.exists", "There already is a team called %s.", id));
		}

		if (this.teams.size() >= MOST_TEAMS) {
			throw new RefusedException(Text.tr("team.too_many", "There can be at most %s teams.", MOST_TEAMS));
		}

		EventTeam team = new EventTeam(id, UUID.randomUUID(), clean, this.freeColour(clean));
		this.teams.put(id, team);
		this.changed(actor, "team create", team, "", clean);
		return team;
	}

	/** The colour with the same name as the team, or the first one that no other team has. */
	private LifeColour freeColour(String name) {
		for (LifeColour colour : LifeColour.values()) {
			if (colour.label().equalsIgnoreCase(name)) {
				return colour;
			}
		}

		return FIRST_COLOURS.stream()
			.filter(colour -> this.teams.values().stream().noneMatch(team -> team.colour == colour))
			.findFirst()
			.orElse(LifeColour.WHITE);
	}

	/** Only {@link TeamChests#delete} calls this, because the chest has to go too. */
	void delete(Actor actor, EventTeam team) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		this.teams.remove(team.id());
		this.changed(actor, "team delete", team, team.members.size() + " players", "");
	}

	public void rename(Actor actor, EventTeam team, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		String before = team.name;
		team.name = Names.check(name);
		this.changed(actor, "team rename", team, before, team.name);
	}

	public void colour(Actor actor, EventTeam team, LifeColour colour) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		String before = team.colour.id();
		team.colour = colour;
		this.changed(actor, "team colour", team, before, colour.id());
	}

	public void friendlyFire(Actor actor, EventTeam team, boolean on) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		String before = team.friendlyFire ? "on" : "off";
		team.friendlyFire = on;
		this.changed(actor, "team friendly fire", team, before, on ? "on" : "off");
	}

	/** Takes them out of the team they are in now. */
	public void add(Actor actor, EventTeam team, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		EventTeam before = this.of(target.id());

		if (before == team) {
			throw new RefusedException(Text.tr("team.already_in", "%s already is in %s.", target.name(), team.name));
		}

		if (before != null) {
			before.members.remove(target.id());
		}

		team.members.put(target.id(), target.name());
		this.changed(actor, "team add", team, before == null ? "" : target.name() + " from " + before.id(), target.name());
		this.tell(actor, target, Text.tr("team.you_joined", "You are in the team %s now.", team.displayName()));
	}

	public EventTeam remove(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		EventTeam team = this.of(target.id());

		if (team == null) {
			throw new RefusedException(Text.tr("team.not_in", "%s is not in a team.", target.name()));
		}

		team.members.remove(target.id());
		this.changed(actor, "team remove", team, target.name(), "");
		this.tell(actor, target, Text.tr("team.you_left", "You are no longer in the team %s.", team.displayName()));
		return team;
	}

	public void clear(Actor actor, EventTeam team) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.TEAMS);
		String before = String.join(", ", team.members.values());
		team.members.clear();
		this.changed(actor, "team clear", team, before, "");
	}

	private void tell(Actor actor, NameAndId target, Component message) {
		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(target.id());

		if (player != null && !actor.is(target.id())) {
			player.sendSystemMessage(message);
		}
	}

	private void changed(Actor actor, String action, EventTeam team, String before, String after) {
		this.omen.audit.record(actor, action, team.id(), before, after);
		this.omen.saves.changed(this);
		this.omen.identity.changed();
		this.omen.views.changed();
		this.omen.board.changed();
	}

	/** Names can change while a player is away. */
	public void joined(ServerPlayer player) {
		EventTeam team = this.of(player.getUUID());
		String name = player.getGameProfile().name();

		if (team != null && !name.equals(team.members.put(player.getUUID(), name))) {
			this.omen.saves.changed(this);
			this.omen.views.changed();
		}
	}

	@Override
	public void save() {
		JsonArray list = new JsonArray();
		this.teams.values().forEach(team -> list.add(team.write()));
		JsonObject json = new JsonObject();
		json.add("teams", list);
		this.file.save(json);
	}
}
