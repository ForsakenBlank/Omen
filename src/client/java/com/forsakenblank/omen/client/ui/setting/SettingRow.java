package com.forsakenblank.omen.client.ui.setting;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.Row;
import com.forsakenblank.omen.client.ui.widget.Suggester;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.Setting;

import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/** One setting: its name, what it does, the widget to change it, and a button to reset it. */
public final class SettingRow<T> extends Group implements Row {
	private static final int PADDING = 5;
	private static final int GAP = 4;
	private static final int MAX_EDITOR_WIDTH = 150;
	private static final long MARK_TIME = 4000;

	private final Setting<T> setting;
	private final Label description;
	private final SettingEditors.Editor editor;
	private final UiButton reset;
	private T value;
	private boolean changed;
	/** Until when it is marked as what the player looked for. */
	private long markedUntil;

	/**
	 * @param onChange gets the new value as text
	 * @param onReset  goes back to the default
	 */
	public SettingRow(Setting<T> setting, Consumer<String> onChange, Runnable onReset) {
		this(setting, onChange, onReset, null);
	}

	/** @param suggestions for a text whose type does not know what can be typed */
	public SettingRow(Setting<T> setting, Consumer<String> onChange, Runnable onReset, Suggester.@Nullable Source suggestions) {
		this.setting = setting;
		this.value = setting.defaultValue();
		this.editor = SettingEditors.create(setting.type(), setting.name(), () -> this.value, value -> onChange.accept(setting.type().format(value)), suggestions);
		this.reset = new UiButton(Text.tr("ui.reset", "Reset"), onReset)
			.hint(Text.tr("setting.default", "Default: %s", setting.type().format(setting.defaultValue())));
		this.add(this.editor.widget());
		this.add(this.reset);
		this.description = this.add(new Label(setting.description()).colour(Theme.textMuted()));
	}

	public Setting<T> setting() {
		return this.setting;
	}

	/** Shows for a moment that this is the one that was looked for. */
	public void mark() {
		this.markedUntil = Util.getMillis() + MARK_TIME;
	}

	/**
	 * The server told what the setting is now.
	 *
	 * @param text    the value, or null when the server does not know the setting
	 * @param changed if it differs from the default
	 */
	public void update(@Nullable String text, boolean changed, boolean editable) {
		try {
			this.value = text == null ? this.setting.defaultValue() : this.setting.type().parse(text);
		} catch (RefusedException e) {
			this.value = this.setting.defaultValue();
		}

		this.changed = changed;
		this.editor.refresh().run();
		enable(this.editor.widget(), editable && text != null);
		this.reset.active = editable && changed;
	}

	/** Large editors, such as the one for debuffs, are under the description. */
	private boolean isLarge() {
		return this.editor.widget() instanceof Row;
	}

	private int descriptionHeight(int width) {
		return this.description.getMessage().getString().isEmpty() ? 0 : this.description.heightFor(width) + 1;
	}

	@Override
	public int heightFor(int width) {
		int inner = width - 2 * PADDING;
		int editorHeight = this.editor.widget() instanceof Row large ? large.heightFor(inner) + GAP : 0;
		return 2 * PADDING + UiButton.HEIGHT + this.descriptionHeight(inner) + editorHeight - 1;
	}

	@Override
	protected void arrange() {
		Area area = this.area().inset(PADDING);
		int resetWidth = this.reset.preferredWidth();
		put(this.reset, area.right() - resetWidth, area.y(), resetWidth, UiButton.HEIGHT);
		int descriptionHeight = this.descriptionHeight(area.width());
		put(this.description, area.x(), area.y() + UiButton.HEIGHT + 1, area.width(), descriptionHeight);
		AbstractWidget widget = this.editor.widget();

		if (widget instanceof Row large) {
			put(widget, area.x(), area.y() + UiButton.HEIGHT + descriptionHeight + GAP, area.width(), large.heightFor(area.width()));
		} else {
			int width = widget instanceof Toggle ? Toggle.WIDTH : Math.min(MAX_EDITOR_WIDTH, area.width() * 2 / 5);
			put(widget, this.reset.getX() - GAP - width, area.y(), width, UiButton.HEIGHT);
		}
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Area area = this.area();
		boolean marked = Util.getMillis() < this.markedUntil;
		Draw.box(graphics, area, Theme.panel(), marked ? Theme.accent() : Theme.line());

		if (marked) {
			graphics.fill(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, Theme.accentSoft());
		}

		if (this.changed) {
			graphics.fill(area.x(), area.y(), area.x() + 2, area.bottom(), Theme.accent());
		}

		int right = this.isLarge() ? this.reset.getX() : this.editor.widget().getX();
		Draw.text(graphics, this.setting.name(), area.x() + PADDING, area.y() + PADDING + 4, right - area.x() - PADDING - GAP, Theme.text());
	}
}
