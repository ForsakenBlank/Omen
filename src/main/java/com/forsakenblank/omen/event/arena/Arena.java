package com.forsakenblank.omen.event.arena;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.setting.ChoiceType;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** An area with rules of its own. Only {@link Arenas} changes it. */
public final class Arena implements Savable {
	private static final ChoiceType<ArenaRule> RULES = new ChoiceType<>(ArenaRule.class);
	private static final ChoiceType<LifeColour> COLOURS = new ChoiceType<>(LifeColour.class);

	private final String id;
	private final JsonFile file;
	String name;
	ResourceKey<Level> world;
	/** The corners, both inside of it. */
	BlockPos min;
	BlockPos max;
	/** Everything that is not forbidden. */
	final Set<ArenaRule> allowed = EnumSet.allOf(ArenaRule.class);
	/** The IDs of abilities, traits and tools that do not work in it. */
	final Set<String> blocked = new TreeSet<>();
	boolean box = true;
	LifeColour colour = LifeColour.AQUA;
	/** When its blocks were saved in milliseconds, or 0 when they were not. */
	long savedAt;
	/** A reset began and did not finish yet. Then it goes on when the server is back. */
	boolean resetting;

	Arena(String id, JsonFile file, String name, ResourceKey<Level> world, BlockPos min, BlockPos max) {
		this.id = id;
		this.file = file;
		this.name = name;
		this.world = world;
		this.min = min;
		this.max = max;
	}

	public String id() {
		return this.id;
	}

	public String name() {
		return this.name;
	}

	public ResourceKey<Level> world() {
		return this.world;
	}

	public BlockPos min() {
		return this.min;
	}

	public BlockPos max() {
		return this.max;
	}

	public boolean allows(ArenaRule rule) {
		return this.allowed.contains(rule);
	}

	public Set<ArenaRule> allowed() {
		return Collections.unmodifiableSet(this.allowed);
	}

	public Set<String> blocked() {
		return Collections.unmodifiableSet(this.blocked);
	}

	public boolean box() {
		return this.box;
	}

	public LifeColour colour() {
		return this.colour;
	}

	public long savedAt() {
		return this.savedAt;
	}

	public long size() {
		return volume(this.min, this.max);
	}

	static long volume(BlockPos min, BlockPos max) {
		return (max.getX() - min.getX() + 1L) * (max.getY() - min.getY() + 1L) * (max.getZ() - min.getZ() + 1L);
	}

	public boolean contains(Level level, BlockPos pos) {
		return level.dimension() == this.world
			&& pos.getX() >= this.min.getX() && pos.getX() <= this.max.getX()
			&& pos.getY() >= this.min.getY() && pos.getY() <= this.max.getY()
			&& pos.getZ() >= this.min.getZ() && pos.getZ() <= this.max.getZ();
	}

	public boolean contains(Level level, Vec3 place) {
		return level.dimension() == this.world
			&& place.x >= this.min.getX() && place.x < this.max.getX() + 1
			&& place.y >= this.min.getY() && place.y < this.max.getY() + 1
			&& place.z >= this.min.getZ() && place.z < this.max.getZ() + 1;
	}

	/** Such as "0 60 0 to 20 80 20, minecraft:overworld". */
	public String describeArea() {
		return corner(this.min) + " to " + corner(this.max) + ", " + this.world.identifier().toShortString();
	}

	private static String corner(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	void delete() {
		this.file.delete();
	}

	@Override
	public void save() {
		JsonObject json = new JsonObject();
		json.addProperty("name", this.name);
		json.addProperty("world", this.world.identifier().toString());
		json.add("min", write(this.min));
		json.add("max", write(this.max));
		JsonArray allowedJson = new JsonArray();
		this.allowed.forEach(rule -> allowedJson.add(rule.id()));
		json.add("allowed", allowedJson);
		JsonArray blockedJson = new JsonArray();
		this.blocked.forEach(blockedJson::add);
		json.add("blocked", blockedJson);
		json.addProperty("box", this.box);
		json.addProperty("colour", this.colour.id());
		json.addProperty("savedAt", this.savedAt);
		json.addProperty("resetting", this.resetting);
		this.file.save(json);
	}

	static Arena read(String id, JsonFile file, JsonObject json) throws RefusedException {
		Arena arena = new Arena(id, file, json.get("name").getAsString(),
			ResourceKey.create(Registries.DIMENSION, Identifier.parse(json.get("world").getAsString())),
			readPos(json.getAsJsonArray("min")), readPos(json.getAsJsonArray("max")));
		arena.allowed.clear();

		for (var rule : json.getAsJsonArray("allowed")) {
			arena.allowed.add(RULES.parse(rule.getAsString()));
		}

		json.getAsJsonArray("blocked").forEach(feature -> arena.blocked.add(feature.getAsString()));
		arena.box = json.get("box").getAsBoolean();
		arena.colour = COLOURS.parse(json.get("colour").getAsString());
		arena.savedAt = json.get("savedAt").getAsLong();
		arena.resetting = json.get("resetting").getAsBoolean();
		return arena;
	}

	private static JsonArray write(BlockPos pos) {
		JsonArray json = new JsonArray();
		json.add(pos.getX());
		json.add(pos.getY());
		json.add(pos.getZ());
		return json;
	}

	private static BlockPos readPos(JsonArray json) {
		return new BlockPos(json.get(0).getAsInt(), json.get(1).getAsInt(), json.get(2).getAsInt());
	}
}
