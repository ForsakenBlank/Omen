package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Set;
import java.util.stream.Stream;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/**
 * One kind of Omen item, such as ability items. Says which ones there are and what happens when one is used. Register it in
 * {@link ItemKinds}. Everything else, such as uses, cooldowns, the look and what an item must not be used for, comes by itself.
 */
public abstract class ItemKind {
	private final String id;
	private final String name;

	protected ItemKind(String id, String name) {
		if (!id.matches("[a-z0-9_]+")) {
			throw new IllegalArgumentException("Bad item kind " + id);
		}

		this.id = id;
		this.name = name;
	}

	public final String id() {
		return this.id;
	}

	public final Component displayName() {
		return Text.tr("items.kind." + this.id, this.name);
	}

	/** Everything of this kind that items can be made from now. These can be given and be the result of recipes. */
	public abstract Stream<? extends ItemEntry> entries(OmenServer omen);

	/** Null when it was deleted. */
	public @Nullable ItemEntry find(OmenServer omen, String key) {
		return this.entries(omen).filter(entry -> entry.key().equals(key)).findFirst().orElse(null);
	}

	/** If this click uses it. A right click never does what it does in Minecraft, and a left click that is not used hits like always. */
	public boolean takes(ItemEntry entry, ItemClick click) {
		return click == ItemClick.RIGHT;
	}

	/** If this use only ends what the same item started. Then the cooldown does not matter. */
	public boolean ends(ItemUse use) {
		return false;
	}

	/** Does it. Nothing is taken when this refuses. */
	public abstract ItemUse.Outcome use(ItemUse use) throws RefusedException;

	/** What Minecraft's own item can do that these items need, such as saving someone from dying. Everything else is taken off. */
	public Set<DataComponentType<?>> keeps() {
		return Set.of();
	}
}
