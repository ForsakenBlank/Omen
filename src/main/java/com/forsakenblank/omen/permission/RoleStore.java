package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** All roles, from the highest priority to the lowest. The Default role is always last. */
public final class RoleStore implements Savable {
	private static final int ADMIN_COLOUR = 0xFF5555;
	private static final int DEFAULT_COLOUR = 0xAAAAAA;

	private final OmenServer omen;
	private final JsonFile file;
	private final List<Role> roles = new ArrayList<>();

	public RoleStore(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("roles.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("roles")) {
					this.roles.add(Role.read(element.getAsJsonObject(), omen.problems));
				}
			} catch (RuntimeException e) {
				this.roles.clear();
				this.file.keepBroken();
			}
		}

		this.addBuiltIn();
		this.repairInheritance();
	}

	private void addBuiltIn() {
		if (this.get(Role.ADMIN) == null) {
			Role admin = new Role(Role.ADMIN, "Admin", ADMIN_COLOUR);
			admin.grants.put(Nodes.ALL, Grant.EVERYTHING);
			this.roles.addFirst(admin);
			this.omen.saves.changed(this);
		}

		Role everyone = this.get(Role.DEFAULT);

		if (everyone == null) {
			everyone = new Role(Role.DEFAULT, "Default", DEFAULT_COLOUR);
			this.omen.saves.changed(this);
		}

		this.roles.remove(everyone);
		this.roles.addLast(everyone);
	}

	/** The commands never make a loop or a missing link, but someone can edit the file by hand. */
	private void repairInheritance() {
		for (Role role : this.roles) {
			List<String> wanted = List.copyOf(role.inherits);
			role.inherits.clear();

			for (String id : wanted) {
				Role parent = this.get(id);

				if (parent == null || role.inherits.contains(id) || this.withInherited(parent).contains(role)) {
					this.omen.problems.report("Role " + role.id() + " can no longer inherit " + id + ", because that role is missing or makes a loop.");
				} else {
					role.inherits.add(id);
				}
			}
		}
	}

	/** From the highest priority to the lowest. */
	public List<Role> all() {
		return Collections.unmodifiableList(this.roles);
	}

	public @Nullable Role get(String id) {
		for (Role role : this.roles) {
			if (role.id().equals(id)) {
				return role;
			}
		}

		return null;
	}

	public Role require(String id) throws RefusedException {
		Role role = this.get(id);

		if (role == null) {
			throw new RefusedException(Text.tr("role.unknown", "There is no role called %s.", id));
		}

		return role;
	}

	/** The roles that count for a player, from high to low, ending with Default. Temporary ones too. */
	public List<Role> of(UUID player) {
		return this.roles.stream().filter(role -> role.isDefault() || role.members.contains(player) || this.omen.temporary.hasRole(player, role.id())).toList();
	}

	/** The roles of a player without the temporary ones. */
	public List<Role> permanentOf(UUID player) {
		return this.roles.stream().filter(role -> role.isDefault() || role.members.contains(player)).toList();
	}

	/** The role itself, followed by everything it inherits in the order it counts. */
	public List<Role> withInherited(Role role) {
		Set<Role> found = new LinkedHashSet<>();
		this.collect(role, found);
		return List.copyOf(found);
	}

	private void collect(Role role, Set<Role> found) {
		if (!found.add(role)) {
			return;
		}

		for (String id : role.inherits) {
			Role parent = this.get(id);

			if (parent != null) {
				this.collect(parent, found);
			}
		}
	}

	/** Adds a new role with the lowest priority above Default. */
	void add(Role role) {
		this.roles.add(this.roles.size() - 1, role);
	}

	void remove(Role role) {
		this.roles.remove(role);
		this.roles.forEach(other -> other.inherits.remove(role.id()));
	}

	/** Undoes {@code remove}. */
	void restore(Role role, int position, Map<Role, List<String>> inherits) {
		this.roles.add(position, role);
		inherits.forEach((other, parents) -> {
			other.inherits.clear();
			other.inherits.addAll(parents);
		});
	}

	/** Position 0 is the highest. Default always stays last. */
	void move(Role role, int position) {
		this.roles.remove(role);
		this.roles.add(Math.clamp(position, 0, this.roles.size() - 1), role);
	}

	@Override
	public void save() {
		JsonArray array = new JsonArray();
		this.roles.forEach(role -> array.add(role.write()));
		JsonObject json = new JsonObject();
		json.add("roles", array);
		this.file.save(json);
	}
}
