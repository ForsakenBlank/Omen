package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** The settings of a pin: its name, its icon, and what it does. Nothing changes until Save. Macros have a {@link MacroPopup} instead. */
final class PinPopup extends Popup {
	private static final int WIDTH = 270;

	private final Pin pin;
	private final @Nullable PinGrid addTo;
	private final Runnable onSave;
	private final Form form = this.add(new Form());
	private final TargetFields fields;
	private final TextField name = new TextField(Text.tr("ui.pin.name", "Name"), Pin.MAX_NAME_LENGTH);
	private final IconRow icon;

	/** @param addTo where the pin goes when saving, or null when it is there already */
	PinPopup(Pin pin, @Nullable PinGrid addTo, Runnable onSave) {
		super(title(pin, addTo != null), WIDTH);
		this.pin = pin;
		this.addTo = addTo;
		this.onSave = onSave;
		this.fields = new TargetFields(this.form, pin.target, Text.tr("ui.pin.default", "When clicked"));
		this.icon = new IconRow(pin.target.icon(), pin.customIcon);

		this.name.setQuietly(pin.customName);
		this.name.placeholder(addTo != null && pin.target instanceof PinTarget.OfCommand ? Text.tr("ui.pin.name_command", "Same as the command") : pin.target.name());
		this.form.row(this.name.getMessage(), this.name);
		this.form.row(Text.tr("ui.pin.icon", "Icon"), this.icon);

		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
	}

	private static Component title(Pin pin, boolean isNew) {
		if (pin.target instanceof PinTarget.OfFolder) {
			return isNew ? Text.tr("ui.folder.new", "New folder") : Text.tr("ui.folder.settings", "Folder settings");
		}

		return isNew ? Text.tr("ui.pin.new_command", "New command") : Text.tr("ui.pin.title", "Pin settings");
	}

	@Override
	protected void confirm() {
		try {
			this.pin.target = this.fields.read();
		} catch (RefusedException e) {
			this.problem(e.reason());
			return;
		}

		this.pin.customName = this.name.getValue().trim();
		this.pin.customIcon = this.icon.icon();

		if (this.addTo != null) {
			this.addTo.pins().add(this.pin);
		}

		ClientData.changed();
		this.close();
		this.onSave.run();
	}

	@Override
	protected void opened() {
		TextField first = this.fields.first();
		this.focus(this.form, first == null ? this.name : first);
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
