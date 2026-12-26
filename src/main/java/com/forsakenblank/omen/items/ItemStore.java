package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingLayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** A file with saved items, and everything that admins can do with them. */
public final class ItemStore implements Savable {
	private static final int MOST = 500;

	private final OmenServer omen;
	private final AdminTool tool;
	private final JsonFile file;
	private final Map<String, SavedItem> items = new TreeMap<>();
	/** Entries of a kind that this version of Omen does not know. They are kept, so that they are not lost. */
	private final List<JsonObject> unknown = new ArrayList<>();

	/** The IDs of the ready made ones that this world got already, so that deleted ones do not come back. */
	private final Set<String> given = new TreeSet<>();

	/**
	 * Something that every world starts with.
	 *
	 * @param id   has to be the one that {@link Names#id} makes of the name
	 * @param fill gives it its values
	 */
	public record Ready(String id, String name, SavedKind kind, Consumer<SettingLayer> fill) {
	}

	/** @param tool who has this can change what is in the file */
	public ItemStore(OmenServer omen, String fileName, AdminTool tool) {
		this(omen, fileName, tool, List.of());
	}

	/** @param ready what is put in once */
	public ItemStore(OmenServer omen, String fileName, AdminTool tool, List<Ready> ready) {
		this.omen = omen;
		this.tool = tool;
		this.file = new JsonFile(omen.folder.resolve(fileName), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("items")) {
					JsonObject entry = element.getAsJsonObject();

					if (ItemKinds.get(entry.get("kind").getAsString()) instanceof SavedKind kind) {
						SavedItem item = SavedItem.read(entry, kind, omen.problems);
						this.items.put(item.id(), item);
					} else {
						this.unknown.add(entry);
					}
				}

				if (json.has("given")) {
					json.getAsJsonArray("given").forEach(id -> this.given.add(id.getAsString()));
				}
			} catch (RuntimeException e) {
				this.items.clear();
				this.unknown.clear();
				this.given.clear();
				this.file.keepBroken();
			}
		}

		for (Ready one : ready) {
			if (this.given.add(one.id())) {
				if (!this.items.containsKey(one.id())) {
					SavedItem item = new SavedItem(one.id(), UUID.randomUUID().toString(), one.kind(), one.name());
					one.fill().accept(item.values);
					this.items.put(item.id(), item);
				}

				omen.saves.changed(this);
			}
		}
	}

	public AdminTool tool() {
		return this.tool;
	}

	public Collection<SavedItem> all() {
		return Collections.unmodifiableCollection(this.items.values());
	}

	public @Nullable SavedItem get(String id) {
		return this.items.get(id);
	}

	public SavedItem require(String id) throws RefusedException {
		SavedItem item = this.items.get(id);

		if (item == null) {
			throw new RefusedException(Text.tr("items.unknown", "There is no saved item called %s.", id));
		}

		return item;
	}

	private SavedItem fresh(String name, SavedKind kind) throws RefusedException {
		String clean = Names.check(name);
		String id = Names.id(clean);

		if (this.items.containsKey(id)) {
			throw new RefusedException(Text.tr("items.exists", "There already is a saved item called %s.", id));
		}

		if (this.items.size() >= MOST) {
			throw new RefusedException(Text.tr("items.too_many", "There can be at most %s saved items.", MOST));
		}

		return new SavedItem(id, UUID.randomUUID().toString(), kind, clean);
	}

	/** @param fill gives the new item its first values */
	public SavedItem create(Actor actor, SavedKind kind, String name, Consumer<SettingLayer> fill) throws RefusedException {
		this.omen.permissions.require(actor, this.tool);
		SavedItem item = this.fresh(name, kind);
		fill.accept(item.values);
		this.items.put(item.id(), item);
		this.changed(actor, "item create", item.id(), "", kind.summary(item).getString());
		return item;
	}

	public SavedItem copy(Actor actor, SavedItem from, String name) throws RefusedException {
		this.omen.permissions.require(actor, this.tool);
		SavedItem item = this.fresh(name, from.kind());
		item.values = from.values.copy();
		this.items.put(item.id(), item);
		this.changed(actor, "item copy", item.id(), "", "from " + from.id());
		return item;
	}

	/** The ID stays, so that commands and recipes still find it. */
	public void rename(Actor actor, SavedItem item, String name) throws RefusedException {
		this.omen.permissions.require(actor, this.tool);
		String clean = Names.check(name);
		String before = item.name;
		item.name = clean;
		item.changed();
		this.changed(actor, "item rename", item.id(), before, clean);
	}

	/** Something ready made. When all of its kind were deleted, there is a new one. */
	public SavedItem requireReady(Actor actor, Ready one) throws RefusedException {
		for (SavedItem item : this.items.values()) {
			if (item.kind() == one.kind()) {
				return item;
			}
		}

		return this.create(actor, one.kind(), one.name(), one.fill());
	}

	/** Something outside of the items changed what this kind of item is like. */
	public void kindChanged(SavedKind kind) {
		this.items.values().stream().filter(item -> item.kind() == kind).forEach(SavedItem::changed);
		this.omen.saves.changed(this);
		this.omen.items.entriesChanged();
	}

	/** Null goes back to the default. */
	public <T> void set(Actor actor, SavedItem item, Setting<T> setting, @Nullable T value) throws RefusedException {
		this.omen.permissions.require(actor, this.tool);
		SettingLayer old = item.values.copy();
		String before = setting.type().format(item.get(setting));

		if (value == null || value.equals(setting.defaultValue())) {
			item.values.remove(setting);
		} else {
			item.values.put(setting, value);
		}

		try {
			item.kind().check(item, setting);
		} catch (RefusedException e) {
			item.values = old;
			throw e;
		}

		item.changed();
		this.changed(actor, "item change", item.id() + ": " + setting.key(), before, setting.type().format(item.get(setting)));
	}

	/** Items that were made from it do nothing from now on, also when another one gets the same name. */
	public void delete(Actor actor, SavedItem item) throws RefusedException {
		this.omen.permissions.require(actor, this.tool);
		this.items.remove(item.id());
		this.changed(actor, "item delete", item.id(), item.kind().summary(item).getString(), "");
	}

	private void changed(Actor actor, String action, String target, String before, String after) {
		this.omen.audit.record(actor, action, target, before, after);
		this.omen.saves.changed(this);
		this.omen.items.entriesChanged();
	}

	@Override
	public void save() {
		JsonArray all = new JsonArray();
		this.items.values().forEach(item -> all.add(item.write()));
		this.unknown.forEach(all::add);
		JsonObject json = new JsonObject();
		json.add("items", all);

		if (!this.given.isEmpty()) {
			JsonArray ids = new JsonArray();
			this.given.forEach(ids::add);
			json.add("given", ids);
		}

		this.file.save(json);
	}
}
