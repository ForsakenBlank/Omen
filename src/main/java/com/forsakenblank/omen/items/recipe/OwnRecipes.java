package com.forsakenblank.omen.items.recipe;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.items.ItemEntry;
import com.forsakenblank.omen.items.ItemTag;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.rules.tracking.ItemTracker;
import com.forsakenblank.omen.rules.tracking.Maces;
import com.forsakenblank.omen.setting.ChoiceType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;

import org.jspecify.annotations.Nullable;

/**
 * ITM-03: recipes that admins make. They are put in next to the ones of Minecraft every time those are loaded, so they are
 * still there after {@code /reload} and are in no data pack. {@link com.forsakenblank.omen.rules.RecipeRules} decides if one
 * can be used, like for all recipes.
 */
public final class OwnRecipes implements Savable {
	private static final int MOST = 500;
	public static final int LONGEST_TIME = 72000;
	public static final int MOST_EXPERIENCE = 10000;
	public static final int MOST_MADE = 1_000_000_000;
	public static final ChoiceType<RecipeKind> KINDS = new ChoiceType<>(RecipeKind.class);

	private final OmenServer omen;
	private final JsonFile file;
	private final Map<String, OwnRecipe> recipes = new TreeMap<>();
	/** Entries that cannot be read, such as with an item of a mod that is gone. They are kept, so that they are not lost. */
	private final List<JsonObject> unusable = new ArrayList<>();
	/** What Minecraft has now. */
	private Set<ResourceKey<Recipe<?>>> installed = Set.of();

	public OwnRecipes(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("recipes.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				json.getAsJsonArray("recipes").forEach(entry -> this.read(entry.getAsJsonObject()));
			} catch (RuntimeException e) {
				this.recipes.clear();
				this.unusable.clear();
				this.file.keepBroken();
			}
		}
	}

	private void read(JsonObject json) {
		String id = json.get("id").getAsString();

		try {
			this.recipes.put(id, OwnRecipe.of(id, this.readPlan(json), json.get("made").getAsInt()));
		} catch (RefusedException | RuntimeException e) {
			this.unusable.add(json);
			this.omen.problems.report("The custom recipe " + id + " is ignored: " + e.getMessage());
		}
	}

	// Reading and writing

	private RegistryOps<JsonElement> ops() {
		return this.omen.server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
	}

	/** Reads what {@link #writePlan} wrote. Anything else gives any exception. */
	private OwnRecipe.Plan readPlan(JsonObject json) throws RefusedException {
		List<@Nullable Part> parts = new ArrayList<>();

		for (JsonElement part : json.getAsJsonArray("parts")) {
			parts.add(part.isJsonNull() ? null : Part.read(part));
		}

		JsonObject result = json.getAsJsonObject("result");
		Part.OmenRef omen = Part.OmenRef.read(result);
		return new OwnRecipe.Plan(json.get("name").getAsString(), KINDS.parse(json.get("kind").getAsString()), Collections.unmodifiableList(parts),
			omen == null ? new Result.OfItem(ItemStack.STRICT_CODEC.parse(this.ops(), result.get("item")).getOrThrow()) : new Result.OfOmen(omen),
			json.get("time").getAsInt(), json.get("experience").getAsFloat(), json.get("limit").getAsInt());
	}

	private JsonObject writePlan(OwnRecipe.Plan plan) {
		return writePlan(plan, this.ops());
	}

	/** Also used by the editor on the player's own game. */
	public static JsonObject writePlan(OwnRecipe.Plan plan, RegistryOps<JsonElement> ops) {
		JsonArray parts = new JsonArray();
		plan.parts().forEach(part -> parts.add(part == null ? JsonNull.INSTANCE : part.write()));
		JsonObject result = switch (plan.result()) {
			case Result.OfOmen of -> of.omen().write();
			case Result.OfItem of -> {
				JsonObject item = new JsonObject();
				item.add("item", ItemStack.CODEC.encodeStart(ops, of.stack()).getOrThrow());
				yield item;
			}
		};
		JsonObject json = new JsonObject();
		json.addProperty("name", plan.name());
		json.addProperty("kind", plan.kind().id());
		json.add("parts", parts);
		json.add("result", result);
		json.addProperty("time", plan.time());
		json.addProperty("experience", plan.experience());
		json.addProperty("limit", plan.limit());
		return json;
	}

	/** Reads a recipe that the editor wrote. */
	public OwnRecipe.Plan parse(String text) throws RefusedException {
		try {
			return this.readPlan(JsonParser.parseString(text).getAsJsonObject());
		} catch (RuntimeException e) {
			throw new RefusedException(Text.tr("own_recipe.bad_text", "This recipe cannot be read: %s", String.valueOf(e.getMessage())));
		}
	}

	@Override
	public void save() {
		JsonArray all = new JsonArray();

		for (OwnRecipe recipe : this.recipes.values()) {
			JsonObject json = this.writePlan(recipe.plan());
			json.addProperty("id", recipe.id());
			json.addProperty("made", recipe.made());
			all.add(json);
		}

		this.unusable.forEach(all::add);
		JsonObject json = new JsonObject();
		json.add("recipes", all);
		this.file.save(json);
	}

	// What there is

	public Collection<OwnRecipe> all() {
		return Collections.unmodifiableCollection(this.recipes.values());
	}

	public OwnRecipe require(String id) throws RefusedException {
		OwnRecipe recipe = this.recipes.get(id);

		if (recipe == null) {
			throw new RefusedException(Text.tr("own_recipe.unknown", "There is no custom recipe called %s.", id));
		}

		return recipe;
	}

	public boolean isOn(OwnRecipe recipe) {
		return !this.omen.recipes.isListed(recipe.key().identifier());
	}

	/** If this is an own recipe that was made as often as allowed. */
	public boolean isUsedUp(ResourceKey<Recipe<?>> key) {
		Identifier id = key.identifier();
		OwnRecipe recipe = id.getNamespace().equals(Omen.MOD_ID) ? this.recipes.get(id.getPath()) : null;
		return recipe != null && recipe.isUsedUp();
	}

	/** What the Omen item that a recipe makes is made from. Null for every other recipe. */
	public @Nullable ItemEntry makes(ResourceKey<Recipe<?>> key) {
		Identifier id = key.identifier();
		OwnRecipe recipe = id.getNamespace().equals(Omen.MOD_ID) ? this.recipes.get(id.getPath()) : null;
		return recipe != null && recipe.plan().result() instanceof Result.OfOmen of ? of.find(this.omen) : null;
	}

	public boolean anyUsedUp() {
		return this.recipes.values().stream().anyMatch(OwnRecipe::isUsedUp);
	}

	/** Why it cannot be made, apart from being switched off. Null when it can. */
	public @Nullable Component problem(OwnRecipe recipe) {
		if (!this.installed.contains(recipe.key())) {
			return Text.tr("own_recipe.broken", "An Omen item in it was deleted, so it cannot be made.");
		}

		return recipe.isUsedUp() ? usedUp(recipe) : null;
	}

	private static Component usedUp(OwnRecipe recipe) {
		return Text.tr("own_recipe.used_up", "This recipe was made %s times, and that is the limit.", recipe.made());
	}

	public Component usedUp(ResourceKey<Recipe<?>> key) {
		return usedUp(Objects.requireNonNull(this.recipes.get(key.identifier().getPath())));
	}

	// Changing them

	private OwnRecipe.Plan check(OwnRecipe.Plan plan, @Nullable OwnRecipe old) throws RefusedException {
		RecipeKind kind = plan.kind();
		String name = Names.check(plan.name());

		if (plan.parts().size() != kind.places() || plan.parts().stream().allMatch(Objects::isNull)) {
			throw new RefusedException(Text.tr("own_recipe.no_parts", "Pick what goes into the recipe first."));
		}

		for (Part part : plan.parts()) {
			if (part != null && part.omen() != null && this.omen.items.find(part.omen().kind(), part.omen().key()) == null) {
				throw new RefusedException(Text.tr("own_recipe.gone", "An Omen item in this recipe was deleted. Pick another one."));
			}
		}

		if (plan.result().make(this.omen).isEmpty()) {
			throw new RefusedException(plan.result() instanceof Result.OfOmen
				? Text.tr("own_recipe.gone", "An Omen item in this recipe was deleted. Pick another one.")
				: Text.tr("own_recipe.no_result", "Pick what the recipe makes first."));
		}

		if (kind.isCooking() && (plan.time() < 1 || plan.time() > LONGEST_TIME)) {
			throw new RefusedException(Text.tr("own_recipe.time", "Cooking takes 1 to %s ticks. There are 20 in a second.", LONGEST_TIME));
		}

		// Also refuses what is not a number.
		if (!(plan.experience() >= 0 && plan.experience() <= MOST_EXPERIENCE) || plan.limit() < 0 || plan.limit() > MOST_MADE) {
			throw new RefusedException(Text.tr("own_recipe.numbers", "The XP must be 0 to %s, and the limit 0 to %s.", MOST_EXPERIENCE, MOST_MADE));
		}

		OwnRecipe.Plan clean = new OwnRecipe.Plan(name, kind, plan.parts(), clean(plan.result()), kind.isCooking() ? plan.time() : 0, kind.isCooking() ? plan.experience() : 0, plan.limit());
		Component same = new SameRecipe(this.omen, clean, old == null ? null : old.key()).find();

		if (same != null) {
			throw new RefusedException(Text.tr("own_recipe.same", "This is the same as another recipe: %s. Change it, or switch the other one off first.", same));
		}

		return clean;
	}

	/** A mace that was copied from someone's hand must not keep its ID, because every new one gets its own. */
	private static Result clean(Result result) {
		if (result instanceof Result.OfItem(ItemStack stack)) {
			ItemStack copy = stack.copy();
			Maces.takeId(copy);
			return new Result.OfItem(copy);
		}

		return result;
	}

	public OwnRecipe create(Actor actor, OwnRecipe.Plan plan) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.RECIPES);
		String id = Names.id(Names.check(plan.name()));

		if (this.recipes.containsKey(id)) {
			throw new RefusedException(Text.tr("own_recipe.exists", "There already is a custom recipe called %s.", id));
		}

		if (this.recipes.size() >= MOST) {
			throw new RefusedException(Text.tr("own_recipe.too_many", "There can be at most %s custom recipes.", MOST));
		}

		OwnRecipe recipe = OwnRecipe.of(id, this.check(plan, null), 0);
		this.recipes.put(id, recipe);
		this.changed(actor, "recipe create", id, "", this.writePlan(recipe.plan()).toString());
		return recipe;
	}

	/** The ID and how often it was made stay. */
	public OwnRecipe change(Actor actor, OwnRecipe recipe, OwnRecipe.Plan plan) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.RECIPES);
		OwnRecipe now = recipe.withPlan(this.check(plan, recipe));
		this.recipes.put(recipe.id(), now);
		this.changed(actor, "recipe change", recipe.id(), this.writePlan(recipe.plan()).toString(), this.writePlan(now.plan()).toString());
		return now;
	}

	public void delete(Actor actor, OwnRecipe recipe) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.RECIPES);
		this.recipes.remove(recipe.id());
		this.setOff(actor, recipe, false);
		this.changed(actor, "recipe delete", recipe.id(), this.writePlan(recipe.plan()).toString(), "");
	}

	/** The same switch as in RUL-08, so that both places always agree. */
	public void switchOn(Actor actor, OwnRecipe recipe, boolean on) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.RECIPES);

		if (this.isOn(recipe) == on) {
			throw new RefusedException(on
				? Text.tr("own_recipe.is_on", "%s is on already.", recipe.name())
				: Text.tr("own_recipe.is_off", "%s is off already.", recipe.name()));
		}

		this.setOff(actor, recipe, !on);
	}

	private void setOff(Actor actor, OwnRecipe recipe, boolean off) throws RefusedException {
		List<Identifier> all = new ArrayList<>(this.omen.settings.get(RuleSettings.RECIPES_OFF));
		boolean changed = off ? all.add(recipe.key().identifier()) : all.remove(recipe.key().identifier());

		if (changed) {
			this.omen.settings.change(actor, RuleSettings.RECIPES_OFF, List.copyOf(all));
		}
	}

	/** Starts counting again. */
	public void reset(Actor actor, OwnRecipe recipe) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.RECIPES);
		this.recipes.put(recipe.id(), recipe.withMade(0));
		this.omen.audit.record(actor, "recipe count reset", recipe.id(), String.valueOf(recipe.made()), "0");
		this.omen.saves.changed(this);

		if (recipe.isUsedUp()) {
			this.omen.recipes.listChanged();
		}

		this.omen.views.changed();
	}

	private void changed(Actor actor, String action, String target, String before, String after) {
		this.omen.audit.record(actor, action, target, before, after);
		this.omen.saves.changed(this);
		this.install();
		this.omen.views.changed();
	}

	/** A saved Omen item was made, changed or deleted. */
	public void itemsChanged() {
		boolean uses = this.recipes.values().stream().map(OwnRecipe::plan)
			.anyMatch(plan -> plan.result() instanceof Result.OfOmen || plan.parts().stream().anyMatch(part -> part != null && part.omen() != null));

		if (uses) {
			this.install();
		}
	}

	/** Other levels of enchantments are allowed now. */
	public void capsChanged() {
		if (!this.recipes.isEmpty()) {
			this.install();
		}
	}

	/** What to save when an admin wants the recipe to make what they hold. */
	public Result resultOf(ItemStack held) throws RefusedException {
		if (held.isEmpty()) {
			throw new RefusedException(Text.tr("own_recipe.empty_hand", "Hold the item that the recipe should make."));
		}

		ItemTag tag = ItemTag.of(held);
		return tag == null ? new Result.OfItem(held.copy()) : new Result.OfOmen(new Part.OmenRef(tag.kind(), tag.key()));
	}

	// Minecraft's side

	/** Puts all of them in what Minecraft has now. */
	public void load() {
		this.omen.server.getRecipeManager().finalizeRecipeLoading(this.omen.server.getWorldData().enabledFeatures());
	}

	/** Puts them in again after a change, and tells everyone. */
	public void install() {
		this.load();
		this.omen.recipes.recipesChanged();
		this.omen.server.getPlayerList().getPlayers().forEach(player -> this.teach(player, true));
	}

	/** Called every time that Minecraft gets its recipes ready. Gives them with the own ones of now. */
	public static RecipeMap join(RecipeMap recipes) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null ? recipes : omen.ownRecipes.joined(recipes);
	}

	private RecipeMap joined(RecipeMap recipes) {
		List<RecipeHolder<?>> all = new ArrayList<>();
		Set<ResourceKey<Recipe<?>>> taken = new HashSet<>();
		Set<ResourceKey<Recipe<?>>> now = new HashSet<>();

		for (RecipeHolder<?> holder : recipes.values()) {
			if (!(holder.value() instanceof OmenRecipe)) {
				all.add(holder);
				taken.add(holder.id());
			}
		}

		for (OwnRecipe recipe : this.recipes.values()) {
			Recipe<?> made = this.create(recipe);

			if (made == null) {
				continue;
			}

			if (taken.contains(recipe.key())) {
				Omen.LOGGER.warn("A data pack already has a recipe called {}, so the own one is left out", recipe.key().identifier());
				continue;
			}

			all.add(new RecipeHolder<>(recipe.key(), made));
			now.add(recipe.key());
		}

		this.installed = now;
		return RecipeMap.create(all);
	}

	/** Null when an Omen item in it was deleted. */
	private @Nullable Recipe<?> create(OwnRecipe recipe) {
		List<@Nullable Ingredient> ingredients = new ArrayList<>();

		for (Part part : recipe.plan().parts()) {
			if (part == null) {
				ingredients.add(null);
			} else if (part.omen() == null) {
				ingredients.add(Ingredient.of(part.items().stream()));
			} else {
				ItemEntry entry = this.omen.items.find(part.omen().kind(), part.omen().key());

				if (entry == null) {
					return null;
				}

				ingredients.add(Ingredient.of(entry.look().item()));
			}
		}

		ItemStack shown = recipe.plan().result().make(this.omen);
		return shown.isEmpty() ? null : OmenRecipe.create(recipe, shown, ingredients);
	}

	/** Everyone knows all own recipes from the start, because nothing in the world unlocks them. */
	private void teach(ServerPlayer player, boolean changed) {
		ServerRecipeBook book = player.getRecipeBook();
		boolean sends = changed;

		for (ResourceKey<Recipe<?>> key : this.installed) {
			if (!book.contains(key)) {
				book.add(key);
				sends = true;
			}
		}

		// Recipes are told apart by their place in the list of all of them, so after a change everything is sent again.
		if (sends) {
			book.sendInitialRecipeBook(player);
		}
	}

	public void joined(ServerPlayer player) {
		this.teach(player, false);
	}

	/** Something was made with a recipe. */
	public static void made(RecipeHolder<?> holder) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen != null && holder.value() instanceof OmenRecipe recipe) {
			omen.ownRecipes.count(recipe.own().id());
		}
	}

	/** A player took something out of a crafting table or stonecutter. Taking something out of a furnace comes here too, but that was counted before. */
	public static void taken(ServerPlayer player, RecipeHolder<?> holder) {
		if (!(holder.value() instanceof OmenRecipe recipe) || holder.value() instanceof AbstractCookingRecipe) {
			return;
		}

		// Crafting tables do this themselves, see ResultSlotMixin.
		if (recipe.own().plan().kind() == RecipeKind.STONECUTTER) {
			ItemTracker.crafted(player, ItemStack.EMPTY);
		}

		made(holder);
	}

	private void count(String id) {
		OwnRecipe recipe = this.recipes.get(id);

		if (recipe == null) {
			return;
		}

		OwnRecipe now = recipe.withMade(Math.min(MOST_MADE, recipe.made() + 1));
		this.recipes.put(id, now);
		this.omen.saves.changed(this);
		this.omen.views.changed();

		if (now.isUsedUp() && !recipe.isUsedUp()) {
			this.omen.recipes.refresh();

			// The list of a stonecutter is closed for this, and someone is still taking something out of one now.
			if (now.plan().kind() == RecipeKind.STONECUTTER) {
				this.omen.scheduler.after(1, this.omen.recipes::listChanged);
			}
		}
	}
}
