package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.RoleDraw;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** The roles that can be drawn. Who got what stays hidden until the host wants to see it, because others may look at the screen. */
public final class RoleDrawPage extends ViewPage<View.Draw> {
	private static final String REST = "rest";
	private static final View.LoadoutTag NO_LOADOUT = new View.LoadoutTag("none", "");

	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton start = new UiButton(Text.tr("ui.draw.start", "Draw..."), this::askStart).look(UiButton.Look.PRIMARY);
	private boolean revealed;

	public RoleDrawPage() {
		super(AdminTool.ROLE_DRAW.displayName(), AdminTool.ROLE_DRAW.icon(), View.Draw.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.ROLE_DRAW.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.start);
	}

	@Override
	public void opened() {
		this.revealed = false;
		super.opened();
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.ROLE_DRAW, "", 1);
	}

	private void askStart() {
		View.Draw view = this.view();

		if (view == null) {
			return;
		}

		FormPopup popup = new FormPopup(AdminTool.ROLE_DRAW.displayName(), Text.tr("ui.draw.go", "Draw"));
		EventFields.Who who = new EventFields.Who(view.groups());
		popup.row(EventFields.Who.label(), who.field());
		popup.note(view.drawn().isEmpty()
			? Text.tr("ui.draw.note", "Everyone gets a private title at the same moment.")
			: Text.tr("ui.draw.note_again", "The roles of the last draw end, and everyone gets a new title."));
		popup.onSave(() -> {
			this.revealed = false;
			Console.run("/omen draw start " + who.id());
		});
		UiScreen.show(popup);
	}

	@Override
	protected void show(View.Draw view) {
		this.start.active = !view.roles().isEmpty();
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Heading(Text.tr("draw.title", "Roles in the draw"), new UiButton(Text.tr("ui.team.add", "Add..."), RoleDrawPage::askAdd)));

		if (view.roles().isEmpty()) {
			all.add(new Label(Text.tr("ui.draw.none", "Add roles such as hunter or traitor first. These only have a name, and nothing to do with what people may do in Omen.")).colour(Theme.textMuted()));
		}

		for (View.DrawRoleInfo role : view.roles()) {
			LifeColour colour = EventFields.colour(role.colour());
			MutableComponent about = role.count() == 0 ? Text.tr("ui.draw.rest", "Everyone else") : Text.tr("ui.draw.count", "%s players", role.count());

			if (!role.task().isEmpty()) {
				about.append(": " + role.task());
			}

			if (!role.loadout().isEmpty()) {
				about.append(" ").append(Text.tr("draw.with_loadout", "(with the loadout %s)", role.loadout()));
			}

			all.add(new EntryRow(Items.FILLED_MAP, Component.literal(role.name()).withStyle(colour.formatting()), about)
				.button(new UiButton(Text.tr("ui.change", "Change..."), () -> askChange(role, view.loadouts())))
				.button(new UiButton(Text.tr("ui.remove", "Remove"), () -> Console.run("/omen draw remove " + role.id()))));
		}

		if (!view.drawn().isEmpty()) {
			all.add(new Heading(Text.tr("draw.who", "Who got what"), new UiButton(Text.tr("ui.draw.end", "End the roles"), () -> Console.run("/omen draw clear")).look(UiButton.Look.DANGER)));

			if (this.revealed) {
				view.drawn().forEach(one -> all.add(new EntryRow(Picture.ofPlayer(one.id()), Text.plain(one.player()), one.role())));
			} else {
				all.add(new EntryRow(Items.ENDER_EYE, Text.tr("ui.draw.hidden", "%s players have a role", view.drawn().size()), Text.tr("ui.draw.hidden.description", "Make sure that nobody else looks at your screen."))
					.button(new UiButton(Text.tr("ui.draw.reveal", "Show"), () -> {
						this.revealed = true;
						this.show(view);
					})));
			}
		}

		this.rows.setRows(all);
	}

	private static void askAdd() {
		FormPopup popup = new FormPopup(Text.tr("ui.draw.new", "New role"), Text.tr("ui.save", "Save"));
		TextField name = popup.text(Text.tr("ui.name", "Name"), Names.MAX_LENGTH, "");
		TextField count = popup.text(Text.tr("ui.draw.how_many", "How many players"), 4, "1");
		popup.note(Text.tr("ui.draw.how_many.note", "Leave the number empty to give it to everyone who gets nothing else."));
		popup.onSave(() -> Console.run("/omen draw add " + count(count.getValue()) + " " + Names.check(name.getValue())));
		UiScreen.show(popup);
	}

	private static String count(String typed) throws RefusedException {
		String clean = typed.trim();

		if (clean.isEmpty() || clean.equals("0") || clean.equalsIgnoreCase(REST)) {
			return REST;
		}

		if (!clean.matches("\\d{1,4}")) {
			throw new RefusedException(Text.tr("ui.player.set_lives.wrong", "That is not a number."));
		}

		return clean;
	}

	/** Only sends what is different. */
	private static void askChange(View.DrawRoleInfo role, List<View.LoadoutTag> loadouts) {
		FormPopup popup = new FormPopup(Text.plain(role.name()), Text.tr("ui.save", "Save"));
		LifeColour[] colour = {EventFields.colour(role.colour())};
		List<View.LoadoutTag> choices = new ArrayList<>(List.of(NO_LOADOUT));
		choices.addAll(loadouts);
		View.LoadoutTag[] loadout = {loadouts.stream().filter(tag -> tag.id().equals(role.loadout())).findFirst().orElse(NO_LOADOUT)};
		View.LoadoutTag before = loadout[0];
		TextField task = popup.text(Text.tr("ui.draw.task", "Text under the title"), RoleDraw.MOST_LETTERS, role.task());
		TextField count = popup.text(Text.tr("ui.draw.how_many", "How many players"), 4, role.count() == 0 ? "" : String.valueOf(role.count()));
		popup.row(Text.tr("ui.event.colour", "Colour"), EventFields.colours(() -> colour[0], picked -> colour[0] = picked));
		popup.row(Text.tr("ui.draw.loadout", "Loadout"), new Dropdown<>(Text.tr("ui.draw.loadout", "Loadout"), choices, loadout[0],
			tag -> tag == NO_LOADOUT ? Text.tr("ui.draw.no_loadout", "None") : Text.plain(tag.name()), picked -> loadout[0] = picked));
		popup.note(Text.tr("ui.draw.how_many.note", "Leave the number empty to give it to everyone who gets nothing else."));
		popup.onSave(() -> {
			String newCount = count(count.getValue());
			String oldCount = role.count() == 0 ? REST : String.valueOf(role.count());

			if (!newCount.equals(oldCount)) {
				Console.run("/omen draw count " + role.id() + " " + newCount);
			}

			if (!task.getValue().trim().equals(role.task())) {
				Console.run(("/omen draw text " + role.id() + " " + task.getValue()).trim());
			}

			if (!colour[0].id().equals(role.colour())) {
				Console.run("/omen draw colour " + role.id() + " " + colour[0].id());
			}

			if (loadout[0] != before) {
				Console.run("/omen draw loadout " + role.id() + " " + loadout[0].id());
			}
		});
		UiScreen.show(popup);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
