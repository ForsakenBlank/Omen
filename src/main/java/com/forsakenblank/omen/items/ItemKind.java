package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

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

	/**
	 * If a left click uses it. Then nothing is hit.
	 *
	 * @param air if the click was on nothing, and not on a block or an entity
	 */
	public boolean takesLeft(ServerPlayer player, ItemEntry entry, boolean air) {
		return this.takes(entry, ItemClick.LEFT);
	}

	/** If this use only ends or steers what the same item started. Then the cooldown and the uses do not matter. */
	public boolean ends(ItemUse use) {
		return false;
	}

	/** Does it. Nothing is taken when this refuses. */
	public abstract ItemUse.Outcome use(ItemUse use) throws RefusedException;

	/** What Minecraft's own item can do that these items need, such as saving someone from dying. Everything else is taken off. */
	public Set<DataComponentType<?>> keeps() {
		return Set.of();
	}

	/** Puts something on a new item that the look has no place for, such as an enchantment. */
	protected void finish(OmenServer omen, ItemStack stack) {
	}

	/** If the uses that are left show as the durability of the item. */
	protected boolean showsUses() {
		return false;
	}

	/** If an item does nothing anymore, although what it was made from is still there. */
	public boolean isDead(OmenServer omen, ItemTag tag) {
		return false;
	}

	/** The lore of an item that does nothing anymore. */
	public Component deadReason() {
		return Text.tr("items.gone", "This item does nothing anymore. What it was made from was deleted.");
	}

	/** If something that this item started still goes on, so that it stays without any uses left. See {@link ItemUse.Outcome#STARTED}. */
	protected boolean isWaiting(OmenServer omen, ServerPlayer player, UUID item) {
		return omen.features.isOnThrough(item)
			|| omen.players.get(player.getUUID()).restore.values().stream().anyMatch(saved -> saved.pass() != null && saved.pass().item().equals(item));
	}

	/** The lore of an item that has no uses left, and only stays because of that. */
	protected Component waitingReason() {
		return Text.tr("items.last_use", "It is on. Use it again to turn it off");
	}
}
