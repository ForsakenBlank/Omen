package com.forsakenblank.omen.data;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Collects changed files, so that many changes close together are written once. */
public final class SaveQueue {
	private final Set<Savable> changed = new LinkedHashSet<>();

	public void changed(Savable savable) {
		this.changed.add(savable);
	}

	/** For something that no longer exists. */
	public void forget(Savable savable) {
		this.changed.remove(savable);
	}

	public void flush() {
		if (this.changed.isEmpty()) {
			return;
		}

		List<Savable> saving = List.copyOf(this.changed);
		this.changed.clear();
		saving.forEach(Savable::save);
	}
}
