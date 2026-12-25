package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The strip at the top of Home: first what has a star, then what was used last. The mouse wheel shows the rest when there is no room. */
final class QuickStrip extends Group {
	static final int HEIGHT = 24;
	private static final int TILE = 20;
	private static final int STEP = 22;
	private static final int PADDING = 2;
	private static final int STAR_WIDTH = 11;
	/** Between the stars and the rest. */
	private static final int GAP = 7;

	/** What to do after something was pinned from here. */
	private final Runnable onChange;
	private List<PinTarget> favourites = List.of();
	private List<PinTarget> recent = List.of();
	/** How many are scrolled out of sight on the left. */
	private int skipped;
	private int lineX;

	QuickStrip(Runnable onChange) {
		this.onChange = onChange;
	}

	/** What was used changes all the time, also by keys and commands. */
	void follow() {
		List<PinTarget> favourites = Quick.favourites();
		List<PinTarget> recent = Quick.recent();

		if (!favourites.equals(this.favourites) || !recent.equals(this.recent)) {
			this.favourites = favourites;
			this.recent = recent;
			this.arrange();
		}
	}

	@Override
	public void tick() {
		super.tick();
		this.follow();
	}

	private int count() {
		return this.favourites.size() + this.recent.size();
	}

	/** How many fit next to each other. */
	private int room() {
		int marks = (this.favourites.isEmpty() ? 0 : STAR_WIDTH) + (this.favourites.isEmpty() || this.recent.isEmpty() ? 0 : GAP);
		return Math.max(1, (this.getWidth() - 2 * PADDING - marks) / STEP);
	}

	@Override
	protected void arrange() {
		this.skipped = Math.clamp(this.skipped, 0, Math.max(0, this.count() - this.room()));
		List<Tile> tiles = new ArrayList<>();
		int x = this.getX() + PADDING + (this.favourites.isEmpty() ? 0 : STAR_WIDTH);
		int end = Math.min(this.count(), this.skipped + this.room());
		this.lineX = 0;

		for (int i = this.skipped; i < end; i++) {
			boolean star = i < this.favourites.size();

			if (!star && this.lineX == 0 && !this.favourites.isEmpty()) {
				this.lineX = x + GAP / 2 - 1;
				x += GAP;
			}

			Tile tile = new Tile(star ? this.favourites.get(i) : this.recent.get(i - this.favourites.size()));
			put(tile, x, this.getY() + PADDING, TILE, TILE);
			tiles.add(tile);
			x += STEP;
		}

		this.setChildren(tiles);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double byX, double byY) {
		if (this.count() <= this.room()) {
			return false;
		}

		this.skipped -= (int) Math.signum(byY);
		this.arrange();
		return true;
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Draw.box(graphics, this.area(), Theme.panel(), Theme.line());
		int textY = this.getY() + (HEIGHT - Draw.TEXT_HEIGHT) / 2;

		if (this.count() == 0) {
			Draw.text(graphics, Text.tr("ui.quick.empty", "What you use last shows up here, and what you give a star."), this.getX() + 6, textY, this.getWidth() - 12, Theme.textMuted());
			return;
		}

		if (!this.favourites.isEmpty()) {
			graphics.drawString(Draw.font(), Draw.STAR, this.getX() + PADDING + 2, textY, Theme.accent());
		}

		if (this.lineX > 0) {
			graphics.fill(this.lineX, this.getY() + 4, this.lineX + 1, this.getBottom() - 4, Theme.line());
		}

		// A line at a side where there are more.
		if (this.skipped > 0) {
			graphics.fill(this.getX(), this.getY(), this.getX() + 2, this.getBottom(), Theme.accent());
		}

		if (this.skipped + this.room() < this.count()) {
			graphics.fill(this.getRight() - 2, this.getY(), this.getRight(), this.getBottom(), Theme.accent());
		}
	}

	/** One thing to use. A click uses it, and a right click opens its menu. */
	private final class Tile extends AbstractButton {
		private final PinTarget target;

		private Tile(PinTarget target) {
			super(0, 0, TILE, TILE, target.name());
			this.target = target;
		}

		@Override
		public boolean shouldTakeFocusAfterInteraction() {
			return false;
		}

		@Override
		public void onPress(InputWithModifiers input) {
			Actions.run(this.target);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (event.button() != 1) {
				return super.mouseClicked(event, doubleClick);
			}

			List<MenuItem> items = new ArrayList<>(PinBoard.menuFor(this.target));
			items.add(MenuItem.of(Text.tr("ui.quick.pin", "Pin to Home"), () -> {
				Pins.add(this.target);
				QuickStrip.this.onChange.run();
			}));
			Menu.open(items, event.x(), event.y());
			return true;
		}

		@Override
		protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
			Feature feature = this.target instanceof PinTarget.OfFeature of ? of.feature() : null;
			ClientState.Status status = feature == null ? null : ClientState.status(feature);
			boolean running = this.target instanceof PinTarget.OfMacro of && of.macro() != null && MacroRunner.runOf(of.macro()) != null;
			boolean on = running || status != null && status.on();
			boolean waiting = status != null && status.cooldownLeft() > 0;
			Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
			Draw.box(graphics, area, this.isHovered() ? Theme.hover() : Theme.button(), Draw.showsFocus(this) ? Theme.text() : on ? Theme.accent() : Theme.line());

			if (on) {
				graphics.fill(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, Theme.accentSoft());
			}

			Draw.icon(graphics, this.target.icon(), area.x() + 2, area.y() + 2);

			if (waiting || !this.target.available()) {
				graphics.fill(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, Theme.unavailable());
			}

			if (waiting) {
				Draw.centredText(graphics, Text.plain(Times.brief(status.cooldownLeft())), area.x() + TILE / 2, area.y() + 6, TILE, Theme.text());
			} else if (this.target instanceof PinTarget.OfFeature of && of.level() > 0) {
				Draw.rightText(graphics, Text.plain(String.valueOf(of.level())), area.right() - 2, area.bottom() - Draw.TEXT_HEIGHT - 1, TILE, Theme.text());
			}

			if (this.isHovered()) {
				List<Component> lines = new ArrayList<>(List.of(this.target.name(), Text.muted(this.target.kind())));

				if (ClientData.keyOf(this.target) != null) {
					lines.add(Text.muted(Text.tr("ui.pin.has_key", "Key: %s", ClientData.keyOf(this.target).keys.displayName())));
				}

				graphics.setComponentTooltipForNextFrame(Draw.font(), lines, mouseX, mouseY);
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}
	}
}
