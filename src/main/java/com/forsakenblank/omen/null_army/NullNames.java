package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.mixin.bot.UserNameCacheAccessor;

import java.util.Locale;
import java.util.function.Predicate;

import net.minecraft.util.RandomSource;

/** Makes up the names of null members. */
final class NullNames {
	private static final String LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
	private static final String SCRAMBLED = LETTERS + "_";
	private static final int SHORTEST = 8;
	private static final int LONGEST = 16;
	private static final String COMMANDER = "____";
	private static final int TRIES = 200;

	private NullNames() {
	}

	/** @param taken if another null member has this name already */
	static String make(OmenServer omen, NullRank rank, Predicate<String> taken) {
		RandomSource random = omen.server.overworld().getRandom();
		String name = rank == NullRank.COMMANDER ? COMMANDER : scrambled(random);

		// With very many commanders all of their names are taken at some point. Then two have the same one.
		for (int tries = 0; tries < TRIES && (taken.test(name) || wasHere(omen, name)); tries++) {
			name = rank == NullRank.COMMANDER ? COMMANDER + LETTERS.charAt(random.nextInt(LETTERS.length())) + COMMANDER : scrambled(random);
		}

		return name;
	}

	private static String scrambled(RandomSource random) {
		StringBuilder name = new StringBuilder();

		for (int left = SHORTEST + random.nextInt(LONGEST - SHORTEST + 1); left > 0; left--) {
			name.append(SCRAMBLED.charAt(random.nextInt(SCRAMBLED.length())));
		}

		return name.toString();
	}

	/** If a real player has this name, now or at some time before. Never asks Mojang, because that takes too long. */
	private static boolean wasHere(OmenServer omen, String name) {
		return omen.server.getPlayerList().getPlayerByName(name) != null
			|| omen.players.loaded().stream().anyMatch(player -> player.name.equalsIgnoreCase(name))
			|| omen.server.services().nameToIdCache() instanceof UserNameCacheAccessor cache && cache.omen$names().containsKey(name.toLowerCase(Locale.ROOT));
	}
}
