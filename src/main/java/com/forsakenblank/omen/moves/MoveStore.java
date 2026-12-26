package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.bot.motion.Motion;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Problems;
import com.forsakenblank.omen.data.ShareFolder;
import com.forsakenblank.omen.null_army.NullBossSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingLayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import com.google.gson.JsonObject;

import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** NUL-17: every move of this world, with one file for each. Every change is checked and logged here. */
public final class MoveStore {
	private static final int MOST = 100;
	private static final String EXTENSION = ".json";

	private final OmenServer omen;
	private final Path folder;
	private final Map<String, Move> moves = new TreeMap<>();

	MoveStore(OmenServer omen) {
		this.omen = omen;
		this.folder = omen.folder.resolve("moves");

		if (!Files.isDirectory(this.folder)) {
			return;
		}

		try (Stream<Path> files = Files.list(this.folder)) {
			files.map(file -> file.getFileName().toString())
				.filter(file -> file.endsWith(EXTENSION))
				.forEach(file -> this.load(file.substring(0, file.length() - EXTENSION.length())));
		} catch (IOException e) {
			Omen.LOGGER.error("Could not read {}", this.folder, e);
			omen.problems.report("The learned moves could not be read.");
		}

		// Null members are never saved, so nobody has these names anymore. Only the boss always has the same one.
		String boss = omen.settings.get(NullBossSettings.NAME);
		this.moves.values().stream().flatMap(move -> move.get(MoveSettings.BOTS).stream()).filter(name -> !name.equals(boss)).distinct().toList().forEach(this::forgetBot);
	}

	private void load(String id) {
		if (!id.matches("[a-z0-9_]+")) {
			this.omen.problems.report("The move " + id + EXTENSION + " is ignored. The name of the file can only have a to z, 0 to 9 and _ in it.");
			return;
		}

		JsonFile file = this.file(id);
		JsonObject json = file.load();

		if (json != null) {
			try {
				this.moves.put(id, Move.read(this.omen, json, id, json.get("name").getAsString(), file, this.omen.problems));
			} catch (RuntimeException e) {
				Omen.LOGGER.error("The move {} cannot be used", id, e);
				file.keepBroken();
			}
		}
	}

	private JsonFile file(String id) {
		return new JsonFile(this.folder.resolve(id + EXTENSION), Move.UPGRADES, this.omen.io, this.omen.problems);
	}

	public Collection<Move> all() {
		return Collections.unmodifiableCollection(this.moves.values());
	}

	public Move require(String id) throws RefusedException {
		Move move = this.moves.get(id);

		if (move == null) {
			throw new RefusedException(Text.tr("move.unknown", "There is no move called %s.", id));
		}

		return move;
	}

	/** Refuses when there is no room for one more. */
	void requireRoom() throws RefusedException {
		if (this.moves.size() >= MOST) {
			throw new RefusedException(Text.tr("move.too_many", "There can be at most %s moves. Delete one first.", MOST));
		}
	}

	/** One that nobody uses yet. */
	String freeName() {
		for (int number = 1; ; number++) {
			if (!this.moves.containsKey("move_" + number)) {
				return "Move " + number;
			}
		}
	}

	private String freeId(String id) {
		int number = 1;

		while (this.moves.containsKey(number == 1 ? id : id + "_" + number)) {
			number++;
		}

		return number == 1 ? id : id + "_" + number;
	}

	private String newId(String name) throws RefusedException {
		String id = Names.id(name);
		this.requireRoom();

		if (this.moves.containsKey(id)) {
			throw new RefusedException(Text.tr("move.exists", "There already is a move called %s.", id));
		}

		return id;
	}

	/** Refuses a name that cannot be used, before something is lost because of it. */
	void requireFree(String name) throws RefusedException {
		this.newId(Names.check(name));
	}

	Move create(Actor actor, String name, Motion motion, List<ItemStack> items, int damage) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		String clean = Names.check(name);
		String id = this.newId(clean);
		Move move = new Move(this.omen, id, clean, motion, items, damage, new SettingLayer(), this.file(id));
		this.moves.put(id, move);
		this.changed(actor, move, "move record", "", move.describe().getString());
		return move;
	}

	public Move copy(Actor actor, Move from, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		String clean = Names.check(name);
		String id = this.newId(clean);
		Move move = from.copy(id, clean, this.file(id));
		this.moves.put(id, move);
		this.changed(actor, move, "move copy", "", "from " + from.id());
		return move;
	}

	/** The ID stays, so that commands still find it. */
	public void rename(Actor actor, Move move, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		String before = move.name;
		move.name = Names.check(name);
		this.changed(actor, move, "move rename", before, move.name);
	}

	public void delete(Actor actor, Move move) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		this.moves.remove(move.id());
		this.omen.saves.forget(move);
		move.file.delete();
		this.omen.audit.record(actor, "move delete", move.id(), move.describe().getString(), "");
		this.omen.views.changed();
	}

	/** Null goes back to the default. */
	public <T> void set(Actor actor, Move move, Setting<T> setting, @Nullable T value) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		String before = setting.type().format(move.get(setting));

		if (value == null || value.equals(setting.defaultValue())) {
			move.values.remove(setting);
		} else {
			move.values.put(setting, value);
		}

		move.changed();
		this.changed(actor, move, "move change " + setting.key(), before, setting.type().format(move.get(setting)));

		if (setting.group() == MoveSettings.GIVES.group()) {
			this.omen.moves.supplyAll(move);
		}
	}

	/** This null member is gone, and nobody has its name again. */
	public void forgetBot(String name) {
		for (Move move : this.moves.values()) {
			List<String> bots = move.get(MoveSettings.BOTS);

			if (bots.contains(name)) {
				move.values.put(MoveSettings.BOTS, bots.stream().filter(other -> !other.equals(name)).toList());

				if (move.get(MoveSettings.BOTS).isEmpty()) {
					move.values.remove(MoveSettings.BOTS);
				}

				move.changed();
				this.omen.saves.changed(move);
			}
		}
	}

	// Files

	/** Makes a new move of the text of a file. It gets a number when there already is one with its name. */
	public Move importText(Actor actor, String text) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		this.requireRoom();
		Move move;

		try {
			if (text.length() > ShareFolder.MAX_TEXT) {
				throw new IOException("The file is too large");
			}

			JsonObject json = JsonFile.read(text, Move.UPGRADES);
			String name = Names.check(json.get("name").getAsString());
			String id = this.freeId(Names.id(name));
			// Problems with this file are only for whoever imports it, and not for the owner at every login.
			move = Move.read(this.omen, json, id, name, this.file(id), new Problems());
		} catch (IOException | RuntimeException e) {
			Omen.LOGGER.warn("{} tried to import a move that cannot be read: {}", actor.name(), e.toString());
			throw new RefusedException(Text.tr("move.not_readable", "This file is not a move, or it was made by a newer version of Omen."));
		}

		// Those are from another world.
		move.values.remove(MoveSettings.BOTS);
		this.moves.put(move.id(), move);
		this.changed(actor, move, "move import", "", move.describe().getString());
		return move;
	}

	/** Gives the text of a move, for saving it outside of this world. */
	public String export(Actor actor, Move move) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		String text = move.text();

		if (text.length() > ShareFolder.MAX_TEXT) {
			throw new RefusedException(Text.tr("preset.too_large", "%s is too large to export.", move.name));
		}

		this.omen.audit.record(actor, "move export", move.id(), "", "");
		return text;
	}

	private void changed(Actor actor, Move move, String action, String before, String after) {
		this.omen.saves.changed(move);
		this.omen.audit.record(actor, action, move.id(), before, after);
		this.omen.views.changed();
	}
}
