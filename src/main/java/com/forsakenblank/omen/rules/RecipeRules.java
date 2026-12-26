package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemRules;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.items.recipe.OmenRecipe;
import com.forsakenblank.omen.mixin.items.StonecutterMenuInvoker;
import com.forsakenblank.omen.weapon.WeaponTracker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

/**
 * RUL-08: recipes that are off. Minecraft never finds them, so they work in nothing that makes items. Recipes for a mace are
 * off by themselves while there are as many as allowed, see {@link com.forsakenblank.omen.rules.tracking.Maces}. The same goes
 * for super weapons, see {@link WeaponTracker}.
 */
public final class RecipeRules {
	private final OmenServer omen;
	private Set<ResourceKey<Recipe<?>>> off = Set.of();
	private boolean read;
	/** Goes up when the answer for any recipe can be another one. For places in Minecraft that remember recipes. */
	private int version;
	/** Above 0 while it is worked out what stays in a crafting grid, which has to follow the recipe that made the result. */
	private int taking;
	private @Nullable Index index;

	/**
	 * A recipe in the list of all of them.
	 *
	 * @param result what it makes, or the block it is for when that depends on what goes in
	 */
	public record Entry(ResourceKey<Recipe<?>> key, Item result, Component name, Item station, String searchText) {
	}

	/** What is known about all recipes, until they are loaded again. */
	private record Index(RecipeManager manager, List<Entry> entries, Set<ResourceKey<Recipe<?>>> maces) {
	}

	public RecipeRules(OmenServer omen) {
		this.omen = omen;
	}

	public int version() {
		return this.version;
	}

	public boolean isListed(Identifier id) {
		return this.omen.settings.get(RuleSettings.RECIPES_OFF).contains(id);
	}

	private Set<ResourceKey<Recipe<?>>> off() {
		if (!this.read) {
			this.read = true;
			this.off = new HashSet<>();
			this.omen.settings.get(RuleSettings.RECIPES_OFF).forEach(id -> this.off.add(ResourceKey.create(Registries.RECIPE, id)));
		}

		return this.off;
	}

	private boolean isOff(ResourceKey<Recipe<?>> recipe) {
		return this.off().contains(recipe) || this.omen.ownRecipes.isUsedUp(recipe) || this.omen.maces.isFull() && this.index().maces.contains(recipe)
			|| this.fullWeapon(recipe) != null;
	}

	/** The super weapon that this recipe makes, when there are as many of it as allowed. Otherwise null. */
	private @Nullable SavedItem fullWeapon(ResourceKey<Recipe<?>> recipe) {
		WeaponTracker tracker = this.omen.weapons.tracker;
		return tracker.anyFull() && this.omen.ownRecipes.makes(recipe) instanceof SavedItem weapon && tracker.isFull(weapon.key()) ? weapon : null;
	}

	/** If this recipe can be used right now. Omen items only go into own recipes that ask for them. */
	public static boolean allows(RecipeHolder<?> recipe, RecipeInput input) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null || (omen.recipes.taking > 0 || !omen.recipes.isOff(recipe.id())) && takes(recipe, input);
	}

	private static boolean takes(RecipeHolder<?> recipe, RecipeInput input) {
		return recipe.value() instanceof OmenRecipe || !ItemRules.hasOmenItem(input);
	}

	private boolean hasRules() {
		return !this.off().isEmpty() || this.omen.ownRecipes.anyUsedUp() || this.omen.maces.isFull() || this.omen.weapons.tracker.anyFull();
	}

	/** Asks something about the recipe of a result that is being taken, with every recipe allowed. */
	public static <T> T whileTaking(Supplier<T> question) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null) {
			return question.get();
		}

		omen.recipes.taking++;

		try {
			return question.get();
		} finally {
			omen.recipes.taking--;
		}
	}

	// Stonecutters send what they can make to every player

	public static SelectableRecipe.SingleInputSet<StonecutterRecipe> stonecutting(SelectableRecipe.SingleInputSet<StonecutterRecipe> all) {
		OmenServer omen = OmenServer.get();

		if (omen == null || omen.recipes.off().isEmpty() && !omen.ownRecipes.anyUsedUp()) {
			return all;
		}

		return new SelectableRecipe.SingleInputSet<>(all.entries().stream()
			.filter(entry -> entry.recipe().recipe().map(recipe -> !omen.recipes.off().contains(recipe.id()) && !omen.ownRecipes.isUsedUp(recipe.id())).orElse(true))
			.toList());
	}

	/** What a stonecutter makes with what is in it. The list is the same for all items of a type, so the recipe itself is asked too. */
	public static Optional<RecipeHolder<StonecutterRecipe>> cutting(Optional<RecipeHolder<StonecutterRecipe>> recipe, ItemStack stack, Level level) {
		SingleRecipeInput input = new SingleRecipeInput(stack);
		return recipe.filter(found -> allows(found, input) && found.value().matches(input, level));
	}

	/** Own recipes were put in or taken out. */
	public void recipesChanged() {
		this.index = null;
		this.listChanged();
	}

	/** The setting changed, or a recipe reached its limit. */
	public void listChanged() {
		this.read = false;
		RecipeManager manager = this.omen.server.getRecipeManager();
		ClientboundUpdateRecipesPacket packet = new ClientboundUpdateRecipesPacket(manager.getSynchronizedItemProperties(), manager.getSynchronizedStonecutterRecipes());

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			// The list in an open one is the old one, and what is picked is only a number in it.
			if (player.containerMenu instanceof StonecutterMenu) {
				player.closeContainer();
			}

			player.connection.send(packet);
		}

		this.refresh();
		this.omen.views.changed();
	}

	/** Other recipes are allowed now, so everything that shows a result has to look again. */
	public void refresh() {
		this.version++;

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			look(player.inventoryMenu);

			if (player.containerMenu != player.inventoryMenu) {
				look(player.containerMenu);
			}
		}
	}

	private static void look(AbstractContainerMenu menu) {
		if (menu instanceof CrafterMenu crafter) {
			// It only looks when something in it changes.
			crafter.slotChanged(crafter, 0, ItemStack.EMPTY);
			return;
		}

		if (menu instanceof StonecutterMenu cutter) {
			((StonecutterMenuInvoker) cutter).omen$setupResultSlot(cutter.getSelectedRecipeIndex());
			return;
		}

		if (!(menu instanceof AbstractCraftingMenu) && !(menu instanceof ItemCombinerMenu)) {
			return;
		}

		Set<Container> inputs = new LinkedHashSet<>();

		for (Slot slot : menu.slots) {
			if (!(slot.container instanceof ResultContainer) && (menu instanceof ItemCombinerMenu || slot.container instanceof CraftingContainer)) {
				inputs.add(slot.container);
			}
		}

		inputs.forEach(menu::slotsChanged);
	}

	/** Tells a player why there is no result. */
	public static void explain(ServerPlayer player, CraftingInput input, ServerLevel level) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null || input.isEmpty() || !omen.recipes.hasRules()) {
			return;
		}

		for (RecipeHolder<?> recipe : omen.server.getRecipeManager().getRecipes()) {
			if (recipe.value() instanceof CraftingRecipe crafting
				&& omen.recipes.isOff(recipe.id()) && takes(recipe, input) && crafting.matches(input, level)) {
				SavedItem weapon = omen.recipes.fullWeapon(recipe.id());
				player.displayClientMessage(Text.bad(omen.recipes.off().contains(recipe.id())
					? Text.tr("recipe.off", "This recipe is switched off.")
					: omen.ownRecipes.isUsedUp(recipe.id())
					? omen.ownRecipes.usedUp(recipe.id())
					: weapon != null
					? omen.weapons.tracker.reason(weapon)
					: Text.tr("mace.full", "There are %s maces already, and that is the limit.", omen.maces.count())), true);
				return;
			}
		}
	}

	// The list of all recipes

	private Index index() {
		RecipeManager manager = this.omen.server.getRecipeManager();

		if (this.index == null || this.index.manager != manager) {
			this.index = this.build(manager);
		}

		return this.index;
	}

	private Index build(RecipeManager manager) {
		ContextMap context = SlotDisplayContext.fromLevel(this.omen.server.overworld());
		List<Entry> entries = new ArrayList<>();
		Set<ResourceKey<Recipe<?>>> maces = new HashSet<>();

		for (RecipeHolder<?> recipe : manager.getRecipes()) {
			Item station = station(recipe.value().getType());
			ItemStack result = ItemStack.EMPTY;

			for (RecipeDisplay display : recipe.value().display()) {
				List<ItemStack> results = display.result().resolveForStacks(context);
				result = result.isEmpty() && !results.isEmpty() ? results.getFirst() : result;

				if (results.stream().anyMatch(stack -> stack.is(Items.MACE))) {
					maces.add(recipe.id());
				}
			}

			String id = recipe.id().identifier().toString();
			// Some recipes, such as dyeing armour, do not know what they make before something is in them.
			Component name = result.isEmpty() ? Component.literal(readable(recipe.id().identifier())) : result.getHoverName();
			String stationId = String.valueOf(BuiltInRegistries.ITEM.getKey(station));
			entries.add(new Entry(recipe.id(), result.isEmpty() ? station : result.getItem(), name, station,
				(name.getString() + " " + id + " " + id.replace('_', ' ') + " " + stationId.replace('_', ' ')).toLowerCase(Locale.ROOT)));
		}

		entries.sort(Comparator.comparing((Entry entry) -> entry.name().getString(), String.CASE_INSENSITIVE_ORDER).thenComparing(entry -> entry.key().identifier()));
		return new Index(manager, List.copyOf(entries), maces);
	}

	/** The name of what a recipe makes, with its ID. */
	public Component nameOf(ResourceKey<Recipe<?>> key) {
		Component id = Component.literal(key.identifier().toString());
		return this.index().entries.stream().filter(entry -> entry.key.equals(key)).findFirst()
			.<Component>map(entry -> Text.tr("recipe.name", "%s (%s)", entry.name, id)).orElse(id);
	}

	private static String readable(Identifier id) {
		String text = id.getPath().replace('_', ' ').replace('/', ' ');
		return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
	}

	private static final Map<RecipeType<?>, Item> STATIONS = new IdentityHashMap<>(Map.of(
		RecipeType.CRAFTING, Items.CRAFTING_TABLE,
		RecipeType.SMELTING, Items.FURNACE,
		RecipeType.BLASTING, Items.BLAST_FURNACE,
		RecipeType.SMOKING, Items.SMOKER,
		RecipeType.CAMPFIRE_COOKING, Items.CAMPFIRE,
		RecipeType.STONECUTTING, Items.STONECUTTER,
		RecipeType.SMITHING, Items.SMITHING_TABLE));

	private static Item station(RecipeType<?> type) {
		return STATIONS.getOrDefault(type, Items.CRAFTING_TABLE);
	}

	/** Every recipe with all of these words in it, by name. */
	public Stream<Entry> find(String text, boolean onlyOff) {
		List<String> words = List.of(text.trim().toLowerCase(Locale.ROOT).split("\\s+"));
		return this.index().entries.stream()
			.filter(entry -> !onlyOff || this.off().contains(entry.key))
			.filter(entry -> words.stream().allMatch(entry.searchText::contains));
	}

	public boolean isSwitchedOff(Entry entry) {
		return this.off().contains(entry.key);
	}
}
