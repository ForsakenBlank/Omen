package com.forsakenblank.omen.data;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.mixin.bot.UserNameCacheAccessor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import com.google.gson.JsonParser;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** Loads player files when they are first needed, and keeps them until the server stops. */
public final class PlayerStore {
	private final OmenServer omen;
	private final Map<UUID, PlayerData> loaded = new HashMap<>();
	/** The names of everyone who ever played here with Omen, in lower case. Empty until the files were read. */
	private volatile Set<String> everyone = Set.of();

	public PlayerStore(OmenServer omen) {
		this.omen = omen;
		Path folder = omen.folder.resolve("players");
		omen.io.run("read the names of all players", () -> this.everyone = readNames(folder));
	}

	/** Minecraft forgets who played here after a month, so the files are asked too. */
	private static Set<String> readNames(Path folder) throws IOException {
		if (!Files.isDirectory(folder)) {
			return Set.of();
		}

		Set<String> names = new HashSet<>();

		try (Stream<Path> files = Files.list(folder)) {
			for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
				try {
					names.add(JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("name").getAsString().toLowerCase(Locale.ROOT));
				} catch (IOException | RuntimeException e) {
					// It is reported when that player is really needed.
				}
			}
		}

		return names;
	}

	/** If a player with this name is or was here since Omen is on this server. */
	public boolean hasPlayed(String name) {
		return !name.isEmpty() && (this.everyone.contains(name.toLowerCase(Locale.ROOT)) || this.omen.server.getPlayerList().getPlayerByName(name) != null
			|| this.loaded.values().stream().anyMatch(player -> player.name.equalsIgnoreCase(name)));
	}

	/** The same, and everyone else who Minecraft knows here. Those can also be accounts that somebody only looked up. Never asks Mojang, because that takes too long. */
	public boolean isKnownName(String name) {
		String key = name.toLowerCase(Locale.ROOT);
		return this.hasPlayed(name) || !key.isEmpty() && (this.omen.server.services().nameToIdCache() instanceof UserNameCacheAccessor cache && cache.omen$names().containsKey(key));
	}

	public PlayerData get(UUID id) {
		PlayerData data = this.loaded.get(id);

		if (data == null) {
			JsonFile file = new JsonFile(this.omen.folder.resolve("players").resolve(id + ".json"), List.of(), this.omen.io, this.omen.problems);
			data = new PlayerData(id, file, this.omen.problems);
			this.loaded.put(id, data);
		}

		return data;
	}

	/** Forgets a bot. Its data was never changed, so there is no file either. */
	public void drop(UUID id) {
		this.loaded.remove(id);
	}

	public Collection<PlayerData> loaded() {
		return this.loaded.values();
	}

	public void changed(PlayerData data) {
		this.omen.saves.changed(data);
	}

	public void joined(ServerPlayer player) {
		PlayerData data = this.get(player.getUUID());
		String name = player.getGameProfile().name();

		if (!data.name.equals(name)) {
			data.name = name;
			this.changed(data);
		}
	}

	/** The best known name of a player, or their UUID. */
	public String name(UUID id) {
		String name = this.get(id).name;

		if (!name.isEmpty()) {
			return name;
		}

		return this.omen.server.services().nameToIdCache().get(id).map(NameAndId::name).orElseGet(id::toString);
	}

	/** Finds an online or offline player by name or UUID. Asks Mojang for names that are not known yet, like vanilla does. */
	public NameAndId find(String nameOrId) throws RefusedException {
		ServerPlayer online = this.omen.server.getPlayerList().getPlayerByName(nameOrId);

		if (online != null) {
			return online.nameAndId();
		}

		if (nameOrId.length() == 36) {
			try {
				UUID id = UUID.fromString(nameOrId);
				return new NameAndId(id, this.name(id));
			} catch (IllegalArgumentException e) {
				throw unknown(nameOrId);
			}
		}

		return this.omen.server.services().nameToIdCache().get(nameOrId).orElseThrow(() -> unknown(nameOrId));
	}

	private static RefusedException unknown(String name) {
		return new RefusedException(Text.tr("player.unknown", "There is no player called %s.", name));
	}
}
