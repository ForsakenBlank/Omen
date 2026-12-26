package com.forsakenblank.omen.bot.motion;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemRules;

import java.util.function.Predicate;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WindChargeItem;
import net.minecraft.world.item.equipment.Equippable;

import org.jspecify.annotations.Nullable;

/**
 * An item that a move needs: any one of a kind, such as a sword, or exactly one item.
 *
 * @param id a group such as {@code #sword}, the ID of an item, or empty for something that does not matter
 */
public record Need(String id) implements Predicate<ItemStack> {
	public static final Need NOTHING = new Need("");
	public static final Need WINGS = new Need(Group.WINGS.id);
	public static final Need ARROW = new Need(Group.ARROW.id);

	/** Kinds of items of which one is as good as another. */
	private enum Group {
		SWORD("#sword", "a sword", Items.NETHERITE_SWORD, stack -> stack.is(ItemTags.SWORDS)),
		AXE("#axe", "an axe", Items.NETHERITE_AXE, stack -> stack.is(ItemTags.AXES)),
		SPEAR("#spear", "a spear", Items.NETHERITE_SPEAR, stack -> stack.is(ItemTags.SPEARS)),
		SHIELD("#shield", "a shield", Items.SHIELD, stack -> stack.has(DataComponents.BLOCKS_ATTACKS)),
		WINGS("#elytra", "an elytra", Items.ELYTRA, stack -> stack.has(DataComponents.GLIDER)),
		ARROW("#arrow", "an arrow", Items.ARROW, stack -> stack.is(ItemTags.ARROWS));

		private final String id;
		private final String name;
		private final Item example;
		private final Predicate<ItemStack> test;

		Group(String id, String name, Item example, Predicate<ItemStack> test) {
			this.id = id;
			this.name = name;
			this.example = example;
			this.test = test;
		}
	}

	private static @Nullable Group group(String id) {
		for (Group group : Group.values()) {
			if (group.id.equals(id)) {
				return group;
			}
		}

		return null;
	}

	private @Nullable Item item() {
		Identifier id = Identifier.tryParse(this.id);
		return id == null || this.id.isEmpty() ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
	}

	/** What stands for this item in a move. {@link #NOTHING} for an empty hand and for Omen items, which bots cannot use. */
	public static Need of(ItemStack stack) {
		if (stack.isEmpty() || ItemRules.isOmenItem(stack)) {
			return NOTHING;
		}

		for (Group group : Group.values()) {
			if (group.test.test(stack)) {
				return new Need(group.id);
			}
		}

		return new Need(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
	}

	/** Reads one from a file. Gives null when this game does not have the item. */
	static @Nullable Need read(String id) {
		Need need = new Need(id);
		return id.isEmpty() || group(id) != null || need.item() != null ? need : null;
	}

	/** If bots can do something with a right click on nothing while they hold this. Everything about blocks is left out. */
	public static boolean isUsable(ItemStack stack, boolean glides) {
		Item item = stack.getItem();

		if (stack.is(Items.FIREWORK_ROCKET)) {
			return glides;
		}

		return stack.has(DataComponents.CONSUMABLE) || stack.has(DataComponents.BLOCKS_ATTACKS) || stack.has(DataComponents.KINETIC_WEAPON)
			|| item instanceof ProjectileWeaponItem || item instanceof TridentItem || item instanceof EnderpearlItem || item instanceof SnowballItem || item instanceof EggItem
			|| item instanceof WindChargeItem || item instanceof ThrowablePotionItem || item instanceof FishingRodItem;
	}

	public boolean isNothing() {
		return this.id.isEmpty();
	}

	public boolean is(Item item) {
		return this.item() == item;
	}

	@Override
	public boolean test(ItemStack stack) {
		Group group = group(this.id);
		return group == null ? !this.isNothing() && stack.is(this.item()) && !ItemRules.isOmenItem(stack) : group.test.test(stack) && !ItemRules.isOmenItem(stack);
	}

	/** If one of them is gone after it was used. */
	public boolean isUsedUp() {
		return group(this.id) == null ? !new ItemStack(this.icon()).isDamageableItem() : this.equals(ARROW);
	}

	/** If it is worn on the chest, and not held. */
	public boolean isWorn() {
		Equippable worn = new ItemStack(this.icon()).get(DataComponents.EQUIPPABLE);
		return worn != null && worn.slot() == EquipmentSlot.CHEST;
	}

	/** The item itself, or one that is an example for its kind. */
	public Item icon() {
		Group group = group(this.id);
		Item item = group == null ? this.item() : group.example;
		return item == null ? Items.BARRIER : item;
	}

	public Component displayName() {
		Group group = group(this.id);
		return group == null ? new ItemStack(this.icon()).getHoverName() : Text.tr("move.need." + group.id.substring(1), group.name);
	}
}
