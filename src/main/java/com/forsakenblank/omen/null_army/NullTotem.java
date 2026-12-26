package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.items.ItemTag;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/**
 * NUL-08: which Totem of Null is the newest, and who carries it.
 *
 * <p>Nothing is remembered about how someone got or lost it. It is always looked for where it can be: in the inventory of
 * someone who is here, on their cursor, or in their small crafting grid. So whatever happened to it, such as a chest, a trade,
 * {@code /clear}, the void or leaving the server, nobody carries it as soon as it is not there anymore.
 *
 * <p>Every item knows when it was made. The first time that someone has one that is newer than all before, that one counts from
 * then on, and older ones are dead. When there are two of the same, such as after a rollback or a snapshot, the one of who has
 * it already stays, and the others are dead.
 */
public final class NullTotem {
	private final OmenServer omen;
	private final NullArmy army;
	private final NullGear file;
	/** Who had it when it was last looked for, and where. Is checked again every time that someone asks. */
	private @Nullable UUID carrier;
	private int slot;
	/** Who heard last that they lead everyone. */
	private @Nullable UUID told;
	/** The tick in which nobody had it, so that it is not looked for again and again. */
	private long missingAt = -1;

	NullTotem(OmenServer omen, NullArmy army, NullGear file) {
		this.omen = omen;
		this.army = army;
		this.file = file;
	}

	/** A stack that somebody has, and how to put something else in its place. */
	private record Held(ServerPlayer player, int slot, ItemStack stack, Consumer<ItemStack> place) {
	}

	/** Everywhere something can be that counts as being carried. What is in a shulker box or bundle is in there, and not on them. */
	private static List<Held> places(ServerPlayer player) {
		// Is asked in every tick, so nothing is made for all the other items.
		List<Held> places = new ArrayList<>(0);
		Inventory inventory = player.getInventory();

		for (int i = 0; i < inventory.getContainerSize(); i++) {
			int slot = i;
			ItemStack stack = inventory.getItem(slot);

			if (tag(stack) != null) {
				places.add(new Held(player, slot, stack, other -> inventory.setItem(slot, other)));
			}
		}

		int more = inventory.getContainerSize();
		ItemStack carried = player.containerMenu.getCarried();

		if (tag(carried) != null) {
			places.add(new Held(player, more, carried, player.containerMenu::setCarried));
		}

		CraftingContainer grid = player.inventoryMenu.getCraftSlots();

		for (int i = 0; i < grid.getContainerSize(); i++) {
			int slot = i;
			ItemStack stack = grid.getItem(slot);

			if (tag(stack) != null) {
				places.add(new Held(player, more + 1 + slot, stack, other -> grid.setItem(slot, other)));
			}
		}

		return places;
	}

	/** What is in one of the {@link #places}. */
	private static ItemStack at(ServerPlayer player, int slot) {
		Inventory inventory = player.getInventory();
		int more = slot - inventory.getContainerSize();
		return more < 0 ? inventory.getItem(slot) : more == 0 ? player.containerMenu.getCarried() : player.inventoryMenu.getCraftSlots().getItem(more - 1);
	}

	/** Null for everything that is no Totem of Null, and for one without power. */
	private static @Nullable ItemTag tag(ItemStack stack) {
		ItemTag tag = stack.isEmpty() ? null : ItemTag.of(stack);
		return tag != null && !tag.isDead() && tag.kind().equals(ItemKinds.TOTEM_OF_NULL.id()) ? tag : null;
	}

	private boolean isNewest(ItemStack stack) {
		ItemTag tag = tag(stack);
		return tag != null && this.file.totem() != null && tag.id().equals(this.file.totem().id());
	}

	/** If a newer one was made since. */
	boolean isOld(ItemTag tag) {
		NullGear.Totem newest = this.file.totem();
		return newest != null && !tag.id().equals(newest.id()) && tag.made() <= newest.made();
	}

	/** Who carries the newest one right now, also when it does not make them the leader. Null for nobody. */
	public @Nullable ServerPlayer carrier() {
		if (this.file.totem() == null) {
			return null;
		}

		ServerPlayer last = this.carrier == null ? null : this.omen.server.getPlayerList().getPlayer(this.carrier);

		if (last != null && this.isNewest(at(last, this.slot))) {
			return last;
		}

		if (this.missingAt == this.omen.scheduler.now()) {
			return null;
		}

		if (last != null) {
			// Moved within their own inventory.
			for (Held held : places(last)) {
				if (this.isNewest(held.stack)) {
					this.slot = held.slot;
					return last;
				}
			}
		}

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			for (Held held : places(player)) {
				if (this.isNewest(held.stack)) {
					this.carrier = player.getUUID();
					this.slot = held.slot;
					return player;
				}
			}
		}

		this.carrier = null;
		this.missingAt = this.omen.scheduler.now();
		return null;
	}

	/** Who leads because of it, or null. Someone who is locked down cannot use anything of Omen, so they do not. */
	@Nullable UUID leader() {
		if (!this.omen.settings.get(NullSettings.TOTEM_LEADS)) {
			return null;
		}

		ServerPlayer player = this.carrier();
		return player == null || this.omen.lockdown.isLocked(player.getUUID()) && !this.omen.permissions.isOwner(player.getUUID()) ? null : player.getUUID();
	}

	/** Looks for new ones and for copies. */
	void tick() {
		List<Held> all = new ArrayList<>();
		this.omen.server.getPlayerList().getPlayers().forEach(player -> all.addAll(places(player)));

		if (all.isEmpty()) {
			this.carrier = null;
			this.told = null;
			return;
		}

		for (Held held : all) {
			ItemTag tag = tag(held.stack);
			NullGear.Totem newest = this.file.totem();

			if (tag != null && (newest == null || tag.made() > newest.made())) {
				this.file.setTotem(new NullGear.Totem(tag.id(), tag.made()));
			}
		}

		ServerPlayer now = this.carrier();

		if (now == null) {
			this.told = null;
			return;
		}

		for (Held held : all) {
			// Old ones become dead by themselves when their items are looked at.
			if (this.isNewest(held.stack) && (held.player != now || held.slot != this.slot)) {
				ItemTag tag = tag(held.stack);

				if (tag != null) {
					held.place.accept(this.omen.items.dead(held.stack, tag));
				}
			}
		}

		if (now.getUUID().equals(this.leader()) && !now.getUUID().equals(this.told)) {
			this.told = now.getUUID();
			this.army.taken(now);
		}
	}

	/** Someone dies. Comes before anything is dropped, also when they keep their inventory. */
	public void dying(ServerPlayer player) {
		if (this.carrier() == player) {
			this.army.doom(player);
		}
	}

	/** A totem saves someone, and is used up right after this. */
	public void popped(ServerPlayer player, ItemStack stack) {
		if (this.isNewest(stack)) {
			this.army.doom(player);
		}
	}
}
