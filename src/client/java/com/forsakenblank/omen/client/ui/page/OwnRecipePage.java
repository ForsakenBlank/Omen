package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.ItemPopup;
import com.forsakenblank.omen.client.ui.setting.ListPopup;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.FieldRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.NumberField;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemSettings;
import com.forsakenblank.omen.items.ItemTag;
import com.forsakenblank.omen.items.recipe.OwnRecipes;
import com.forsakenblank.omen.items.recipe.Part;
import com.forsakenblank.omen.items.recipe.RecipeKind;
import com.forsakenblank.omen.net.RunPayload;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.EnchantmentLevelType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** The editor for one custom recipe. Everything is only on this page until Save, because half a recipe means nothing. */
final class OwnRecipePage extends ViewPage<View.OwnRecipes> {
	private static final int MILLISECONDS_PER_TICK = 50;
	/** How long each of several items is shown in a place. */
	private static final int SHOW_TIME = 1000;
	private static final int MAX_NUMBER_LENGTH = 12;
	private static final DurationType TIME = new DurationType(MILLISECONDS_PER_TICK, (long) OwnRecipes.LONGEST_TIME * MILLISECONDS_PER_TICK);
	private static final DecimalType EXPERIENCE = new DecimalType(0, OwnRecipes.MOST_EXPERIENCE);
	private static final WholeType LIMIT = new WholeType(0, OwnRecipes.MOST_MADE);

	private final RowList rows = this.add(new RowList(Text.tr("ui.own_recipe.gone", "This recipe was deleted.")));
	private final UiButton hand = new UiButton(Text.tr("ui.own_recipe.hand", "Make what I hold"), this::takeHand)
		.hint(Text.tr("ui.own_recipe.hand.hint", "The recipe makes the item in your hand, with its name, lore, enchantments and everything else"));
	private final UiButton save = new UiButton(Text.tr("ui.save", "Save"), this::save).look(UiButton.Look.PRIMARY);
	private final Label state = new Label(Component.empty()).colour(Theme.textMuted());
	/** Null while the recipe is new. */
	private @Nullable String id;
	private @Nullable RecipeDraft draft;
	/** What the server had the last time, to notice that something was saved. */
	private String known = "";
	private boolean edited;
	private boolean saving;
	/** The draft that the rows are for. They stay when only something else changed, so that nobody is interrupted while typing. */
	private @Nullable RecipeDraft shown;

	OwnRecipePage(RecipeKind kind) {
		super(Text.tr("ui.own_recipe.new_title", "New recipe"), AdminTool.RECIPES.icon(), View.OwnRecipes.class);
		this.draft = new RecipeDraft(kind);
	}

	OwnRecipePage(String id) {
		super(AdminTool.RECIPES.displayName(), AdminTool.RECIPES.icon(), View.OwnRecipes.class);
		this.id = id;
	}

	@Override
	public Component name() {
		return this.id == null || this.draft == null ? super.name() : Text.plain(this.draft.name);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.RECIPES.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.hand, this.save);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.OWN_RECIPES, "", 1);
	}

	private static @Nullable ClientPacketListener connection() {
		return Minecraft.getInstance().getConnection();
	}

	// What comes from the server

	@Override
	protected void show(View.OwnRecipes view) {
		if (this.id == null && this.saving) {
			String made = this.newId();
			this.id = view.recipes().stream().map(View.OwnRecipeInfo::id).filter(found -> found.equals(made)).findFirst().orElse(null);
		}

		if (this.id != null) {
			View.OwnRecipeInfo recipe = view.recipes().stream().filter(found -> found.id().equals(this.id)).findFirst().orElse(null);

			if (recipe == null) {
				this.draft = null;
				this.known = "";
			} else {
				String now = signature(recipe);

				// Someone else can change it too. What is being edited here is kept then.
				if (this.draft == null || !this.edited || this.saving && !now.equals(this.known)) {
					this.draft = new RecipeDraft(recipe);
					this.edited = false;
					this.saving = false;
				}

				this.known = now;
			}
		}

		if (this.draft == null || this.draft != this.shown) {
			this.rebuild();
		} else {
			this.showState();
		}
	}

	private String newId() {
		try {
			return this.draft == null ? "" : Names.id(this.draft.name);
		} catch (RefusedException e) {
			return "";
		}
	}

	private static String signature(View.OwnRecipeInfo recipe) {
		ClientPacketListener connection = connection();

		try {
			return connection == null ? "" : new RecipeDraft(recipe).write(connection);
		} catch (RefusedException e) {
			return "";
		}
	}

	private void edit(Consumer<RecipeDraft> change) {
		if (this.draft != null) {
			change.accept(this.draft);
			this.edited = true;
			this.showState();
			// The line about it can need more room now.
			this.arrange();
		}
	}

	/** For changes after which other rows are needed. */
	private void editAll(Consumer<RecipeDraft> change) {
		this.edit(change);
		this.rebuild();
	}

	private void showState() {
		this.save.active = this.draft != null && this.edited;
		this.hand.active = this.draft != null;
		View.OwnRecipes view = this.view();
		View.OwnRecipeInfo saved = view == null ? null : view.recipes().stream().filter(found -> found.id().equals(this.id)).findFirst().orElse(null);
		MutableComponent text = Component.empty();

		if (saved != null) {
			text.append(OwnRecipesPage.about(saved)).append(". ");
		}

		this.state.setMessage(text.append(this.edited || saved == null
			? Text.tr("ui.own_recipe.unsaved", "Nothing changes until you press Save.")
			: Text.tr("ui.own_recipe.saved", "Everything is saved.")));
	}

	// Saving

	private void save() {
		ClientPacketListener connection = connection();
		View.OwnRecipes view = this.view();

		if (this.draft == null || connection == null || view == null) {
			return;
		}

		try {
			this.draft.name = Names.check(this.draft.name);
			String command = "/omen recipe write " + (this.id == null ? "-" : this.id) + " " + this.draft.write(connection);

			if (command.length() > RunPayload.MAX_LENGTH) {
				throw new RefusedException(Text.tr("ui.own_recipe.too_long", "There is too much about this item to send it. Save a simple recipe first, hold the item, and use %s.",
					Text.value("/omen recipe from-hand " + (this.id == null ? this.newId() : this.id))));
			}

			// With a name that is taken, the server refuses it, and the other one must not be opened instead.
			String made = this.newId();
			this.saving = this.id != null || view.recipes().stream().noneMatch(recipe -> recipe.id().equals(made));
			Console.run(command);
		} catch (RefusedException e) {
			Actions.notice(Text.bad(e.reason()));
		}
	}

	private void takeHand() {
		Minecraft minecraft = Minecraft.getInstance();
		ItemStack held = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();

		if (held.isEmpty()) {
			Actions.notice(Text.bad(Text.tr("own_recipe.empty_hand", "Hold the item that the recipe should make.")));
			return;
		}

		ItemTag tag = ItemTag.of(held);
		this.editAll(draft -> {
			if (tag == null) {
				draft.take(held);
			} else {
				draft.take(new Part.OmenRef(tag.kind(), tag.key()));
			}
		});
	}

	// The rows

	private void rebuild() {
		this.showState();
		RecipeDraft draft = this.draft;
		this.shown = draft;

		if (draft == null) {
			this.rows.setRows(List.of());
			return;
		}

		List<AbstractWidget> all = new ArrayList<>();
		all.add(this.state);

		Component nameLabel = Text.tr("ui.name", "Name");
		TextField name = new TextField(nameLabel, Names.MAX_LENGTH);
		name.setQuietly(draft.name);
		name.onEdit(() -> {
			// Moving the cursor also counts as an edit.
			if (!name.getValue().equals(draft.name)) {
				this.edit(changed -> changed.name = name.getValue());
			}
		});
		all.add(new FieldRow(nameLabel, name));
		all.add(new FieldRow(Text.tr("own_recipe.kind", "Made in"), new Dropdown<>(Text.tr("own_recipe.kind", "Made in"), OwnRecipes.KINDS.choices, draft.kind, RecipeKind::displayName,
			kind -> this.editAll(changed -> changed.change(kind)))));
		all.add(new RecipeGrid(draft.kind.places(), this::shownPart, this::shownResult, this::pickPart, this::pickResult));

		if (draft.kind == RecipeKind.SHAPELESS) {
			all.add(new Label(Text.tr("ui.own_recipe.shapeless", "Where the items lie in the grid does not matter.")).colour(Theme.textMuted()));
		}

		if (!draft.result.isEmpty()) {
			this.addResult(all, draft);
		}

		if (draft.kind.isCooking()) {
			Component time = Text.tr("ui.own_recipe.time", "Cooking time");
			Component experience = Text.tr("ui.own_recipe.experience", "XP for each");
			all.add(new Heading(Text.tr("ui.own_recipe.cooking", "Cooking")));
			all.add(new FieldRow(time, new ValueField(time, MAX_NUMBER_LENGTH, () -> DurationType.text((long) draft.time * MILLISECONDS_PER_TICK), typed -> {
				int ticks = (int) (TIME.parse(typed) / MILLISECONDS_PER_TICK);
				this.edit(changed -> changed.time = ticks);
			})));
			all.add(new FieldRow(experience, new ValueField(experience, MAX_NUMBER_LENGTH, () -> EXPERIENCE.format(Double.parseDouble(Float.toString(draft.experience))), typed -> {
				float each = EXPERIENCE.parse(typed).floatValue();
				this.edit(changed -> changed.experience = each);
			})));
		}

		Component limit = Text.tr("ui.own_recipe.limit", "Most times on the server");
		all.add(new Heading(Text.tr("ui.own_recipe.limit_title", "Limit")));
		all.add(new FieldRow(limit, new NumberField(limit, LIMIT, () -> draft.limit, most -> this.edit(changed -> changed.limit = most))));
		all.add(new Label(Text.tr("ui.own_recipe.limit_note", "How often it can be made by everyone together. 0 is no limit.")).colour(Theme.textMuted()));
		this.rows.setRows(all);
	}

	private void addResult(List<AbstractWidget> all, RecipeDraft draft) {
		all.add(new Heading(Text.tr("ui.own_recipe.result", "What it makes")));
		Component count = Text.tr("ui.list.amount", "How many");
		all.add(new FieldRow(count, new NumberField(count, new WholeType(1, draft.result.getMaxStackSize()), draft.result::getCount, many -> this.edit(changed -> changed.result.setCount(many)))));
		Component name = Text.tr("ui.own_recipe.result_name", "Name of the item");
		all.add(new FieldRow(name, new ValueField(name, Names.MAX_LENGTH * 2, draft::resultName, typed -> this.edit(changed -> changed.setResultName(typed)))));
		Component lore = Text.tr("ui.own_recipe.lore", "Lore, with | between lines");
		all.add(new FieldRow(lore, new ValueField(lore, ItemSettings.LORE.longest(), () -> ItemSettings.LORE.format(draft.lore()), typed -> {
			List<String> lines = ItemSettings.LORE.parse(typed);
			this.edit(changed -> changed.setLore(lines));
		})));
		Component enchantments = Text.tr("ui.own_recipe.enchantments", "Enchantments");
		all.add(new FieldRow(enchantments, new UiButton(Text.tr("ui.list.count", "%s entries...", draft.enchantments().size()), () ->
			UiScreen.show(new ListPopup<>(enchantments, EnchantmentLevelType.LIST, draft.enchantments(), levels -> {
				ClientPacketListener connection = connection();

				if (connection != null) {
					this.editAll(changed -> changed.setEnchantments(connection, levels));
				}
			})))));
	}

	// The grid

	private RecipeGrid.@Nullable Shown shownPart(int place) {
		Part part = this.draft == null ? null : this.draft.parts[place];

		if (part == null) {
			return null;
		}

		if (part.omen() != null) {
			return this.shownOmen(part.omen());
		}

		List<Item> items = part.items();
		MutableComponent names = Component.empty();
		items.forEach(item -> names.append(names.getSiblings().isEmpty() ? "" : "\n").append(new ItemStack(item).getHoverName()));
		return new RecipeGrid.Shown(Picture.of(items.get((int) (Util.getMillis() / SHOW_TIME % items.size()))), names, 1);
	}

	private RecipeGrid.@Nullable Shown shownResult() {
		if (this.draft == null || this.draft.makes == null && this.draft.result.isEmpty()) {
			return null;
		}

		if (this.draft.makes != null) {
			return this.shownOmen(this.draft.makes);
		}

		ItemStack result = this.draft.result;
		return new RecipeGrid.Shown((graphics, x, y) -> graphics.renderFakeItem(result, x, y), result.getHoverName(), result.getCount());
	}

	private RecipeGrid.Shown shownOmen(Part.OmenRef ref) {
		View.OwnRecipes view = this.view();
		View.OmenItem item = view == null ? null : view.items().stream().filter(found -> found.ref().equals(ref)).findFirst().orElse(null);
		return item == null
			? new RecipeGrid.Shown(Picture.of(Items.BARRIER), Text.bad(Text.tr("own_recipe.deleted_item", "deleted item")), 1)
			: new RecipeGrid.Shown(Picture.of(item.icon()), Component.empty().append(item.name()).append("\n").append(Text.muted(Text.tr("ui.own_recipe.omen_item", "Omen item"))), 1);
	}

	private List<MenuItem> omenItems(Consumer<Part.OmenRef> onPick) {
		View.OwnRecipes view = this.view();
		return view == null || view.items().isEmpty() ? List.of() : List.of(MenuItem.more(Text.tr("ui.own_recipe.omen_item", "Omen item"),
			view.items().stream().map(item -> MenuItem.of(Text.plain(item.name()), () -> onPick.accept(item.ref()))).toList()));
	}

	private void pickPart(Area under, int place) {
		Part now = this.draft == null ? null : this.draft.parts[place];
		Component title = Text.tr("ui.own_recipe.pick_part", "What goes here?");
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.of(Text.tr("ui.own_recipe.pick_item", "Pick an item..."), () -> UiScreen.show(new ItemPopup(title, item -> this.setPart(place, List.of(item))))));

		if (now != null && now.omen() == null) {
			items.add(MenuItem.of(Text.tr("ui.own_recipe.or_item", "Or another item..."), () -> UiScreen.show(new ItemPopup(title, item -> {
				List<Item> several = new ArrayList<>(now.items());
				several.add(item);
				this.setPart(place, several);
			}))));
		}

		items.addAll(this.omenItems(ref -> this.edit(draft -> draft.parts[place] = Part.of(ref))));

		if (now != null) {
			items.add(MenuItem.of(Text.tr("ui.own_recipe.clear", "Empty"), () -> this.edit(draft -> draft.parts[place] = null)));
		}

		Menu.openUnder(items, under);
	}

	private void setPart(int place, List<Item> items) {
		try {
			Part part = Part.of(items);
			this.edit(draft -> draft.parts[place] = part);
		} catch (RefusedException e) {
			Actions.notice(Text.bad(e.reason()));
		}
	}

	private void pickResult(Area under) {
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.of(Text.tr("ui.own_recipe.pick_item", "Pick an item..."), () -> UiScreen.show(new ItemPopup(Text.tr("ui.own_recipe.pick_result", "What does it make?"),
			item -> this.editAll(draft -> draft.take(item))))));
		items.add(MenuItem.of(this.hand.getMessage(), this::takeHand));
		items.addAll(this.omenItems(ref -> this.editAll(draft -> draft.take(ref))));
		Menu.openUnder(items, under);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
