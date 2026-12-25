package com.forsakenblank.omen.client.ui.layer;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/** The base of every Omen screen. Holds a stack of layers and sends the mouse and keys to the top one. */
public abstract class UiScreen extends Screen {
	private static final long NOTICE_TIME = 5000;

	private final List<Layer> layers = new ArrayList<>();
	private @Nullable Component notice;
	private int moreNotices;
	private long noticeEnds;
	private @Nullable NarratableEntry lastNarrated;

	protected UiScreen(Component title) {
		super(title);
	}

	/** The layer that is always there. */
	protected abstract Layer createBase();

	/** The Omen screen that is open, or null. */
	public static @Nullable UiScreen current() {
		return Minecraft.getInstance().screen instanceof UiScreen screen ? screen : null;
	}

	/** Shows a popup or menu on the Omen screen that is open. */
	public static void show(Layer layer) {
		UiScreen screen = current();

		if (screen != null) {
			screen.open(layer);
		}
	}

	/** Closes a popup or menu, with everything that lies on top of it. */
	public static void close(Layer layer) {
		UiScreen screen = current();
		int index = screen == null ? -1 : screen.layers.indexOf(layer);

		if (index > 0) {
			screen.layers.subList(index, screen.layers.size()).clear();
			screen.setFocused(screen.top());
		}
	}

	/** Closes everything that lies on top of the screen itself. */
	protected final void closePopups() {
		if (this.hasPopups()) {
			close(this.layers.get(1));
		}
	}

	protected final boolean hasPopups() {
		return this.layers.size() > 1;
	}

	static void closeMenus() {
		UiScreen screen = current();

		while (screen != null && screen.top().isMenu()) {
			close(screen.top());
		}
	}

	private void open(Layer layer) {
		this.layers.add(layer);
		layer.resize(this.width, this.height);
		this.setFocused(layer);
		layer.opened();
	}

	protected final Layer top() {
		return this.layers.getLast();
	}

	/** Shows a message at the bottom for a moment, such as what a command answered. */
	public final void notice(Component message) {
		this.notice = message;
		this.moreNotices = 0;
		this.noticeEnds = Util.getMillis() + NOTICE_TIME;
	}

	/** The command that gave the last notice said more, which does not fit there. */
	public final void moreNotice() {
		this.moreNotices++;
		this.noticeEnds = Util.getMillis() + NOTICE_TIME;
	}

	/** If the answers of commands can already be read somewhere on this screen. */
	public boolean showsConsole() {
		return false;
	}

	/** Text with something to click was clicked, such as in the console. */
	public final void clickText(ClickEvent event) {
		if (event instanceof ClickEvent.RunCommand run) {
			this.fillConsole(run.command());
		} else {
			defaultHandleGameClickEvent(event, this.minecraft, this);
		}
	}

	/** Puts a command where the player can type it further. */
	protected abstract void fillConsole(String command);

	/** Minecraft calls this for text that suggests a command. */
	@Override
	protected final void insertText(String text, boolean replace) {
		this.fillConsole(text);
	}

	// Layout

	@Override
	protected void init() {
		this.open(this.createBase());
	}

	/** The layers keep what was typed and scrolled, so they are moved and not made again. */
	@Override
	protected void repositionElements() {
		this.layers.forEach(layer -> layer.resize(this.width, this.height));
	}

	@Override
	protected void setInitialFocus() {
	}

	@Override
	public List<? extends GuiEventListener> children() {
		return this.layers.isEmpty() ? List.of() : List.of(this.top());
	}

	@Override
	public void tick() {
		List.copyOf(this.layers).forEach(Layer::tick);
	}

	// Drawing

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.renderBlurredBackground(graphics);
		graphics.fill(0, 0, this.width, this.height, Theme.shade());
		this.minecraft.gui.renderDeferredSubtitles();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		for (Layer layer : List.copyOf(this.layers)) {
			boolean top = layer == this.top();
			graphics.nextStratum();
			layer.draw(graphics, top ? mouseX : Draw.NO_MOUSE, top ? mouseY : Draw.NO_MOUSE, delta);
		}

		if (this.notice != null && Util.getMillis() < this.noticeEnds) {
			graphics.nextStratum();
			this.drawNotice(graphics, this.notice);
		}
	}

	private void drawNotice(GuiGraphics graphics, Component message) {
		Component text = this.moreNotices == 0 ? message : Component.empty().append(message).append(" ")
			.append(Text.muted(Text.tr("ui.notice_more", "(%s more in the Console)", this.moreNotices)));
		int width = Math.min(this.width - 8, Draw.font().width(text) + 12);
		Area area = new Area((this.width - width) / 2, this.height - 22, width, 16);
		Draw.box(graphics, area, Theme.popup(), Theme.accent());
		Draw.centredText(graphics, text, this.width / 2, area.y() + 4, width - 8, Theme.text());
	}

	// Input

	/** Clicking a button that opens a layer leaves the focus on the old one. */
	private void focusTop() {
		if (this.getFocused() != this.top()) {
			this.setFocused(this.top());
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		boolean closed = false;

		while (this.top().isMenu() && !this.top().covers(event.x(), event.y())) {
			close(this.top());
			closed = true;
		}

		// The click that closes a menu does nothing else, except for opening the next menu.
		if (closed && event.button() == 0 && !this.top().isMenu()) {
			return true;
		}

		this.focusTop();
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		this.focusTop();

		if (event.isEscape()) {
			Layer top = this.top();

			if (!top.escape()) {
				if (this.layers.size() > 1) {
					close(top);
				} else {
					this.onClose();
				}
			}

			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		this.focusTop();
		return super.charTyped(event);
	}

	// Rest

	/** Commands have to run while this is open. */
	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isAllowedInPortal() {
		return true;
	}

	@Override
	protected void updateNarratedWidget(NarrationElementOutput output) {
		List<? extends NarratableEntry> entries = this.top().children().stream()
			.flatMap(widget -> widget.getNarratables().stream())
			.filter(NarratableEntry::isActive)
			.toList();
		NarratableSearchResult found = findNarratableWidget(entries, this.lastNarrated);

		if (found != null) {
			this.lastNarrated = found.entry();
			found.entry().updateNarration(output.nest());
		}
	}
}
