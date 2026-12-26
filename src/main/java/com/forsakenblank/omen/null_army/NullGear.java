package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.Belt;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.items.ItemRules;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.rules.tracking.Maces;
import com.forsakenblank.omen.setting.Choice;
import com.forsakenblank.omen.setting.EnchantmentLevel;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

import org.jspecify.annotations.Nullable;

/** NUL-02: what soldiers and commanders wear and carry. How many apples, pearls and totems they have is in {@link NullSettings}. */
public final class NullGear implements Savable {
	private final OmenServer omen;
	private final JsonFile file;
	/** Only what is different from the start. Nothing at all in a place is an empty stack. */
	private final Map<NullRank, Map<Slot, ItemStack>> changed = new EnumMap<>(NullRank.class);
	private @Nullable Totem totem;

	/** A place for an item, in the order of the UI. */
	public enum Slot implements Choice {
		HELMET("helmet", "Helmet", EquipmentSlot.HEAD),
		CHESTPLATE("chestplate", "Chestplate", EquipmentSlot.CHEST),
		LEGGINGS("leggings", "Leggings", EquipmentSlot.LEGS),
		BOOTS("boots", "Boots", EquipmentSlot.FEET),
		SWORD("sword", "Sword", null),
		AXE("axe", "Axe", null),
		SHIELD("shield", "Shield", EquipmentSlot.OFFHAND);

		private final String id;
		private final String label;
		/** Null for what is in the hotbar. */
		private final @Nullable EquipmentSlot equipment;

		Slot(String id, String label, @Nullable EquipmentSlot equipment) {
			this.id = id;
			this.label = label;
			this.equipment = equipment;
		}

		@Override
		public String id() {
			return this.id;
		}

		@Override
		public String label() {
			return this.label;
		}
	}

	/** The newest Totem of Null, see {@link NullTotem}. It is in the same file. */
	record Totem(UUID id, long made) {
	}

	@Nullable Totem totem() {
		return this.totem;
	}

	void setTotem(Totem totem) {
		this.totem = totem;
		this.omen.saves.changed(this);
	}

	NullGear(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("null.json"), List.of(), omen.io, omen.problems);

		for (NullRank rank : NullRank.values()) {
			this.changed.put(rank, new EnumMap<>(Slot.class));
		}

		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.read(json.getAsJsonObject("gear"));

				// Not in files from before there was a totem.
				if (json.has("totem")) {
					JsonObject totem = json.getAsJsonObject("totem");
					this.totem = new Totem(UUID.fromString(totem.get("id").getAsString()), totem.get("made").getAsLong());
				}
			} catch (RuntimeException e) {
				this.changed.values().forEach(Map::clear);
				this.totem = null;
				this.file.keepBroken();
			}
		}
	}

	// Saving

	private RegistryOps<JsonElement> ops() {
		return this.omen.server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
	}

	private void read(JsonObject json) {
		for (NullRank rank : NullRank.values()) {
			JsonObject items = json.getAsJsonObject(rank.id());

			for (Slot slot : Slot.values()) {
				if (items != null && items.has(slot.id)) {
					ItemStack.OPTIONAL_CODEC.parse(this.ops(), items.get(slot.id))
						.ifSuccess(stack -> this.changed.get(rank).put(slot, stack))
						// Such as an item of a mod that is gone. The normal one takes its place.
						.ifError(error -> this.omen.problems.report("The " + slot.id + " of a null " + rank.id() + " is ignored: " + error.message()));
				}
			}
		}
	}

	@Override
	public void save() {
		JsonObject gear = new JsonObject();
		this.changed.forEach((rank, items) -> {
			JsonObject json = new JsonObject();
			items.forEach((slot, stack) -> json.add(slot.id, ItemStack.OPTIONAL_CODEC.encodeStart(this.ops(), stack).getOrThrow()));
			gear.add(rank.id(), json);
		});
		JsonObject json = new JsonObject();
		json.add("gear", gear);

		if (this.totem != null) {
			JsonObject totemJson = new JsonObject();
			totemJson.addProperty("id", this.totem.id.toString());
			totemJson.addProperty("made", this.totem.made);
			json.add("totem", totemJson);
		}

		this.file.save(json);
	}

	// What they have

	/** A copy of what is in a place, or nothing. */
	public ItemStack get(NullRank rank, Slot slot) {
		ItemStack own = this.changed.get(rank).get(slot);
		return own == null ? this.normal(rank, slot) : own.copy();
	}

	public List<ItemStack> all(NullRank rank) {
		return Arrays.stream(Slot.values()).map(slot -> this.get(rank, slot)).toList();
	}

	/** Which places are different from the start. */
	public List<Slot> changes(NullRank rank) {
		return List.copyOf(this.changed.get(rank).keySet());
	}

	/** Full netherite with everything that helps in a fight. Commanders are told apart by their chestplate. */
	private ItemStack normal(NullRank rank, Slot slot) {
		ItemStack stack = new ItemStack(switch (slot) {
			case HELMET -> Items.NETHERITE_HELMET;
			case CHESTPLATE -> Items.NETHERITE_CHESTPLATE;
			case LEGGINGS -> Items.NETHERITE_LEGGINGS;
			case BOOTS -> Items.NETHERITE_BOOTS;
			case SWORD -> Items.NETHERITE_SWORD;
			case AXE -> Items.NETHERITE_AXE;
			case SHIELD -> Items.SHIELD;
		});
		List<ResourceKey<Enchantment>> enchantments = switch (slot) {
			case HELMET -> List.of(Enchantments.PROTECTION, Enchantments.RESPIRATION, Enchantments.AQUA_AFFINITY);
			case CHESTPLATE -> List.of(Enchantments.PROTECTION);
			case LEGGINGS -> List.of(Enchantments.PROTECTION, Enchantments.SWIFT_SNEAK);
			case BOOTS -> List.of(Enchantments.PROTECTION, Enchantments.FEATHER_FALLING, Enchantments.DEPTH_STRIDER, Enchantments.SOUL_SPEED);
			case SWORD -> List.of(Enchantments.SHARPNESS, Enchantments.SWEEPING_EDGE, Enchantments.FIRE_ASPECT);
			case AXE -> List.of(Enchantments.SHARPNESS);
			case SHIELD -> List.of();
		};
		enchantments.forEach(key -> this.enchant(stack, key));
		this.enchant(stack, Enchantments.UNBREAKING);
		this.enchant(stack, Enchantments.MENDING);

		if (slot.equipment != null && slot != Slot.SHIELD) {
			boolean white = rank == NullRank.COMMANDER && slot == Slot.CHESTPLATE;
			stack.set(DataComponents.TRIM, new ArmorTrim(this.registry(Registries.TRIM_MATERIAL).getOrThrow(white ? TrimMaterials.QUARTZ : TrimMaterials.NETHERITE),
				this.registry(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.FLOW)));
		}

		return stack;
	}

	private <T> Registry<T> registry(ResourceKey<? extends Registry<T>> key) {
		return this.omen.server.registryAccess().lookupOrThrow(key);
	}

	/** At its highest level. A data pack can have taken the enchantment away. */
	private void enchant(ItemStack stack, ResourceKey<Enchantment> key) {
		this.registry(Registries.ENCHANTMENT).get(key).ifPresent(enchantment -> stack.enchant(enchantment, enchantment.value().getMaxLevel()));
	}

	// Changing it

	/** Puts another item there. What was on the old one stays, as far as it fits. */
	public void setItem(Actor actor, NullRank rank, Slot slot, Item item) throws RefusedException {
		ItemStack old = this.get(rank, slot);
		ItemStack stack = new ItemStack(item);

		EnchantmentHelper.getEnchantmentsForCrafting(old).entrySet().stream()
			.filter(entry -> entry.getKey().value().isSupportedItem(stack))
			.forEach(entry -> stack.enchant(entry.getKey(), entry.getIntValue()));

		if (old.has(DataComponents.TRIM) && stack.is(ItemTags.TRIMMABLE_ARMOR)) {
			stack.set(DataComponents.TRIM, old.get(DataComponents.TRIM));
		}

		this.change(actor, rank, slot, stack);
	}

	/** Uses a copy of an item just the way it is. */
	public void setStack(Actor actor, NullRank rank, Slot slot, ItemStack item) throws RefusedException {
		this.change(actor, rank, slot, clean(item));
	}

	/** Bots cannot use Omen items, and every mace gets an ID of its own when it is made. */
	private static ItemStack clean(ItemStack item) throws RefusedException {
		if (ItemRules.isOmenItem(item)) {
			throw new RefusedException(Text.tr("null.omen_item", "Null members cannot use Omen items."));
		}

		ItemStack stack = item.copyWithCount(1);
		Maces.takeId(stack);
		return stack;
	}

	public void setEnchantments(Actor actor, NullRank rank, Slot slot, List<EnchantmentLevel> enchantments) throws RefusedException {
		ItemStack stack = this.require(rank, slot);
		Map<Holder<Enchantment>, Integer> found = new LinkedHashMap<>();

		for (EnchantmentLevel level : enchantments) {
			found.put(this.registry(Registries.ENCHANTMENT).get(level.enchantment())
				.orElseThrow(() -> new RefusedException(Text.tr("null.no_enchantment", "There is no enchantment called %s.", level.enchantment().toString()))), level.count());
		}

		EnchantmentHelper.updateEnchantments(stack, all -> {
			all.removeIf(enchantment -> true);
			found.forEach(all::set);
		});
		this.change(actor, rank, slot, stack);
	}

	/** @param pattern null for no trim at all */
	public void setTrim(Actor actor, NullRank rank, Slot slot, @Nullable Identifier pattern, @Nullable Identifier material) throws RefusedException {
		ItemStack stack = this.require(rank, slot);

		if (pattern == null || material == null) {
			stack.remove(DataComponents.TRIM);
		} else if (!stack.is(ItemTags.TRIMMABLE_ARMOR)) {
			throw new RefusedException(Text.tr("null.no_trim", "%s cannot have a trim.", stack.getHoverName()));
		} else {
			Holder<TrimPattern> shape = this.registry(Registries.TRIM_PATTERN).get(pattern)
				.orElseThrow(() -> new RefusedException(Text.tr("null.no_pattern", "There is no trim pattern called %s.", pattern.toString())));
			Holder<TrimMaterial> colour = this.registry(Registries.TRIM_MATERIAL).get(material)
				.orElseThrow(() -> new RefusedException(Text.tr("null.no_material", "There is no trim colour called %s.", material.toString())));
			stack.set(DataComponents.TRIM, new ArmorTrim(colour, shape));
		}

		this.change(actor, rank, slot, stack);
	}

	private ItemStack require(NullRank rank, Slot slot) throws RefusedException {
		ItemStack stack = this.get(rank, slot);

		if (stack.isEmpty()) {
			throw new RefusedException(Text.tr("null.no_item", "There is nothing in this place. Pick an item first."));
		}

		return stack;
	}

	/** Takes over what a player wears and carries: their armour, their other hand, and the first sword and axe they have. */
	public void copy(Actor actor, NullRank rank, ServerPlayer from) throws RefusedException {
		Map<Slot, ItemStack> all = new EnumMap<>(Slot.class);

		for (Slot slot : Slot.values()) {
			ItemStack item = slot.equipment != null ? from.getItemBySlot(slot.equipment) : find(from, slot == Slot.AXE);
			all.put(slot, item.isEmpty() ? ItemStack.EMPTY : clean(item));
		}

		this.omen.permissions.require(actor, AdminTool.NULL);
		String before = this.describe(rank);
		this.changed.get(rank).putAll(all);
		this.finish(actor, rank, "copy from " + from.getGameProfile().name(), before);
	}

	/** What is held counts first, also when it is another weapon than a sword. */
	private static ItemStack find(ServerPlayer player, boolean axe) {
		ItemStack held = player.getMainHandItem();

		if (axe ? held.is(ItemTags.AXES) : held.is(ItemTags.SWORDS) || held.is(ItemTags.SPEARS) || held.is(Items.MACE) || held.is(Items.TRIDENT)) {
			return held;
		}

		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (inventory.getItem(slot).is(axe ? ItemTags.AXES : ItemTags.SWORDS)) {
				return inventory.getItem(slot);
			}
		}

		return ItemStack.EMPTY;
	}

	/** @param slot null for all of them */
	public void reset(Actor actor, NullRank rank, @Nullable Slot slot) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		String before = this.describe(rank);

		if (slot == null) {
			this.changed.get(rank).clear();
		} else {
			this.changed.get(rank).remove(slot);
		}

		this.finish(actor, rank, slot == null ? "reset" : "reset " + slot.id, before);
	}

	private void change(Actor actor, NullRank rank, Slot slot, ItemStack stack) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		String before = describe(this.get(rank, slot));
		this.changed.get(rank).put(slot, stack);
		this.omen.audit.record(actor, "null gear", rank.id() + " " + slot.id, before, describe(stack));
		this.changed(rank);
	}

	private void finish(Actor actor, NullRank rank, String action, String before) {
		this.omen.audit.record(actor, "null gear " + action, rank.id(), before, this.describe(rank));
		this.changed(rank);
	}

	private void changed(NullRank rank) {
		this.omen.saves.changed(this);
		this.omen.army.gearChanged(rank);
		this.omen.views.changed();
	}

	private static String describe(ItemStack stack) {
		return stack.isEmpty() ? "nothing" : String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	private String describe(NullRank rank) {
		return String.join(", ", this.all(rank).stream().map(NullGear::describe).toList());
	}

	// Giving it to someone

	/** Dresses a new null member, and gives it everything it can use up. */
	void pack(ServerPlayer body, NullRank rank) {
		this.dress(body, rank);
		NullSettings.Rank settings = NullSettings.of(rank);
		Inventory inventory = body.getInventory();
		inventory.setSelectedSlot(Belt.SWORD);
		int rest = Belt.REST;
		rest = put(inventory, Items.GOLDEN_APPLE, this.omen.settings.get(settings.apples), Belt.APPLE, rest);
		rest = put(inventory, Items.ENCHANTED_GOLDEN_APPLE, this.omen.settings.get(settings.greatApples), Belt.GREAT_APPLE, rest);
		rest = put(inventory, Items.ENDER_PEARL, this.omen.settings.get(settings.pearls), Belt.PEARL, rest);
		put(inventory, Items.TOTEM_OF_UNDYING, this.omen.settings.get(settings.totems), rest, rest + 1);
	}

	/** Puts as many stacks as needed in the inventory, the first one in a place of its own. Gives the next free place. */
	private static int put(Inventory inventory, Item item, int count, int first, int rest) {
		int slot = first;
		int next = rest;

		for (int left = count; left > 0 && slot < Inventory.INVENTORY_SIZE; ) {
			int size = Math.min(left, item.getDefaultMaxStackSize());
			inventory.setItem(slot, new ItemStack(item, size));
			left -= size;
			slot = next++;
		}

		return slot == first ? rest : next - 1;
	}

	/** Changes what someone wears and holds, and leaves everything else. */
	void dress(ServerPlayer body, NullRank rank) {
		for (Slot slot : Slot.values()) {
			ItemStack item = this.get(rank, slot);

			if (item.isDamageableItem()) {
				item.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
			}

			switch (slot) {
				case SWORD -> body.getInventory().setItem(Belt.SWORD, item);
				case AXE -> body.getInventory().setItem(Belt.AXE, item);
				case SHIELD -> putShield(body, item);
				default -> body.setItemSlot(slot.equipment, item);
			}
		}
	}

	/** Whoever holds a totem instead has the shield in the inventory. */
	private static void putShield(ServerPlayer body, ItemStack shield) {
		if (!body.getOffhandItem().has(DataComponents.DEATH_PROTECTION)) {
			body.setItemSlot(EquipmentSlot.OFFHAND, shield);
			return;
		}

		for (int slot = Belt.REST; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (body.getInventory().getItem(slot).has(DataComponents.BLOCKS_ATTACKS)) {
				body.getInventory().setItem(slot, shield);
				return;
			}
		}
	}
}
