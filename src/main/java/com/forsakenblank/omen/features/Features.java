package com.forsakenblank.omen.features;

import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.features.cloak.Cloak;
import com.forsakenblank.omen.features.disguise.DisguiseAbility;
import com.forsakenblank.omen.features.silentstep.SilentStep;

/** Every ability, trait and tool of Omen, in the order they are shown. */
public final class Features {
	public static final Cloak CLOAK = FeatureRegistry.register(new Cloak());
	public static final DisguiseAbility DISGUISE = FeatureRegistry.register(new DisguiseAbility());
	public static final SilentStep SILENT_STEP = FeatureRegistry.register(new SilentStep());

	private Features() {
	}

	/** Call this while the game starts. */
	public static void register() {
		CLOAK.registerRules();
		DISGUISE.registerRules();
	}
}
