package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.permission.Role;

import java.util.UUID;

/** Whose value of a setting is changed. */
public sealed interface SettingScope {
	Server SERVER = new Server();

	/** Everyone who has no value of their own or through a role. */
	record Server() implements SettingScope {
	}

	record OfRole(Role role) implements SettingScope {
	}

	record OfPlayer(UUID id, String name) implements SettingScope {
	}
}
