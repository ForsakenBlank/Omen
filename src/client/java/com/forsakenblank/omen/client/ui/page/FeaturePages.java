package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.features.Features;

import java.util.Map;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/** Tools with a page of their own in the UI, next to their settings. */
public final class FeaturePages {
	private static final Map<Feature, Supplier<Tab>> PAGES = Map.of(
		Features.VOID_CHEST, VoidChestPage::new,
		Features.HOMES, HomesPage::new,
		Features.SPECTATE, SpectatePage::new,
		Features.DEATH_REPLAY, ReplaysPage::new,
		Features.POLLS, PollsPage::new,
		Features.NULL_ORDERS, NullOrdersPage::new);

	private FeaturePages() {
	}

	/** Null for a feature without a page. */
	public static @Nullable Supplier<Tab> of(Feature feature) {
		return PAGES.get(feature);
	}
}
