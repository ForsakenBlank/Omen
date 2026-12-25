package com.forsakenblank.omen.bot;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.mixin.bot.PlayerListAccessor;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Makes bots, and keeps track of them. Carpet makes their bodies, and only {@link CarpetBots} knows about Carpet.
 *
 * <p>A bot is a real player in the world, but it never joins. So it is not in {@code PlayerList}, and everything that goes
 * through all players leaves it out by itself: saving, the player list, polls, teams and settings. Games only get the
 * entry they need to show it, which is not in the list. {@code ServerLevel#players()} does have bots in it.
 */
public final class BotService {
	private static final String CARPET = "carpet";
	private static final int SEEN_CHUNKS = 2;
	private static @Nullable BotMaker maker;

	private final OmenServer omen;
	private final Map<UUID, Bot> bots = new LinkedHashMap<>();

	public BotService(OmenServer omen) {
		this.omen = omen;
	}

	/** Call this while the game starts. */
	public static void register() {
		maker = findMaker();
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			Bot bot = of(entity);

			if (bot == null) {
				return true;
			}

			bot.life().outOfHealth(bot, source);
			return false;
		});
	}

	private static @Nullable BotMaker findMaker() {
		if (!FabricLoader.getInstance().isModLoaded(CARPET)) {
			Omen.LOGGER.warn("Carpet is missing, so there are no test dummies and no level 3 decoys. Everything else works.");
			return null;
		}

		try {
			return new CarpetBots();
		} catch (LinkageError e) {
			Omen.LOGGER.error("This version of Carpet does not work with Omen, so there are no test dummies and no level 3 decoys", e);
			return null;
		}
	}

	public static boolean available() {
		return maker != null;
	}

	public static void requireAvailable() throws RefusedException {
		if (maker == null) {
			throw new RefusedException(Text.tr("bot.missing", "Bots do not work, because Carpet could not be loaded. The server log has the details."));
		}
	}

	private static @Nullable Bot of(@Nullable Entity entity) {
		OmenServer omen = entity instanceof ServerPlayer ? OmenServer.get() : null;
		return omen == null || omen.bots.bots.isEmpty() ? null : omen.bots.bots.get(entity.getUUID());
	}

	/** If this is a bot of Omen. Quick, and always false for real players. */
	public static boolean isBot(@Nullable Entity entity) {
		return of(entity) != null;
	}

	/** What a bot does, or null when this is no bot. Tells what kind of bot it is. */
	public static Bot.@Nullable Life life(@Nullable Entity entity) {
		Bot bot = of(entity);
		return bot == null ? null : bot.life();
	}

	/** If this is a bot that does not keep the world around it loaded. */
	public static boolean loadsNothing(ServerPlayer player) {
		Bot bot = of(player);
		return bot != null && !bot.life().loadsChunks();
	}

	/** If a bot is in the player list. */
	public boolean isListed(ServerPlayer body) {
		Bot bot = this.bots.get(body.getUUID());
		return bot != null && bot.life().isListed();
	}

	/** The bot with this ID, or null. */
	public @Nullable ServerPlayer body(UUID id) {
		Bot bot = this.bots.get(id);
		return bot == null ? null : bot.body();
	}

	public List<ServerPlayer> bodies() {
		return this.bots.isEmpty() ? List.of() : this.bots.values().stream().map(Bot::body).toList();
	}

	/** @param looks which layers of the skin are shown, and the main hand */
	public Bot spawn(GameProfile look, ClientInformation looks, ServerLevel level, Vec3 place, float yaw, Bot.Life life) throws RefusedException {
		requireAvailable();
		// Never the ID of a real account, because two players with the same one cannot be in a world.
		GameProfile profile = new GameProfile(UUID.randomUUID(), look.name(), look.properties());
		ServerPlayer body;

		try {
			// The body looks no further than it has to.
			body = maker.make(level, profile, new ClientInformation(looks.language(), SEEN_CHUNKS, looks.chatVisibility(), looks.chatColors(),
				looks.modelCustomisation(), looks.mainHand(), looks.textFilteringEnabled(), looks.allowsListing(), looks.particleStatus()));
		} catch (LinkageError | RuntimeException e) {
			this.forget(profile.id());
			Omen.LOGGER.error("Carpet could not make a bot", e);
			throw new RefusedException(Text.tr("bot.missing", "Bots do not work, because Carpet could not be loaded. The server log has the details."));
		}

		// From here on, nobody hears of its advancements and statistics, and they are never written to a file.
		body.getAdvancements().stopListening();
		this.forget(profile.id());

		body.snapTo(place.x, place.y, place.z, yaw, 0);
		body.setYHeadRot(yaw);
		body.setYBodyRot(yaw);
		body.getAttribute(Attributes.WAYPOINT_TRANSMIT_RANGE).setBaseValue(0);
		body.getAttribute(Attributes.WAYPOINT_RECEIVE_RANGE).setBaseValue(0);

		Bot bot = new Bot(body, life, (forward, left, sneaking, sprinting) -> maker.steer(body, forward, left, sneaking, sprinting));
		this.bots.put(profile.id(), bot);
		this.omen.identity.botJoins(body);
		body.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
		level.addNewPlayer(body);
		// Without this it could not be hurt during the first seconds, like a player whose game is still loading.
		body.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		return bot;
	}

	/** Takes a bot out of the world. Nothing drops. */
	public void remove(Bot bot) {
		ServerPlayer body = bot.body();

		if (this.bots.remove(body.getUUID()) == null) {
			return;
		}

		// They would bring back someone who is not there anymore.
		List.copyOf(body.getEnderPearls()).forEach(Entity::discard);
		this.omen.identity.botLeaves(body);
		body.disconnect();
		body.stopRiding();

		if (!body.isRemoved()) {
			body.level().removePlayerImmediately(body, Entity.RemovalReason.DISCARDED);
		}

		body.getTextFilter().leave();
		this.forget(body.getUUID());
		this.omen.players.drop(body.getUUID());
		this.omen.homes.forget(body.getUUID());
		this.omen.movement.forget(body.getUUID());
		this.omen.items.left(body.getUUID());
		this.omen.identity.changed();
	}

	/** Minecraft remembers the statistics and advancements of everyone it ever made. */
	private void forget(UUID id) {
		PlayerListAccessor players = (PlayerListAccessor) this.omen.server.getPlayerList();
		players.omen$stats().remove(id);
		players.omen$advancements().remove(id);
	}

	/** Something wants to take this player off the server. Gives false when it is no bot, and then nothing happened. */
	public static boolean kicked(ServerPlayer player) {
		Bot bot = of(player);
		OmenServer omen = OmenServer.get();

		if (bot == null || omen == null) {
			return false;
		}

		omen.bots.remove(bot);
		bot.life().gone(bot);
		return true;
	}

	public void tick() {
		if (this.bots.isEmpty()) {
			return;
		}

		for (Bot bot : List.copyOf(this.bots.values())) {
			if (bot.body().isRemoved()) {
				this.remove(bot);
				bot.life().gone(bot);
				continue;
			}

			try {
				bot.life().tick(bot);
			} catch (RuntimeException e) {
				Omen.LOGGER.error("A bot had an error and was removed", e);
				this.remove(bot);
				bot.life().gone(bot);
			}
		}
	}

	/** The world closes. */
	public void close() {
		Collection<Bot> all = List.copyOf(this.bots.values());
		all.forEach(this::remove);
	}
}
