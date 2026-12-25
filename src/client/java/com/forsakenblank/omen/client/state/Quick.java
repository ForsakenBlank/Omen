package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;

import java.util.List;

import org.jspecify.annotations.Nullable;

/** What was used last, and what the player gave a star. */
public final class Quick {
	private static final int MAX_RECENT = 12;
	private static final int MAX_FAVOURITES = 60;

	/** While a macro sends its commands. The macro itself was used, and not everything in it. */
	private static boolean ignoring;

	private Quick() {
	}

	/** Runs something that does not count as using anything. */
	public static void without(Runnable action) {
		ignoring = true;

		try {
			action.run();
		} finally {
			ignoring = false;
		}
	}

	/** Something was used. It goes to the front, also when it was used in another way before. */
	public static void used(PinTarget target) {
		if (ignoring || ClientState.previewing()) {
			return;
		}

		PinTarget kept = target;

		if (target instanceof PinTarget.OfFeature of && !of.options().isEmpty()) {
			// Doing exactly the same again is often not wanted, such as saving a home. So it asks.
			kept = new PinTarget.OfFeature(of.id(), true, 0, "");
		}

		ClientData.RECENT.removeIf(old -> isSame(old, target));
		ClientData.RECENT.addFirst(kept);

		while (ClientData.RECENT.size() > MAX_RECENT) {
			ClientData.RECENT.removeLast();
		}

		ClientData.changed();
	}

	/** One feature is only there once, whatever its level is. */
	private static boolean isSame(PinTarget one, PinTarget two) {
		return one instanceof PinTarget.OfFeature first && two instanceof PinTarget.OfFeature second ? first.id().equals(second.id()) : one.equals(two);
	}

	/** A command was sent. When it uses a feature, that counts as using it. */
	public static void sent(String command) {
		String[] words = command.trim().split("\\s+", 3);
		boolean longForm = words.length == 3 && words[0].equals("omen") && words[1].equals("use");
		String[] use = longForm ? words[2].split("\\s+", 2) : command.trim().split("\\s+", 2);
		Feature feature = longForm ? FeatureRegistry.get(use[0]) : byCommand(use[0]);

		if (feature == null || ClientState.ownAccess(feature.id()) == null) {
			return;
		}

		String rest = use.length < 2 ? "" : use[1].trim();
		String[] parts = rest.split("\\s+", 2);
		int level = 0;

		if (feature.takesLevel() && parts[0].matches("\\d{1,3}")) {
			level = Integer.parseInt(parts[0]);
			rest = parts.length < 2 ? "" : parts[1];
		}

		// Turning something off is not another way of using it.
		if (level == 0 && rest.isEmpty() && ClientState.ownStatus(feature).on()) {
			for (PinTarget old : ClientData.RECENT) {
				if (old instanceof PinTarget.OfFeature of && of.id().equals(feature.id())) {
					used(of);
					return;
				}
			}
		}

		used(new PinTarget.OfFeature(feature.id(), false, level, rest));
	}

	private static @Nullable Feature byCommand(String word) {
		for (Feature feature : FeatureRegistry.all()) {
			if (word.equals(feature.command())) {
				return feature;
			}
		}

		return null;
	}

	/** The last things that were used and can be used here, newest first. What has a star is left out. */
	public static List<PinTarget> recent() {
		return ClientData.RECENT.stream().filter(target -> target.available() && !isFavourite(target)).toList();
	}

	public static void clearRecent() {
		ClientData.RECENT.clear();
		ClientData.changed();
	}

	/** What has a star, also what cannot be used here. */
	public static List<PinTarget> favourites() {
		return List.copyOf(ClientData.FAVOURITES);
	}

	public static boolean isFavourite(PinTarget target) {
		return ClientData.FAVOURITES.contains(target);
	}

	/** Gives something a star, or takes it away. Gives false when there are too many already. */
	public static boolean toggleFavourite(PinTarget target) {
		if (!ClientData.FAVOURITES.remove(target)) {
			if (ClientData.FAVOURITES.size() >= MAX_FAVOURITES) {
				return false;
			}

			ClientData.FAVOURITES.add(target);
		}

		ClientData.changed();
		return true;
	}
}
