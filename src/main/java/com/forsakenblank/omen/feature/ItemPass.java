package com.forsakenblank.omen.feature;

import java.util.UUID;

import com.google.gson.JsonObject;

/**
 * An ability that is used through an item. The item takes the place of the permission, and of nothing else.
 *
 * @param item        the own ID of the item
 * @param entry       what the item was made from, which is the same for every item of its kind
 * @param needsAccess if the player also needs the permission
 * @param ownCooldown if the item has a cooldown of its own. Then the cooldown and charges of the ability are left alone
 * @param extras      if the costs and debuffs of the ability count
 */
public record ItemPass(UUID item, String entry, boolean needsAccess, boolean ownCooldown, boolean extras) {
	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("item", this.item.toString());
		json.addProperty("entry", this.entry);
		json.addProperty("needsAccess", this.needsAccess);
		json.addProperty("ownCooldown", this.ownCooldown);
		json.addProperty("extras", this.extras);
		return json;
	}

	static ItemPass read(JsonObject json) {
		return new ItemPass(UUID.fromString(json.get("item").getAsString()), json.get("entry").getAsString(),
			json.get("needsAccess").getAsBoolean(), json.get("ownCooldown").getAsBoolean(), json.get("extras").getAsBoolean());
	}
}
