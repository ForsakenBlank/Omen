package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Asks for several things at once. Whoever opens it adds the rows and says what happens with them. */
final class FormPopup extends Popup {
	private static final int WIDTH = 270;

	private final Form form = this.add(new Form());
	private @Nullable TextField first;
	private Answer onSave = () -> { };

	@FunctionalInterface
	interface Answer {
		/** Something is wrong when this refuses it, and then the popup stays open. */
		void run() throws RefusedException;
	}

	/** @param yes what the button says that does it */
	FormPopup(Component title, Component yes) {
		super(title, WIDTH);
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(yes, this::confirm).look(UiButton.Look.PRIMARY));
	}

	<W extends AbstractWidget> W row(Component label, W widget) {
		return this.form.row(label, widget);
	}

	/** A line of text to fill in. The first one gets the keyboard. */
	TextField text(Component label, int maxLength, String text) {
		TextField field = this.row(label, new TextField(label, maxLength));
		field.setQuietly(text);

		if (this.first == null) {
			this.first = field;
		}

		return field;
	}

	FormPopup note(Component text) {
		this.form.wide(new Label(text));
		return this;
	}

	FormPopup onSave(Answer action) {
		this.onSave = action;
		return this;
	}

	@Override
	protected void confirm() {
		try {
			this.onSave.run();
			this.close();
		} catch (RefusedException e) {
			this.problem(e.reason());
		}
	}

	@Override
	protected void opened() {
		if (this.first != null) {
			this.focus(this.form, this.first);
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
