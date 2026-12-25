package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.data.IoThread;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Problems;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.util.Mth;

/** Everything about the interface that belongs to this player's own game. Saved in {@code config/omen/client.json}. */
public final class ClientData {
	public static final int MIN_LINES = 1;
	public static final int MAX_LINES = 10;
	private static final int DEFAULT_LINES = 4;
	private static final int MAX_HISTORY = 100;
	private static final int SAVE_INTERVAL = 20;

	/** Reads and writes every file that belongs to this player's own game. */
	public static final IoThread IO = new IoThread("Omen client IO");
	private static final JsonFile FILE = new JsonFile(
		FabricLoader.getInstance().getConfigDir().resolve(Omen.MOD_ID).resolve("client.json"), List.of(), IO, new Problems());

	public static final List<Pin> PINS = new ArrayList<>();
	/** Commands that were typed in the console, oldest first. */
	public static final List<String> HISTORY = new ArrayList<>();
	/** Where the mini command line is on Home. */
	public static Side consoleSide = Side.NONE;
	/** If the mini command line is also on the game screen. */
	public static boolean consoleOnHud;
	/** How many lines of output the mini command line shows. */
	public static int consoleLines = DEFAULT_LINES;

	private static boolean changed;
	private static int ticks;

	private ClientData() {
	}

	/** Saves soon. Call it after changing anything in here. */
	public static void changed() {
		changed = true;
	}

	public static void addHistory(String command) {
		HISTORY.remove(command);
		HISTORY.add(command);

		if (HISTORY.size() > MAX_HISTORY) {
			HISTORY.removeFirst();
		}

		changed();
	}

	public static void tick() {
		if (++ticks % SAVE_INTERVAL == 0) {
			save();
		}
	}

	/** The game closes. */
	public static void close() {
		save();
		IO.close();
	}

	private static void save() {
		if (!changed) {
			return;
		}

		changed = false;
		JsonObject json = new JsonObject();
		JsonArray pins = new JsonArray();
		PINS.forEach(pin -> pins.add(pin.write()));
		json.add("pins", pins);

		JsonObject console = new JsonObject();
		console.addProperty("side", consoleSide.id());
		console.addProperty("hud", consoleOnHud);
		console.addProperty("lines", consoleLines);
		json.add("console", console);

		JsonArray history = new JsonArray();
		HISTORY.forEach(history::add);
		json.add("history", history);
		FILE.save(json);
	}

	public static void load() {
		JsonObject json = FILE.load();

		if (json == null) {
			return;
		}

		try {
			List<Pin> pins = new ArrayList<>();
			List<String> history = new ArrayList<>();

			for (JsonElement pin : json.getAsJsonArray("pins")) {
				pins.add(Pin.read(pin.getAsJsonObject()));
			}

			for (JsonElement command : json.getAsJsonArray("history")) {
				history.add(command.getAsString());
			}

			JsonObject console = json.getAsJsonObject("console");
			Side side = Side.read(console.get("side").getAsString());
			boolean hud = console.get("hud").getAsBoolean();
			int lines = Mth.clamp(console.get("lines").getAsInt(), MIN_LINES, MAX_LINES);

			// Only now, so that a broken file does not leave half of it behind.
			PINS.addAll(pins);
			HISTORY.addAll(history);
			consoleSide = side;
			consoleOnHud = hud;
			consoleLines = lines;
		} catch (RuntimeException e) {
			Omen.LOGGER.error("Could not use client.json", e);
			FILE.keepBroken();
		}
	}
}
