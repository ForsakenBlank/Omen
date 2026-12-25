package com.forsakenblank.omen.event;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.setting.ChoiceType;

import com.google.gson.JsonObject;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A role that can be drawn, such as hunter or traitor. Has nothing to do with the roles that decide what people may do.
 *
 * @param count   how many players get it, or 0 for everyone who gets nothing else
 * @param task    goes under the title, or empty
 * @param loadout the ID of a loadout that comes with it, or empty
 */
public record DrawRole(String id, String name, int count, LifeColour colour, String task, String loadout) {
	private static final ChoiceType<LifeColour> COLOURS = new ChoiceType<>(LifeColour.class);

	public MutableComponent displayName() {
		return Component.literal(this.name).withStyle(this.colour.formatting());
	}

	DrawRole withCount(int count) {
		return new DrawRole(this.id, this.name, count, this.colour, this.task, this.loadout);
	}

	DrawRole withColour(LifeColour colour) {
		return new DrawRole(this.id, this.name, this.count, colour, this.task, this.loadout);
	}

	DrawRole withTask(String task) {
		return new DrawRole(this.id, this.name, this.count, this.colour, task, this.loadout);
	}

	DrawRole withLoadout(String loadout) {
		return new DrawRole(this.id, this.name, this.count, this.colour, this.task, loadout);
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("id", this.id);
		json.addProperty("name", this.name);
		json.addProperty("count", this.count);
		json.addProperty("colour", this.colour.id());
		json.addProperty("task", this.task);
		json.addProperty("loadout", this.loadout);
		return json;
	}

	static DrawRole read(JsonObject json) throws RefusedException {
		return new DrawRole(json.get("id").getAsString(), json.get("name").getAsString(), json.get("count").getAsInt(), COLOURS.parse(json.get("colour").getAsString()),
			json.get("task").getAsString(), json.get("loadout").getAsString());
	}
}
