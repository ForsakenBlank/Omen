package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TickBox;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Grant;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.SettingRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Every permission of one role or player: allowed or not, at which levels, and if they can change its settings for themselves. */
public final class AccessPage extends ViewPage<View.OfAccess> {
	private static final int STATE_WIDTH = 62;

	private final UiButton choose = new UiButton(Text.tr("ui.access.choose", "Choose..."), this::openMenu)
		.hint(Text.tr("ui.access.choose.hint", "Look at another role or player"));
	private final RowList rows = this.add(new RowList(Text.tr("ui.access.nobody", "Choose a role or player at the top right.")));
	/** Empty while nothing is chosen. */
	private String target;

	private AccessPage(String target) {
		super(AdminTool.ACCESS.displayName(), AdminTool.ACCESS.icon(), View.OfAccess.class);
		this.target = target;
	}

	/** Starts with choosing someone. */
	public static AccessPage empty() {
		return new AccessPage("");
	}

	public static AccessPage ofRole(String id) {
		return new AccessPage(WatchPayload.Kind.ROLE + id);
	}

	public static AccessPage ofPlayer(UUID player) {
		return new AccessPage(WatchPayload.Kind.PLAYER_PREFIX + player);
	}

	/** What a permission can be set to. */
	private enum State {
		INHERIT(Text.tr("ui.access.inherit", "Not set")),
		ALLOW(Text.tr("ui.access.allow", "Allow")),
		DENY(Text.tr("ui.access.deny", "Deny"));

		private final Component label;

		State(Component label) {
			this.label = label;
		}
	}

	private boolean isRole() {
		return this.target.startsWith(WatchPayload.Kind.ROLE);
	}

	@Override
	public Component name() {
		return this.view() == null || this.target.isEmpty() ? super.name() : Text.tr("access.title", "Access of %s", this.view().name());
	}

	@Override
	public boolean visible() {
		return ClientState.has((this.isRole() ? AdminTool.ROLES : AdminTool.ACCESS).node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.choose);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ACCESS, this.target, 1);
	}

	@Override
	public void opened() {
		super.opened();
		this.rebuild();
	}

	private void setTarget(String target) {
		this.target = target;
		this.opened();
	}

	private void openMenu() {
		List<MenuItem> items = new ArrayList<>();

		if (ClientState.has(AdminTool.ACCESS.node())) {
			items.add(MenuItem.of(Text.tr("ui.access.player", "A player..."), () ->
				UiScreen.show(new PlayerPopup(Text.tr("ui.access.pick_player", "Whose access?"), player -> this.setTarget(WatchPayload.Kind.PLAYER_PREFIX + player)))));
		}

		if (ClientState.has(AdminTool.ROLES.node()) && this.view() != null) {
			this.view().roles().forEach(role -> {
				String id = WatchPayload.Kind.ROLE + role.id();
				items.add(MenuItem.choice(role.displayName(), id.equals(this.target), () -> this.setTarget(id)));
			});
		}

		Menu.openUnder(items, new Area(this.choose.getX(), this.choose.getY(), this.choose.getWidth(), this.choose.getHeight()));
	}

	private void rebuild() {
		List<AbstractWidget> all = new ArrayList<>();

		if (!this.target.isEmpty()) {
			all.add(new Label(this.isRole()
				? Text.tr("ui.access.note_role", "Not set leaves it to the other roles of a player. Tick the levels they can use. Edit lets them change the settings for themselves.")
				: Text.tr("ui.access.note_player", "Not set leaves it to their roles. Tick the levels they can use. Edit lets them change the settings for themselves."))
				.colour(Theme.textMuted()));
			this.addFeatures(all, Text.tr("ui.tab.abilities", "Abilities"), feature -> feature instanceof Ability);
			this.addFeatures(all, Text.tr("ui.tab.traits", "Traits"), feature -> feature instanceof Trait);
			this.addFeatures(all, Text.tr("ui.access.tools", "Tools"), feature -> feature instanceof Tool);
			all.add(new Heading(Text.tr("ui.access.pages", "Settings pages")));
			SettingRegistry.pages().forEach(page -> all.add(this.row(Nodes.settings(page), PinTarget.OfPage.iconOf(page), page.name(), 0)));
			all.add(new Heading(Text.tr("ui.access.admin", "Admin tools")));

			for (AdminTool tool : AdminTool.values()) {
				all.add(this.row(tool.node(), tool.icon(), tool.displayName(), 0));
			}

			int mostLevels = FeatureRegistry.all().stream().mapToInt(Feature::levels).max().orElse(1);
			all.add(new Heading(Text.tr("ui.access.whole", "Everything at once, also what is added later")));
			Nodes.wildcards().forEach(node -> all.add(this.row(node, Items.NETHER_STAR, Nodes.describe(node), Nodes.isForFeatures(node) ? mostLevels : 0)));
		}

		this.rows.setRows(all);
	}

	private void addFeatures(List<AbstractWidget> all, Component title, Predicate<Feature> which) {
		List<Feature> features = FeatureRegistry.all().stream().filter(which).toList();

		if (!features.isEmpty()) {
			all.add(new Heading(title));
			features.forEach(feature -> {
				EntryRow row = this.row(Nodes.feature(feature.id()), feature.icon(), feature.name(), feature.levels());

				// Cooldowns, charges, costs and other values of this role or player are changed right here.
				if (!feature.page().settings().isEmpty() && ClientState.has(Nodes.settings(feature.page()))) {
					row.button(new UiButton(Text.tr("ui.settings", "Settings"), () -> this.openSettings(feature))
						.hint(this.isRole()
							? Text.tr("ui.access.settings_role", "Cooldown, charges, cost and more for this role")
							: Text.tr("ui.access.settings", "Cooldown, charges, cost and more for this player only")));
				}

				all.add(row);
			});
		}
	}

	private void openSettings(Feature feature) {
		if (this.view() != null) {
			Actions.open(this.isRole()
				? SettingsPage.ofRole(feature.page(), this.target.substring(WatchPayload.Kind.ROLE.length()), this.view().name())
				: SettingsPage.ofPlayer(feature.page(), this.target.substring(WatchPayload.Kind.PLAYER_PREFIX.length()), this.view().name()));
		}
	}

	/** @param levels how many levels there are, or 0 when it is not about features */
	private EntryRow row(String node, Item icon, Component name, int levels) {
		EntryRow row = new EntryRow(icon, name, Nodes.describe(node))
			.on(() -> this.now(node).allow())
			.state(() -> this.describe(node));

		if (levels > 1) {
			for (int level = 1; level <= levels; level++) {
				int ticked = level;
				TickBox box = new TickBox(Text.plain(String.valueOf(level)), () -> Levels.has(this.now(node).levels(), ticked), on -> this.setLevel(node, levels, ticked, on))
					.hint(Text.tr("ui.access.level", "Can use level %s", level));
				row.button(box, box.getWidth());
			}
		}

		if (levels > 0) {
			row.button(new UiButton(Text.tr("ui.edit", "Edit"), () -> {
				Grant now = this.now(node);
				this.allow(node, now.allow() ? now.levels() : Levels.ALL, !now.edit());
			}).selected(() -> this.now(node).edit())
				.hint(Text.tr("ui.access.edit", "On: they can use it and change its settings for themselves. Off: they can only use it.")));
		}

		return row.button(new Dropdown<>(name, List.of(State.values()), State.INHERIT, state -> state.label, state -> this.setState(node, state))
			.follow(() -> this.state(node)), STATE_WIDTH);
	}

	/** What is set on the role or player itself, or null. */
	private @Nullable Grant own(String node) {
		return this.view() == null ? null : this.view().own().get(node);
	}

	private State state(String node) {
		Grant own = this.own(node);
		return own == null ? State.INHERIT : own.allow() ? State.ALLOW : State.DENY;
	}

	/** What counts in the end, wherever it comes from. */
	private Grant now(String node) {
		View.Result result = this.view() == null ? null : this.view().result().get(node);
		return result == null || !result.allowed() ? Grant.DENY : Grant.allow(result.levels(), result.edit());
	}

	private @Nullable Component describe(String node) {
		View.Result result = this.view() == null ? null : this.view().result().get(node);

		if (result == null) {
			return null;
		}

		return result.allowed()
			? Text.tr("ui.access.allowed", "Allowed by: %s", result.source())
			: Text.tr("ui.access.denied", "Not allowed: %s", result.source());
	}

	/** Changing one level makes it a permission of its own, with everything else as it was. */
	private void setLevel(String node, int existing, int level, boolean on) {
		Grant now = this.now(node);
		int levels = now.levels() & Levels.upTo(existing);
		levels = on ? levels | Levels.only(level) : levels & ~Levels.only(level);

		if (levels == Levels.NONE) {
			this.setState(node, State.DENY);
		} else {
			this.allow(node, levels == Levels.upTo(existing) ? Levels.ALL : levels, now.edit());
		}
	}

	private void allow(String node, int levels, boolean edit) {
		this.run("allow " + node + (Nodes.isForFeatures(node) ? " " + Levels.format(levels) + (edit ? " edit" : "") : ""));
	}

	private void setState(String node, State state) {
		if (state != this.state(node)) {
			switch (state) {
				case INHERIT -> this.run("clear " + node);
				case ALLOW -> this.allow(node, Levels.ALL, false);
				case DENY -> this.run("deny " + node);
			}
		}
	}

	private void run(String change) {
		String who = this.target.substring(this.target.indexOf(':') + 1);
		Console.run((this.isRole() ? "/omen role permission " : "/omen access ") + who + " " + change);
	}

	@Override
	protected void show(View.OfAccess view) {
		this.rows.enableRows(!view.fixed());
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
