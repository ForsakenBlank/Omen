package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.core.Text;

import com.google.gson.JsonObject;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/** Something on Home. After changing one, call {@link ClientData#changed}. */
public final class Pin {
	public static final int MAX_NAME_LENGTH = 40;

	public PinTarget target;
	/** Empty for the default name. */
	public String customName = "";
	/** Null for the default icon. */
	public @Nullable Identifier customIcon;
	/** Where it was put. It is shown elsewhere when the screen is too small for that. */
	public Cell cell;

	public Pin(PinTarget target, Cell cell) {
		this.target = target;
		this.cell = cell;
	}

	public Component name() {
		return this.customName.isEmpty() ? this.target.name() : Text.plain(this.customName);
	}

	public Item icon() {
		return this.customIcon == null ? this.target.icon() : BuiltInRegistries.ITEM.getOptional(this.customIcon).orElseGet(this.target::icon);
	}

	JsonObject write() {
		JsonObject json = this.target.write();
		json.addProperty("name", this.customName);

		if (this.customIcon != null) {
			json.addProperty("icon", this.customIcon.toString());
		}

		json.addProperty("column", this.cell.column());
		json.addProperty("row", this.cell.row());
		return json;
	}

	static Pin read(JsonObject json) {
		Cell cell = new Cell(Math.max(0, json.get("column").getAsInt()), Math.max(0, json.get("row").getAsInt()));
		Pin pin = new Pin(PinTarget.read(json), cell);
		pin.customName = json.get("name").getAsString();
		pin.customIcon = json.has("icon") ? Identifier.tryParse(json.get("icon").getAsString()) : null;
		return pin;
	}
}
