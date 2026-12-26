package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.weapon.Formation;
import com.forsakenblank.omen.weapon.StrikeShape;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** SWP-11: pick how the TNT of a nuke comes down, from pictures. Everything else about the weapon is one click further. */
final class FormationPage extends ViewPage<View.Items> {
	private static final int GAP = 6;
	private static final int MOST_SIZE = 150;

	private final ItemShelf shelf;
	private final String id;
	private final Label note = this.add(new Label(Text.tr("ui.formation.note", "The formation in which its TNT comes down. Pick one.")).colour(Theme.textMuted()));
	private final List<FormationTile> tiles = new ArrayList<>();
	private final UiButton settings;
	private final UiButton take = this.add(new UiButton(Text.tr("ui.formation.take", "Take one"), () -> this.take(false))
		.hint(Text.tr("ui.formation.take.hint", "Gives you one, with the uses that are set for it")));
	private final UiButton takeOnce = this.add(new UiButton(Text.tr("ui.formation.take_once", "Take one for one use"), () -> this.take(true))
		.hint(Text.tr("ui.weapon.once.hint", "It has 1 durability and breaks when it is used, whatever is set for this weapon")));
	private @Nullable SavedItem weapon;

	FormationPage(ItemShelf shelf, String id) {
		super(shelf.tool.displayName(), shelf.tool.icon(), View.Items.class);
		this.shelf = shelf;
		this.id = id;
		this.settings = this.add(new UiButton(Text.tr("ui.formation.settings", "Other settings"), () -> Actions.open(new ItemPage(shelf, id))).look(UiButton.Look.PRIMARY)
			.hint(Text.tr("ui.formation.settings.hint", "How high it starts, how wide it is, its fuse, how strong it is, and the rest")));

		for (Formation formation : Formation.values()) {
			this.tiles.add(this.add(new FormationTile(formation, () -> this.weapon != null && this.weapon.get(ItemKinds.ORBITAL.formation) == formation,
				() -> this.shelf.run("set " + this.id + " " + ItemKinds.ORBITAL.formation.key() + " " + formation.id()))));
		}
	}

	private static SavedItem read(View.ItemInfo item) {
		return SavedItem.shown(ItemKinds.ORBITAL, item.id(), item.name(), item.values());
	}

	/** If this item is a nuke. Nothing else has a formation. */
	static boolean isFor(View.ItemInfo item) {
		return item.kind().equals(ItemKinds.ORBITAL.id()) && read(item).get(ItemKinds.ORBITAL.shape) == StrikeShape.NUKE;
	}

	private void take(boolean once) {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.player != null) {
			this.shelf.run("give " + this.id + " " + minecraft.player.getGameProfile().name() + " 1" + (once ? " once" : ""));
		}
	}

	@Override
	public Component name() {
		return this.weapon == null ? super.name() : Text.plain(this.weapon.name());
	}

	@Override
	public boolean visible() {
		return this.shelf.visible();
	}

	@Override
	protected void watch() {
		this.shelf.watch();
	}

	@Override
	protected void show(View.Items view) {
		this.weapon = view.items().stream().filter(item -> item.id().equals(this.id) && isFor(item)).findFirst().map(FormationPage::read).orElse(null);
		SavedItem weapon = this.weapon;
		this.tiles.forEach(tile -> tile.visible = weapon != null);
		this.take.active = weapon != null;
		this.takeOnce.active = weapon != null;
		this.settings.active = view.items().stream().anyMatch(item -> item.id().equals(this.id));
		this.note.setMessage(weapon != null
			? Text.tr("ui.formation.note", "The formation in which its TNT comes down. Pick one.")
			: Text.tr("ui.formation.none", "This is not a nuke anymore. Only a nuke has a formation."));

		if (weapon != null) {
			this.tiles.forEach(tile -> tile.show(weapon.get(ItemKinds.ORBITAL.amount), weapon.get(ItemKinds.ORBITAL.rings), weapon.get(ItemKinds.ORBITAL.size)));
		}
	}

	@Override
	protected void arrangeBody(Area area) {
		int noteHeight = this.note.heightFor(area.width());
		put(this.note, area.x(), area.y(), area.width(), noteHeight);
		int buttonsY = area.bottom() - UiButton.HEIGHT;
		int x = area.x();

		for (UiButton button : List.of(this.settings, this.take, this.takeOnce)) {
			put(button, x, buttonsY, button.preferredWidth(), UiButton.HEIGHT);
			x += button.preferredWidth() + GAP;
		}

		Area body = area.cutTop(noteHeight + GAP).cutBottom(UiButton.HEIGHT + GAP);
		// Next to each other, or two and two, whatever gives larger pictures.
		int inRow = size(body, this.tiles.size()) >= size(body, 2) ? this.tiles.size() : 2;
		int size = size(body, inRow);

		for (int i = 0; i < this.tiles.size(); i++) {
			put(this.tiles.get(i), body.x() + i % inRow * (size + GAP), body.y() + i / inRow * (size + FormationTile.NAME_HEIGHT + GAP), size, size + FormationTile.NAME_HEIGHT);
		}
	}

	/** How large a picture can be with this many in a row. */
	private static int size(Area body, int inRow) {
		int rows = (Formation.values().length + inRow - 1) / inRow;
		int wide = (body.width() - (inRow - 1) * GAP) / inRow;
		int high = (body.height() - (rows - 1) * GAP) / rows - FormationTile.NAME_HEIGHT;
		return Math.clamp(Math.min(wide, high), 1, MOST_SIZE);
	}
}
