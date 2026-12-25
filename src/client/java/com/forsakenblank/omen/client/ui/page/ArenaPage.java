package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.FieldRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.arena.ArenaRule;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** One arena: its saved blocks, its rules, and what works in it. */
final class ArenaPage extends ViewPage<View.Arenas> {
	private final String id;
	private final RowList rows = this.add(new RowList(Text.tr("ui.arena.gone", "This arena was deleted.")));
	private final UiButton rename = new UiButton(Text.tr("ui.loadout.rename", "Rename"), this::rename);
	private final UiButton delete = new UiButton(Text.tr("ui.delete", "Delete"), this::delete).look(UiButton.Look.DANGER);
	private View.@Nullable ArenaInfo arena;

	ArenaPage(String id) {
		super(AdminTool.ARENAS.displayName(), AdminTool.ARENAS.icon(), View.Arenas.class);
		this.id = id;
	}

	@Override
	public Component name() {
		return this.arena == null ? super.name() : Text.plain(this.arena.name());
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ARENAS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.rename, this.delete);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ARENAS, "", 1);
	}

	private void rename() {
		if (this.arena != null) {
			UiScreen.show(TextPopup.name(this.rename.getMessage(), this.arena.name(), name -> Console.run("/omen arena rename " + this.id + " " + name)));
		}
	}

	private void delete() {
		if (this.arena != null) {
			Actions.confirm(Text.tr("ui.delete", "Delete"), Text.tr("ui.arena.ask_delete", "Delete the arena %s with its rules and saved blocks? What is there now stays.", this.arena.name()),
				Text.tr("ui.delete", "Delete"), () -> Console.run("/omen arena delete " + this.id));
		}
	}

	@Override
	protected void show(View.Arenas view) {
		this.arena = view.arenas().stream().filter(found -> found.id().equals(this.id)).findFirst().orElse(null);
		View.ArenaInfo arena = this.arena;
		this.rename.active = arena != null;
		this.delete.active = arena != null;

		if (arena == null) {
			this.rows.setRows(List.of());
			return;
		}

		List<AbstractWidget> all = new ArrayList<>();
		boolean idle = view.working().isEmpty();
		UiButton move = new UiButton(Text.tr("ui.arena.move", "Use selection"), () -> Actions.confirm(Text.tr("ui.arena.move", "Use selection"),
			Text.tr("ui.arena.ask_move", "Move this arena to the area you selected? Its saved blocks are of the old place, so they are deleted."),
			Text.tr("ui.arena.move", "Use selection"), () -> Console.run("/omen arena area " + this.id)));
		move.active = idle && !view.first().isEmpty() && !view.second().isEmpty();
		all.add(new EntryRow(Items.COMPASS, Text.tr("arena.info_area", "Area"), Text.plain(arena.area())).button(move));

		UiButton save = new UiButton(Text.tr("ui.arena.save", "Save"), () -> {
			if (arena.savedAt() == 0) {
				Console.run("/omen arena save " + this.id);
			} else {
				Actions.confirm(Text.tr("ui.arena.save", "Save"), Text.tr("ui.arena.ask_save", "Save how it looks now? What was saved before is replaced."),
					Text.tr("ui.arena.save", "Save"), () -> Console.run("/omen arena save " + this.id));
			}
		}).look(UiButton.Look.PRIMARY);
		save.active = idle;
		UiButton reset = new UiButton(Text.tr("ui.arena.reset", "Reset"), () -> ArenasPage.askReset(arena));
		reset.active = idle && arena.savedAt() > 0;
		boolean working = arena.id().equals(view.working());
		all.add(new EntryRow(Items.CLOCK, Text.tr("ui.arena.blocks", "Blocks and chests"), working ? ArenasPage.working(view)
			: arena.savedAt() == 0 ? Text.tr("ui.arena.never", "Not saved yet, so it cannot be reset") : Text.tr("ui.arena.saved", "Saved %s", Times.date(arena.savedAt())))
			.on(() -> working)
			.button(save)
			.button(reset));
		all.add(new EntryRow(Items.LEAD, Text.tr("ui.arena.box", "Line box"), Text.tr("ui.arena.box.description", "Everyone sees lines around it. Players without Omen see particles."))
			.on(arena::box)
			.button(new Toggle(Text.tr("ui.arena.box", "Line box"), arena::box, on -> Console.run("/omen arena box " + this.id + (on ? " on" : " off"))), Toggle.WIDTH));
		all.add(new FieldRow(Text.tr("ui.event.colour", "Colour"), EventFields.colours(() -> EventFields.colour(arena.colour()), colour -> Console.run("/omen arena colour " + this.id + " " + colour.id()))));

		all.add(new Heading(Text.tr("ui.arena.rules", "What is allowed")));

		for (ArenaRule rule : ArenaRule.values()) {
			boolean allowed = arena.allowed().contains(rule.id());
			all.add(new EntryRow(icon(rule), rule.displayName(), Text.tr("ui.arena.rule." + rule.id(), rule.about()))
				.on(() -> allowed)
				.button(new Toggle(rule.displayName(), () -> allowed, on -> Console.run("/omen arena rule " + this.id + " " + rule.id() + (on ? " on" : " off"))), Toggle.WIDTH));
		}

		all.add(new Label(Text.tr("ui.arena.works", "Switch off what does not work in this arena. An ability that is on ends when its player goes in.")).colour(Theme.textMuted()));
		this.addFeatures(all, arena, Text.tr("ui.tab.abilities", "Abilities"), feature -> feature instanceof Ability);
		this.addFeatures(all, arena, Text.tr("ui.tab.traits", "Traits"), feature -> feature instanceof Trait);
		this.addFeatures(all, arena, Text.tr("ui.arena.tools", "Tools"), feature -> feature instanceof Tool);
		this.rows.setRows(all);
	}

	private static Item icon(ArenaRule rule) {
		return switch (rule) {
			case BUILDING -> Items.BRICKS;
			case PVP -> Items.IRON_SWORD;
			case ENTERING -> Items.OAK_DOOR;
			case LEAVING -> Items.IRON_DOOR;
		};
	}

	private void addFeatures(List<AbstractWidget> all, View.ArenaInfo arena, Component title, Predicate<Feature> which) {
		all.add(new Heading(title));

		for (Feature feature : FeatureRegistry.all()) {
			if (which.test(feature)) {
				boolean works = !arena.blocked().contains(feature.id());
				all.add(new EntryRow(feature.icon(), feature.name(), feature.description())
					.on(() -> works)
					.button(new Toggle(feature.name(), () -> works, on -> Console.run("/omen arena " + (on ? "unblock " : "block ") + this.id + " " + feature.id())), Toggle.WIDTH));
			}
		}
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
