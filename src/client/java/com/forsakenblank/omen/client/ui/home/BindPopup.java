package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.KeyBind;
import com.forsakenblank.omen.client.state.KeyCombo;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;

import org.jspecify.annotations.Nullable;

/** Gives a key to something, or changes one. Nothing changes until Save. */
public final class BindPopup extends Popup {
	private static final int WIDTH = 270;
	/** The left and right mouse buttons are needed for the popup itself. */
	private static final int FIRST_BUTTON = 2;

	private final KeyBind bind;
	private final boolean isNew;
	private final Runnable onSave;
	private final Form form = this.add(new Form());
	private final TargetFields fields;
	private final UiButton keyButton = new UiButton(Component.empty(), this::listen).selected(() -> this.listening);
	private final Label note = new Label(Component.empty()).colour(Theme.textMuted());
	private KeyCombo keys;
	/** The next key that is pressed is the new one. */
	private boolean listening;
	/** Ctrl, Shift or Alt was pressed. It is the key itself when nothing else is pressed before letting go. */
	private InputConstants.@Nullable Key modifier;

	/** @param isNew if it is added when saving */
	public BindPopup(KeyBind bind, boolean isNew, Runnable onSave) {
		super(isNew ? Text.tr("ui.keys.new", "New key") : Text.tr("ui.keys.change", "Change key"), WIDTH);
		this.bind = bind;
		this.isNew = isNew;
		this.onSave = onSave;
		this.keys = bind.keys;
		this.form.wide(new UiButton(bind.target.name(), () -> { }).picture(Picture.of(bind.target.icon()))).active = false;
		this.form.children().getLast().setHeight(20);
		this.fields = new TargetFields(this.form, bind.target, Text.tr("ui.keys.does", "When pressed"));
		this.form.row(Text.tr("ui.keys.key", "Key"), this.keyButton);
		this.form.wide(this.note);
		this.showKeys();

		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));

		if (!isNew) {
			this.button(new UiButton(Text.tr("ui.remove", "Remove"), () -> {
				ClientData.KEYS.remove(bind);
				ClientData.changed();
				this.close();
				onSave.run();
			}).look(UiButton.Look.DANGER));
		}

		this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
	}

	/** The key of something that can be used. Makes one when it has none yet. */
	static BindPopup of(PinTarget target) {
		KeyBind known = ClientData.keyOf(target);
		return new BindPopup(known == null ? new KeyBind(KeyCombo.NONE, target) : known, known == null, () ->
			Actions.notice(Text.tr("ui.keys.saved", "Saved. All your keys are under Interface, Keys.")));
	}

	private void listen() {
		this.listening = true;
		this.modifier = null;
		this.keyButton.setMessage(Text.tr("ui.keys.press", "Press a key..."));
	}

	private void showKeys() {
		this.listening = false;
		this.keyButton.setMessage(this.keys.isSet() ? this.keys.displayName() : Text.tr("ui.keys.choose", "Click to choose"));
		this.note.setMessage(note(this.keys, this.bind));
		this.rearrange();
	}

	/** What else the keys do. */
	public static Component note(KeyCombo keys, KeyBind own) {
		List<Component> others = new ArrayList<>();

		for (KeyBind other : ClientData.KEYS) {
			if (other != own && keys.isSet() && other.keys.equals(keys)) {
				others.add(other.target.name());
			}
		}

		if (keys.isSet() && keys.modifiers() == 0) {
			// With Ctrl, Shift or Alt, Minecraft does not get the key.
			for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
				if (KeyBindingHelper.getBoundKeyOf(mapping).equals(keys.key())) {
					others.add(Component.translatable(mapping.getName()));
				}
			}
		}

		if (others.isEmpty()) {
			return Text.tr("ui.keys.hint", "Can be any key or mouse button, also together with Ctrl, Shift or Alt. It works while no screen is open.");
		}

		return Text.bad(Text.tr("ui.keys.also", "This key also does: %s", ComponentUtils.formatList(others, Component.literal(", "))));
	}

	private void take(InputConstants.Key key, boolean ctrl, boolean shift, boolean alt) {
		this.keys = new KeyCombo(key, ctrl, shift, alt);
		this.showKeys();
	}

	@Override
	public boolean takesAllKeys() {
		return this.listening;
	}

	@Override
	protected boolean escape() {
		if (this.listening) {
			this.showKeys();
			return true;
		}

		return super.escape();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!this.listening) {
			return super.keyPressed(event);
		}

		InputConstants.Key key = InputConstants.getKey(event);

		if (KeyCombo.isModifier(key)) {
			this.modifier = key;
		} else {
			this.take(key, event.hasControlDown(), event.hasShiftDown(), event.hasAltDown());
		}

		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (this.listening && this.modifier != null && this.modifier.equals(InputConstants.getKey(event))) {
			this.take(this.modifier, false, false, false);
			return true;
		}

		return super.keyReleased(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.listening) {
			if (event.button() >= FIRST_BUTTON) {
				this.take(InputConstants.Type.MOUSE.getOrCreate(event.button()), event.hasControlDown(), event.hasShiftDown(), event.hasAltDown());
				return true;
			}

			this.showKeys();
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	protected void confirm() {
		try {
			if (!this.keys.isSet()) {
				throw new RefusedException(Text.tr("ui.keys.missing", "Choose a key first."));
			}

			this.bind.target = this.fields.read();
		} catch (RefusedException e) {
			this.problem(e.reason());
			return;
		}

		this.bind.keys = this.keys;

		if (this.isNew) {
			ClientData.KEYS.add(this.bind);
		}

		ClientData.changed();
		this.close();
		this.onSave.run();
	}

	@Override
	protected void opened() {
		TextField first = this.fields.first();

		if (first != null) {
			this.focus(this.form, first);
		} else if (this.isNew) {
			this.listen();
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
