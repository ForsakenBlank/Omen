package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemEntry;
import com.forsakenblank.omen.items.recipe.OwnRecipe;
import com.forsakenblank.omen.items.recipe.OwnRecipes;
import com.forsakenblank.omen.items.recipe.Part;
import com.forsakenblank.omen.items.recipe.RecipeKind;
import com.forsakenblank.omen.items.recipe.Result;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ItemAmountType;
import com.forsakenblank.omen.setting.RegistryType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** {@code /omen recipe} */
final class RecipeCommands {
	private static final String RECIPE = "recipe";
	private static final String KIND = "kind";
	private static final String NAME = "name";
	private static final String PARTS = "parts";
	private static final String VALUE = "value";
	private static final String TEXT = "text";
	/** What the editor sends instead of an ID when the recipe is new. */
	private static final String NEW = "-";
	private static final String MAKES = "=";
	private static final String NEXT_ROW = "/";
	private static final String NOTHING = "-";
	private static final String HAND = "hand";
	private static final int TICKS_PER_SECOND = 20;
	private static final DurationType TIME = new DurationType(50, TimeUnit.SECONDS.toMillis(OwnRecipes.LONGEST_TIME / TICKS_PER_SECOND));

	private RecipeCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("recipe").requires(CommandTools.has(AdminTool.RECIPES))
			.executes(CommandTools.admin(RecipeCommands::list))
			.then(Commands.literal("list").executes(CommandTools.admin(RecipeCommands::list)))
			.then(Commands.literal("info").then(recipe().executes(CommandTools.admin(call -> info(call, find(call))))))
			.then(Commands.literal("create").then(CommandTools.word(KIND, call -> Arrays.stream(RecipeKind.values()).map(RecipeKind::id))
				.then(CommandTools.word(NAME, call -> Stream.empty())
					.then(CommandTools.rest(PARTS).suggests(RecipeCommands::suggestParts).executes(CommandTools.admin(RecipeCommands::create))))))
			.then(Commands.literal("from-hand").then(recipe().executes(CommandTools.admin(call -> {
				OwnRecipe recipe = find(call);
				Result result = call.omen().ownRecipes.resultOf(call.actor().requirePlayer().getMainHandItem());
				OwnRecipe.Plan plan = recipe.plan();
				changed(call, recipe, new OwnRecipe.Plan(plan.name(), plan.kind(), plan.parts(), result, plan.time(), plan.experience(), plan.limit()));
			}))))
			.then(Commands.literal("time").then(recipe().then(CommandTools.word(VALUE, call -> Stream.of("5s", "10s", "30s")).executes(CommandTools.admin(call -> {
				OwnRecipe recipe = find(call);
				OwnRecipe.Plan plan = recipe.plan();

				if (!plan.kind().isCooking()) {
					throw new RefusedException(Text.tr("own_recipe.no_time", "Only furnaces, smokers and campfires need time."));
				}

				int ticks = Math.max(1, (int) (TIME.parse(call.text(VALUE)) * TICKS_PER_SECOND / TimeUnit.SECONDS.toMillis(1)));
				changed(call, recipe, new OwnRecipe.Plan(plan.name(), plan.kind(), plan.parts(), plan.result(), ticks, plan.experience(), plan.limit()));
			})))))
			.then(Commands.literal("xp").then(recipe().then(Commands.argument(VALUE, FloatArgumentType.floatArg(0, OwnRecipes.MOST_EXPERIENCE)).executes(CommandTools.admin(call -> {
				OwnRecipe recipe = find(call);
				OwnRecipe.Plan plan = recipe.plan();

				if (!plan.kind().isCooking()) {
					throw new RefusedException(Text.tr("own_recipe.no_xp", "Only furnaces, smokers and campfires give XP."));
				}

				changed(call, recipe, new OwnRecipe.Plan(plan.name(), plan.kind(), plan.parts(), plan.result(), plan.time(), FloatArgumentType.getFloat(call.context(), VALUE), plan.limit()));
			})))))
			.then(Commands.literal("limit").then(recipe().then(Commands.argument(VALUE, IntegerArgumentType.integer(0, OwnRecipes.MOST_MADE)).executes(CommandTools.admin(call -> {
				OwnRecipe recipe = find(call);
				OwnRecipe.Plan plan = recipe.plan();
				changed(call, recipe, new OwnRecipe.Plan(plan.name(), plan.kind(), plan.parts(), plan.result(), plan.time(), plan.experience(), call.number(VALUE)));
			})))))
			.then(Commands.literal("reset").then(recipe().executes(CommandTools.admin(call -> {
				OwnRecipe recipe = find(call);
				call.omen().ownRecipes.reset(call.actor(), recipe);
				call.reply(Text.tr("own_recipe.reset", "Counting how often %s is made starts again at 0.", Text.value(recipe.name())));
			}))))
			.then(Commands.literal("on").then(recipe().executes(CommandTools.admin(call -> switchOn(call, true)))))
			.then(Commands.literal("off").then(recipe().executes(CommandTools.admin(call -> switchOn(call, false)))))
			.then(Commands.literal("delete").then(recipe().executes(CommandTools.admin(call -> {
				OwnRecipe recipe = find(call);
				call.omen().ownRecipes.delete(call.actor(), recipe);
				call.reply(Text.tr("own_recipe.deleted", "Deleted the recipe %s. What was made with it stays.", Text.value(recipe.name())));
			}))))
			// What the editor in the UI sends.
			.then(Commands.literal("write").then(CommandTools.word(RECIPE, RecipeCommands::ids).then(CommandTools.rest(TEXT).executes(CommandTools.admin(RecipeCommands::write)))));
	}

	private static Stream<String> ids(CommandCall call) {
		return call.omen().ownRecipes.all().stream().map(OwnRecipe::id);
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> recipe() {
		return CommandTools.word(RECIPE, RecipeCommands::ids);
	}

	private static OwnRecipe find(CommandCall call) throws RefusedException {
		return call.omen().ownRecipes.require(call.id(RECIPE));
	}

	private static void changed(CommandCall call, OwnRecipe recipe, OwnRecipe.Plan plan) throws RefusedException {
		OwnRecipe now = call.omen().ownRecipes.change(call.actor(), recipe, plan);
		call.reply(Text.tr("own_recipe.changed", "Changed the recipe %s.", Text.value(now.name())));
	}

	private static void switchOn(CommandCall call, boolean on) throws RefusedException {
		OwnRecipe recipe = find(call);
		call.omen().ownRecipes.switchOn(call.actor(), recipe, on);
		call.reply(on
			? Text.tr("own_recipe.now_on", "%s can be made again.", Text.value(recipe.name()))
			: Text.tr("own_recipe.now_off", "%s cannot be made anymore.", Text.value(recipe.name())));
	}

	private static void write(CommandCall call) throws RefusedException {
		OwnRecipe.Plan plan = call.omen().ownRecipes.parse(call.text(TEXT));

		if (call.text(RECIPE).equals(NEW)) {
			created(call, call.omen().ownRecipes.create(call.actor(), plan));
		} else {
			changed(call, find(call), plan);
		}
	}

	private static void created(CommandCall call, OwnRecipe recipe) {
		call.reply(Text.tr("own_recipe.created", "Made the recipe %s. It is in the recipe book of everyone.", Text.value(recipe.name())));
	}

	// Typing a whole recipe

	/** Such as {@code shaped Magic_Stick diamond / stick / stick = ability.blink_stick}. */
	private static void create(CommandCall call) throws RefusedException {
		RecipeKind kind = OwnRecipes.KINDS.parse(call.id(KIND));
		String text = call.text(PARTS);
		int makes = text.lastIndexOf(MAKES);

		if (makes < 0) {
			throw new RefusedException(Text.tr("own_recipe.how", "Type what goes in, then = and what it makes. For example: %s. A row ends with /, a - is an empty place, and oak_planks|birch_planks takes either. %s takes the item in your hand.",
				Text.value("diamond / stick / stick = diamond_sword"), Text.value("= hand")));
		}

		List<@Nullable Part> parts = kind == RecipeKind.SHAPED ? grid(call, text.substring(0, makes)) : loose(call, kind, text.substring(0, makes));
		created(call, call.omen().ownRecipes.create(call.actor(), new OwnRecipe.Plan(call.text(NAME).replace('_', ' '), kind, parts, result(call, text.substring(makes + 1).trim()), kind.normalTime(), 0, 0)));
	}

	private static List<@Nullable Part> grid(CommandCall call, String text) throws RefusedException {
		List<@Nullable Part> parts = new ArrayList<>(Collections.nCopies(RecipeKind.GRID, null));
		String[] rows = text.trim().split(NEXT_ROW, -1);

		if (rows.length > RecipeKind.GRID_WIDTH) {
			throw tooMany();
		}

		for (int y = 0; y < rows.length; y++) {
			String[] cells = rows[y].trim().split("\\s+");

			if (cells.length > RecipeKind.GRID_WIDTH) {
				throw tooMany();
			}

			for (int x = 0; x < cells.length; x++) {
				parts.set(x + y * RecipeKind.GRID_WIDTH, part(call, cells[x]));
			}
		}

		return parts;
	}

	private static List<@Nullable Part> loose(CommandCall call, RecipeKind kind, String text) throws RefusedException {
		List<@Nullable Part> parts = new ArrayList<>();

		for (String cell : text.trim().split("\\s+")) {
			Part part = part(call, cell);

			if (part != null) {
				parts.add(part);
			}
		}

		if (parts.size() > kind.places()) {
			throw kind.isCrafting() ? tooMany() : new RefusedException(Text.tr("own_recipe.only_one", "Only one thing goes into this. Use | for one of several items."));
		}

		while (parts.size() < kind.places()) {
			parts.add(null);
		}

		return parts;
	}

	private static RefusedException tooMany() {
		return new RefusedException(Text.tr("own_recipe.too_big", "A crafting grid has 3 rows of 3 places."));
	}

	private static @Nullable Part part(CommandCall call, String text) throws RefusedException {
		if (text.isEmpty() || text.equals(NOTHING)) {
			return null;
		}

		ItemEntry entry = omenItem(call, text);

		if (entry != null) {
			return Part.of(new Part.OmenRef(entry.kind().id(), entry.key()));
		}

		List<Item> items = new ArrayList<>();

		for (String item : text.split("\\|")) {
			items.add(RegistryType.ITEM.parse(item));
		}

		return Part.of(items);
	}

	/** Omen items have a dot between their kind and ID, and no vanilla item has one. */
	private static @Nullable ItemEntry omenItem(CommandCall call, String text) throws RefusedException {
		return text.contains(".") && !text.contains(":") ? call.omen().items.require(text) : null;
	}

	private static Result result(CommandCall call, String text) throws RefusedException {
		if (text.equalsIgnoreCase(HAND)) {
			return call.omen().ownRecipes.resultOf(call.actor().requirePlayer().getMainHandItem());
		}

		ItemEntry entry = omenItem(call, text);

		if (entry != null) {
			return new Result.OfOmen(new Part.OmenRef(entry.kind().id(), entry.key()));
		}

		ItemAmount amount = ItemAmountType.INSTANCE.parse(text);
		ItemStack stack = new ItemStack(amount.item());

		if (amount.count() > stack.getMaxStackSize()) {
			throw new RefusedException(Text.tr("own_recipe.stack", "At most %s of this fit in one stack.", stack.getMaxStackSize()));
		}

		stack.setCount(amount.count());
		return new Result.OfItem(stack);
	}

	/** Suggests an item for the last word. */
	private static CompletableFuture<Suggestions> suggestParts(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) throws CommandSyntaxException {
		String typed = builder.getRemaining();
		int start = Math.max(typed.lastIndexOf(' '), typed.lastIndexOf('|')) + 1;
		SuggestionsBuilder word = builder.createOffset(builder.getStart() + start);
		SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), word);
		return CommandTools.suggest(call -> {
			Stream<String> omen = call.omen().items.entries().map(ItemEntry::ref);
			return typed.contains(MAKES) ? Stream.concat(Stream.of(HAND), omen) : omen;
		}).getSuggestions(context, word);
	}

	// Showing them

	private static void list(CommandCall call) {
		if (call.omen().ownRecipes.all().isEmpty()) {
			call.reply(Text.tr("own_recipe.none", "There are no custom recipes yet. Make one with %s.", Text.value("/omen recipe create <kind> <name> <what goes in> = <what it makes>")));
			return;
		}

		call.reply(Text.title(AdminTool.RECIPES.displayName()));

		for (OwnRecipe recipe : call.omen().ownRecipes.all()) {
			MutableComponent line = Component.literal("- ")
				.append(Text.clickable(Text.value(recipe.name()), "/omen recipe info " + recipe.id(), Text.tr("click.type", "Click to type this command")))
				.append(Text.muted(Text.plain(" (" + recipe.id() + ") ")))
				.append(recipe.plan().kind().displayName())
				.append(Text.muted(Component.literal(", ").append(made(recipe))));

			if (!call.omen().ownRecipes.isOn(recipe)) {
				line.append(Text.bad(Component.literal(", ").append(Text.tr("own_recipe.off", "off"))));
			}

			call.reply(line);
		}
	}

	private static Component made(OwnRecipe recipe) {
		return recipe.plan().limit() == 0
			? Text.tr("own_recipe.made", "made %s times", recipe.made())
			: Text.tr("own_recipe.made_of", "made %s of %s times", recipe.made(), recipe.plan().limit());
	}

	private static void info(CommandCall call, OwnRecipe recipe) {
		OwnRecipe.Plan plan = recipe.plan();
		call.reply(Text.title(Text.plain(recipe.name())));
		call.reply(CommandTools.line(Text.tr("own_recipe.kind", "Made in"), plan.kind().displayName()));

		if (plan.kind() == RecipeKind.SHAPED) {
			for (int y = 0; y < RecipeKind.GRID_WIDTH; y++) {
				MutableComponent row = Component.literal("  ");

				for (int x = 0; x < RecipeKind.GRID_WIDTH; x++) {
					row.append(x == 0 ? "" : ", ").append(name(call, plan.parts().get(x + y * RecipeKind.GRID_WIDTH)));
				}

				call.reply(row);
			}
		} else {
			call.reply(CommandTools.line(Text.tr("own_recipe.parts", "From"), CommandTools.join(plan.parts().stream().filter(part -> part != null).map(part -> name(call, part)).toList())));
		}

		ItemStack result = plan.result().make(call.omen());
		call.reply(CommandTools.line(Text.tr("own_recipe.result", "Makes"), result.isEmpty() ? Text.tr("none", "none") : Component.literal(result.getCount() + " x ").append(result.getDisplayName())));

		if (plan.kind().isCooking()) {
			call.reply(CommandTools.line(Text.tr("own_recipe.cooking", "Time and XP"), Text.value(DurationType.text(plan.time() * TimeUnit.SECONDS.toMillis(1) / TICKS_PER_SECOND) + ", " + plan.experience())));
		}

		call.reply(made(recipe));
		Component problem = call.omen().ownRecipes.problem(recipe);

		if (problem != null) {
			call.reply(Text.bad(problem));
		}
	}

	private static Component name(CommandCall call, @Nullable Part part) {
		if (part == null) {
			return Text.muted(Text.plain(NOTHING));
		}

		if (part.omen() != null) {
			ItemEntry entry = call.omen().items.find(part.omen().kind(), part.omen().key());
			return entry == null ? Text.bad(Text.tr("own_recipe.deleted_item", "deleted item")) : Text.value(entry.name());
		}

		MutableComponent all = Component.empty();
		part.items().forEach(item -> all.append(all.getSiblings().isEmpty() ? "" : "|").append(new ItemStack(item).getHoverName()));
		return all;
	}
}
