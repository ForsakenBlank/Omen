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

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Entries of the audit log, newest first. Click on one to see all of it. */
final class AuditList extends ListView<View.AuditLine> {
	private static final int HEIGHT = 23;

	AuditList() {
		super(HEIGHT, line -> Text.plain(line.actor() + " " + line.action() + " " + line.target()), line -> UiScreen.show(new Details(line)));
	}

	@Override
	protected void drawEntry(GuiGraphics graphics, View.AuditLine line, Area area, boolean pointed) {
		drawRow(graphics, area, pointed);
		graphics.fill(area.x(), area.bottom() - 1, area.right(), area.bottom(), Theme.line());
		int width = area.width() - 6;
		Component date = Text.plain(Times.date(line.time()));
		int dateWidth = Draw.font().width(date);
		Component title = Component.empty().append(Text.plain(line.actor()).withColor(Theme.accent())).append(" " + line.action());
		Draw.text(graphics, title, area.x() + 3, area.y() + 2, width - dateWidth - 6, Theme.text());
		Draw.rightText(graphics, date, area.right() - 3, area.y() + 2, dateWidth, Theme.textMuted());
		Draw.text(graphics, change(line), area.x() + 3, area.y() + 12, width, Theme.textMuted());
	}

	private static Component change(View.AuditLine line) {
		if (line.before().isEmpty() && line.after().isEmpty()) {
			return Text.plain(line.target());
		}

		return Text.tr("ui.audit.change", "%s: from %s to %s", line.target(), orNothing(line.before()), orNothing(line.after()));
	}

	private static Component orNothing(String text) {
		return text.isEmpty() ? Text.tr("ui.audit.nothing", "nothing") : Text.plain(text);
	}

	/** Everything about one entry. */
	private static final class Details extends Popup {
		private static final int WIDTH = 320;

		private final Form form = this.add(new Form());

		private Details(View.AuditLine line) {
			super(Text.tr("ui.audit.title", "Audit log entry"), WIDTH);
			this.row(Text.tr("ui.audit.when", "When"), Text.plain(Times.date(line.time())));
			this.row(Text.tr("ui.audit.who", "Who"), Text.plain(line.actor()));
			this.row(Text.tr("ui.audit.what", "What"), Text.plain(line.action()));
			this.row(Text.tr("ui.audit.target", "About"), Text.plain(line.target()));

			if (!line.before().isEmpty() || !line.after().isEmpty()) {
				this.row(Text.tr("ui.audit.before", "Before"), orNothing(line.before()));
				this.row(Text.tr("ui.audit.after", "After"), orNothing(line.after()));
			}

			this.button(new UiButton(Text.tr("ui.done", "Done"), this::close).look(UiButton.Look.PRIMARY));
		}

		private void row(Component name, Component text) {
			this.form.wide(new Label(name).colour(Theme.textMuted()));
			this.form.wide(new Label(text));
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
