package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.permission.Role;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonObject;

import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** The values of all settings. Looked up for a player, then their roles from high to low, then the server, then the default. */
public final class SettingService implements Savable {
	private final OmenServer omen;
	private final JsonFile file;
	private final SettingLayer server = new SettingLayer();
	private final Map<UUID, Map<Setting<?>, Object>> cache = new HashMap<>();

	public SettingService(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("settings.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.server.read(json.getAsJsonObject("settings"), "the server", omen.problems);
			} catch (RuntimeException e) {
				this.server.clear();
				this.file.keepBroken();
			}
		}
	}

	/** The value for the whole server. */
	public <T> T get(Setting<T> setting) {
		T value = this.server.get(setting);
		return value == null ? setting.defaultValue() : value;
	}

	/** The value that counts for one player. */
	@SuppressWarnings("unchecked")
	public <T> T get(Setting<T> setting, UUID player) {
		if (setting.gameWide()) {
			return this.get(setting);
		}

		Map<Setting<?>, Object> values = this.cache.computeIfAbsent(player, id -> new HashMap<>());
		T value = (T) values.get(setting);

		if (value == null) {
			value = this.find(setting, player);
			values.put(setting, value);
		}

		return value;
	}

	private <T> T find(Setting<T> setting, UUID player) {
		T value = this.omen.players.get(player).settings.get(setting);

		if (value != null) {
			return value;
		}

		for (Role role : this.omen.roles.of(player)) {
			value = this.ofRole(setting, role);

			if (value != null) {
				return value;
			}
		}

		if (setting.adminValue() != null && this.omen.permissions.isAdmin(player)) {
			return setting.adminValue();
		}

		return this.get(setting);
	}

	/** The value for someone who only has this role and Default. For the preview. */
	public <T> T ofOnlyRole(Setting<T> setting, Role role) {
		if (setting.gameWide()) {
			return this.get(setting);
		}

		T value = this.ofRole(setting, role);
		Role everyone = this.omen.roles.get(Role.DEFAULT);

		if (value == null && everyone != null) {
			value = this.ofRole(setting, everyone);
		}

		if (value == null && setting.adminValue() != null && this.omen.roles.withInherited(role).stream().anyMatch(source -> source.id().equals(Role.ADMIN))) {
			return setting.adminValue();
		}

		return value == null ? this.get(setting) : value;
	}

	/** The value a role gives, from itself or from a role it inherits. Null when it gives none. */
	private <T> @Nullable T ofRole(Setting<T> setting, Role role) {
		for (Role source : this.omen.roles.withInherited(role)) {
			T value = source.settings.get(setting);

			if (value != null) {
				return value;
			}
		}

		return null;
	}

	/** The value that counts in a scope, which can come from a lower layer. */
	public <T> T get(Setting<T> setting, SettingScope scope) {
		return switch (scope) {
			case SettingScope.Server all -> this.get(setting);
			case SettingScope.OfRole of -> {
				T value = this.ofRole(setting, of.role());
				yield value == null ? this.get(setting) : value;
			}
			case SettingScope.OfPlayer of -> this.get(setting, of.id());
		};
	}

	/** If the scope has a value of its own. */
	public boolean isChanged(Setting<?> setting, SettingScope scope) {
		return this.layer(scope).has(setting);
	}

	/** If any role, or any player that is loaded, has a value of its own. */
	public boolean hasOverrides(Setting<?> setting) {
		return this.omen.roles.all().stream().anyMatch(role -> role.settings.has(setting))
			|| this.omen.players.loaded().stream().anyMatch(player -> player.settings.has(setting));
	}

	private SettingLayer layer(SettingScope scope) {
		return switch (scope) {
			case SettingScope.Server all -> this.server;
			case SettingScope.OfRole of -> of.role().settings;
			case SettingScope.OfPlayer of -> this.omen.players.get(of.id()).settings;
		};
	}

	/** Admins of a page see it, and so does everyone who can use the feature it belongs to. */
	public boolean canSee(Actor actor, SettingPage page) {
		return this.omen.permissions.allowed(actor, Nodes.settings(page))
			|| page.ofFeature() && this.omen.permissions.allowed(actor, Nodes.feature(page.id()));
	}

	/** Admins of a page can change it for everyone. Who can edit a feature can change it for themselves. */
	public boolean canEdit(Actor actor, SettingPage page, SettingScope scope) {
		return this.omen.permissions.allowed(actor, Nodes.settings(page))
			|| scope instanceof SettingScope.OfPlayer of && this.canEditOwn(actor, page, of.id());
	}

	private boolean canEditOwn(Actor actor, SettingPage page, UUID player) {
		return actor.is(player) && page.ofFeature() && this.omen.permissions.canEdit(actor, Nodes.feature(page.id()));
	}

	/** Refuses when the actor may not change this setting in this scope. */
	public void requireAccess(Actor actor, Setting<?> setting, SettingScope scope) throws RefusedException {
		if (setting.gameWide() && !(scope instanceof SettingScope.Server)) {
			throw new RefusedException(Text.tr("setting.game_wide", "%s is the same for everyone, so it cannot differ per role or player.", setting.name()));
		}

		if (scope instanceof SettingScope.OfPlayer of && !this.canEditOwn(actor, setting.page(), of.id())) {
			this.omen.permissions.requireNotOwner(actor, of.id());
		}

		if (!this.canEdit(actor, setting.page(), scope)) {
			throw new RefusedException(Text.tr("setting.no_access", "You cannot change the settings of %s.", setting.page().name()));
		}
	}

	public <T> void set(Actor actor, Setting<T> setting, SettingScope scope, T value) throws RefusedException {
		this.requireAccess(actor, setting, scope);
		this.apply(actor, setting, scope, value);
	}

	/** Another tool with a permission of its own changes a value of the server. It has to check that permission first. */
	public <T> void change(Actor actor, Setting<T> setting, T value) {
		this.apply(actor, setting, SettingScope.SERVER, value);
	}

	/** A player picks something for themselves that a feature lets them pick. The feature decides if they may. */
	public <T> void choose(ServerPlayer player, Setting<T> setting, T value) {
		Actor actor = Actor.of(player);
		this.apply(actor, setting, new SettingScope.OfPlayer(player.getUUID(), actor.name()), value);
	}

	/** Goes back to the next layer. Gives false when there was nothing to reset. */
	public boolean reset(Actor actor, Setting<?> setting, SettingScope scope) throws RefusedException {
		return this.reset(actor, List.of(setting), scope) > 0;
	}

	/** Resets several settings and gives how many changed. Changes nothing at all when one of them is not allowed. */
	public int reset(Actor actor, Collection<Setting<?>> settings, SettingScope scope) throws RefusedException {
		for (Setting<?> setting : settings) {
			this.requireAccess(actor, setting, scope);
		}

		int count = 0;

		for (Setting<?> setting : settings) {
			if (this.layer(scope).has(setting)) {
				this.apply(actor, setting, scope, null);
				count++;
			}
		}

		return count;
	}

	/** Everything that differs from the defaults on the server now. */
	public SettingLayer snapshot() {
		return this.server.copy();
	}

	/** The settings that would change if the server had the values of this layer, and defaults for everything else. */
	public List<Setting<?>> differences(SettingLayer wanted) {
		return SettingRegistry.settings().stream().filter(setting -> this.differs(setting, wanted)).toList();
	}

	private <T> boolean differs(Setting<T> setting, SettingLayer wanted) {
		T value = wanted.get(setting);
		return !this.get(setting).equals(value == null ? setting.defaultValue() : value);
	}

	/** Gives the server the values of this layer, and defaults for everything else. Changes nothing at all when one of them is not allowed. */
	public int load(Actor actor, SettingLayer wanted) throws RefusedException {
		List<Setting<?>> different = this.differences(wanted);

		for (Setting<?> setting : different) {
			this.requireAccess(actor, setting, SettingScope.SERVER);
		}

		different.forEach(setting -> this.take(actor, setting, wanted));
		return different.size();
	}

	private <T> void take(Actor actor, Setting<T> setting, SettingLayer wanted) {
		this.apply(actor, setting, SettingScope.SERVER, wanted.get(setting));
	}

	private <T> void apply(Actor actor, Setting<T> setting, SettingScope scope, @Nullable T value) {
		SettingLayer layer = this.layer(scope);
		String before = setting.type().format(this.get(setting, scope));

		// The server has nothing below it, so its defaults do not have to be remembered.
		if (value == null || scope instanceof SettingScope.Server && value.equals(setting.defaultValue())) {
			layer.remove(setting);
		} else {
			layer.put(setting, value);
		}

		this.forgetCache();
		String after = setting.type().format(this.get(setting, scope));

		switch (scope) {
			case SettingScope.Server all -> this.omen.saves.changed(this);
			case SettingScope.OfRole of -> this.omen.saves.changed(this.omen.roles);
			case SettingScope.OfPlayer of -> {
				PlayerData data = this.omen.players.get(of.id());
				this.omen.players.changed(data);
			}
		}

		String target = switch (scope) {
			case SettingScope.Server all -> setting.id();
			case SettingScope.OfRole of -> setting.id() + " for role " + of.role().id();
			case SettingScope.OfPlayer of -> setting.id() + " for player " + of.name();
		};
		this.omen.audit.record(actor, value == null ? "setting reset" : "setting change", target, before, after);
		this.omen.sync.settingsChanged();
		this.omen.features.settingChanged(setting);
		setting.changed(this.omen);
	}

	/** Also needed when roles change, because they decide which values count. */
	public void forgetCache() {
		this.cache.clear();
	}

	@Override
	public void save() {
		JsonObject json = new JsonObject();
		json.add("settings", this.server.write());
		this.file.save(json);
	}
}
