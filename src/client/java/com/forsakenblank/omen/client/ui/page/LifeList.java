package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.ListView;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.permission.AdminTool;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Entries of the life log, newest first. */
final class LifeList extends ListView<View.LifeLine> {
	private static final int HEIGHT = 23;

	LifeList() {
		super(HEIGHT, View.LifeLine::text, line -> UiScreen.show(new Details(line)));
	}

	@Override
	protected void drawEntry(GuiGraphics graphics, View.LifeLine line, Area area, boolean pointed) {
		drawRow(graphics, area, pointed);
		graphics.fill(area.x(), area.bottom() - 1, area.right(), area.bottom(), Theme.line());
		int width = area.width() - 6;
		Draw.text(graphics, line.text(), area.x() + 3, area.y() + 2, width, line.undone() ? Theme.textMuted() : Theme.text());
		Component under = Component.empty().append(Text.plain(Times.date(line.time()) + "  " + line.id()));

		if (line.undone()) {
			under = Component.empty().append(under).append(Text.tr("lives.was_undone", " (undone)"));
		}

		Draw.text(graphics, under, area.x() + 3, area.y() + 12, width, Theme.textMuted());
	}

	private static final class Details extends Popup {
		private static final int WIDTH = 300;

		private final Form form = this.add(new Form());

		private Details(View.LifeLine line) {
			super(Text.tr("ui.lives.entry", "Life log entry"), WIDTH);
			this.form.wide(new Label(line.text()));
			this.form.wide(new Label(Text.plain(Times.date(line.time()) + "  " + line.id())).colour(Theme.textMuted()));
			this.button(new UiButton(Text.tr("ui.done", "Done"), this::close));

			if (line.hidden() && ClientState.has(AdminTool.REVEAL.node())) {
				this.button(new UiButton(AdminTool.REVEAL.displayName(), () -> {
					this.close();
					Console.run("/omen lives reveal " + line.id());
				}));
			}

			if (line.undoable() && ClientState.has(AdminTool.LIVES.node())) {
				this.button(new UiButton(Text.tr("ui.lives.undo", "Undo"), () -> {
					this.close();
					Console.run("/omen lives undo " + line.id());
				}).look(UiButton.Look.PRIMARY));
			}
		}

		@Override
		protected int contentHeight(int width) {
			return this.form.heightFor(width);
		}

		@Override
		protected void arrangeContent(Area area) {
			Group.put(this.form, area);
		}
	}
}
