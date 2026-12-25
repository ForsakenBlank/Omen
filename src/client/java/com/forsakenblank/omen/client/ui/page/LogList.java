package com.forsakenblank.omen.client.ui.page;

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

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Lines of a log with an icon, newest first. Click on one to see all of it. */
final class LogList extends ListView<View.LogLine> {
	private static final int HEIGHT = 23;
	private static final int TEXT_X = Draw.ICON_SIZE + 7;

	private final Component emptyText;
	private boolean empty;

	/** @param emptyText shown when there is nothing */
	LogList(Component emptyText) {
		super(HEIGHT, View.LogLine::text, line -> UiScreen.show(new Details(line)));
		this.emptyText = emptyText;
	}

	void show(List<View.LogLine> lines) {
		this.empty = lines.isEmpty();
		this.setEntries(lines);
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.renderWidget(graphics, mouseX, mouseY, delta);

		if (this.empty) {
			Draw.text(graphics, this.emptyText, this.getX() + 3, this.getY() + 4, this.getWidth() - 6, Theme.textMuted());
		}
	}

	private static Component under(View.LogLine line) {
		return Text.plain(Times.date(line.time()) + (line.place().isEmpty() ? "" : "  " + line.place()));
	}

	@Override
	protected void drawEntry(GuiGraphics graphics, View.LogLine line, Area area, boolean pointed) {
		drawRow(graphics, area, pointed);
		graphics.fill(area.x(), area.bottom() - 1, area.right(), area.bottom(), Theme.line());
		Draw.icon(graphics, line.icon(), area.x() + 3, area.y() + 3);
		int width = area.width() - TEXT_X - 3;
		Draw.text(graphics, line.text(), area.x() + TEXT_X, area.y() + 2, width, Theme.text());
		Draw.text(graphics, under(line), area.x() + TEXT_X, area.y() + 12, width, Theme.textMuted());
	}

	private static final class Details extends Popup {
		private static final int WIDTH = 300;

		private final Form form = this.add(new Form());

		private Details(View.LogLine line) {
			super(Text.tr("ui.log.entry", "Log entry"), WIDTH);
			this.form.wide(new Label(line.text()));
			this.form.wide(new Label(under(line)).colour(Theme.textMuted()));
			this.button(new UiButton(Text.tr("ui.done", "Done"), this::close).look(UiButton.Look.PRIMARY));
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
