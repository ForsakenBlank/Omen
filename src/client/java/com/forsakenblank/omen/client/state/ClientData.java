package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.data.IoThread;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Problems;
import com.forsakenblank.omen.setting.ColourType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.util.Mth;

import org.jspecify.annotations.Nullable;

/**
 * Everything about the interface that belongs to this player's own game. Saved in {@code config/omen/client.json}.
 *
 * <p>Version 1 had one set of pins. Version 2 has layouts, and everything that came with them.
 */
public final class ClientData {
	public static final int MIN_LINES = 1;
	public static final int MAX_LINES = 10;
	/** The blue green of ominous trial spawners. */
	public static final int DEFAULT_ACCENT = 0x3BC9C0;
	public static final int DEFAULT_OPACITY = 86;
	public static final int MIN_OPACITY = 20;
	/** The interface is as large as Minecraft's own screens. */
	public static final int SAME_SCALE = 0;
	public static final int MAX_SCALE = 8;
	private static final int DEFAULT_LINES = 4;
	private static final int MAX_HISTORY = 100;
	private static final int SAVE_INTERVAL = 20;

	/** Reads and writes every file that belongs to this player's own game. */
	public static final IoThread IO = new IoThread("Omen client IO");
	private static final JsonFile FILE = new JsonFile(
		FabricLoader.getInstance().getConfigDir().resolve(Omen.MOD_ID).resolve("client.json"), List.of(ClientData::addLayouts), IO, new Problems());

	/** At least one. */
	private static final List<Layout> LAYOUTS = new ArrayList<>(List.of(new Layout(Layout.FIRST)));
	/** Every macro that a pin or key can use. Those that nothing uses are gone when the game starts again. */
	public static final List<Macro> MACROS = new ArrayList<>();
	public static final List<KeyBind> KEYS = new ArrayList<>();
	/** What was used last, newest first. Goes through {@link Quick}. */
	static final List<PinTarget> RECENT = new ArrayList<>();
	/** What has a star, in the order it got one. */
	static final List<PinTarget> FAVOURITES = new ArrayList<>();
	private static final Map<HudPart, HudPlace> HUD = new EnumMap<>(HudPart.class);

	static {
		for (HudPart part : HudPart.values()) {
			HUD.put(part, new HudPlace(part));
		}
	}

	/** Commands that were typed in the console, oldest first. */
	public static final List<String> HISTORY = new ArrayList<>();
	/** Where the mini command line is on Home. */
	public static Side consoleSide = Side.NONE;
	/** How many lines of output the mini command line shows. */
	public static int consoleLines = DEFAULT_LINES;
	/** If Home shows what was used last and what has a star. */
	public static boolean quickStrip = true;
	/** The colour of what is selected or on. */
	public static int accent = DEFAULT_ACCENT;
	/** How solid windows are, in percent. */
	public static int opacity = DEFAULT_OPACITY;
	/** The GUI scale while the Omen screen is open, or {@link #SAME_SCALE}. */
	public static int uiScale = SAME_SCALE;
	/** The place of the layout that is shown in {@link #layouts}. */
	private static int layout;

	private static boolean changed;
	private static int ticks;

	private ClientData() {
	}

	/** Saves soon. Call it after changing anything in here. */
	public static void changed() {
		changed = true;
	}

	// Layouts

	/** What Home shows now. */
	public static Layout layout() {
		return LAYOUTS.get(layout);
	}

	public static List<Layout> layouts() {
		return Collections.unmodifiableList(LAYOUTS);
	}

	/** Shows this layout, and adds it when it is new. */
	public static void show(Layout shown) {
		if (!LAYOUTS.contains(shown)) {
			LAYOUTS.add(shown);
		}

		layout = LAYOUTS.indexOf(shown);
		changed();
	}

	/** The last one always stays. */
	public static void remove(Layout removed) {
		if (LAYOUTS.size() > 1) {
			Layout shown = layout();
			LAYOUTS.remove(removed);
			layout = Math.max(0, LAYOUTS.indexOf(shown));
			changed();
		}
	}

	// Rest

	public static @Nullable Macro macro(String id) {
		for (Macro macro : MACROS) {
			if (macro.id().equals(id)) {
				return macro;
			}
		}

		return null;
	}

	/** The key that does this, or null. */
	public static @Nullable KeyBind keyOf(PinTarget target) {
		for (KeyBind bind : KEYS) {
			if (bind.keys.isSet() && bind.target.equals(target)) {
				return bind;
			}
		}

		return null;
	}

	public static HudPlace hud(HudPart part) {
		return Objects.requireNonNull(HUD.get(part));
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
		json.add("layouts", array(LAYOUTS, Layout::write));
		json.addProperty("layout", layout);
		json.add("macros", array(MACROS, Macro::write));
		json.add("keys", array(KEYS, KeyBind::write));

		JsonObject quick = new JsonObject();
		quick.addProperty("shown", quickStrip);
		quick.add("favourites", array(FAVOURITES, PinTarget::write));
		quick.add("recent", array(RECENT, PinTarget::write));
		json.add("quick", quick);

		JsonObject console = new JsonObject();
		console.addProperty("side", consoleSide.id());
		console.addProperty("lines", consoleLines);
		json.add("console", console);

		JsonObject hud = new JsonObject();
		HUD.forEach((part, place) -> hud.add(part.id(), place.write()));
		json.add("hud", hud);

		JsonObject theme = new JsonObject();
		theme.addProperty("accent", ColourType.INSTANCE.format(accent));
		theme.addProperty("opacity", opacity);
		theme.addProperty("scale", uiScale);
		json.add("theme", theme);

		json.add("history", array(HISTORY, JsonPrimitive::new));
		FILE.save(json);
	}

	private static <T> JsonArray array(List<T> list, Function<T, JsonElement> write) {
		JsonArray json = new JsonArray();
		list.forEach(entry -> json.add(write.apply(entry)));
		return json;
	}

	private static <T> List<T> list(JsonObject json, String key, Function<JsonElement, T> read) {
		List<T> list = new ArrayList<>();
		json.getAsJsonArray(key).forEach(element -> list.add(read.apply(element)));
		return list;
	}

	/** Version 1 to 2. The pins become the first layout, and everything that is new starts with its default. */
	private static JsonObject addLayouts(JsonObject old) {
		JsonObject json = old.deepCopy();
		JsonObject first = new JsonObject();
		first.addProperty("name", Layout.FIRST);
		first.add("pins", json.remove("pins"));
		JsonArray layouts = new JsonArray();
		layouts.add(first);
		json.add("layouts", layouts);
		json.addProperty("layout", 0);
		json.add("macros", new JsonArray());
		json.add("keys", new JsonArray());

		JsonObject quick = new JsonObject();
		quick.addProperty("shown", true);
		quick.add("favourites", new JsonArray());
		quick.add("recent", new JsonArray());
		json.add("quick", quick);

		// If the mini command line is on the game screen belongs to the places there now.
		JsonObject place = new JsonObject();
		place.add("shown", json.getAsJsonObject("console").remove("hud"));
		JsonObject hud = new JsonObject();
		hud.add(HudPart.CONSOLE.id(), place);
		json.add("hud", hud);

		JsonObject theme = new JsonObject();
		theme.addProperty("accent", ColourType.INSTANCE.format(DEFAULT_ACCENT));
		theme.addProperty("opacity", DEFAULT_OPACITY);
		theme.addProperty("scale", SAME_SCALE);
		json.add("theme", theme);
		return json;
	}

	public static void load() {
		JsonObject json = FILE.load();

		if (json == null) {
			return;
		}

		try {
			List<Layout> layouts = list(json, "layouts", element -> Layout.read(element.getAsJsonObject()));
			List<Macro> macros = list(json, "macros", element -> Macro.read(element.getAsJsonObject()));
			List<KeyBind> keys = list(json, "keys", element -> KeyBind.read(element.getAsJsonObject()));
			List<String> history = list(json, "history", JsonElement::getAsString);
			int shownLayout = json.get("layout").getAsInt();

			JsonObject quick = json.getAsJsonObject("quick");
			boolean quickShown = quick.get("shown").getAsBoolean();
			List<PinTarget> favourites = list(quick, "favourites", element -> PinTarget.read(element.getAsJsonObject()));
			List<PinTarget> recent = list(quick, "recent", element -> PinTarget.read(element.getAsJsonObject()));

			JsonObject console = json.getAsJsonObject("console");
			Side side = Side.read(console.get("side").getAsString());
			int lines = Mth.clamp(console.get("lines").getAsInt(), MIN_LINES, MAX_LINES);

			JsonObject theme = json.getAsJsonObject("theme");
			int colour = ColourType.INSTANCE.parse(theme.get("accent").getAsString());
			int solid = Mth.clamp(theme.get("opacity").getAsInt(), MIN_OPACITY, 100);
			int scale = Mth.clamp(theme.get("scale").getAsInt(), SAME_SCALE, MAX_SCALE);

			JsonObject hud = json.getAsJsonObject("hud");
			Map<HudPart, HudPlace> places = new EnumMap<>(HudPart.class);

			for (HudPart part : HudPart.values()) {
				HudPlace place = new HudPlace(part);
				places.put(part, place);

				if (hud.has(part.id())) {
					place.read(hud.getAsJsonObject(part.id()));
				}
			}

			// Only now, so that a broken file does not leave half of it behind.
			if (!layouts.isEmpty()) {
				LAYOUTS.clear();
				LAYOUTS.addAll(layouts);
				layout = Mth.clamp(shownLayout, 0, layouts.size() - 1);
			}

			KEYS.addAll(keys);
			FAVOURITES.addAll(favourites);
			MACROS.addAll(usedMacros(macros));
			RECENT.addAll(recent.stream().filter(target -> !(target instanceof PinTarget.OfMacro of) || of.macro() != null).toList());
			HISTORY.addAll(history);
			HUD.putAll(places);
			quickStrip = quickShown;
			consoleSide = side;
			consoleLines = lines;
			accent = colour;
			opacity = solid;
			uiScale = scale;
		} catch (RefusedException | RuntimeException e) {
			Omen.LOGGER.error("Could not use client.json", e);
			FILE.keepBroken();
		}
	}

	/** Leaves out the macros that no pin, key or star uses any more. */
	private static List<Macro> usedMacros(List<Macro> macros) {
		Set<PinTarget> used = new HashSet<>(FAVOURITES);
		KEYS.forEach(bind -> used.add(bind.target));

		for (Layout layout : LAYOUTS) {
			for (Pin pin : layout.pins) {
				used.add(pin.target);

				if (pin.target instanceof PinTarget.OfFolder of) {
					of.folder().pins.forEach(inside -> used.add(inside.target));
				}
			}
		}

		return macros.stream().filter(macro -> used.contains(new PinTarget.OfMacro(macro.id()))).toList();
	}
}
