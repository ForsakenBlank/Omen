package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TickBox;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Levels;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Which abilities and traits, at which levels, are in one loadout. */
public final class LoadoutPage extends ViewPage<View.Loadouts> {
	private final String id;
	private final RowList rows = this.add(new RowList(Text.tr("ui.loadout.gone", "This loadout was deleted.")));
	private final UiButton rename = new UiButton(Text.tr("ui.loadout.rename", "Rename"), this::rename);
	private View.@Nullable LoadoutInfo loadout;

	public LoadoutPage(String id) {
		super(AdminTool.LOADOUTS.displayName(), Items.ARMOR_STAND, View.Loadouts.class);
		this.id = id;
	}

	@Override
	public Component name() {
		return this.loadout == null ? super.name() : Text.plain(this.loadout.name());
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.LOADOUTS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.rename);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.LOADOUTS, "", 1);
	}

	private void rename() {
		if (this.loadout != null) {
			UiScreen.show(TextPopup.name(this.rename.getMessage(), this.loadout.name(), name -> Console.run("/omen loadout rename " + this.id + " " + name)));
		}
	}

	@Override
	protected void show(View.Loadouts view) {
		this.loadout = view.loadouts().stream().filter(found -> found.id().equals(this.id)).findFirst().orElse(null);
		this.rename.active = this.loadout != null;

		if (this.loadout == null) {
			this.rows.setRows(List.of());
			return;
		}

		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.loadout.note", "Tick what is in this loadout. Changing it does not change who was given it.")).colour(Theme.textMuted()));
		this.addFeatures(all, Text.tr("ui.tab.abilities", "Abilities"), feature -> feature instanceof Ability);
		this.addFeatures(all, Text.tr("ui.tab.traits", "Traits"), feature -> feature instanceof Trait);
		this.rows.setRows(all);
	}

	private void addFeatures(List<AbstractWidget> all, Component title, Predicate<Feature> which) {
		all.add(new Heading(title));
		FeatureRegistry.all().stream().filter(which).forEach(feature -> all.add(this.row(feature)));
	}

	private int levels(Feature feature) {
		Integer levels = this.loadout == null ? null : this.loadout.levels().get(feature.id());
		return levels == null ? Levels.NONE : levels & Levels.upTo(feature.levels());
	}

	private EntryRow row(Feature feature) {
		EntryRow row = new EntryRow(feature.icon(), feature.name(), feature.description()).on(() -> this.levels(feature) != Levels.NONE);

		if (feature.levels() == 1) {
			row.button(new Toggle(feature.name(), () -> this.levels(feature) != Levels.NONE, on -> this.set(feature, on ? Levels.ALL : Levels.NONE)), Toggle.WIDTH);
			return row;
		}

		for (int level = 1; level <= feature.levels(); level++) {
			int ticked = level;
			TickBox box = new TickBox(Text.plain(String.valueOf(level)), () -> Levels.has(this.levels(feature), ticked), on -> {
				int levels = this.levels(feature);
				this.set(feature, on ? levels | Levels.only(ticked) : levels & ~Levels.only(ticked));
			});
			row.button(box, box.getWidth());
		}

		return row;
	}

	private void set(Feature feature, int levels) {
		if (levels == Levels.NONE) {
			Console.run("/omen loadout unset " + this.id + " " + feature.id());
		} else {
			Console.run("/omen loadout set " + this.id + " " + feature.id() + " " + (levels == Levels.upTo(feature.levels()) ? "all" : Levels.format(levels).replace(" ", "")));
		}
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
