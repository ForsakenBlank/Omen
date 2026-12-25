package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Macro;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Makes or changes a macro: its name, its icon and the commands with the time between them. Nothing changes until Save. */
public final class MacroPopup extends Popup {
	private static final int WIDTH = 320;
	private static final int MAX_TIME_LENGTH = 12;
	private static final long FIRST_WAIT = TimeUnit.SECONDS.toMillis(1);
	private static final DurationType WAIT = new DurationType(0, TimeUnit.HOURS.toMillis(1));

	private final Macro macro;
	private final Runnable onSave;
	private final Form form = this.add(new Form());
	private final TextField name = new TextField(Text.tr("ui.pin.name", "Name"), Pin.MAX_NAME_LENGTH);
	private final IconRow icon;
	private final Label hint = new Label(Text.tr("ui.macro.hint", "The commands run from top to bottom. The time is how long to wait before the next one, such as 2s or 500ms. %s stops every macro.",
		OmenKeys.stopMacros().getTranslatedKeyMessage())).colour(Theme.textMuted());
	private final UiButton add = new UiButton(Text.tr("ui.macro.add", "Add a command"), () -> this.addStep(new Macro.Step("", FIRST_WAIT)));
	private final List<StepRow> steps = new ArrayList<>();

	/** Makes a new macro. {@code onSave} runs after it can be used. */
	public static MacroPopup ofNew(Macro macro, Runnable onSave) {
		return new MacroPopup(macro, Text.tr("ui.macro.new", "New macro"), () -> {
			ClientData.MACROS.add(macro);
			onSave.run();
		});
	}

	public static MacroPopup of(Macro macro, Runnable onSave) {
		return new MacroPopup(macro, Text.tr("ui.macro.settings", "Macro settings"), onSave);
	}

	private MacroPopup(Macro macro, Component title, Runnable onSave) {
		super(title, WIDTH);
		this.macro = macro;
		this.onSave = onSave;
		this.name.setQuietly(macro.name);
		this.name.placeholder(Text.tr("ui.kind.macro", "Macro"));
		this.icon = new IconRow(Macro.defaultIcon(), macro.icon);
		List<Macro.Step> first = macro.steps.isEmpty() ? List.of(new Macro.Step("", FIRST_WAIT)) : macro.steps;
		first.forEach(step -> this.steps.add(new StepRow(step)));
		this.fill();
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
	}

	/** Puts everything in the form again, after steps were added, moved or removed. */
	private void fill() {
		this.form.empty();
		this.form.row(this.name.getMessage(), this.name);
		this.form.row(Text.tr("ui.pin.icon", "Icon"), this.icon);
		this.form.wide(this.hint);

		for (int i = 0; i < this.steps.size(); i++) {
			this.steps.get(i).placed(i, this.steps.size());
			this.form.wide(this.steps.get(i));
		}

		this.add.active = this.steps.size() < Macro.MAX_STEPS;
		this.form.wide(this.add);
	}

	private void addStep(Macro.Step step) {
		StepRow row = new StepRow(step);
		this.steps.add(row);
		this.fill();
		this.rearrange();
		this.focus(this.form, row, row.command);
		this.form.reveal(this.add);
	}

	private void change(Runnable change) {
		change.run();
		this.fill();
		this.rearrange();
	}

	/** A number without a unit is seconds, also with a part such as 0.5. */
	private static long readWait(String typed) throws RefusedException {
		String clean = typed.trim().replace(',', '.');

		if (clean.isEmpty()) {
			return 0;
		}

		if (clean.matches("\\d{0,4}\\.\\d{1,3}")) {
			return WAIT.parse(Math.round(Double.parseDouble(clean) * TimeUnit.SECONDS.toMillis(1)) + "ms");
		}

		return WAIT.parse(clean);
	}

	@Override
	protected void confirm() {
		List<Macro.Step> read = new ArrayList<>();

		try {
			for (StepRow row : this.steps) {
				read.add(new Macro.Step(TargetFields.readCommand(row.command), readWait(row.wait.getValue())));
			}
		} catch (RefusedException e) {
			this.problem(Text.tr("ui.macro.problem", "Command %s: %s", read.size() + 1, e.reason()));
			return;
		}

		this.macro.name = this.name.getValue().trim();
		this.macro.icon = this.icon.icon();
		this.macro.steps = List.copyOf(read);
		ClientData.changed();
		this.close();
		this.onSave.run();
	}

	@Override
	protected void opened() {
		StepRow first = this.steps.getFirst();
		this.focus(this.form, first, first.command);
	}

	@Override
	protected int contentHeight(int width) {
		return this.form.heightFor(width);
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.form, area);
	}

	/** One command, the time after it, and buttons to move and remove it. */
	private final class StepRow extends Group {
		private static final int NUMBER_WIDTH = 16;
		private static final int WAIT_WIDTH = 44;
		private static final int BUTTON_WIDTH = 14;
		private static final int GAP = 2;

		private final TextField command;
		private final TextField wait;
		private final UiButton up = new UiButton(Text.plain("^"), () -> this.move(-1)).hint(Text.tr("ui.macro.up", "Move up"));
		private final UiButton down = new UiButton(Text.plain("v"), () -> this.move(1)).hint(Text.tr("ui.macro.down", "Move down"));
		private final UiButton remove = new UiButton(Text.plain("x"), () -> MacroPopup.this.change(() -> MacroPopup.this.steps.remove(this))).hint(Text.tr("ui.remove", "Remove"));
		private int index;

		private StepRow(Macro.Step step) {
			this.setHeight(UiButton.HEIGHT);
			this.command = this.add(TargetFields.commandField(step.command()));
			this.wait = this.add(new TextField(Text.tr("ui.macro.wait", "Time before the next command"), MAX_TIME_LENGTH));
			this.wait.setQuietly(WAIT.format(step.pause()));
			this.add(this.up);
			this.add(this.down);
			this.add(this.remove);
		}

		private void placed(int index, int count) {
			this.index = index;
			this.up.active = index > 0;
			this.down.active = index < count - 1;
			this.remove.active = count > 1;
			// Nothing comes after the last one.
			enable(this.wait, index < count - 1);
		}

		private void move(int step) {
			MacroPopup.this.change(() -> Collections.swap(MacroPopup.this.steps, this.index, this.index + step));
		}

		@Override
		protected void arrange() {
			int x = this.getRight();

			for (UiButton button : List.of(this.remove, this.down, this.up)) {
				x -= BUTTON_WIDTH;
				put(button, x, this.getY(), BUTTON_WIDTH, UiButton.HEIGHT);
				x -= GAP;
			}

			put(this.wait, x - WAIT_WIDTH, this.getY(), WAIT_WIDTH, UiButton.HEIGHT);
			int commandX = this.getX() + NUMBER_WIDTH;
			put(this.command, commandX, this.getY(), this.wait.getX() - GAP - commandX, UiButton.HEIGHT);
		}

		@Override
		protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
			Draw.text(graphics, Text.plain(String.valueOf(this.index + 1)), this.getX(), this.getY() + 4, NUMBER_WIDTH, Theme.textMuted());
		}
	}
}
