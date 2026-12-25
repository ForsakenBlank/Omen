package com.forsakenblank.omen.log;

import com.forsakenblank.omen.Omen;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.DynamicOps;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

/**
 * One line of the block and chest logs. Nothing in here may be changed after it was made, because it is written on another
 * thread.
 */
public sealed interface BlockEntry {
	/** In milliseconds. */
	long time();

	/** Who did it. Without a UUID when it was not a player, such as a creeper. */
	LifeEntry.Person who();

	BlockPos pos();

	/**
	 * A block became another one.
	 *
	 * @param data what was stored in the block that is gone, such as the items of a chest or the text of a sign
	 */
	record Changed(long time, LifeEntry.Person who, BlockPos pos, BlockState before, BlockState after, @Nullable CompoundTag data) implements BlockEntry {
	}

	/**
	 * Someone put something in a block, or took it out.
	 *
	 * @param item   one of them
	 * @param amount how many went in, below 0 for what was taken out
	 * @param slot   where it was taken from
	 */
	record Moved(long time, LifeEntry.Person who, BlockPos pos, ItemStack item, int amount, int slot) implements BlockEntry {
	}

	/**
	 * A rollback changed this place.
	 *
	 * @param id    of the rollback
	 * @param of    whose changes were undone
	 * @param since what they did here from this moment on does not count anymore
	 * @param items if it was about the items in the block, and not the block itself
	 */
	record RolledBack(long time, LifeEntry.Person who, BlockPos pos, String id, LifeEntry.Person of, long since, boolean items) implements BlockEntry {
	}

	/** A rollback was undone here, so it does not count anymore. */
	record Restored(long time, LifeEntry.Person who, BlockPos pos, String id, LifeEntry.Person of, boolean items) implements BlockEntry {
	}

	/** Written first, so that {@link #placeOf} can find it without reading the rest. */
	String X = "{\"x\":";
	Map<String, BlockState> STATES = new ConcurrentHashMap<>();

	/** The item and other things that depend on data packs need the registries of the world. */
	default String write(DynamicOps<JsonElement> ops) {
		JsonObject json = new JsonObject();
		json.addProperty("x", this.pos().getX());
		json.addProperty("y", this.pos().getY());
		json.addProperty("z", this.pos().getZ());
		json.addProperty("time", this.time());
		json.addProperty("who", this.who().uuid());
		json.addProperty("name", this.who().name());

		if (this.who().hidden()) {
			json.addProperty("shown", this.who().shown());
		}

		switch (this) {
			case Changed changed -> {
				json.addProperty("before", BlockStateParser.serialize(changed.before));
				json.addProperty("after", BlockStateParser.serialize(changed.after));

				if (changed.data != null) {
					json.addProperty("data", changed.data.toString());
				}
			}
			case Moved moved -> {
				json.add("item", ItemStack.CODEC.encodeStart(ops, moved.item).resultOrPartial(problem -> Omen.LOGGER.error("Could not completely log {}: {}", moved.item, problem))
					.orElseGet(JsonObject::new));
				json.addProperty("amount", moved.amount);
				json.addProperty("slot", moved.slot);
			}
			case RolledBack rolled -> {
				json.addProperty("rollback", rolled.id);
				writeOf(json, rolled.of, rolled.items);
				json.addProperty("since", rolled.since);
			}
			case Restored restored -> {
				json.addProperty("restored", restored.id);
				writeOf(json, restored.of, restored.items);
			}
		}

		return json.toString();
	}

	private static void writeOf(JsonObject json, LifeEntry.Person of, boolean items) {
		json.addProperty("of", of.uuid());
		json.addProperty("ofName", of.name());
		json.addProperty("items", items);
	}

	/** Null for a line that does not make sense, for example when the mod of a block is gone. */
	static @Nullable BlockEntry read(String line, DynamicOps<JsonElement> ops) {
		try {
			JsonObject json = JsonParser.parseString(line).getAsJsonObject();
			long time = json.get("time").getAsLong();
			String name = AuditEntry.text(json, "name");
			LifeEntry.Person who = new LifeEntry.Person(AuditEntry.text(json, "who"), name, json.has("shown") ? AuditEntry.text(json, "shown") : name, "");
			BlockPos pos = new BlockPos(json.get("x").getAsInt(), json.get("y").getAsInt(), json.get("z").getAsInt());

			if (json.has("item")) {
				ItemStack item = ItemStack.CODEC.parse(ops, json.get("item")).getOrThrow();
				return new Moved(time, who, pos, item, json.get("amount").getAsInt(), json.get("slot").getAsInt());
			}

			if (json.has("before")) {
				CompoundTag data = json.has("data") ? TagParser.parseCompoundFully(json.get("data").getAsString()) : null;
				return new Changed(time, who, pos, state(AuditEntry.text(json, "before")), state(AuditEntry.text(json, "after")), data);
			}

			LifeEntry.Person of = LifeEntry.Person.plain(AuditEntry.text(json, "of"), AuditEntry.text(json, "ofName"));
			boolean items = json.get("items").getAsBoolean();
			return json.has("rollback")
				? new RolledBack(time, who, pos, AuditEntry.text(json, "rollback"), of, json.get("since").getAsLong(), items)
				: new Restored(time, who, pos, AuditEntry.text(json, "restored"), of, items);
		} catch (RuntimeException | CommandSyntaxException e) {
			return null;
		}
	}

	private static BlockState state(String text) throws CommandSyntaxException {
		BlockState known = STATES.get(text);

		if (known == null) {
			known = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
			STATES.put(text, known);
		}

		return known;
	}

	/** Only reads where a line is about, because most lines are about somewhere else. Null when that cannot be found. */
	static @Nullable BlockPos placeOf(String line) {
		if (!line.startsWith(X)) {
			return null;
		}

		try {
			int first = line.indexOf(',');
			int second = line.indexOf(',', first + 1);
			int third = line.indexOf(',', second + 1);
			// Skips "y": and "z":
			return new BlockPos(
				Integer.parseInt(line, X.length(), first, 10),
				Integer.parseInt(line, first + 5, second, 10),
				Integer.parseInt(line, second + 5, third, 10));
		} catch (IndexOutOfBoundsException | NumberFormatException e) {
			return null;
		}
	}

	/** If this was done by the player with this name or UUID. */
	default boolean isBy(String player) {
		return this.who().name().equalsIgnoreCase(player) || this.who().uuid().equalsIgnoreCase(player);
	}

	default boolean isBy(UUID player) {
		return this.who().uuid().equals(player.toString());
	}
}
