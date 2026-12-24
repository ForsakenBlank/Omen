package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Problems;
import com.forsakenblank.omen.permission.AdminTool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import com.google.gson.JsonObject;

/** The presets of this world, with one file for each. Every change is checked and logged here. */
public final class PresetStore {
	/** The longest text that can be imported, in characters. */
	public static final int MAX_TEXT = 1 << 18;
	private static final int MAX_PRESETS = 100;
	private static final String EXTENSION = ".json";

	private final OmenServer omen;
	private final Path folder;
	private final Map<String, Preset> presets = new TreeMap<>();

	public PresetStore(OmenServer omen) {
		this.omen = omen;
		this.folder = omen.folder.resolve("presets");

		if (!Files.isDirectory(this.folder)) {
			return;
		}

		try (Stream<Path> files = Files.list(this.folder)) {
			files.map(file -> file.getFileName().toString())
				.filter(file -> file.endsWith(EXTENSION))
				.forEach(file -> this.load(file.substring(0, file.length() - EXTENSION.length())));
		} catch (IOException e) {
			Omen.LOGGER.error("Could not read {}", this.folder, e);
			omen.problems.report("The settings presets could not be read.");
		}
	}

	private void load(String id) {
		if (!id.matches("[a-z0-9_]+")) {
			this.omen.problems.report("Preset " + id + EXTENSION + " is ignored. The name of the file can only have a to z, 0 to 9 and _ in it.");
			return;
		}

		JsonFile file = this.file(id);
		JsonObject json = file.load();

		if (json != null) {
			try {
				SettingLayer settings = new SettingLayer();
				String name = json.get("name").getAsString();
				settings.read(json.getAsJsonObject("settings"), "preset " + id, this.omen.problems);
				this.presets.put(id, new Preset(id, name, settings, file));
			} catch (RuntimeException e) {
				file.keepBroken();
			}
		}
	}

	private JsonFile file(String id) {
		return new JsonFile(this.folder.resolve(id + EXTENSION), Preset.UPGRADES, this.omen.io, this.omen.problems);
	}

	public Collection<Preset> all() {
		return Collections.unmodifiableCollection(this.presets.values());
	}

	public Preset require(String id) throws RefusedException {
		Preset preset = this.presets.get(id);

		if (preset == null) {
			throw new RefusedException(Text.tr("preset.unknown", "There is no preset called %s.", id));
		}

		return preset;
	}

	/** If the server has exactly the values of this preset. */
	public boolean isInUse(Preset preset) {
		return this.omen.settings.differences(preset.settings).isEmpty();
	}

	/** Makes a new preset of the settings as they are now. */
	public Preset create(Actor actor, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PRESETS);
		String clean = Names.check(name);
		String id = Names.id(clean);

		if (this.presets.containsKey(id)) {
			throw new RefusedException(Text.tr("preset.exists", "There already is a preset called %s.", id));
		}

		Preset preset = this.add(id, clean, this.omen.settings.snapshot());
		this.changed(actor, preset, "preset create", "", describe(preset));
		return preset;
	}

	private Preset add(String id, String name, SettingLayer settings) throws RefusedException {
		if (this.presets.size() >= MAX_PRESETS) {
			throw new RefusedException(Text.tr("preset.too_many", "There can be at most %s presets.", MAX_PRESETS));
		}

		Preset preset = new Preset(id, name, settings, this.file(id));
		this.presets.put(id, preset);
		return preset;
	}

	/** Puts the settings as they are now in a preset that exists. */
	public void update(Actor actor, Preset preset) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PRESETS);
		String before = describe(preset);
		preset.settings = this.omen.settings.snapshot();
		this.changed(actor, preset, "preset update", before, describe(preset));
	}

	public void rename(Actor actor, Preset preset, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PRESETS);
		String before = preset.name;
		preset.name = Names.check(name);
		this.changed(actor, preset, "preset rename", before, preset.name);
	}

	public void delete(Actor actor, Preset preset) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PRESETS);
		this.presets.remove(preset.id());
		this.omen.saves.forget(preset);
		preset.file.delete();
		this.omen.audit.record(actor, "preset delete", preset.id(), describe(preset), "");
	}

	/** Changes all settings of the server to those of the preset. Gives how many changed. */
	public int use(Actor actor, Preset preset) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PRESETS);
		int count = this.omen.settings.load(actor, preset.settings);
		this.omen.audit.record(actor, "preset use", preset.id(), "", "settings changed: " + count);
		return count;
	}

	/** Makes a new preset of the text of a preset file. It gets a number when there already is one with its name. */
	public Preset importText(Actor actor, String text) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PRESETS);
		String name;
		SettingLayer settings = new SettingLayer();

		try {
			if (text.length() > MAX_TEXT) {
				throw new IOException("The file is too large");
			}

			JsonObject json = JsonFile.read(text, Preset.UPGRADES);
			name = json.get("name").getAsString();
			// Problems with this file are only for whoever imports it, and not for the owner at every login.
			settings.read(json.getAsJsonObject("settings"), "the imported preset", new Problems());
		} catch (IOException | RuntimeException e) {
			Omen.LOGGER.warn("{} tried to import a preset that cannot be read: {}", actor.name(), e.toString());
			throw new RefusedException(Text.tr("preset.not_readable", "This file is not a preset, or it was made by a newer version of Omen."));
		}

		String clean = Names.check(name);
		String id = Names.id(clean);
		int number = 1;

		while (this.presets.containsKey(number == 1 ? id : id + "_" + number)) {
			number++;
		}

		Preset preset = this.add(number == 1 ? id : id + "_" + number, clean, settings);
		this.changed(actor, preset, "preset import", "", describe(preset));
		return preset;
	}

	/** Gives the text of a preset, for saving it outside of this world. */
	public String export(Actor actor, Preset preset) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PRESETS);
		String text = preset.text();

		if (text.length() > MAX_TEXT) {
			throw new RefusedException(Text.tr("preset.too_large", "%s is too large to export.", preset.name));
		}

		this.omen.audit.record(actor, "preset export", preset.id(), "", "");
		return text;
	}

	private void changed(Actor actor, Preset preset, String action, String before, String after) {
		this.omen.saves.changed(preset);
		this.omen.audit.record(actor, action, preset.id(), before, after);
	}

	private static String describe(Preset preset) {
		return preset.settings.write().toString();
	}
}
