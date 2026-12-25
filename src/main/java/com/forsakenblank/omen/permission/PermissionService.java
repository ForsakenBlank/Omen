package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.OwnerIds;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import org.jspecify.annotations.Nullable;

/** Answers who may do what. Answers are remembered until anything about access changes. */
public final class PermissionService {
	private final OmenServer omen;
	private final Map<UUID, Map<String, Access>> cache = new HashMap<>();
	private boolean changed;

	public PermissionService(OmenServer omen) {
		this.omen = omen;
	}

	/** The UUID in {@link OwnerIds}, and the host of a singleplayer or LAN world. */
	public boolean isOwner(UUID player) {
		GameProfile host = this.omen.server.getSingleplayerProfile();
		return OwnerIds.isOwner(player) || host != null && host.id().equals(player);
	}

	public boolean isOwner(Actor actor) {
		return actor.isConsole() || this.isOwner(actor.requireId());
	}

	/** The owner, and everyone in the Admin role or in a role that copies it. */
	public boolean isAdmin(UUID player) {
		return this.isOwner(player) || this.omen.roles.of(player).stream()
			.flatMap(role -> this.omen.roles.withInherited(role).stream())
			.anyMatch(role -> role.id().equals(Role.ADMIN));
	}

	public Access check(UUID player, String node) {
		Map<String, Access> known = this.cache.computeIfAbsent(player, id -> new HashMap<>());
		Access access = known.get(node);

		if (access == null) {
			if (this.omen.lockdown.isLocked(player) && !this.isOwner(player)) {
				access = new Access(false, Levels.NONE, false, Text.tr("access.lockdown", "being locked down"));
			} else if (node.startsWith(Nodes.FEATURE) && !worksWithoutLives(node) && !this.isOwner(player) && this.omen.lives.isOut(player)) {
				access = new Access(false, Levels.NONE, false, Text.tr("access.out_of_lives", "being out of lives"));
			} else {
				access = this.decide(player, node);
			}

			known.put(node, access);
		}

		return access;
	}

	public Access check(Actor actor, String node) {
		return actor.isConsole() ? owner() : this.check(actor.requireId(), node);
	}

	private static boolean worksWithoutLives(String node) {
		Feature feature = Nodes.featureOf(node);
		return feature != null && (feature.isForEveryone() || feature.isWithoutLives());
	}

	/** The answer without looking at lockdown. */
	Access decide(UUID player, String node) {
		return this.decide(player, node, true);
	}

	/** @param temporary if temporary roles and features count */
	private Access decide(UUID player, String node, boolean temporary) {
		if (this.isOwner(player)) {
			return owner();
		}

		Grant own = this.omen.players.get(player).grants.decide(node);

		if (own != null && !own.allow()) {
			return Access.from(own, Text.tr("access.own", "their own access"));
		}

		Access lasting = own != null
			? Access.from(own, Text.tr("access.own", "their own access"))
			: this.fromRoles(player, node, temporary ? this.omen.roles.of(player) : this.omen.roles.permanentOf(player));

		Feature feature = temporary ? Nodes.featureOf(node) : null;
		Grant extra = feature == null ? null : this.omen.temporary.feature(player, feature.id());

		if (extra == null) {
			return lasting;
		}

		// Something given for a time adds to what they have, and never takes anything away.
		return lasting.allowed()
			? new Access(true, lasting.levels() | extra.levels(), lasting.edit() || extra.edit(), Text.tr("access.temporary", "a temporary permission"))
			: Access.from(extra, Text.tr("access.temporary", "a temporary permission"));
	}

	private Access fromRoles(UUID player, String node, List<Role> roles) {
		for (Role role : roles) {
			Access access = this.ofRole(role, node);

			if (access != null) {
				return access;
			}
		}

		return this.normally(player, node);
	}

	/** What someone has who only has this role and Default. For the preview. */
	public Access ofOnlyRole(Role role, String node) {
		Access access = this.ofRole(role, node);

		if (access == null) {
			Role everyone = this.omen.roles.get(Role.DEFAULT);
			access = everyone == null ? null : this.ofRole(everyone, node);
		}

		if (access != null) {
			return access;
		}

		Feature feature = Nodes.featureOf(node);
		return feature != null && feature.isForEveryone()
			? Access.from(Grant.allow(Levels.ALL, false), Text.tr("access.everyone", "everyone having it"))
			: nothing();
	}

	/**
	 * What someone has without anything temporary. Only this can be passed on, so that nobody keeps for good, or gives to
	 * others, what they only have for a while.
	 */
	private Access lasting(Actor actor, String node) {
		Access now = this.check(actor, node);

		if (actor.isConsole() || !now.allowed() || !this.omen.temporary.hasAny(actor.requireId())) {
			return now;
		}

		return this.decide(actor.requireId(), node, false);
	}

	/** What someone has when nothing says anything about it. */
	private Access normally(UUID player, String node) {
		Feature feature = Nodes.featureOf(node);

		if (feature != null && feature.isForEveryone()) {
			return Access.from(Grant.allow(Levels.ALL, false), Text.tr("access.everyone", "everyone having it"));
		}

		if (feature != null && feature.isWithoutLives() && this.omen.lives.isOut(player)) {
			return Access.from(Grant.allow(Levels.ALL, false), Text.tr("access.out_of_lives", "being out of lives"));
		}

		return nothing();
	}

	/** What a role says about a permission, itself or through what it inherits. Null when it says nothing, and then the next role decides. */
	public @Nullable Access ofRole(Role role, String node) {
		for (Role source : this.omen.roles.withInherited(role)) {
			Grant grant = source.grants.decide(node);

			if (grant != null) {
				return Access.from(grant, source == role
					? Text.tr("access.role", "the role %s", role.displayName())
					: Text.tr("access.inherited", "the role %s, which inherits %s", role.displayName(), source.displayName()));
			}
		}

		return null;
	}

	/** The answer when nothing says anything about a permission. */
	public static Access nothing() {
		return new Access(false, Levels.NONE, false, Text.tr("access.nothing", "nothing giving it"));
	}

	private static Access owner() {
		return Access.from(Grant.EVERYTHING, Text.tr("access.owner", "being the owner"));
	}

	public boolean allowed(Actor actor, String node) {
		return this.check(actor, node).allowed();
	}

	/** The levels of a feature this player may use, without levels that do not exist. */
	public int levels(UUID player, Feature feature) {
		Access access = this.check(player, Nodes.feature(feature.id()));
		return access.allowed() ? access.levels() & Levels.upTo(feature.levels()) : Levels.NONE;
	}

	public boolean canEdit(Actor actor, String featureNode) {
		Access access = this.check(actor, featureNode);
		return access.allowed() && access.edit();
	}

	public void require(Actor actor, AdminTool tool) throws RefusedException {
		if (!this.allowed(actor, tool.node())) {
			throw new RefusedException(Text.tr("access.no_tool", "You do not have access to: %s.", tool.displayName()));
		}
	}

	/** The owner cannot be changed by anyone else. */
	public void requireNotOwner(Actor actor, UUID target) throws RefusedException {
		if (this.isOwner(target) && !this.isOwner(actor)) {
			throw new RefusedException(Text.tr("access.is_owner", "The owner cannot be changed by anyone else."));
		}
	}

	/** If the actor has everything in this grant. Nobody can give what they do not have. */
	public boolean holds(Actor actor, String node, Grant grant) {
		if (this.isOwner(actor)) {
			return true;
		}

		// Someone who has every permission one by one does not have the ones that are added later.
		if (Nodes.isWildcard(node) && !covers(this.lasting(actor, node), Levels.ALL, node, grant)) {
			return false;
		}

		for (String single : Nodes.covered(node)) {
			Feature feature = Nodes.featureOf(single);
			int existing = feature == null ? Levels.ALL : Levels.upTo(feature.levels());

			if (!covers(this.lasting(actor, single), existing, single, grant)) {
				return false;
			}
		}

		return true;
	}

	private static boolean covers(Access access, int existingLevels, String node, Grant grant) {
		if (!access.allowed()) {
			return false;
		}

		return !Nodes.isForFeatures(node)
			|| (grant.levels() & existingLevels & ~access.levels()) == 0 && (access.edit() || !grant.edit());
	}

	/** Forgets all answers. At the end of the tick, commands, abilities and clients follow. */
	public void accessChanged() {
		this.cache.clear();
		this.omen.settings.forgetCache();
		this.changed = true;
	}

	/** If access changed since the last call. */
	public boolean takeChanged() {
		boolean result = this.changed;
		this.changed = false;
		return result;
	}
}
