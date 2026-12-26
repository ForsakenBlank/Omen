package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;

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
		for (int tries = 0; tries < TRIES && (taken.test(name) || omen.players.isKnownName(name)); tries++) {
			name = rank == NullRank.COMMANDER ? COMMANDER + LETTERS.charAt(random.nextInt(LETTERS.length())) + COMMANDER : scrambled(random);
		}

		return name;
	}

	/** The one from the settings, when it is free. Otherwise one like other commanders. */
	static String boss(OmenServer omen, Predicate<String> taken) {
		String name = omen.settings.get(NullBossSettings.NAME);
		return name.isEmpty() || taken.test(name) || omen.players.isKnownName(name) ? make(omen, NullRank.COMMANDER, taken) : name;
	}

	private static String scrambled(RandomSource random) {
		StringBuilder name = new StringBuilder();

		for (int left = SHORTEST + random.nextInt(LONGEST - SHORTEST + 1); left > 0; left--) {
			name.append(SCRAMBLED.charAt(random.nextInt(SCRAMBLED.length())));
		}

		return name.toString();
	}
}
