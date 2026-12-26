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
import com.forsakenblank.omen.setting.EffectAmount;
import com.forsakenblank.omen.setting.EnchantmentLevel;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;

import org.jspecify.annotations.Nullable;

/** NUL-02 and NUL-13: what soldiers, commanders and the boss wear and carry. How many apples, pearls and other things they have is in the settings. */
public final class NullGear implements Savable {
	private final OmenServer omen;
	private final JsonFile file;
	/** Only what is different from the start. Nothing at all in a place is an empty stack. */
	private final Map<NullKit, Map<Slot, ItemStack>> changed = new EnumMap<>(NullKit.class);
	private @Nullable Totem totem;

	/** A place for an item, in the order of the UI. */
	public enum Slot implements Choice {
		HELMET("helmet", "Helmet", EquipmentSlot.HEAD, null),
		CHESTPLATE("chestplate", "Chestplate", EquipmentSlot.CHEST, null),
		LEGGINGS("leggings", "Leggings", EquipmentSlot.LEGS, null),
		BOOTS("boots", "Boots", EquipmentSlot.FEET, null),
		SWORD("sword", "Sword", null, null),
		AXE("axe", "Axe", null, null),
		SHIELD("shield", "Shield", EquipmentSlot.OFFHAND, null),
		/** Takes the place of the chestplate in the air. */
		ELYTRA("elytra", "Elytra", null, NullStyle.DIVER),
		MACE("mace", "Mace", null, NullStyle.DIVER),
		BOW("bow", "Bow or crossbow", null, NullStyle.ARCHER);

		private final String id;
		private final String label;
		/** Null for what is in the inventory. */
		private final @Nullable EquipmentSlot equipment;
		private final @Nullable NullStyle style;

		Slot(String id, String label, @Nullable EquipmentSlot equipment, @Nullable NullStyle style) {
			this.id = id;
			this.label = label;
			this.equipment = equipment;
			this.style = style;
		}

		/** The only style that uses it, or null for all of them. */
		public @Nullable NullStyle style() {
			return this.style;
		}

		/** If someone with this style carries it. */
		boolean isFor(NullStyle style) {
			return this.style == null || this.style == style;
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

		for (NullKit kit : NullKit.values()) {
			this.changed.put(kit, new EnumMap<>(Slot.class));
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
		for (NullKit kit : NullKit.values()) {
			// Files from before there were styles only have soldiers and commanders.
			JsonObject items = json.getAsJsonObject(kit.id());

			for (Slot slot : Slot.values()) {
				if (items != null && items.has(slot.id)) {
					ItemStack.OPTIONAL_CODEC.parse(this.ops(), items.get(slot.id))
						.ifSuccess(stack -> this.changed.get(kit).put(slot, stack))
						// Such as an item of a mod that is gone. The normal one takes its place.
						.ifError(error -> this.omen.problems.report("The " + slot.id + " of a null " + kit.id() + " is ignored: " + error.message()));
				}
			}
		}
	}

	@Override
	public void save() {
		JsonObject gear = new JsonObject();
		this.changed.forEach((kit, items) -> {
			JsonObject json = new JsonObject();
			items.forEach((slot, stack) -> json.add(slot.id, ItemStack.OPTIONAL_CODEC.encodeStart(this.ops(), stack).getOrThrow()));
			gear.add(kit.id(), json);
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
	public ItemStack get(NullKit kit, Slot slot) {
		ItemStack stack = this.own(kit, slot);

		if (slot == Slot.SHIELD && stack.is(Items.SHIELD) && this.omen.settings.get(NullSettings.BLACK_SHIELDS)) {
			this.paint(stack);
		}

		return stack;
	}

	/** The way it is saved, so without the design that all shields have. */
	private ItemStack own(NullKit kit, Slot slot) {
		ItemStack own = this.changed.get(kit).get(slot);
		return own == null ? this.normal(kit, slot) : own.copy();
	}

	/** Black with a white dot in the middle, as a banner pattern. */
	private void paint(ItemStack shield) {
		shield.set(DataComponents.BASE_COLOR, DyeColor.BLACK);
		shield.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
			.addIfRegistered(this.registry(Registries.BANNER_PATTERN), BannerPatterns.CIRCLE_MIDDLE, DyeColor.WHITE).build());
	}

	/** Everything that someone new with this kit and style has, with one stack for each kind of item. */
	public List<ItemStack> carried(NullKit kit, NullStyle style) {
		List<ItemStack> all = new ArrayList<>();
		kit.slots().stream().filter(slot -> slot.isFor(style)).forEach(slot -> all.add(this.get(kit, slot)));
		NullSettings.Pack settings = NullSettings.of(kit);
		add(all, new ItemStack(Items.GOLDEN_APPLE), this.omen.settings.get(settings.apples));
		add(all, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), this.omen.settings.get(settings.greatApples));
		add(all, new ItemStack(Items.ENDER_PEARL), this.omen.settings.get(settings.pearls));
		add(all, new ItemStack(Items.TOTEM_OF_UNDYING), this.omen.settings.get(settings.totems));

		switch (style) {
			case BASIC -> {
			}
			case DIVER -> add(all, new ItemStack(Items.FIREWORK_ROCKET), this.omen.settings.get(NullStyleSettings.ROCKETS));
			case ARCHER -> add(all, new ItemStack(Items.ARROW), this.omen.settings.get(NullStyleSettings.ARROWS));
			case HEALER -> add(all, this.potion(), this.omen.settings.get(NullStyleSettings.POTIONS));
			case CART -> add(all, new ItemStack(Items.TNT_MINECART), this.omen.settings.get(NullStyleSettings.CART_COUNT));
		}

		all.removeIf(ItemStack::isEmpty);
		return all;
	}

	private static void add(List<ItemStack> all, ItemStack item, int count) {
		all.add(item.copyWithCount(count));
	}

	/** In the order of {@link NullKit#slots}. */
	public List<ItemStack> all(NullKit kit) {
		return kit.slots().stream().map(slot -> this.get(kit, slot)).toList();
	}

	/** Which places are different from the start. */
	public List<Slot> changes(NullKit kit) {
		return List.copyOf(this.changed.get(kit).keySet());
	}

	/** Full netherite with everything that helps in a fight. Each style has trims of its own colour, and commanders are told apart by their chestplate. */
	private ItemStack normal(NullKit kit, Slot slot) {
		ItemStack stack = new ItemStack(switch (slot) {
			case HELMET -> Items.NETHERITE_HELMET;
			case CHESTPLATE -> Items.NETHERITE_CHESTPLATE;
			case LEGGINGS -> Items.NETHERITE_LEGGINGS;
			case BOOTS -> Items.NETHERITE_BOOTS;
			case SWORD -> Items.NETHERITE_SWORD;
			case AXE -> Items.NETHERITE_AXE;
			case SHIELD -> Items.SHIELD;
			case ELYTRA -> Items.ELYTRA;
			case MACE -> Items.MACE;
			case BOW -> Items.BOW;
		});
		List<ResourceKey<Enchantment>> enchantments = switch (slot) {
			case HELMET -> List.of(Enchantments.PROTECTION, Enchantments.RESPIRATION, Enchantments.AQUA_AFFINITY);
			case CHESTPLATE -> List.of(Enchantments.PROTECTION);
			case LEGGINGS -> List.of(Enchantments.PROTECTION, Enchantments.SWIFT_SNEAK);
			case BOOTS -> List.of(Enchantments.PROTECTION, Enchantments.FEATHER_FALLING, Enchantments.DEPTH_STRIDER, Enchantments.SOUL_SPEED);
			case SWORD -> List.of(Enchantments.SHARPNESS, Enchantments.SWEEPING_EDGE, Enchantments.FIRE_ASPECT);
			case AXE -> List.of(Enchantments.SHARPNESS);
			// With Density one hit would kill through all of this armour.
			case MACE -> List.of(Enchantments.WIND_BURST);
			case BOW -> List.of(Enchantments.POWER);
			case SHIELD, ELYTRA -> List.of();
		};
		enchantments.forEach(key -> this.enchant(stack, key));
		this.enchant(stack, Enchantments.UNBREAKING);
		this.enchant(stack, Enchantments.MENDING);

		if (slot.equipment != null && slot != Slot.SHIELD) {
			stack.set(DataComponents.TRIM, new ArmorTrim(this.registry(Registries.TRIM_MATERIAL).getOrThrow(colour(kit, slot)),
				this.registry(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.FLOW)));
		}

		return stack;
	}

	private static ResourceKey<TrimMaterial> colour(NullKit kit, Slot slot) {
		return switch (kit) {
			case SOLDIER -> TrimMaterials.NETHERITE;
			case COMMANDER -> slot == Slot.CHESTPLATE ? TrimMaterials.QUARTZ : TrimMaterials.NETHERITE;
			case DIVER -> TrimMaterials.DIAMOND;
			case ARCHER -> TrimMaterials.EMERALD;
			case HEALER -> TrimMaterials.REDSTONE;
			case CART -> TrimMaterials.RESIN;
			case BOSS -> TrimMaterials.AMETHYST;
		};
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
	public void setItem(Actor actor, NullKit kit, Slot slot, Item item) throws RefusedException {
		ItemStack old = this.own(kit, slot);
		ItemStack stack = new ItemStack(item);

		EnchantmentHelper.getEnchantmentsForCrafting(old).entrySet().stream()
			.filter(entry -> entry.getKey().value().isSupportedItem(stack))
			.forEach(entry -> stack.enchant(entry.getKey(), entry.getIntValue()));

		if (old.has(DataComponents.TRIM) && stack.is(ItemTags.TRIMMABLE_ARMOR)) {
			stack.set(DataComponents.TRIM, old.get(DataComponents.TRIM));
		}

		this.change(actor, kit, slot, stack);
	}

	/** Uses a copy of an item just the way it is. */
	public void setStack(Actor actor, NullKit kit, Slot slot, ItemStack item) throws RefusedException {
		this.change(actor, kit, slot, clean(item));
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

	public void setEnchantments(Actor actor, NullKit kit, Slot slot, List<EnchantmentLevel> enchantments) throws RefusedException {
		ItemStack stack = this.require(kit, slot);
		Map<Holder<Enchantment>, Integer> found = new LinkedHashMap<>();

		for (EnchantmentLevel level : enchantments) {
			found.put(this.registry(Registries.ENCHANTMENT).get(level.enchantment())
				.orElseThrow(() -> new RefusedException(Text.tr("null.no_enchantment", "There is no enchantment called %s.", level.enchantment().toString()))), level.count());
		}

		EnchantmentHelper.updateEnchantments(stack, all -> {
			all.removeIf(enchantment -> true);
			found.forEach(all::set);
		});
		this.change(actor, kit, slot, stack);
	}

	/** @param pattern null for no trim at all */
	public void setTrim(Actor actor, NullKit kit, Slot slot, @Nullable Identifier pattern, @Nullable Identifier material) throws RefusedException {
		ItemStack stack = this.require(kit, slot);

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

		this.change(actor, kit, slot, stack);
	}

	private ItemStack require(NullKit kit, Slot slot) throws RefusedException {
		ItemStack stack = this.own(kit, slot);

		if (stack.isEmpty()) {
			throw new RefusedException(Text.tr("null.no_item", "There is nothing in this place. Pick an item first."));
		}

		return stack;
	}

	/** Takes over what a player wears and carries: their armour, their other hand, and the first sword and axe they have. For divers and archers also elytra, mace and bow, when they have one. */
	public void copy(Actor actor, NullKit kit, ServerPlayer from) throws RefusedException {
		Map<Slot, ItemStack> all = new EnumMap<>(Slot.class);

		for (Slot slot : kit.slots()) {
			if (slot.style == null) {
				ItemStack item = slot.equipment != null ? from.getItemBySlot(slot.equipment) : find(from, slot == Slot.AXE);
				all.put(slot, item.isEmpty() ? ItemStack.EMPTY : clean(item));
				continue;
			}

			ItemStack item = find(from, slot);

			// Without one they could not fight their way anymore, so what they had stays.
			if (!item.isEmpty()) {
				all.put(slot, clean(item));
			}
		}

		this.omen.permissions.require(actor, AdminTool.NULL);
		String before = this.describe(kit);
		this.changed.get(kit).putAll(all);
		this.finish(actor, kit, "copy from " + from.getGameProfile().name(), before);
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

	/** The first thing that belongs in the place of a style, also when it is worn. */
	private static ItemStack find(ServerPlayer player, Slot slot) {
		Inventory inventory = player.getInventory();

		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);

			if (switch (slot) {
				case ELYTRA -> stack.has(DataComponents.GLIDER);
				case MACE -> stack.is(Items.MACE);
				case BOW -> stack.getItem() instanceof ProjectileWeaponItem;
				default -> false;
			}) {
				return stack;
			}
		}

		return ItemStack.EMPTY;
	}

	/** @param slot null for all of them */
	public void reset(Actor actor, NullKit kit, @Nullable Slot slot) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		String before = this.describe(kit);

		if (slot == null) {
			this.changed.get(kit).clear();
		} else {
			this.changed.get(kit).remove(slot);
		}

		this.finish(actor, kit, slot == null ? "reset" : "reset " + slot.id, before);
	}

	private void change(Actor actor, NullKit kit, Slot slot, ItemStack stack) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.NULL);
		String before = describe(this.own(kit, slot));
		this.changed.get(kit).put(slot, stack);
		this.omen.audit.record(actor, "null gear", kit.id() + " " + slot.id, before, describe(stack));
		this.changed(kit);
	}

	private void finish(Actor actor, NullKit kit, String action, String before) {
		this.omen.audit.record(actor, "null gear " + action, kit.id(), before, this.describe(kit));
		this.changed(kit);
	}

	private void changed(NullKit kit) {
		this.omen.saves.changed(this);
		this.omen.army.gearChanged(kit);
		this.omen.views.changed();
	}

	private static String describe(ItemStack stack) {
		return stack.isEmpty() ? "nothing" : String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	private String describe(NullKit kit) {
		return String.join(", ", this.all(kit).stream().map(NullGear::describe).toList());
	}

	// Giving it to someone

	/** Dresses a new null member, and gives it everything it can use up. */
	void pack(ServerPlayer body, NullKit kit, NullStyle style) {
		this.dress(body, kit, style);
		NullSettings.Pack settings = NullSettings.of(kit);
		Inventory inventory = body.getInventory();
		inventory.setSelectedSlot(Belt.SWORD);
		int rest = Belt.REST;
		rest = put(inventory, new ItemStack(Items.GOLDEN_APPLE), this.omen.settings.get(settings.apples), Belt.APPLE, rest);
		rest = put(inventory, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), this.omen.settings.get(settings.greatApples), Belt.GREAT_APPLE, rest);
		rest = put(inventory, new ItemStack(Items.ENDER_PEARL), this.omen.settings.get(settings.pearls), Belt.PEARL, rest);

		switch (style) {
			case BASIC -> {
			}
			case DIVER -> rest = put(inventory, new ItemStack(Items.FIREWORK_ROCKET), this.omen.settings.get(NullStyleSettings.ROCKETS), Belt.TOOL, rest);
			case ARCHER -> rest = this.putArrows(inventory, rest);
			case HEALER -> rest = put(inventory, this.potion(), this.omen.settings.get(NullStyleSettings.POTIONS), Belt.TOOL, rest);
			case CART -> rest = put(inventory, many(new ItemStack(Items.TNT_MINECART)), this.omen.settings.get(NullStyleSettings.CART_COUNT), Belt.TOOL, rest);
		}

		put(inventory, new ItemStack(Items.TOTEM_OF_UNDYING), this.omen.settings.get(settings.totems), rest, rest + 1);
	}

	/** As many of each kind. */
	private int putArrows(Inventory inventory, int rest) {
		int count = this.omen.settings.get(NullStyleSettings.ARROWS);
		List<Potion> potions = this.omen.settings.get(NullStyleSettings.ARROW_POTIONS);
		int kinds = Math.max(1, potions.size());
		int next = rest;

		for (int i = 0; i < kinds; i++) {
			ItemStack arrow = potions.isEmpty() ? new ItemStack(Items.ARROW) : PotionContents.createItemStack(Items.TIPPED_ARROW, BuiltInRegistries.POTION.wrapAsHolder(potions.get(i)));
			next = put(inventory, arrow, count / kinds + (i < count % kinds ? 1 : 0), next, next + 1);
		}

		return next;
	}

	/** Water when there is nothing in the settings, which helps nobody. */
	private ItemStack potion() {
		ItemStack stack = many(new ItemStack(Items.SPLASH_POTION));
		stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(),
			this.omen.settings.get(NullStyleSettings.POTION_EFFECTS).stream().map(EffectAmount::create).toList(), Optional.empty()));
		return stack;
	}

	/** Makes something stack that normally does not, so that it fits. */
	public static ItemStack many(ItemStack stack) {
		stack.set(DataComponents.MAX_STACK_SIZE, Item.DEFAULT_MAX_STACK_SIZE);
		return stack;
	}

	/** Puts as many stacks as needed in the inventory, the first one in a place of its own. Gives the next free place. */
	private static int put(Inventory inventory, ItemStack item, int count, int first, int rest) {
		int slot = first;
		int next = rest;

		for (int left = count; left > 0 && slot < Inventory.INVENTORY_SIZE; ) {
			int size = Math.min(left, item.getMaxStackSize());
			inventory.setItem(slot, item.copyWithCount(size));
			left -= size;
			slot = next++;
		}

		return slot == first ? rest : next - 1;
	}

	/** Changes what someone wears and holds, and leaves everything else. */
	void dress(ServerPlayer body, NullKit kit, NullStyle style) {
		// With an elytra on, its chestplate is in the inventory. That can also be so for others than divers, see NUL-17.
		int spare = findChestplate(body.getInventory());
		boolean glides = body.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER) && (style == NullStyle.DIVER || spare >= 0);

		for (Slot slot : kit.slots()) {
			if (!slot.isFor(style)) {
				continue;
			}

			ItemStack item = this.get(kit, slot);

			if (item.isDamageableItem()) {
				item.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
			}

			switch (slot) {
				case SWORD -> body.getInventory().setItem(Belt.SWORD, item);
				case AXE -> body.getInventory().setItem(Belt.AXE, item);
				case MACE, BOW -> body.getInventory().setItem(Belt.SPECIAL, item);
				case SHIELD -> putShield(body, item);
				// The one that is not worn right now is in the inventory.
				case CHESTPLATE -> putChest(body, item, !glides, spare < 0 ? Belt.SPARE : spare);
				case ELYTRA -> putChest(body, item, glides, Belt.SPARE);
				default -> body.setItemSlot(slot.equipment, item);
			}
		}
	}

	/** Where a chestplate is that is not worn, or -1. */
	private static int findChestplate(Inventory inventory) {
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			Equippable worn = inventory.getItem(slot).get(DataComponents.EQUIPPABLE);

			if (worn != null && worn.slot() == EquipmentSlot.CHEST && !inventory.getItem(slot).has(DataComponents.GLIDER)) {
				return slot;
			}
		}

		return -1;
	}

	private static void putChest(ServerPlayer body, ItemStack item, boolean worn, int spare) {
		if (worn) {
			body.setItemSlot(EquipmentSlot.CHEST, item);
		} else {
			body.getInventory().setItem(spare, item);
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
