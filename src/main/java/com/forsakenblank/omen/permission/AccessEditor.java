package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.setting.ColourType;
import com.forsakenblank.omen.setting.DurationType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/**
 * Every change to roles and access goes through here, where it is checked and logged.
 *
 * <p>Nobody can give what they do not have. Taking something away can also give someone a permission, because a lower role
 * decides from then on. {@link #guarded} looks for that.
 */
public final class AccessEditor {
	private final OmenServer omen;

	public AccessEditor(OmenServer omen) {
		this.omen = omen;
	}

	public Role createRole(Actor actor, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLES);
		String clean = Names.check(name);
		String id = Names.id(clean);

		if (this.omen.roles.get(id) != null) {
			throw new RefusedException(Text.tr("role.exists", "There already is a role called %s.", id));
		}

		Role role = new Role(id, clean, Role.WHITE);
		this.omen.roles.add(role);
		this.rolesChanged(actor, "role create", id, "", clean);
		return role;
	}

	public void deleteRole(Actor actor, Role role) throws RefusedException {
		this.requireWholeRole(actor, role);

		if (role.isBuiltIn()) {
			throw new RefusedException(Text.tr("role.built_in", "%s is built in and cannot be deleted.", role.displayName()));
		}

		String before = role.write().toString();
		int position = this.omen.roles.all().indexOf(role);
		Map<Role, List<String>> inherits = new HashMap<>();
		this.omen.roles.all().forEach(other -> inherits.put(other, other.inherits()));
		this.guarded(actor, () -> this.omen.roles.remove(role), () -> this.omen.roles.restore(role, position, inherits));
		this.rolesChanged(actor, "role delete", role.id(), before, "");
	}

	public void renameRole(Actor actor, Role role, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLES);
		String before = role.name;
		role.name = Names.check(name);
		this.rolesChanged(actor, "role rename", role.id(), before, role.name);
	}

	public void colourRole(Actor actor, Role role, int colour) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLES);
		String before = ColourType.INSTANCE.format(role.colour);
		role.colour = colour;
		this.rolesChanged(actor, "role colour", role.id(), before, ColourType.INSTANCE.format(colour));
	}

	/** Position 0 is the highest priority. */
	public void moveRole(Actor actor, Role role, int position) throws RefusedException {
		this.requireWholeRole(actor, role);

		if (role.isDefault()) {
			throw new RefusedException(Text.tr("role.default_last", "%s always has the lowest priority.", role.displayName()));
		}

		int before = this.omen.roles.all().indexOf(role);
		this.guarded(actor, () -> this.omen.roles.move(role, position), () -> this.omen.roles.move(role, before));
		int after = this.omen.roles.all().indexOf(role);

		if (before == after) {
			throw new RefusedException(Text.tr("role.not_moved", "%s is already at that place.", role.displayName()));
		}

		this.rolesChanged(actor, "role move", role.id(), "place " + (before + 1), "place " + (after + 1));
	}

	public void addInherit(Actor actor, Role role, Role parent) throws RefusedException {
		this.requireWholeRole(actor, parent);

		if (role.inherits.contains(parent.id())) {
			throw new RefusedException(Text.tr("role.inherits_already", "%s already inherits %s.", role.displayName(), parent.displayName()));
		}

		if (this.omen.roles.withInherited(parent).contains(role)) {
			throw new RefusedException(Text.tr("role.loop", "%s cannot inherit %s, because that would make a loop.", role.displayName(), parent.displayName()));
		}

		String before = inheritText(role);
		role.inherits.add(parent.id());
		this.rolesChanged(actor, "role inherit", role.id(), before, inheritText(role));
	}

	public void removeInherit(Actor actor, Role role, Role parent) throws RefusedException {
		this.requireWholeRole(actor, parent);
		String before = inheritText(role);
		int index = role.inherits.indexOf(parent.id());

		if (index < 0) {
			throw new RefusedException(Text.tr("role.inherits_not", "%s does not inherit %s.", role.displayName(), parent.displayName()));
		}

		this.guarded(actor, () -> role.inherits.remove(index), () -> role.inherits.add(index, parent.id()));

		this.rolesChanged(actor, "role inherit", role.id(), before, inheritText(role));
	}

	/** Gives a role for a while, or starts it again with a new time. */
	public void giveTemporaryRole(Actor actor, Role role, NameAndId target, long time) throws RefusedException {
		this.requireMembershipChange(actor, role, target);

		if (role.members.contains(target.id())) {
			throw new RefusedException(Text.tr("role.member_already", "%s already has the role %s.", target.name(), role.displayName()));
		}

		this.giveTemporary(actor, target, TempGrant.Kind.ROLE, role.id(), Levels.ALL, false, time);
	}

	/** Gives levels of a feature for a while. */
	public void giveTemporaryFeature(Actor actor, Feature feature, NameAndId target, int levels, boolean edit, long time) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ACCESS);
		this.omen.permissions.requireNotOwner(actor, target.id());

		if (levels != Levels.ALL && (levels == Levels.NONE || (levels & ~Levels.upTo(feature.levels())) != 0)) {
			throw new RefusedException(Text.tr("access.no_level", "%s has %s levels.", feature.name(), feature.levels()));
		}

		if (!this.omen.permissions.holds(actor, Nodes.feature(feature.id()), Grant.allow(levels, edit))) {
			throw new RefusedException(Text.tr("access.not_yours", "You can only give or take what you have yourself. You do not have all of this for %s.", Nodes.feature(feature.id())));
		}

		this.giveTemporary(actor, target, TempGrant.Kind.FEATURE, feature.id(), levels, edit, time);
	}

	private void giveTemporary(Actor actor, NameAndId target, TempGrant.Kind kind, String id, int levels, boolean edit, long time) throws RefusedException {
		PlayerData data = this.omen.players.get(target.id());
		ServerPlayer online = this.omen.server.getPlayerList().getPlayer(target.id());
		boolean pause = online == null && this.omen.settings.get(TemporarySettings.PAUSE_OFFLINE, target.id());
		TempGrant grant = new TempGrant(kind, id, levels, edit, pause ? 0 : System.currentTimeMillis() + time, pause ? time : 0);
		data.temporary.removeIf(old -> old.isSame(kind, id, levels));
		data.temporary.add(grant);
		this.omen.players.changed(data);
		this.omen.permissions.accessChanged();
		Component what = this.omen.temporary.describe(grant);
		this.omen.audit.record(actor, "temporary give", target.name(), "", what.getString() + " for " + DurationType.text(time));

		if (online != null) {
			online.sendSystemMessage(Text.tr("temp.given", "You now have %s for %s.", what, DurationType.text(time)));
		}
	}

	/** Takes away everything temporary of one role or feature. */
	public void removeTemporary(Actor actor, NameAndId target, TempGrant.Kind kind, String id) throws RefusedException {
		this.omen.permissions.requireNotOwner(actor, target.id());
		Role role = kind == TempGrant.Kind.ROLE ? this.omen.roles.get(id) : null;

		if (role != null) {
			this.requireWholeRole(actor, role);
		} else {
			this.omen.permissions.require(actor, kind == TempGrant.Kind.ROLE ? AdminTool.ROLES : AdminTool.ACCESS);
		}

		PlayerData data = this.omen.players.get(target.id());
		List<TempGrant> removed = data.temporary.stream().filter(grant -> grant.kind() == kind && grant.target().equals(id)).toList();

		if (removed.isEmpty()) {
			throw new RefusedException(Text.tr("temp.nothing", "%s does not have that for a time.", target.name()));
		}

		List<TempGrant> before = List.copyOf(data.temporary);
		this.guarded(actor, () -> data.temporary.removeAll(removed), () -> {
			data.temporary.clear();
			data.temporary.addAll(before);
		});
		this.omen.players.changed(data);
		this.omen.permissions.accessChanged();
		Component what = this.omen.temporary.describe(removed.getFirst());
		this.omen.audit.record(actor, "temporary remove", target.name(), what.getString(), "");
		ServerPlayer online = this.omen.server.getPlayerList().getPlayer(target.id());

		if (online != null) {
			online.sendSystemMessage(Text.tr("temp.ended", "Your time with %s is over.", what));
		}
	}

	/**
	 * Changes several grants of one role or player together. Changes nothing when one of them is not allowed. A null
	 * value goes back to inherit. The caller checks who may, saves and logs.
	 */
	void changeGrants(Actor actor, Grants grants, Map<String, @Nullable Grant> changes) throws RefusedException {
		Map<String, Grant> before = new HashMap<>();

		for (Map.Entry<String, @Nullable Grant> entry : changes.entrySet()) {
			before.put(entry.getKey(), grants.get(entry.getKey()));
			this.requireHeld(actor, entry.getKey(), grants.decide(entry.getKey()), entry.getValue());
		}

		this.guarded(actor, () -> changes.forEach(grants::put), () -> before.forEach(grants::put));
	}

	private static String inheritText(Role role) {
		return role.inherits.isEmpty() ? "nothing" : String.join(", ", role.inherits);
	}

	public void addMember(Actor actor, Role role, NameAndId target) throws RefusedException {
		this.requireMembershipChange(actor, role, target);

		if (!role.members.add(target.id())) {
			throw new RefusedException(Text.tr("role.member_already", "%s already has the role %s.", target.name(), role.displayName()));
		}

		this.rolesChanged(actor, "role add", target.name(), "not in " + role.id(), "in " + role.id());
	}

	public void removeMember(Actor actor, Role role, NameAndId target) throws RefusedException {
		this.requireMembershipChange(actor, role, target);

		if (!role.members.contains(target.id())) {
			throw new RefusedException(Text.tr("role.member_not", "%s does not have the role %s.", target.name(), role.displayName()));
		}

		this.guarded(actor, () -> role.members.remove(target.id()), () -> role.members.add(target.id()));

		this.rolesChanged(actor, "role remove", target.name(), "in " + role.id(), "not in " + role.id());
	}

	private void requireMembershipChange(Actor actor, Role role, NameAndId target) throws RefusedException {
		this.requireWholeRole(actor, role);
		this.omen.permissions.requireNotOwner(actor, target.id());

		if (role.isDefault()) {
			throw new RefusedException(Text.tr("role.default_everyone", "Everyone always has the role %s.", role.displayName()));
		}
	}

	/** Null goes back to inherit. */
	public void setGrant(Actor actor, Role role, String node, @Nullable Grant grant) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLES);
		String before = this.changeGrant(actor, role.grants, node, grant);
		this.rolesChanged(actor, "role permission", role.id() + ": " + node, before, Grant.describe(grant, Nodes.isForFeatures(node)));
	}

	/** Null goes back to what their roles say. */
	public void setGrant(Actor actor, NameAndId target, String node, @Nullable Grant grant) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ACCESS);
		this.omen.permissions.requireNotOwner(actor, target.id());
		PlayerData data = this.omen.players.get(target.id());
		String before = this.changeGrant(actor, data.grants, node, grant);
		this.omen.players.changed(data);
		this.omen.permissions.accessChanged();
		this.omen.audit.record(actor, "player permission", node + " for player " + target.name(), before, Grant.describe(grant, Nodes.isForFeatures(node)));
	}

	private String changeGrant(Actor actor, Grants grants, String node, @Nullable Grant grant) throws RefusedException {
		Grant old = grants.get(node);
		boolean forFeature = Nodes.isForFeatures(node);

		// A node that is no longer used can still be cleared.
		if (grant != null && !Nodes.all().contains(node)) {
			throw new RefusedException(Text.tr("access.unknown_node", "There is no permission called %s.", node));
		}

		Feature feature = Nodes.featureOf(node);

		if (feature != null && grant != null && grant.allow() && grant.levels() != Levels.ALL && (grant.levels() & ~Levels.upTo(feature.levels())) != 0) {
			throw new RefusedException(Text.tr("access.no_level", "%s has %s levels.", feature.name(), feature.levels()));
		}

		if (Objects.equals(old, grant)) {
			throw new RefusedException(Text.tr("access.same", "%s already is: %s.", node, Grant.describe(grant, forFeature)));
		}

		this.requireHeld(actor, node, grants.decide(node), grant);
		this.guarded(actor, () -> grants.put(node, grant), () -> grants.put(node, old));
		return Grant.describe(old, forFeature);
	}

	/** @param before what counted for this permission until now, also when it came from a wider permission */
	private void requireHeld(Actor actor, String node, @Nullable Grant before, @Nullable Grant after) throws RefusedException {
		boolean mayTake = before == null || !before.allow() || this.omen.permissions.holds(actor, node, before);
		boolean mayGive = after != null && after.allow()
			? this.omen.permissions.holds(actor, node, after)
			: this.omen.permissions.allowed(actor, node);

		if (!mayTake || !mayGive) {
			throw new RefusedException(Text.tr("access.not_yours", "You can only give or take what you have yourself. You do not have all of this for %s.", node));
		}
	}

	/**
	 * Makes a change, unless it would give anyone something the actor does not have. Tries it, compares what everyone could
	 * do before and after, and puts it back before deciding, because the change can also touch the actor.
	 */
	private void guarded(Actor actor, Runnable change, Runnable undo) throws RefusedException {
		if (!this.omen.permissions.isOwner(actor)) {
			Set<UUID> people = this.everyone();
			Map<UUID, Map<String, Access>> before = this.accessOf(people);
			change.run();
			Map<UUID, Map<String, Access>> after = this.accessOf(people);
			undo.run();
			this.omen.permissions.accessChanged();

			for (UUID person : people) {
				for (String node : Nodes.single()) {
					Grant gained = gained(node, before.get(person).get(node), after.get(person).get(node));

					if (gained != null && !this.omen.permissions.holds(actor, node, gained)) {
						throw new RefusedException(Text.tr("access.exposes", "You cannot do this, because it would give someone more of %s than you have yourself.", node));
					}
				}
			}
		}

		change.run();
	}

	/** Everyone whose access can differ from others, and one made up player who only has the Default role. */
	private Set<UUID> everyone() {
		Set<UUID> people = new HashSet<>();
		people.add(Util.NIL_UUID);
		this.omen.roles.all().forEach(role -> people.addAll(role.members));
		this.omen.players.loaded().forEach(player -> people.add(player.id));
		return people;
	}

	private Map<UUID, Map<String, Access>> accessOf(Set<UUID> people) {
		Map<UUID, Map<String, Access>> result = new HashMap<>();

		for (UUID person : people) {
			Map<String, Access> access = new HashMap<>();
			Nodes.single().forEach(node -> access.put(node, this.omen.permissions.decide(person, node)));
			result.put(person, access);
		}

		return result;
	}

	/** What someone can do now that they could not do before, or null when that is nothing. */
	private static @Nullable Grant gained(String node, Access before, Access after) {
		if (!after.allowed()) {
			return null;
		}

		if (!before.allowed()) {
			return Grant.allow(after.levels(), after.edit());
		}

		int levels = after.levels() & ~before.levels();
		boolean edit = after.edit() && !before.edit();
		return Nodes.isForFeatures(node) && (levels != Levels.NONE || edit) ? Grant.allow(levels, edit) : null;
	}

	/** Refuses unless the actor may manage roles and has everything this role mentions. */
	void requireWholeRole(Actor actor, Role role) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ROLES);
		List<Role> sources = this.omen.roles.withInherited(role);

		for (Role source : sources) {
			for (Map.Entry<String, Grant> entry : source.grants.all().entrySet()) {
				boolean held = entry.getValue().allow()
					? this.omen.permissions.holds(actor, entry.getKey(), entry.getValue())
					: this.omen.permissions.allowed(actor, entry.getKey());

				if (!held) {
					throw new RefusedException(Text.tr("access.role_not_yours", "You can only do this with roles whose permissions you all have yourself. %s has %s.", role.displayName(), entry.getKey()));
				}
			}
		}
	}

	private void rolesChanged(Actor actor, String action, String target, String before, String after) {
		this.omen.saves.changed(this.omen.roles);
		this.omen.permissions.accessChanged();
		this.omen.audit.record(actor, action, target, before, after);
	}
}
