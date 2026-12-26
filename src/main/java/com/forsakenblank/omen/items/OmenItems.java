package com.forsakenblank.omen.items;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.LimitState;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.moderation.blocks.Inspector;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.UseCooldown;

import org.jspecify.annotations.Nullable;

/**
 * ITM-01: vanilla items with hidden data that says what they do. Makes them, keeps them up to date with what they were made
 * from, and runs them when someone clicks. What a kind of item does is in its {@link ItemKind}.
 */
public final class OmenItems {
	/** The one item that every world starts with. */
	public static final ItemStore.Ready TOTEM = new ItemStore.Ready("totem_of_null", "Totem of Null", ItemKinds.TOTEM_OF_NULL, ItemKinds.TOTEM_OF_NULL::fill);
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	/** A button that is held down clicks every 4 ticks. */
	private static final int HELD_TICKS = 5;
	/** How long after a right click the arm can still swing because of it. */
	private static final int SWING_TICKS = 2;
	/** The durability of a new fishing rod. An item with one use left has 1 of it. */
	private static final int ALMOST_BROKEN = 64;

	/**
	 * Everything in Minecraft's items that does something by itself, or that a player's own game would already show before the
	 * server answers. {@link ItemKind#keeps} can keep some of it.
	 */
	private static final List<DataComponentType<?>> TAKEN_OFF = List.of(
		DataComponents.MAX_DAMAGE, DataComponents.DAMAGE, DataComponents.REPAIRABLE, DataComponents.ENCHANTABLE,
		DataComponents.FOOD, DataComponents.CONSUMABLE, DataComponents.USE_REMAINDER, DataComponents.USE_COOLDOWN,
		DataComponents.EQUIPPABLE, DataComponents.GLIDER, DataComponents.DEATH_PROTECTION, DataComponents.BLOCKS_ATTACKS,
		DataComponents.PIERCING_WEAPON, DataComponents.KINETIC_WEAPON, DataComponents.CHARGED_PROJECTILES, DataComponents.BUNDLE_CONTENTS,
		DataComponents.WRITABLE_BOOK_CONTENT, DataComponents.INSTRUMENT, DataComponents.JUKEBOX_PLAYABLE,
		DataComponents.PROVIDES_TRIM_MATERIAL, DataComponents.PROVIDES_BANNER_PATTERNS);

	private final OmenServer omen;
	/** {@code items.json}. Kinds with a file of their own have another store. */
	public final ItemStore saved;
	private final Map<UUID, Clicks> clicks = new HashMap<>();

	/** When a player last pressed something, in ticks. */
	private static final class Clicks {
		private long right = Long.MIN_VALUE / 2;
		private long left = Long.MIN_VALUE / 2;
		/** The last right click with anything that made the arm swing. */
		private long swung = Long.MIN_VALUE / 2;
		/** The last right click that belonged to an Omen item in the main hand. */
		private long main = Long.MIN_VALUE / 2;
	}

	public OmenItems(OmenServer omen) {
		this.omen = omen;
		this.saved = new ItemStore(omen, "items.json", AdminTool.ITEMS, List.of(TOTEM));
		omen.scheduler.every(TICKS_PER_SECOND, () -> List.copyOf(omen.server.getPlayerList().getPlayers()).forEach(this::check));
	}

	// What there is

	/** Everything that items can be made from, of every kind. */
	public Stream<ItemEntry> entries() {
		return ItemKinds.all().stream().flatMap(kind -> kind.entries(this.omen));
	}

	/** Finds an entry by its kind and ID, such as {@code ability.blink_stick}, or only by its ID when no other kind has the same one. */
	public ItemEntry require(String ref) throws RefusedException {
		String typed = ref.trim().toLowerCase(Locale.ROOT);
		List<ItemEntry> found = this.entries().filter(entry -> entry.ref().equals(typed) || entry.id().equals(typed)).toList();

		if (found.isEmpty()) {
			throw new RefusedException(Text.tr("items.unknown", "There is no saved item called %s.", ref));
		}

		if (found.size() > 1) {
			throw new RefusedException(Text.tr("items.several", "There are several items called %s. Use one of these: %s.", ref, String.join(", ", found.stream().map(ItemEntry::ref).toList())));
		}

		return found.getFirst();
	}

	public @Nullable ItemEntry find(String kind, String key) {
		ItemKind found = ItemKinds.get(kind);
		return found == null ? null : found.find(this.omen, key);
	}

	/** What an item was made from. Null when it is no Omen item, or when that was deleted. */
	public @Nullable ItemEntry entryOf(ItemStack stack) {
		ItemTag tag = ItemTag.of(stack);
		return tag == null ? null : this.find(tag.kind(), tag.key());
	}

	/** Something was made, changed or deleted. Items in the world follow when someone has them. */
	void entriesChanged() {
		this.omen.ownRecipes.itemsChanged();
		this.omen.weapons.tracker.weaponsChanged();
		this.omen.views.changed();
	}

	// Making items

	/** A new item. */
	public ItemStack create(ItemEntry entry) {
		return this.create(entry, false);
	}

	/** @param once if it breaks after one use, whatever the entry says */
	private ItemStack create(ItemEntry entry, boolean once) {
		return this.build(entry.kind(), entry.look(), entry.cooldown(), ItemTag.fresh(entry, once));
	}

	private ItemStack build(@Nullable ItemKind kind, ItemLook look, long cooldown, ItemTag tag) {
		ItemStack stack = new ItemStack(look.item());
		Set<DataComponentType<?>> kept = kind == null || tag.isDead() ? Set.of() : kind.keeps();

		for (DataComponentType<?> type : TAKEN_OFF) {
			if (!kept.contains(type)) {
				stack.remove(type);
			}
		}

		List<Component> lines = new ArrayList<>(look.lore());

		if (!tag.isDead() && tag.left() != ItemTag.NO_LIMIT) {
			lines.add(Component.empty().append(uses(kind, tag.left())).withStyle(ChatFormatting.DARK_GRAY));
		}

		stack.set(DataComponents.MAX_STACK_SIZE, 1);
		stack.set(DataComponents.CUSTOM_NAME, plain(look.name()));
		stack.set(DataComponents.LORE, new ItemLore(lines.stream().map(OmenItems::plain).toList()));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, look.glint());

		if (cooldown > 0) {
			// Every item of the same entry shows it, and nothing else that is made of the same vanilla item.
			stack.set(DataComponents.USE_COOLDOWN, new UseCooldown(cooldown / 1000F, Optional.of(cooldownGroup(tag))));
		}

		if (kind != null && kind.showsUses() && !tag.isDead() && tag.left() != ItemTag.NO_LIMIT) {
			showUses(stack, tag);
		}

		tag.write(stack);

		if (kind != null && !tag.isDead()) {
			kind.finish(this.omen, stack);
		}

		return stack;
	}

	/** The uses that are left are the durability of the item. With the last one, it looks like a tool that is about to break. */
	private static void showUses(ItemStack stack, ItemTag tag) {
		// Those would take some of it in a fight or while mining.
		stack.remove(DataComponents.TOOL);
		stack.remove(DataComponents.WEAPON);
		int most = tag.left() <= 1 ? ALMOST_BROKEN : Math.max(tag.of(), tag.left());
		stack.set(DataComponents.MAX_DAMAGE, most);
		stack.set(DataComponents.DAMAGE, most - Math.max(1, tag.left()));
	}

	private static Component uses(@Nullable ItemKind kind, int left) {
		return switch (left) {
			case 0 -> kind == null ? Component.empty() : kind.waitingReason();
			case 1 -> Text.tr("items.one_use", "1 use left");
			default -> Text.tr("items.uses", "%s uses left", left);
		};
	}

	/** Names and lore of items are in italics unless they say otherwise. */
	private static Component plain(Component text) {
		return Component.empty().withStyle(style -> style.withItalic(false)).append(text);
	}

	private static Identifier cooldownGroup(ItemTag tag) {
		return Omen.id("item/" + tag.kind() + "/" + tag.key());
	}

	/** Refuses when there cannot be this many more of something. Everything that gives items has to ask this first. */
	public void requireRoom(ItemEntry entry, int more) throws RefusedException {
		this.omen.weapons.tracker.requireRoom(entry, more);
	}

	/** Gives someone new items. What does not fit lies at their feet, and nobody else can take it. See {@link #requireRoom}. */
	public void give(ServerPlayer player, ItemEntry entry, int count) {
		this.give(player, entry, count, false);
	}

	/** @param once if each of them breaks after one use, whatever the entry says */
	public void give(ServerPlayer player, ItemEntry entry, int count, boolean once) {
		for (int i = 0; i < count; i++) {
			this.hand(player, this.create(entry, once));
		}

		// Before anyone else can get one.
		ItemTracker.crafted(player, ItemStack.EMPTY);
	}

	/** Puts a stack in someone's inventory, and what does not fit at their feet. */
	public void hand(ServerPlayer player, ItemStack stack) {
		if (player.getInventory().add(stack) && stack.isEmpty()) {
			player.containerMenu.broadcastChanges();
			return;
		}

		ItemEntity dropped = player.drop(stack, false);

		if (dropped != null) {
			dropped.setNoPickUpDelay();
			dropped.setTarget(player.getUUID());
		}
	}

	// Following changes

	/**
	 * What this item should be now. Gives the same object when nothing is different, and an empty one when its last use is
	 * over.
	 */
	private ItemStack current(ServerPlayer player, ItemStack stack) {
		ItemTag tag = ItemTag.of(stack);

		if (tag == null) {
			return stack;
		}

		ItemEntry entry = this.find(tag.kind(), tag.key());

		if (entry == null || entry.kind().isDead(this.omen, tag)) {
			return tag.isDead() ? stack : this.dead(stack, tag);
		}

		if (tag.left() == 0 && (tag.once() || entry.uses() != 0) && !entry.kind().isWaiting(this.omen, player, tag.id())) {
			return ItemStack.EMPTY;
		}

		if (tag.revision() == entry.revision()) {
			return stack;
		}

		return this.rebuild(stack, entry, tag.follow(entry));
	}

	/** The same item, but it does nothing anymore and says why. For everything else that is still true, see {@link ItemKind#isDead}. */
	public ItemStack dead(ItemStack stack, ItemTag tag) {
		ItemKind kind = ItemKinds.get(tag.kind());
		return keepOther(stack, this.build(kind, deadLook(stack, kind), 0, tag.dead()));
	}

	private ItemStack rebuild(ItemStack old, ItemEntry entry, ItemTag tag) {
		return keepOther(old, this.build(entry.kind(), entry.look(), entry.cooldown(), tag));
	}

	/** Other hidden data stays, such as the ID of a mace. */
	private static ItemStack keepOther(ItemStack old, ItemStack fresh) {
		if (old.is(fresh.getItem())) {
			ItemTag tag = ItemTag.of(fresh);
			fresh.set(DataComponents.CUSTOM_DATA, old.get(DataComponents.CUSTOM_DATA));

			if (tag != null) {
				tag.write(fresh);
			}
		}

		return fresh;
	}

	private static ItemLook deadLook(ItemStack stack, @Nullable ItemKind kind) {
		return new ItemLook(stack.getItem(), Component.empty().append(stack.getHoverName()).withStyle(ChatFormatting.GRAY),
			List.of(Component.empty().append(kind == null ? gone() : kind.deadReason()).withStyle(ChatFormatting.RED)), false);
	}

	private static Component gone() {
		return Text.tr("items.gone", "This item does nothing anymore. What it was made from was deleted.");
	}

	/** Brings everything up to date that a player has and looks at. */
	private void check(ServerPlayer player) {
		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			ItemStack now = this.current(player, stack);

			if (now != stack) {
				inventory.setItem(slot, now);
				this.replaced(player, now);
			}
		}

		AbstractContainerMenu menu = player.containerMenu;
		ItemStack carried = menu.getCarried();
		ItemStack carriedNow = this.current(player, carried);

		if (carriedNow != carried) {
			menu.setCarried(carriedNow);
			this.replaced(player, carriedNow);
		}

		for (Slot slot : menu.slots) {
			ItemStack stack = slot.getItem();

			// Results are made new all the time, and what an admin may only look at stays as it is.
			if (slot.container == inventory || !ItemRules.isOmenItem(stack) || !slot.mayPickup(player) || slot.isFake()) {
				continue;
			}

			ItemStack now = this.current(player, stack);

			if (now != stack) {
				slot.set(now);
				this.replaced(player, now);
			}
		}
	}

	private void replaced(ServerPlayer player, ItemStack now) {
		if (now.isEmpty()) {
			this.playBreaking(player);
		}
	}

	private void playBreaking(ServerPlayer player) {
		ServerPlayer before = Quiet.enter(player);

		try {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_BREAK, player.getSoundSource(), 0.8F, 1);
		} finally {
			Quiet.leave(before);
		}
	}

	/** What an item started is over, or an item has to be right at this very moment. When that was its last use, it breaks. */
	public void ended(ServerPlayer player) {
		this.check(player);
	}

	// Clicks

	private Clicks clicks(ServerPlayer player) {
		return this.clicks.computeIfAbsent(player.getUUID(), id -> new Clicks());
	}

	public void left(UUID player) {
		this.clicks.remove(player);
	}

	/**
	 * A right click with something in this hand. Gives true when it belongs to an Omen item, also when that does nothing right
	 * now. Then Minecraft must not use the item.
	 */
	public boolean rightClick(ServerPlayer player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		ItemTag tag = ItemTag.of(stack);
		long now = this.omen.scheduler.now();
		Clicks clicks = this.clicks(player);
		clicks.swung = now;

		if (tag == null) {
			// The other hand gets its turn when the player's own game thinks that the main hand did nothing.
			return hand == InteractionHand.OFF_HAND && !stack.isEmpty() && now - clicks.main <= 1;
		}

		boolean held = now - clicks.right <= HELD_TICKS;
		clicks.right = now;

		if (hand == InteractionHand.MAIN_HAND && this.takesRight(tag)) {
			clicks.main = now;
		}

		if (!held) {
			this.click(player, hand, stack, tag, ItemClick.RIGHT);
		}

		return true;
	}

	private boolean takesRight(ItemTag tag) {
		ItemEntry entry = this.find(tag.kind(), tag.key());
		return entry != null && entry.kind().takes(entry, ItemClick.RIGHT);
	}

	/** The player's arm swings because of a right click that did something else, such as opening a chest. */
	public void clickedBlock(ServerPlayer player) {
		this.clicks(player).swung = this.omen.scheduler.now();
	}

	/**
	 * A left click. Gives true when it used the item, so that nothing is hit.
	 *
	 * @param air if it was on nothing, and not on a block or an entity
	 */
	public boolean leftClick(ServerPlayer player, boolean air) {
		ItemStack stack = player.getMainHandItem();
		ItemTag tag = ItemTag.of(stack);

		if (tag == null) {
			return false;
		}

		long now = this.omen.scheduler.now();
		Clicks clicks = this.clicks(player);
		boolean held = now - clicks.left <= HELD_TICKS;
		clicks.left = now;

		ItemEntry entry = this.find(tag.kind(), tag.key());

		if (entry == null || !entry.kind().takesLeft(player, entry, air)) {
			return false;
		}

		if (!held) {
			this.click(player, InteractionHand.MAIN_HAND, stack, tag, ItemClick.LEFT);
		}

		return true;
	}

	/** The arm of a player swings, which is all that the server hears of a left click in the air. */
	public void swung(ServerPlayer player) {
		if (ItemRules.isOmenItem(player.getMainHandItem()) && this.omen.scheduler.now() - this.clicks(player).swung > SWING_TICKS
			&& !Inspector.isInspecting(player) && !this.omen.arenas.isSelecting(player)) {
			this.leftClick(player, true);
		}
	}

	private void click(ServerPlayer player, InteractionHand hand, ItemStack stack, ItemTag tag, ItemClick click) {
		if (player.isSpectator() || !player.isAlive()) {
			return;
		}

		ItemEntry entry = this.find(tag.kind(), tag.key());

		if (entry == null) {
			player.setItemInHand(hand, this.current(player, stack));
			tell(player, gone());
			return;
		}

		// A left click was looked at before it got here.
		if (click == ItemClick.RIGHT && !entry.kind().takes(entry, click)) {
			return;
		}

		ItemStack now = this.current(player, stack);

		if (now != stack) {
			player.setItemInHand(hand, now);
			this.replaced(player, now);
			tag = ItemTag.of(now);

			if (tag == null) {
				return;
			}
		}

		try {
			this.use(player, hand, tag, entry, click);
		} catch (RefusedException e) {
			tell(player, e.reason());
		} catch (RuntimeException e) {
			Omen.LOGGER.error("The item {} failed for {}", entry.ref(), player.getGameProfile().name(), e);
			tell(player, Text.tr("items.error", "This item ran into an error. The server log has the details."));
		}
	}

	private void use(ServerPlayer player, InteractionHand hand, ItemTag tag, ItemEntry entry, ItemClick click) throws RefusedException {
		ItemUse use = new ItemUse(this.omen, player, hand, click, tag, entry);

		if (!entry.kind().ends(use)) {
			this.requireReady(player, tag, entry);
		}

		ItemUse.Outcome outcome = entry.kind().use(use);

		if (click == ItemClick.RIGHT) {
			player.swing(hand, true);
		}

		if (outcome == ItemUse.Outcome.FREE) {
			return;
		}

		if (entry.cooldown() > 0) {
			PlayerData data = this.omen.players.get(player.getUUID());
			data.limits.computeIfAbsent(limitId(entry), id -> new LimitState()).use(System.currentTimeMillis());
			this.omen.players.changed(data);
			player.getCooldowns().addCooldown(cooldownGroup(tag), (int) Math.min(Integer.MAX_VALUE, Math.max(1, entry.cooldown() / MILLISECONDS_PER_TICK)));
		}

		if (tag.left() > 0) {
			this.takeUse(player, hand, tag, entry, outcome);
		}
	}

	/** Everything that stops an item, whatever it does. */
	private void requireReady(ServerPlayer player, ItemTag tag, ItemEntry entry) throws RefusedException {
		this.omen.features.requireNotStopped(player);

		if (this.omen.lives.isOut(player.getUUID()) && !this.omen.permissions.isOwner(player.getUUID())) {
			throw new RefusedException(Text.tr("lives.out", "You are out of lives."));
		}

		// Someone else still has on what it started.
		if (tag.left() == 0) {
			throw new RefusedException(Text.tr("items.used_up", "This item is used up."));
		}

		LimitState state = entry.cooldown() == 0 ? null : this.omen.players.get(player.getUUID()).limit(limitId(entry));
		long wait = state == null ? 0 : state.cooldownLeft(System.currentTimeMillis(), entry.cooldown());

		if (wait > 0) {
			throw new RefusedException(Text.tr("limit.cooldown", "%s is on cooldown for %s.", entry.name(), DurationType.secondsLeft(wait)));
		}
	}

	private static String limitId(ItemEntry entry) {
		return "item." + entry.kind().id() + "." + entry.key();
	}

	/** The item can have gone somewhere else because of what it did, so it is looked for. */
	private void takeUse(ServerPlayer player, InteractionHand hand, ItemTag tag, ItemEntry entry, ItemUse.Outcome outcome) {
		int left = tag.left() - 1;
		boolean breaks = left == 0 && outcome == ItemUse.Outcome.USED;
		ItemTag held = ItemTag.of(player.getItemInHand(hand));

		if (held != null && held.id().equals(tag.id())) {
			ItemStack old = player.getItemInHand(hand);

			if (breaks) {
				// The game of everyone who sees it plays the sound and shows the pieces.
				player.onEquippedItemBroken(old.getItem(), hand.asEquipmentSlot());
			}

			player.setItemInHand(hand, breaks ? ItemStack.EMPTY : this.rebuild(old, entry, tag.withLeft(left)));
			return;
		}

		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemTag found = ItemTag.of(inventory.getItem(slot));

			if (found != null && found.id().equals(tag.id())) {
				inventory.setItem(slot, breaks ? ItemStack.EMPTY : this.rebuild(inventory.getItem(slot), entry, tag.withLeft(left)));

				if (breaks) {
					this.playBreaking(player);
				}

				return;
			}
		}
	}

	private static void tell(ServerPlayer player, Component message) {
		player.displayClientMessage(Text.bad(message), true);
	}

	/** The player's own game may already show what the vanilla item would do, so it is told what is really going on. */
	static void undo(ServerPlayer player) {
		Mechanics.undo(player);
	}
}
