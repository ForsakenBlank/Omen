package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

import org.jspecify.annotations.Nullable;

/** The loadouts of this world, and the last times one was given to someone, so that it can be taken back. */
public final class LoadoutStore implements Savable {
	private static final int MAX_LOADOUTS = 100;
	/** Enough for everyone in a role draw, so that all of it can be taken back. */
	private static final int MAX_HISTORY = 100;

	private final OmenServer omen;
	private final JsonFile file;
	private final Map<String, Loadout> loadouts = new TreeMap<>();
	/** Oldest first. */
	private final List<Application> history = new ArrayList<>();
	private int nextNumber = 1;

	public LoadoutStore(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("loadouts.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.read(json);
			} catch (RuntimeException e) {
				this.loadouts.clear();
				this.history.clear();
				this.file.keepBroken();
			}
		}
	}

	/**
	 * One time a loadout was given to a player or a role.
	 *
	 * @param role    the role, or empty when it was a player
	 * @param player  the player, or null when it was a role
	 * @param before  what was set before, by permission. A null value was not set
	 * @param after   what the loadout set
	 * @param traits  the levels picked before, by trait. A null value was not picked
	 * @param picked  the levels picked by the loadout
	 */
	public record Application(int number, long time, String by, String loadout, String role, @Nullable UUID player, String target,
			Map<String, @Nullable Grant> before, Map<String, Grant> after, Map<String, @Nullable Integer> traits, Map<String, Integer> picked) {
		public Component describe() {
			return this.player == null
				? Text.tr("loadout.history_role", "%s to the role %s", this.loadout, this.target)
				: Text.tr("loadout.history_player", "%s to %s", this.loadout, this.target);
		}
	}

	public Collection<Loadout> all() {
		return Collections.unmodifiableCollection(this.loadouts.values());
	}

	/** Newest first. */
	public List<Application> history() {
		return this.history.reversed();
	}

	public Loadout require(String id) throws RefusedException {
		Loadout loadout = this.loadouts.get(id);

		if (loadout == null) {
			throw new RefusedException(Text.tr("loadout.unknown", "There is no loadout called %s.", id));
		}

		return loadout;
	}

	/** Only abilities and traits can be in a loadout. */
	public static boolean fits(Feature feature) {
		return feature instanceof Ability || feature instanceof Trait;
	}

	public Loadout create(Actor actor, String name) throws RefusedException {
		return this.add(actor, name, Map.of(), "empty");
	}

	/** Saves the abilities and traits that a player has right now. */
	public Loadout saveFromPlayer(Actor actor, String name, NameAndId target) throws RefusedException {
		if (!actor.is(target.id())) {
			this.omen.permissions.require(actor, AdminTool.ACCESS);
		}

		Map<String, Grant> features = new LinkedHashMap<>();
		PlayerData data = this.omen.players.get(target.id());

		for (Feature feature : FeatureRegistry.all()) {
			int levels = fits(feature) ? this.omen.permissions.levels(target.id(), feature) : Levels.NONE;
			Integer picked = data.traits.get(feature.id());

			// A trait that is turned off is not part of what they have on them.
			if (levels == Levels.NONE || feature instanceof Trait && picked != null && picked == 0) {
				continue;
			}

			if (feature instanceof Trait && picked != null && Levels.has(levels, picked)) {
				levels = Levels.only(picked);
			}

			features.put(feature.id(), Grant.allow(levels == Levels.upTo(feature.levels()) ? Levels.ALL : levels, false));
		}

		return this.add(actor, name, features, "from " + target.name());
	}

	/** Saves the abilities and traits of a role. */
	public Loadout saveFromRole(Actor actor, String name, Role role) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLES);
		Map<String, Grant> features = new LinkedHashMap<>();

		for (Feature feature : FeatureRegistry.all()) {
			Access access = fits(feature) ? this.omen.permissions.ofRole(role, Nodes.feature(feature.id())) : null;

			if (access != null && access.allowed()) {
				features.put(feature.id(), Grant.allow(access.levels(), access.edit()));
			}
		}

		return this.add(actor, name, features, "from the role " + role.id());
	}

	private Loadout add(Actor actor, String name, Map<String, Grant> features, String source) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOADOUTS);
		String clean = Names.check(name);
		String id = Names.id(clean);

		if (this.loadouts.containsKey(id)) {
			throw new RefusedException(Text.tr("loadout.exists", "There already is a loadout called %s.", id));
		}

		if (this.loadouts.size() >= MAX_LOADOUTS) {
			throw new RefusedException(Text.tr("loadout.too_many", "There can be at most %s loadouts.", MAX_LOADOUTS));
		}

		Loadout loadout = new Loadout(id, clean);
		loadout.features.putAll(features);
		this.loadouts.put(id, loadout);
		this.changed(actor, "loadout create", id, "", source + ": " + describe(loadout));
		return loadout;
	}

	/** Null takes the feature out. */
	public void set(Actor actor, Loadout loadout, Feature feature, @Nullable Grant grant) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOADOUTS);

		if (!fits(feature)) {
			throw new RefusedException(Text.tr("loadout.not_fits", "Only abilities and traits can be in a loadout, not %s.", feature.name()));
		}

		if (grant != null && grant.levels() != Levels.ALL && (grant.levels() == Levels.NONE || (grant.levels() & ~Levels.upTo(feature.levels())) != 0)) {
			throw new RefusedException(Text.tr("access.no_level", "%s has %s levels.", feature.name(), feature.levels()));
		}

		if (Objects.equals(loadout.features.get(feature.id()), grant)) {
			throw new RefusedException(Text.tr("loadout.same", "%s already is like that in this loadout.", feature.name()));
		}

		Grant old = grant == null ? loadout.features.remove(feature.id()) : loadout.features.put(feature.id(), grant);
		this.changed(actor, "loadout change", loadout.id() + ": " + feature.id(),
			old == null ? "not in it" : Grant.describe(old, true), grant == null ? "not in it" : Grant.describe(grant, true));
	}

	public void rename(Actor actor, Loadout loadout, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOADOUTS);
		String before = loadout.name;
		loadout.name = Names.check(name);
		this.changed(actor, "loadout rename", loadout.id(), before, loadout.name);
	}

	public void delete(Actor actor, Loadout loadout) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOADOUTS);
		this.loadouts.remove(loadout.id());
		this.changed(actor, "loadout delete", loadout.id(), describe(loadout), "");
	}

	public Application applyToRole(Actor actor, Loadout loadout, Role role) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOADOUTS);
		this.omen.access.requireWholeRole(actor, role);
		Map<String, Grant> changes = differences(loadout, role.grants);

		if (changes.isEmpty()) {
			throw new RefusedException(Text.tr("loadout.nothing", "%s already has everything in %s.", role.displayName(), loadout.name));
		}

		Map<String, @Nullable Grant> before = current(role.grants, changes.keySet());
		this.omen.access.changeGrants(actor, role.grants, new LinkedHashMap<>(changes));
		this.omen.saves.changed(this.omen.roles);
		Application application = this.remember(actor, loadout, role.id(), null, role.name(), before, changes, Map.of(), Map.of());
		this.omen.permissions.accessChanged();
		this.changed(actor, "loadout apply", loadout.id() + " to role " + role.id(), "", describe(loadout));
		return application;
	}

	public Application applyToPlayer(Actor actor, Loadout loadout, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOADOUTS);

		if (!actor.is(target.id())) {
			this.omen.permissions.require(actor, AdminTool.ACCESS);
			this.omen.permissions.requireNotOwner(actor, target.id());
		}

		PlayerData data = this.omen.players.get(target.id());
		Map<String, Grant> changes = differences(loadout, data.grants);
		// Traits are on right away, at the highest level of the loadout.
		Map<String, Integer> picked = new LinkedHashMap<>();
		loadout.features.forEach((id, grant) -> {
			Feature feature = FeatureRegistry.get(id);

			if (feature instanceof Trait && grant.allow()) {
				int level = Levels.highest(grant.levels() & Levels.upTo(feature.levels()));

				if (level > 0 && !Objects.equals(data.traits.get(id), level)) {
					picked.put(id, level);
				}
			}
		});

		if (changes.isEmpty() && picked.isEmpty()) {
			throw new RefusedException(Text.tr("loadout.nothing", "%s already has everything in %s.", target.name(), loadout.name));
		}

		Map<String, @Nullable Grant> before = current(data.grants, changes.keySet());
		Map<String, @Nullable Integer> traitsBefore = new LinkedHashMap<>();
		picked.keySet().forEach(id -> traitsBefore.put(id, data.traits.get(id)));
		this.omen.access.changeGrants(actor, data.grants, new LinkedHashMap<>(changes));
		data.traits.putAll(picked);
		this.omen.players.changed(data);
		Application application = this.remember(actor, loadout, "", target.id(), target.name(), before, changes, traitsBefore, picked);
		this.omen.permissions.accessChanged();
		this.changed(actor, "loadout apply", loadout.id() + " to " + target.name(), "", describe(loadout));
		ServerPlayer online = this.omen.server.getPlayerList().getPlayer(target.id());

		if (online != null && !actor.is(target.id())) {
			online.sendSystemMessage(Text.tr("loadout.given", "You were given the loadout %s.", loadout.name));
		}

		return application;
	}

	/**
	 * Takes back one time a loadout was given. What someone changed since then stays. Gives how many were left alone.
	 *
	 * @param number 0 for the newest one
	 */
	public int undo(Actor actor, int number) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.LOADOUTS);
		Application found = this.history.reversed().stream()
			.filter(application -> number == 0 || application.number() == number)
			.findFirst()
			.orElseThrow(() -> new RefusedException(Text.tr("loadout.no_undo", "There is nothing to undo with that number.")));
		Grants grants;
		PlayerData data = null;

		if (found.player() == null) {
			Role role = this.omen.roles.require(found.role());
			this.omen.access.requireWholeRole(actor, role);
			grants = role.grants;
		} else {
			if (!actor.is(found.player())) {
				this.omen.permissions.require(actor, AdminTool.ACCESS);
				this.omen.permissions.requireNotOwner(actor, found.player());
			}

			data = this.omen.players.get(found.player());
			grants = data.grants;
		}

		Map<String, @Nullable Grant> changes = new LinkedHashMap<>();
		int skipped = 0;

		for (Map.Entry<String, Grant> entry : found.after().entrySet()) {
			if (Objects.equals(grants.get(entry.getKey()), entry.getValue())) {
				changes.put(entry.getKey(), found.before().get(entry.getKey()));
			} else {
				skipped++;
			}
		}

		this.omen.access.changeGrants(actor, grants, changes);

		if (data != null) {
			PlayerData player = data;
			found.picked().forEach((trait, level) -> {
				if (Objects.equals(player.traits.get(trait), level)) {
					Integer old = found.traits().get(trait);

					if (old == null) {
						player.traits.remove(trait);
					} else {
						player.traits.put(trait, old);
					}
				}
			});
			this.omen.players.changed(data);
		} else {
			this.omen.saves.changed(this.omen.roles);
		}

		this.history.remove(found);
		this.omen.permissions.accessChanged();
		this.changed(actor, "loadout undo", found.loadout() + " from " + (found.player() == null ? "role " + found.role() : found.target()), "", "left alone: " + skipped);
		return skipped;
	}

	/** What the loadout would change about these grants. */
	private static Map<String, Grant> differences(Loadout loadout, Grants grants) {
		Map<String, Grant> changes = new LinkedHashMap<>();
		loadout.features.forEach((id, grant) -> {
			// A feature that this version does not have stays in the loadout, but is not given.
			if (FeatureRegistry.get(id) != null && !grant.equals(grants.get(Nodes.feature(id)))) {
				changes.put(Nodes.feature(id), grant);
			}
		});
		return changes;
	}

	private static Map<String, @Nullable Grant> current(Grants grants, Collection<String> nodes) {
		Map<String, @Nullable Grant> current = new LinkedHashMap<>();
		nodes.forEach(node -> current.put(node, grants.get(node)));
		return current;
	}

	private Application remember(Actor actor, Loadout loadout, String role, @Nullable UUID player, String target,
			Map<String, @Nullable Grant> before, Map<String, Grant> after, Map<String, @Nullable Integer> traits, Map<String, Integer> picked) {
		Application application = new Application(this.nextNumber++, Instant.now().toEpochMilli(), actor.name(), loadout.name, role, player, target, before, after, traits, picked);
		this.history.add(application);

		while (this.history.size() > MAX_HISTORY) {
			this.history.removeFirst();
		}

		return application;
	}

	private void changed(Actor actor, String action, String target, String before, String after) {
		this.omen.saves.changed(this);
		this.omen.audit.record(actor, action, target, before, after);
	}

	private static String describe(Loadout loadout) {
		List<String> parts = new ArrayList<>();
		loadout.features.forEach((id, grant) -> parts.add(id + " (" + Levels.format(grant.levels()) + ")"));
		return parts.isEmpty() ? "nothing" : String.join(", ", parts);
	}

	private void read(JsonObject json) {
		this.nextNumber = json.get("nextNumber").getAsInt();

		for (JsonElement element : json.getAsJsonArray("loadouts")) {
			JsonObject entry = element.getAsJsonObject();
			Loadout loadout = new Loadout(entry.get("id").getAsString(), entry.get("name").getAsString());
			entry.getAsJsonObject("features").entrySet().forEach(feature -> loadout.features.put(feature.getKey(), Grant.read(feature.getValue().getAsJsonObject())));
			this.loadouts.put(loadout.id(), loadout);
		}

		for (JsonElement element : json.getAsJsonArray("history")) {
			JsonObject entry = element.getAsJsonObject();
			Map<String, @Nullable Grant> before = new LinkedHashMap<>();
			Map<String, Grant> after = new LinkedHashMap<>();
			Map<String, @Nullable Integer> traits = new LinkedHashMap<>();
			Map<String, Integer> picked = new LinkedHashMap<>();
			entry.getAsJsonObject("before").entrySet().forEach(node -> before.put(node.getKey(),
				node.getValue().isJsonNull() ? null : Grant.read(node.getValue().getAsJsonObject())));
			entry.getAsJsonObject("after").entrySet().forEach(node -> after.put(node.getKey(), Grant.read(node.getValue().getAsJsonObject())));
			entry.getAsJsonObject("traits").entrySet().forEach(trait -> traits.put(trait.getKey(), trait.getValue().isJsonNull() ? null : trait.getValue().getAsInt()));
			entry.getAsJsonObject("picked").entrySet().forEach(trait -> picked.put(trait.getKey(), trait.getValue().getAsInt()));
			this.history.add(new Application(entry.get("number").getAsInt(), entry.get("time").getAsLong(), entry.get("by").getAsString(),
				entry.get("loadout").getAsString(), entry.get("role").getAsString(),
				entry.has("player") ? UUID.fromString(entry.get("player").getAsString()) : null,
				entry.get("target").getAsString(), before, after, traits, picked));
		}
	}

	@Override
	public void save() {
		JsonArray loadoutJson = new JsonArray();

		for (Loadout loadout : this.loadouts.values()) {
			JsonObject features = new JsonObject();
			loadout.features.forEach((id, grant) -> features.add(id, grant.write()));
			JsonObject entry = new JsonObject();
			entry.addProperty("id", loadout.id());
			entry.addProperty("name", loadout.name);
			entry.add("features", features);
			loadoutJson.add(entry);
		}

		JsonArray historyJson = new JsonArray();

		for (Application application : this.history) {
			JsonObject before = new JsonObject();
			application.before().forEach((node, grant) -> before.add(node, grant == null ? JsonNull.INSTANCE : grant.write()));
			JsonObject after = new JsonObject();
			application.after().forEach((node, grant) -> after.add(node, grant.write()));
			JsonObject traits = new JsonObject();
			application.traits().forEach(traits::addProperty);
			JsonObject picked = new JsonObject();
			application.picked().forEach(picked::addProperty);
			JsonObject entry = new JsonObject();
			entry.addProperty("number", application.number());
			entry.addProperty("time", application.time());
			entry.addProperty("by", application.by());
			entry.addProperty("loadout", application.loadout());
			entry.addProperty("role", application.role());

			if (application.player() != null) {
				entry.addProperty("player", application.player().toString());
			}

			entry.addProperty("target", application.target());
			entry.add("before", before);
			entry.add("after", after);
			entry.add("traits", traits);
			entry.add("picked", picked);
			historyJson.add(entry);
		}

		JsonObject json = new JsonObject();
		json.addProperty("nextNumber", this.nextNumber);
		json.add("loadouts", loadoutJson);
		json.add("history", historyJson);
		this.file.save(json);
	}
}
