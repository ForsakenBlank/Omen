package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.recipe.RecipeKind;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.Arrays;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Every custom recipe. The ones of Minecraft are on {@link RecipesPage}, together with these. */
public final class OwnRecipesPage extends ViewPage<View.OwnRecipes> {
	private final RowList rows = this.add(new RowList(Text.tr("ui.own_recipe.none", "There are no custom recipes yet. Everyone can use them, also players without Omen.")));
	private final UiButton create = new UiButton(Text.tr("ui.loadout.new", "New"), this::pickKind).look(UiButton.Look.PRIMARY);

	public OwnRecipesPage() {
		super(AdminTool.RECIPES.displayName(), AdminTool.RECIPES.icon(), View.OwnRecipes.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.RECIPES.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.create);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.OWN_RECIPES, "", 1);
	}

	private void pickKind() {
		List<MenuItem> items = Arrays.stream(RecipeKind.values()).map(kind -> MenuItem.of(kind.displayName(), () -> Actions.open(new OwnRecipePage(kind)))).toList();
		Menu.openUnder(items, new Area(this.create.getX(), this.create.getY(), this.create.getWidth(), this.create.getHeight()));
	}

	@Override
	protected void show(View.OwnRecipes view) {
		this.rows.setRows(view.recipes().stream().map(recipe -> {
			EntryRow row = new EntryRow(picture(view, recipe), Text.plain(recipe.name()), about(recipe))
				.on(recipe::on)
				.button(new Toggle(Text.plain(recipe.name()), recipe::on, on -> Console.run("/omen recipe " + (on ? "on " : "off ") + recipe.id())), Toggle.WIDTH);

			if (recipe.made() > 0) {
				row.button(new UiButton(Text.tr("ui.own_recipe.reset", "Reset count"), () -> Console.run("/omen recipe reset " + recipe.id()))
					.hint(Text.tr("ui.own_recipe.reset.hint", "Start counting at 0 again how often it was made")));
			}

			return row
				.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new OwnRecipePage(recipe.id()))))
				.button(new UiButton(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(Text.tr("ui.delete", "Delete"),
					Text.tr("ui.own_recipe.ask_delete", "Delete the recipe %s? What was made with it stays.", recipe.name()),
					Text.tr("ui.delete", "Delete"), () -> Console.run("/omen recipe delete " + recipe.id()))).look(UiButton.Look.DANGER));
		}).toList());
	}

	private static Picture picture(View.OwnRecipes view, View.OwnRecipeInfo recipe) {
		return recipe.makes().flatMap(ref -> view.items().stream().filter(item -> item.ref().equals(ref)).findFirst())
			.map(item -> Picture.of(item.icon()))
			.orElseGet(() -> Picture.of(recipe.result().isEmpty() ? recipe.kind().station() : recipe.result().getItem()));
	}

	/** Where it is made, and how often it was. */
	static Component about(View.OwnRecipeInfo recipe) {
		MutableComponent text = Component.empty();
		recipe.problem().ifPresent(problem -> text.append(Text.bad(problem)).append(" "));
		return text.append(recipe.kind().displayName()).append(", ").append(recipe.limit() == 0
			? Text.tr("own_recipe.made", "made %s times", recipe.made())
			: Text.tr("own_recipe.made_of", "made %s of %s times", recipe.made(), recipe.limit()));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
