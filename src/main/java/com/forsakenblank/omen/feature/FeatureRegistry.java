package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingRegistry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/** Every feature. Registering one here is all it takes to get its commands, permission and settings page. */
public final class FeatureRegistry {
	private static final Map<String, Feature> FEATURES = new LinkedHashMap<>();
	private static final List<Trait> TRAITS = new ArrayList<>();

	private FeatureRegistry() {
	}

	/** Call this while the game starts. */
	public static <F extends Feature> F register(F feature) {
		if (FEATURES.putIfAbsent(feature.id(), feature) != null) {
			throw new IllegalStateException("Feature " + feature.id() + " exists twice");
		}

		SettingRegistry.register(feature.page());

		if (feature instanceof Trait trait) {
			TRAITS.add(trait);
		}

		return feature;
	}

	public static Collection<Feature> all() {
		return Collections.unmodifiableCollection(FEATURES.values());
	}

	static List<Trait> traits() {
		return Collections.unmodifiableList(TRAITS);
	}

	public static @Nullable Feature get(String id) {
		return FEATURES.get(id);
	}

	public static Feature require(String id) throws RefusedException {
		Feature feature = FEATURES.get(id);

		if (feature == null) {
			throw new RefusedException(Text.tr("feature.unknown", "There is no feature called %s.", id));
		}

		return feature;
	}
}
