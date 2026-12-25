package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.core.Text;

import com.google.gson.JsonObject;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A key or mouse button, with the keys that have to be held with it. */
public record KeyCombo(InputConstants.Key key, boolean ctrl, boolean shift, boolean alt) {
	public static final KeyCombo NONE = new KeyCombo(InputConstants.UNKNOWN, false, false, false);

	public boolean isSet() {
		return !this.key.equals(InputConstants.UNKNOWN);
	}

	/** If this is a key that others are held together with. */
	public static boolean isModifier(InputConstants.Key key) {
		return key.getType() == InputConstants.Type.KEYSYM && switch (key.getValue()) {
			case InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL, InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT, InputConstants.KEY_LALT, InputConstants.KEY_RALT -> true;
			default -> false;
		};
	}

	/** How many keys have to be held with it. */
	public int modifiers() {
		return (this.ctrl ? 1 : 0) + (this.shift ? 1 : 0) + (this.alt ? 1 : 0);
	}

	/** If everything that has to be held with it is held. Others can be held too, because players sneak and sprint meanwhile. */
	public boolean isHeldWith(Minecraft minecraft) {
		return (!this.ctrl || minecraft.hasControlDown()) && (!this.shift || minecraft.hasShiftDown()) && (!this.alt || minecraft.hasAltDown());
	}

	public Component displayName() {
		if (!this.isSet()) {
			return Text.tr("ui.keys.none", "No key");
		}

		MutableComponent name = Component.empty();

		if (this.ctrl) {
			name.append(Text.tr("ui.keys.ctrl", "Ctrl")).append(" + ");
		}

		if (this.shift) {
			name.append(Text.tr("ui.keys.shift", "Shift")).append(" + ");
		}

		if (this.alt) {
			name.append(Text.tr("ui.keys.alt", "Alt")).append(" + ");
		}

		return name.append(this.key.getDisplayName());
	}

	void write(JsonObject json) {
		json.addProperty("key", this.key.getName());
		json.addProperty("ctrl", this.ctrl);
		json.addProperty("shift", this.shift);
		json.addProperty("alt", this.alt);
	}

	static KeyCombo read(JsonObject json) {
		InputConstants.Key key;

		try {
			key = InputConstants.getKey(json.get("key").getAsString());
		} catch (IllegalArgumentException e) {
			// Another version of Minecraft can have other keys. The rest of it is still worth keeping.
			return NONE;
		}

		return new KeyCombo(key, json.get("ctrl").getAsBoolean(), json.get("shift").getAsBoolean(), json.get("alt").getAsBoolean());
	}
}
