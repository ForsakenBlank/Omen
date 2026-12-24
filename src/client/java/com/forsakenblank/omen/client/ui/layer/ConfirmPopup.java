package com.forsakenblank.omen.client.ui.layer;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;

/** Asks if the player is sure. */
public final class ConfirmPopup extends Popup {
	private static final int WIDTH = 270;

	private final Form form = this.add(new Form());

	public ConfirmPopup(Component title, Component question) {
		super(title, WIDTH);
		this.form.wide(new Label(question));
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
	}

	/** Adds something to choose. The popup closes first. */
	public ConfirmPopup choice(Component label, UiButton.Look look, Runnable action) {
		this.button(new UiButton(label, () -> {
			this.close();
			action.run();
		}).look(look));
		return this;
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
