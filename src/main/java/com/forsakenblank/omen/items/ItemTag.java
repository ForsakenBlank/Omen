package com.forsakenblank.omen.items;

import com.forsakenblank.omen.mixin.items.CustomDataAccessor;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import org.jspecify.annotations.Nullable;

/**
 * The hidden data that makes a vanilla item an Omen item.
 *
 * @param kind     the ID of its {@link ItemKind}
 * @param key      the key of its {@link ItemEntry}
 * @param id       its own ID, so that no two items are the same
 * @param left     the uses that are left, or {@link #NO_LIMIT}
 * @param of       the uses that the entry had when this was written
 * @param revision the revision of the entry when this was written
 * @param made     when it was made, in milliseconds since 1970. 0 for items from before this was written down
 * @param once     if it can be used once and then breaks, whatever its entry says
 */
public record ItemTag(String kind, String key, UUID id, int left, int of, int revision, long made, boolean once) {
	public static final int NO_LIMIT = -1;
	/** The revision of an item whose entry was deleted. */
	static final int DEAD = -1;
	private static final String TAG = "omen_item";

	/** Null for everything that is not an Omen item. */
	public static @Nullable ItemTag of(ItemStack stack) {
		CompoundTag tag = find(stack);
		return tag == null ? null : new ItemTag(tag.getStringOr("kind", ""), tag.getStringOr("key", ""), tag.read("id", UUIDUtil.CODEC).orElse(Util.NIL_UUID),
			tag.getIntOr("left", 0), tag.getIntOr("of", 0), tag.getIntOr("revision", DEAD), tag.getLongOr("made", 0), tag.getBooleanOr("once", false));
	}

	/** Quick, and works on the player's own game too. */
	static boolean isOn(ItemStack stack) {
		return find(stack) != null;
	}

	private static @Nullable CompoundTag find(ItemStack stack) {
		CustomData data = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
		// Without copying all of it, because this is asked very often.
		return data == null ? null : ((CustomDataAccessor) (Object) data).omen$tag().getCompound(TAG).orElse(null);
	}

	void write(ItemStack stack) {
		CompoundTag tag = new CompoundTag();
		tag.putString("kind", this.kind);
		tag.putString("key", this.key);
		tag.store("id", UUIDUtil.CODEC, this.id);
		tag.putInt("left", this.left);
		tag.putInt("of", this.of);
		tag.putInt("revision", this.revision);
		tag.putLong("made", this.made);

		if (this.once) {
			tag.putBoolean("once", true);
		}

		CustomData.update(DataComponents.CUSTOM_DATA, stack, all -> all.put(TAG, tag));
	}

	/** A new item. */
	static ItemTag fresh(ItemEntry entry, boolean once) {
		if (once) {
			return new ItemTag(entry.kind().id(), entry.key(), UUID.randomUUID(), 1, 1, entry.revision(), System.currentTimeMillis(), true);
		}

		return new ItemTag(entry.kind().id(), entry.key(), UUID.randomUUID(), entry.uses() == 0 ? NO_LIMIT : entry.uses(), entry.uses(), entry.revision(), System.currentTimeMillis(), false);
	}

	/** The same item after its entry changed. What was used already stays used, but nothing breaks because of a change. */
	ItemTag follow(ItemEntry entry) {
		if (this.once) {
			return new ItemTag(this.kind, this.key, this.id, this.left, this.of, entry.revision(), this.made, true);
		}

		int uses = entry.uses();
		int now = uses == 0 ? NO_LIMIT
			: this.left == 0 ? 0
			: this.left == NO_LIMIT ? uses
			: Math.clamp((long) this.left + uses - this.of, 1, uses);
		return new ItemTag(this.kind, this.key, this.id, now, uses, entry.revision(), this.made, false);
	}

	/** Gives an Omen item a new ID, because it is a copy of another one. */
	public static UUID renew(ItemStack stack) {
		ItemTag tag = Objects.requireNonNull(of(stack));
		ItemTag now = new ItemTag(tag.kind, tag.key, UUID.randomUUID(), tag.left, tag.of, tag.revision, tag.made, tag.once);
		now.write(stack);
		return now.id;
	}

	/** Gets an ID of its own, because it can be a copy of one that still works. */
	ItemTag dead() {
		return new ItemTag(this.kind, this.key, UUID.randomUUID(), this.left, this.of, DEAD, this.made, this.once);
	}

	public boolean isDead() {
		return this.revision == DEAD;
	}

	ItemTag withLeft(int left) {
		return new ItemTag(this.kind, this.key, this.id, left, this.of, this.revision, this.made, this.once);
	}

	boolean isFor(ItemEntry entry) {
		return this.key.equals(entry.key()) && this.kind.equals(entry.kind().id());
	}
}
