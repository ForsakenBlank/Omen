package com.forsakenblank.omen.client.state;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** One set of pins for Home, such as Admin or Building. */
public final class Layout {
	public static final int MAX_NAME_LENGTH = 24;
	/** The name of the one that everyone starts with. */
	static final String FIRST = "Main";

	public String name;
	public final List<Pin> pins = new ArrayList<>();

	public Layout(String name) {
		this.name = name;
	}

	/** The same pins again, which can be changed without changing this one. */
	public Layout copy(String name) {
		return read(this.write(), name);
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("name", this.name);
		json.add("pins", writePins(this.pins));
		return json;
	}

	static Layout read(JsonObject json) {
		return read(json, json.get("name").getAsString());
	}

	private static Layout read(JsonObject json, String name) {
		Layout layout = new Layout(name);
		layout.pins.addAll(readPins(json.getAsJsonArray("pins")));
		return layout;
	}

	static JsonArray writePins(List<Pin> pins) {
		JsonArray json = new JsonArray();
		pins.forEach(pin -> json.add(pin.write()));
		return json;
	}

	static List<Pin> readPins(JsonArray json) {
		List<Pin> pins = new ArrayList<>();

		for (JsonElement pin : json) {
			pins.add(Pin.read(pin.getAsJsonObject()));
		}

		return pins;
	}
}
