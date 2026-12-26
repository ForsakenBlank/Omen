package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.setting.SettingRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.FeatureOptions;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.items.SavedKind;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import org.jspecify.annotations.Nullable;

/** One saved Omen item. Made completely from the settings of its kind. */
final class ItemPage extends ViewPage<View.Items> {
	private final ItemShelf shelf;
	private final String id;
	private final RowList rows = this.add(new RowList(Text.tr("ui.items.gone", "This item was deleted.")));
	private final List<SettingRow<?>> settingRows = new ArrayList<>();
	private final UiButton give = new UiButton(Text.tr("ui.items.give", "Give..."), this::give).look(UiButton.Look.PRIMARY);
	private final UiButton copy = new UiButton(Text.tr("ui.items.copy", "Copy"), this::copy).hint(Text.tr("ui.items.copy.hint", "Make another item with the same settings"));
	private final UiButton rename = new UiButton(Text.tr("ui.loadout.rename", "Rename"), this::rename);
	private View.@Nullable ItemInfo item;
	/** The ability that the rows are for, because each one has other options. */
	private @Nullable Feature ability;
	/** The settings that do something with the values of now. */
	private List<Setting<?>> shown = List.of();

	ItemPage(ItemShelf shelf, String id) {
		super(shelf.tool.displayName(), shelf.tool.icon(), View.Items.class);
		this.shelf = shelf;
		this.id = id;
	}

	@Override
	public Component name() {
		return this.item == null ? super.name() : Text.plain(this.item.name());
	}

	@Override
	public boolean visible() {
		return this.shelf.visible();
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.rename, this.copy, this.give);
	}

	@Override
	protected void watch() {
		this.shelf.watch();
	}

	private void give() {
		if (this.view() != null && this.item != null) {
			ItemsPage.askGive(this.shelf, this.view(), this.item);
		}
	}

	private void copy() {
		if (this.item != null) {
			UiScreen.show(TextPopup.name(this.copy.getMessage(), this.item.name(), name -> this.shelf.run("copy " + this.id + " " + name)));
		}
	}

	private void rename() {
		if (this.item != null) {
			UiScreen.show(TextPopup.name(this.rename.getMessage(), this.item.name(), name -> this.shelf.run("rename " + this.id + " " + name)));
		}
	}

	@Override
	public void opened() {
		this.settingRows.clear();
		super.opened();
	}

	@Override
	protected void show(View.Items view) {
		this.item = view.items().stream().filter(found -> found.id().equals(this.id)).findFirst().orElse(null);
		View.ItemInfo item = this.item;
		SavedKind kind = item != null && ItemKinds.get(item.kind()) instanceof SavedKind saved ? saved : null;
		this.give.active = kind != null;
		this.copy.active = kind != null;
		this.rename.active = kind != null;

		if (item == null || kind == null) {
			this.settingRows.clear();
			this.rows.setRows(List.of());
			return;
		}

		Feature ability = kind == ItemKinds.ABILITY ? FeatureRegistry.get(item.values().getOrDefault(ItemKinds.ABILITY.ability.key(), "")) : null;

		SavedItem values = SavedItem.shown(kind, item.id(), item.name(), item.values());
		List<Setting<?>> shown = kind.page().settings().stream().filter(setting -> kind.matters(values, setting)).toList();

		// Otherwise the rows stay, so that nobody is interrupted while typing.
		if (this.settingRows.isEmpty() || ability != this.ability || !shown.equals(this.shown)) {
			this.ability = ability;
			this.shown = shown;
			this.rebuild(kind);
		}

		for (SettingRow<?> row : this.settingRows) {
			String key = row.setting().key();
			row.update(item.values().get(key), item.changed().contains(key), true);
		}
	}

	private void rebuild(SavedKind kind) {
		List<AbstractWidget> all = new ArrayList<>();
		this.settingRows.clear();
		all.add(new Label(Text.tr("ui.items.note", "Changes also count for items that already exist, as soon as someone has them or looks at them.")).colour(Theme.textMuted()));

		for (SettingGroup group : kind.page().groups()) {
			// Such as for an item that has nothing to set about what it does.
			if (group.settings().stream().noneMatch(this.shown::contains)) {
				continue;
			}

			all.add(new Heading(group.name()));

			for (Setting<?> setting : group.settings()) {
				if (!this.shown.contains(setting)) {
					continue;
				}

				if (setting == ItemKinds.ABILITY.level && this.ability != null && this.ability.levels() == 1) {
					continue;
				}

				if (setting == ItemKinds.ABILITY.options) {
					if (this.ability == null || this.ability.options().isEmpty()) {
						continue;
					}

					all.add(this.row(setting));
					all.add(new Label(this.describeOptions(this.ability)).colour(Theme.textMuted()));
					continue;
				}

				all.add(this.row(setting));
			}
		}

		this.rows.setRows(all);
	}

	private Component describeOptions(Feature feature) {
		MutableComponent names = Component.empty();

		for (FeatureOption<?> option : feature.options()) {
			names.append(names.getSiblings().isEmpty() ? "" : ", ").append(option.displayName());
		}

		return Text.tr("ui.items.options", "Options of %s: %s", feature.name(), names);
	}

	private <T> SettingRow<T> row(Setting<T> setting) {
		String what = this.id + " " + setting.key();
		SettingRow<T> row = new SettingRow<>(setting,
			// There is no command for setting something to nothing.
			value -> this.shelf.run(value.isBlank() ? "reset " + what : "set " + what + " " + value),
			() -> this.shelf.run("reset " + what),
			setting == ItemKinds.ABILITY.options && this.ability != null ? (text, cursor) -> FeatureOptions.suggest(this.ability, new SuggestionsBuilder(text.substring(0, cursor), 0)) : null);
		this.settingRows.add(row);
		return row;
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
