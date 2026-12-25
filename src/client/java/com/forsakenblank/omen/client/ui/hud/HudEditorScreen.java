package com.forsakenblank.omen.client.ui.hud;

import com.forsakenblank.omen.client.hud.HudParts;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.HudPart;
import com.forsakenblank.omen.client.state.HudPlace;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.OmenScreen;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Layer;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.page.InterfacePage;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.Slider;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/** Moves and scales what Omen shows on the game screen. Everything changes right away. The game stays visible behind it. */
public final class HudEditorScreen extends UiScreen {
	/** How close to a side or the middle a part has to be to stick to it. */
	private static final int SNAP = 5;
	private static final int SCALE_STEP = 10;

	private final Base base = new Base();

	public HudEditorScreen() {
		super(Text.tr("ui.hud.editor", "HUD editor"));
	}

	@Override
	protected Layer createBase() {
		return this.base;
	}

	/** There is nowhere to type here. */
	@Override
	protected void fillConsole(String command) {
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
	}

	/** Back to where it was opened. */
	@Override
	public void onClose() {
		this.minecraft.setScreen(OmenScreen.at(new InterfacePage()));
	}

	private final class Base extends Layer {
		private final List<PartWidget> parts = new ArrayList<>();
		private final Toolbar toolbar;
		private HudPart selected = HudPart.ACTIVE;
		/** The part that is being dragged sticks to the middle of the screen. */
		private boolean middleX;
		private boolean middleY;

		private Base() {
			for (HudPart part : HudPart.values()) {
				this.parts.add(this.add(new PartWidget(part)));
			}

			// Last, so that it is drawn over the parts.
			this.toolbar = this.add(new Toolbar());
		}

		@Override
		protected void arrange(int width, int height) {
			this.placeParts();
			int toolbarWidth = Math.min(Toolbar.WIDTH, width - 8);
			int toolbarHeight = Math.min(this.toolbar.wantedHeight(toolbarWidth), height - 8);
			Group.put(this.toolbar, (width - toolbarWidth) / 2, (height - toolbarHeight) / 2, toolbarWidth, toolbarHeight);
		}

		private void placeParts() {
			for (PartWidget widget : this.parts) {
				Group.put(widget, HudParts.sampleArea(widget.part, HudEditorScreen.this.width, HudEditorScreen.this.height));
			}
		}

		/** What the parts show can get larger or smaller by itself. */
		@Override
		protected void tick() {
			super.tick();
			this.placeParts();
		}

		/** The toolbar lies over the parts, and the last part over the first. */
		@Override
		public Optional<GuiEventListener> getChildAt(double x, double y) {
			if (this.toolbar.isMouseOver(x, y)) {
				return Optional.of(this.toolbar);
			}

			for (PartWidget widget : this.parts.reversed()) {
				if (widget.isMouseOver(x, y)) {
					return Optional.of(widget);
				}
			}

			return Optional.empty();
		}

		@Override
		protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), Theme.shade());

			if (this.middleX) {
				graphics.fill(graphics.guiWidth() / 2, 0, graphics.guiWidth() / 2 + 1, graphics.guiHeight(), Theme.accent());
			}

			if (this.middleY) {
				graphics.fill(0, graphics.guiHeight() / 2, graphics.guiWidth(), graphics.guiHeight() / 2 + 1, Theme.accent());
			}
		}

		private void changed() {
			ClientData.changed();
			this.placeParts();
		}
	}

	/** One part of the game screen. Dragging moves it, and the mouse wheel changes its size. The arrow keys move it too. */
	private final class PartWidget extends AbstractWidget {
		private final HudPart part;
		private double grabX;
		private double grabY;

		private PartWidget(HudPart part) {
			super(0, 0, 0, 0, part.displayName());
			this.part = part;
		}

		private HudPlace place() {
			return ClientData.hud(this.part);
		}

		private Area area() {
			return new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
		}

		private void moveTo(double left, double top) {
			this.place().moveTo(left, top, this.area(), HudEditorScreen.this.width, HudEditorScreen.this.height);
			HudEditorScreen.this.base.changed();
		}

		private void scaleBy(int steps) {
			this.place().setScale(this.place().scale() + steps * SCALE_STEP);
			HudEditorScreen.this.base.changed();
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			HudEditorScreen.this.base.selected = this.part;
			this.grabX = event.x() - this.getX();
			this.grabY = event.y() - this.getY();
		}

		@Override
		protected void onDrag(MouseButtonEvent event, double byX, double byY) {
			Base base = HudEditorScreen.this.base;
			base.toolbar.visible = false;
			int middleX = (HudEditorScreen.this.width - this.getWidth()) / 2;
			int middleY = (HudEditorScreen.this.height - this.getHeight()) / 2;
			double left = snap(event.x() - this.grabX, middleX, HudEditorScreen.this.width - this.getWidth());
			double top = snap(event.y() - this.grabY, middleY, HudEditorScreen.this.height - this.getHeight());
			base.middleX = left == middleX;
			base.middleY = top == middleY;
			this.moveTo(left, top);
		}

		/** Sticks to the sides and the middle. */
		private static double snap(double place, int middle, int end) {
			return Math.abs(place - middle) < SNAP ? middle : place < SNAP ? 0 : place > end - SNAP ? end : place;
		}

		@Override
		public void onRelease(MouseButtonEvent event) {
			Base base = HudEditorScreen.this.base;
			base.toolbar.visible = true;
			base.middleX = false;
			base.middleY = false;
		}

		@Override
		public boolean mouseScrolled(double x, double y, double byX, double byY) {
			HudEditorScreen.this.base.selected = this.part;
			this.scaleBy((int) Math.signum(byY));
			return true;
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			int step = event.hasShiftDown() ? 10 : 1;

			if (event.isLeft() || event.isRight()) {
				this.moveTo(this.getX() + (event.isLeft() ? -step : step), this.getY());
			} else if (event.isUp() || event.isDown()) {
				this.moveTo(this.getX(), this.getY() + (event.isUp() ? -step : step));
			} else {
				return false;
			}

			return true;
		}

		@Override
		public void setFocused(boolean focused) {
			super.setFocused(focused);

			if (focused) {
				HudEditorScreen.this.base.selected = this.part;
			}
		}

		@Override
		public void playDownSound(SoundManager sounds) {
		}

		@Override
		protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
			boolean selected = HudEditorScreen.this.base.selected == this.part;
			HudParts.drawSample(graphics, this.part);

			if (!this.place().shown) {
				graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), Theme.unavailable());
			}

			graphics.renderOutline(this.getX() - 1, this.getY() - 1, this.getWidth() + 2, this.getHeight() + 2, selected ? Theme.accent() : this.isHovered() ? Theme.text() : Theme.line());

			if (this.isHovered()) {
				Component name = this.place().shown ? this.getMessage() : Text.tr("ui.hud.hidden", "%s (hidden)", this.getMessage());
				graphics.setTooltipForNextFrame(Draw.font(), name, mouseX, mouseY);
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, this.getMessage());
		}
	}

	/** The settings of the selected part. It is out of the way while something is dragged. */
	private final class Toolbar extends Group {
		private static final int WIDTH = 230;
		private static final int PADDING = 6;
		private static final int GAP = 4;

		private final Form form = this.add(new Form());
		private final UiButton reset = this.add(new UiButton(Text.tr("ui.reset", "Reset"), () -> {
			this.place().reset();
			HudEditorScreen.this.base.changed();
		}).hint(Text.tr("ui.hud.reset", "Puts this part back where it was at first")));
		private final UiButton resetAll = this.add(new UiButton(Text.tr("ui.hud.reset_all", "Reset all"), () -> {
			Arrays.stream(HudPart.values()).forEach(part -> ClientData.hud(part).reset());
			HudEditorScreen.this.base.changed();
		}));
		private final UiButton done = this.add(new UiButton(Text.tr("ui.done", "Done"), HudEditorScreen.this::onClose).look(UiButton.Look.PRIMARY));

		private Toolbar() {
			this.form.wide(new Label(Text.tr("ui.hud.help", "Drag a part to move it. Scroll over it to change its size.")).colour(Theme.textMuted()));
			Component part = Text.tr("ui.hud.part", "Part");
			this.form.row(part, new Dropdown<>(part, List.of(HudPart.values()), HudPart.ACTIVE, HudPart::displayName, picked -> HudEditorScreen.this.base.selected = picked)
				.follow(() -> HudEditorScreen.this.base.selected));
			Component shown = Text.tr("ui.hud.shown", "Shown");
			this.form.row(shown, new Toggle(shown, () -> this.place().shown, value -> {
				this.place().shown = value;
				ClientData.changed();
			}));
			Component scale = Text.tr("ui.hud.scale", "Size in percent");
			this.form.row(scale, new Slider(scale, HudPlace.MIN_SCALE, HudPlace.MAX_SCALE, HudPlace.MIN_SCALE, value -> {
				this.place().setScale(value);
				HudEditorScreen.this.base.changed();
			}).follow(() -> this.place().scale()));
		}

		private HudPlace place() {
			return ClientData.hud(HudEditorScreen.this.base.selected);
		}

		private int wantedHeight(int width) {
			return this.form.heightFor(width - 2 * PADDING) + UiButton.HEIGHT + GAP + 2 * PADDING;
		}

		@Override
		protected void arrange() {
			Area inner = this.area().inset(PADDING);
			put(this.form, inner.cutBottom(UiButton.HEIGHT + GAP));
			int width = (inner.width() + GAP) / 3 - GAP;
			int y = inner.bottom() - UiButton.HEIGHT;
			put(this.reset, inner.x(), y, width, UiButton.HEIGHT);
			put(this.resetAll, inner.x() + width + GAP, y, width, UiButton.HEIGHT);
			put(this.done, inner.right() - width, y, width, UiButton.HEIGHT);
		}

		@Override
		protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
			Draw.box(graphics, this.area(), Theme.popup(), Theme.accent());
		}
	}
}
