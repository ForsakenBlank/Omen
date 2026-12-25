package com.forsakenblank.omen.client.ui;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.home.HomeTab;
import com.forsakenblank.omen.client.ui.layer.Layer;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.tab.AdminTab;
import com.forsakenblank.omen.client.ui.tab.ConsoleTab;
import com.forsakenblank.omen.client.ui.tab.FeatureTab;
import com.forsakenblank.omen.client.ui.tab.SettingsTab;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.net.PreviewPayload;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;

import org.jspecify.annotations.Nullable;

/** The main screen, with tabs on the left. */
public final class OmenScreen extends UiScreen {
	private final Frame frame = new Frame();

	public OmenScreen() {
		super(Text.plain("Omen"));
	}

	@Override
	protected Layer createBase() {
		return this.frame;
	}

	/** Goes to the Home tab. */
	public void showHome() {
		this.frame.show(this.frame.home);
	}

	/** Goes to the Console tab. */
	public void showConsole() {
		this.frame.show(this.frame.console);
	}

	/** Opens a page on top of what is shown now. Escape goes back. */
	public void open(Tab page) {
		this.frame.open(page);
	}

	/** Goes back from a page to where it was opened. */
	public void back() {
		this.frame.back();
	}

	void rearrange() {
		this.frame.rearrange();
	}

	/** Puts a command in the console that is on screen, or else in the Console tab. */
	@Override
	public void fillConsole(String command) {
		if (!this.frame.current.showsConsole()) {
			this.showConsole();
		}

		this.frame.current.fill(command);
		this.frame.focusOn(this.frame.current.consoleFocus());
	}

	@Override
	public boolean showsConsole() {
		return this.frame.current.showsConsole();
	}

	@Override
	public void removed() {
		this.frame.leave();
		ClientState.endPreview();
		super.removed();
	}

	/** The key that opens this also closes it, unless the player is typing. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (super.keyPressed(event)) {
			return true;
		}

		if (this.top().typingIn() == null && OmenKeys.open().matches(event)) {
			this.onClose();
			return true;
		}

		return false;
	}

	/** The window with the tabs. */
	private static final class Frame extends Layer {
		private static final int MAX_WIDTH = 760;
		private static final int MAX_HEIGHT = 480;
		private static final int MARGIN = 8;
		private static final int PADDING = 6;
		private static final int HEADER_HEIGHT = 22;
		private static final int TAB_HEIGHT = 20;
		private static final int WIDE_TABS = 108;
		private static final int NARROW_TABS = 22;
		/** From this width on, the tabs have their name next to the icon. */
		private static final int WIDE_FROM = 420;
		/** The height of the line over the window that says it is a preview. */
		private static final int BANNER_HEIGHT = 20;

		private final HomeTab home = new HomeTab();
		private final ConsoleTab console = new ConsoleTab();
		private final List<Tab> tabs = List.of(this.home, this.console, FeatureTab.abilities(), FeatureTab.traits(), new SettingsTab(), new AdminTab());
		private final List<TabButton> tabButtons = new ArrayList<>();
		/** Where the open page was opened from, with the tab first. Empty while a tab itself is shown. */
		private final List<Tab> trail = new ArrayList<>();
		private final UiButton backButton = new UiButton(Text.plain("<"), this::back).hint(Text.tr("ui.back", "Back"));
		private final UiButton exitPreview = new UiButton(Text.tr("ui.preview.exit", "Exit preview"), Frame::endPreview).look(UiButton.Look.PRIMARY);
		private Area banner = Area.NOTHING;
		private Tab current = this.home;
		private Area window = Area.NOTHING;
		private boolean wide;
		private @Nullable AccessPayload shownAccess;

		private Frame() {
			this.add(this.current);
			this.current.buttons().forEach(this::add);
			this.add(this.exitPreview);
		}

		/** Back to the player's own screen. */
		private static void endPreview() {
			Minecraft minecraft = Minecraft.getInstance();
			// Closing ends the preview.
			minecraft.setScreen(null);
			minecraft.setScreen(new OmenScreen());
		}

		private void show(Tab tab) {
			this.trail.clear();
			this.change(tab);
		}

		private void open(Tab page) {
			this.trail.add(this.current);
			this.change(page);
		}

		/** Gives false when no page is open on top of a tab. */
		private boolean back() {
			if (this.trail.isEmpty()) {
				return false;
			}

			this.change(this.trail.removeLast());
			return true;
		}

		private void change(Tab tab) {
			if (tab != this.current) {
				// Taking the keyboard away also sends what was typed in a field.
				this.remove(this.current);
				this.current.buttons().forEach(this::remove);
				this.current.closed();
				this.current = tab;
				this.add(tab);
				tab.buttons().forEach(this::add);
				this.remove(this.backButton);

				if (!this.trail.isEmpty()) {
					this.add(this.backButton);
				}

				tab.opened();
				tab.refresh();
				this.rearrange();
			}

			this.focusOn(tab.startFocus());
		}

		/** The screen closes. */
		private void leave() {
			this.setFocused(null);
			this.current.closed();
		}

		/** The tab on the left that the player is in. */
		private Tab root() {
			return this.trail.isEmpty() ? this.current : this.trail.getFirst();
		}

		@Override
		protected boolean escape() {
			return super.escape() || this.back();
		}

		private void focusOn(List<GuiEventListener> path) {
			this.focus(path.toArray(GuiEventListener[]::new));
		}

		/** What the player has access to changed. */
		private void refresh() {
			this.shownAccess = ClientState.access();
			this.tabButtons.forEach(this::remove);
			this.tabButtons.clear();

			for (Tab tab : this.tabs) {
				if (tab.visible()) {
					this.tabButtons.add(this.add(new TabButton(tab)));
				}
			}

			// Losing access to a page goes back to the last one that can still be used.
			while (!this.current.visible() && this.back()) {
			}

			if (!this.current.visible()) {
				this.show(this.home);
			}

			this.current.refresh();
			this.rearrange();
		}

		@Override
		protected void opened() {
			this.refresh();
		}

		@Override
		protected void tick() {
			super.tick();

			if (this.shownAccess != ClientState.access()) {
				this.refresh();
			}
		}

		@Override
		protected void arrange(int width, int height) {
			boolean preview = ClientState.previewing();
			this.window = Area.centred(width, preview ? height - BANNER_HEIGHT : height, MAX_WIDTH, MAX_HEIGHT, MARGIN);
			this.exitPreview.visible = preview;
			this.banner = Area.NOTHING;

			if (preview) {
				this.window = new Area(this.window.x(), this.window.y() + BANNER_HEIGHT, this.window.width(), this.window.height());
				this.banner = new Area(this.window.x(), this.window.y() - BANNER_HEIGHT, this.window.width(), BANNER_HEIGHT - 2);
				int buttonWidth = this.exitPreview.preferredWidth();
				Group.put(this.exitPreview, this.banner.right() - buttonWidth - 2, this.banner.y() + 1, buttonWidth, UiButton.HEIGHT);
			}

			this.wide = this.window.width() >= WIDE_FROM;
			int tabsWidth = this.wide ? WIDE_TABS : NARROW_TABS;
			int y = this.window.y() + HEADER_HEIGHT + 4;

			for (TabButton button : this.tabButtons) {
				Group.put(button, this.window.x() + 1, y, tabsWidth - 2, TAB_HEIGHT);
				button.setTooltip(this.wide ? null : Tooltip.create(button.getMessage()));
				y += TAB_HEIGHT + 1;
			}

			int x = this.window.right() - 3;
			List<UiButton> buttons = this.current.buttons();

			Group.put(this.backButton, this.titleX(), this.window.y() + 3, this.backButton.preferredWidth(), UiButton.HEIGHT);

			for (int i = buttons.size() - 1; i >= 0; i--) {
				UiButton button = buttons.get(i);

				if (!button.visible) {
					continue;
				}

				x -= button.preferredWidth();
				Group.put(button, x, this.window.y() + 3, button.preferredWidth(), UiButton.HEIGHT);
				x -= 3;
			}

			Group.put(this.current, this.window.cutTop(HEADER_HEIGHT).cutLeft(tabsWidth).inset(PADDING));
		}

		private int titleX() {
			return this.window.x() + (this.wide ? WIDE_TABS : 0) + PADDING;
		}

		@Override
		protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
			int tabsWidth = this.wide ? WIDE_TABS : NARROW_TABS;
			int headerBottom = this.window.y() + HEADER_HEIGHT;
			PreviewPayload preview = ClientState.preview();

			if (preview != null) {
				Draw.box(graphics, this.banner, Theme.popup(), Theme.accent());
				Draw.text(graphics, Text.tr("ui.preview.banner", "Preview as %s. View only.", preview.name()), this.banner.x() + 6, this.banner.y() + 5,
					this.banner.width() - this.exitPreview.getWidth() - 14, Theme.accent());
			}

			Draw.box(graphics, this.window, Theme.window(), Theme.line());
			graphics.fill(this.window.x() + 1, this.window.y() + 1, this.window.right() - 1, headerBottom - 1, Theme.bar());
			graphics.fill(this.window.x() + 1, headerBottom, this.window.x() + tabsWidth, this.window.bottom() - 1, Theme.bar());
			graphics.fill(this.window.x() + 1, headerBottom - 1, this.window.right() - 1, headerBottom, Theme.accent());
			graphics.fill(this.window.x() + tabsWidth, headerBottom, this.window.x() + tabsWidth + 1, this.window.bottom() - 1, Theme.line());

			int textY = this.window.y() + 7;
			int titleX = this.titleX() + (this.trail.isEmpty() ? 0 : this.backButton.getWidth() + 5);
			int titleEnd = this.current.buttons().stream().filter(button -> button.visible).mapToInt(UiButton::getX).min().orElse(this.window.right()) - 6;

			if (this.wide) {
				graphics.drawString(Draw.font(), "Omen", this.window.x() + 8, textY, Theme.accent());
				Draw.text(graphics, Text.plain(Omen.version()), this.window.x() + 38, textY, tabsWidth - 42, Theme.textMuted());
			}

			Draw.text(graphics, this.current.name(), titleX, textY, titleEnd - titleX, Theme.text());

			if (!ClientState.connected()) {
				int x = titleX + Draw.font().width(this.current.name()) + 10;
				Draw.text(graphics, Text.tr("ui.not_connected", "This server does not have the same Omen"), x, textY, titleEnd - x, Theme.bad());
			}
		}

		private final class TabButton extends AbstractButton {
			private final Tab tab;

			private TabButton(Tab tab) {
				super(0, 0, 0, 0, tab.name());
				this.tab = tab;
			}

			/** The tab that opens chooses what gets the keyboard. */
			@Override
			public boolean shouldTakeFocusAfterInteraction() {
				return false;
			}

			@Override
			public void onPress(InputWithModifiers input) {
				Frame.this.show(this.tab);
			}

			@Override
			protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
				boolean selected = Frame.this.root() == this.tab;

				if (selected || this.isHovered()) {
					graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), selected ? Theme.accentSoft() : Theme.hover());
				}

				if (selected) {
					graphics.fill(this.getX(), this.getY(), this.getX() + 2, this.getBottom(), Theme.accent());
				}

				if (Draw.showsFocus(this)) {
					graphics.renderOutline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), Theme.text());
				}

				Draw.icon(graphics, this.tab.icon(), this.getX() + (Frame.this.wide ? 6 : 3), this.getY() + 2);

				if (Frame.this.wide) {
					Draw.text(graphics, this.getMessage(), this.getX() + 27, this.getY() + 6, this.getWidth() - 29, selected ? Theme.text() : Theme.textMuted());
				}
			}

			@Override
			protected void updateWidgetNarration(NarrationElementOutput output) {
				this.defaultButtonNarrationText(output);
			}
		}
	}
}
