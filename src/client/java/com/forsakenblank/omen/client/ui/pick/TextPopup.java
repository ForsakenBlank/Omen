package com.forsakenblank.omen.client.ui.pick;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;

/** Asks for one line of text, such as a name. */
public final class TextPopup extends Popup {
	private static final int WIDTH = 230;

	private final Form form = this.add(new Form());
	private final TextField field;
	private final Answer onSave;

	@FunctionalInterface
	public interface Answer {
		/** What was typed is wrong when this refuses it, and then the popup stays open. */
		void accept(String typed) throws RefusedException;
	}

	public TextPopup(Component title, Component label, String text, int maxLength, Answer onSave) {
		super(title, WIDTH);
		this.onSave = onSave;
		this.field = this.form.row(label, new TextField(label, maxLength));
		this.field.setQuietly(text);
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
	}

	/** Asks for the name of a role or preset. */
	public static TextPopup name(Component title, String name, Consumer<String> onSave) {
		return new TextPopup(title, Text.tr("ui.name", "Name"), name, Names.MAX_LENGTH, typed -> onSave.accept(Names.check(typed)));
	}

	@Override
	protected void confirm() {
		try {
			this.onSave.accept(this.field.getValue());
			this.close();
		} catch (RefusedException e) {
			this.problem(e.reason());
		}
	}

	@Override
	protected void opened() {
		this.focus(this.form, this.field);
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
