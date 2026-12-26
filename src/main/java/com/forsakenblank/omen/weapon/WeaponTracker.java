package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemEntry;
import com.forsakenblank.omen.items.ItemTag;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.rules.tracking.Tracked;
import com.forsakenblank.omen.storage.ItemTree;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/**
 * SWP-08: every super weapon that exists as an item, and the limits for how many there can be of each one. They have an ID of
 * their own already, like all Omen items.
 */
public final class WeaponTracker extends ItemTracker {
	private final Weapons weapons;
	/** The keys of the weapons of which there are as many as allowed. */
	private Set<String> full = Set.of();

	WeaponTracker(OmenServer omen, Weapons weapons) {
		super(omen, "weapon-tracker.json", "weapons");
		this.weapons = weapons;
		this.full = this.findFull();
	}

	// The limits

	public int count(SavedItem weapon) {
		return (int) this.all().stream().filter(one -> one.what().equals(weapon.key())).count();
	}

	/** 0 is no limit. */
	public static int limit(SavedItem weapon) {
		return weapon.kind() instanceof WeaponKind kind ? weapon.get(kind.most) : 0;
	}

	/** Null when it was deleted. */
	public @Nullable SavedItem weaponOf(Tracked one) {
		return this.weapon(one.what());
	}

	private @Nullable SavedItem weapon(String key) {
		return this.weapons.saved.all().stream().filter(weapon -> weapon.key().equals(key)).findFirst().orElse(null);
	}

	private Set<String> findFull() {
		Set<String> found = new HashSet<>();

		for (SavedItem weapon : this.weapons.saved.all()) {
			if (limit(weapon) > 0 && this.count(weapon) >= limit(weapon)) {
				found.add(weapon.key());
			}
		}

		return found;
	}

	/** If there are as many of any weapon as allowed. */
	public boolean anyFull() {
		return !this.full.isEmpty();
	}

	/** If no more of these can be made. For everything that is not a super weapon this is false. */
	public boolean isFull(String key) {
		return this.full.contains(key);
	}

	/** A weapon was made, changed or deleted. */
	public void weaponsChanged() {
		this.countChanged();
	}

	/** Recipes for a weapon are on or off depending on this. */
	@Override
	protected void countChanged() {
		Set<String> now = this.findFull();

		if (!now.equals(this.full)) {
			this.full = now;
			this.omen.recipes.refresh();
		}
	}

	/** Refuses to make more of something than there can be. */
	public void requireRoom(ItemEntry entry, int more) throws RefusedException {
		if (entry instanceof SavedItem weapon && limit(weapon) > 0 && this.count(weapon) + (long) more > limit(weapon)) {
			throw new RefusedException(this.reason(weapon));
		}
	}

	/** Why there cannot be more. */
	public Component reason(SavedItem weapon) {
		return Text.tr("weapon.full", "There are %s of %s already, and there can be at most %s.", this.count(weapon), weapon.name(), limit(weapon));
	}

	@Override
	public boolean hasRoomFor(ItemStack stack) {
		Map<String, Integer> inside = new HashMap<>();
		ItemTree.visit(stack, (found, around) -> {
			if (this.counts(found)) {
				inside.merge(this.whatIs(found), 1, Integer::sum);
			}
		});
		return inside.entrySet().stream().allMatch(entry -> {
			SavedItem weapon = this.weapon(entry.getKey());
			return weapon == null || limit(weapon) == 0 || this.count(weapon) + entry.getValue() <= limit(weapon);
		});
	}

	// What counts

	/** What does nothing anymore does not count. */
	@Override
	protected boolean counts(ItemStack stack) {
		ItemTag tag = ItemTag.of(stack);
		return tag != null && !tag.isDead() && this.weapon(tag.key()) != null;
	}

	@Override
	protected @Nullable UUID idOf(ItemStack stack) {
		ItemTag tag = ItemTag.of(stack);
		return tag == null ? null : tag.id();
	}

	@Override
	protected UUID giveId(ItemStack stack) {
		return ItemTag.renew(stack);
	}

	@Override
	protected String whatIs(ItemStack stack) {
		return Objects.requireNonNull(ItemTag.of(stack)).key();
	}

	@Override
	protected boolean canExist(Tracked one) {
		return this.weaponOf(one) != null;
	}

	@Override
	protected AdminTool tool() {
		return AdminTool.WEAPONS;
	}

	@Override
	protected String auditName() {
		return "weapon";
	}

	@Override
	protected Component unknown(String id) {
		return Text.tr("weapon.unknown", "There is no super weapon with the ID %s.", id);
	}
}
