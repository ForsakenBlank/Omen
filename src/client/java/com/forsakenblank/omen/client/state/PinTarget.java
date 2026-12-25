package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

import com.google.gson.JsonObject;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** What a pin or a key does. Kept by ID, so that it survives when this version or server does not know what it is for. */
public sealed interface PinTarget {
	/** The name when the player did not give the pin one. */
	Component name();

	Item icon();

	/** What kind of thing this is, shown when pointing at the pin. */
	Component kind();

	/** If the player can use this on the server they are on. */
	boolean available();

	/** Kinds with a lower number come first after organising. */
	int order();

	JsonObject write();

	/**
	 * An ability, trait or tool.
	 *
	 * @param ask     asks for the level and options every time
	 * @param level   0 for the default level of the feature
	 * @param options what is typed after the level
	 */
	record OfFeature(String id, boolean ask, int level, String options) implements PinTarget {
		/** For a new pin. It asks when the feature cannot do anything without being told more. */
		public static OfFeature of(Feature feature) {
			return new OfFeature(feature.id(), feature.options().stream().anyMatch(FeatureOption::required), 0, "");
		}

		public @Nullable Feature feature() {
			return FeatureRegistry.get(this.id);
		}

		@Override
		public Component name() {
			Feature feature = this.feature();

			if (feature == null) {
				return Text.plain(this.id);
			}

			return this.ask || this.level == 0 ? feature.name() : feature.nameWithLevel(this.level);
		}

		@Override
		public Item icon() {
			Feature feature = this.feature();
			return feature == null ? Items.BARRIER : feature.icon();
		}

		@Override
		public Component kind() {
			return switch (this.feature()) {
				case Ability ability -> Text.tr("ui.kind.ability", "Ability");
				case Trait trait -> Text.tr("ui.kind.trait", "Trait");
				case Tool tool -> Text.tr("ui.kind.tool", "Tool");
				case null -> Text.tr("ui.kind.unknown", "Not in this version of Omen");
			};
		}

		@Override
		public boolean available() {
			return this.feature() != null && ClientState.access(this.id) != null;
		}

		@Override
		public int order() {
			return switch (this.feature()) {
				case Ability ability -> 0;
				case Trait trait -> 1;
				case Tool tool -> 2;
				case null -> 6;
			};
		}

		@Override
		public JsonObject write() {
			JsonObject json = typed("feature");
			json.addProperty("id", this.id);
			json.addProperty("ask", this.ask);
			json.addProperty("level", this.level);
			json.addProperty("options", this.options);
			return json;
		}
	}

	record OfCommand(String command) implements PinTarget {
		@Override
		public Component name() {
			return Text.plain(this.command);
		}

		@Override
		public Item icon() {
			return Items.COMMAND_BLOCK;
		}

		@Override
		public Component kind() {
			return Text.tr("ui.kind.command", "Command");
		}

		@Override
		public boolean available() {
			return true;
		}

		@Override
		public int order() {
			return 3;
		}

		@Override
		public JsonObject write() {
			JsonObject json = typed("command");
			json.addProperty("command", this.command);
			return json;
		}
	}

	record OfPage(String id) implements PinTarget {
		public @Nullable SettingPage page() {
			return SettingRegistry.page(this.id);
		}

		@Override
		public Component name() {
			SettingPage page = this.page();
			return page == null ? Text.plain(this.id) : page.name();
		}

		@Override
		public Item icon() {
			SettingPage page = this.page();
			return page == null ? Items.BARRIER : iconOf(page);
		}

		/** The page of a feature has the icon of the feature. */
		public static Item iconOf(SettingPage page) {
			Feature feature = page.ofFeature() ? FeatureRegistry.get(page.id()) : null;
			return feature == null ? Items.COMPARATOR : feature.icon();
		}

		@Override
		public Component kind() {
			return Text.tr("ui.kind.page", "Settings");
		}

		@Override
		public boolean available() {
			SettingPage page = this.page();
			return page != null && canOpen(page);
		}

		/** Everyone who can use a feature can also see its settings. */
		public static boolean canOpen(SettingPage page) {
			return ClientState.has(Nodes.settings(page)) || page.ofFeature() && ClientState.access(page.id()) != null;
		}

		@Override
		public int order() {
			return 4;
		}

		@Override
		public JsonObject write() {
			JsonObject json = typed("page");
			json.addProperty("id", this.id);
			return json;
		}
	}

	record OfTool(String id) implements PinTarget {
		public @Nullable AdminTool tool() {
			return AdminTool.find(this.id);
		}

		@Override
		public Component name() {
			AdminTool tool = this.tool();
			return tool == null ? Text.plain(this.id) : tool.displayName();
		}

		@Override
		public Item icon() {
			AdminTool tool = this.tool();
			return tool == null ? Items.BARRIER : tool.icon();
		}

		@Override
		public Component kind() {
			return Text.tr("ui.kind.admin", "Admin tool");
		}

		@Override
		public boolean available() {
			AdminTool tool = this.tool();
			return tool != null && tool.hasPage() && ClientState.has(tool.node());
		}

		@Override
		public int order() {
			return 5;
		}

		@Override
		public JsonObject write() {
			JsonObject json = typed("admin");
			json.addProperty("id", this.id);
			return json;
		}
	}

	/** A macro of this player, see {@link ClientData#MACROS}. */
	record OfMacro(String id) implements PinTarget {
		public @Nullable Macro macro() {
			return ClientData.macro(this.id);
		}

		@Override
		public Component name() {
			Macro macro = this.macro();
			return macro == null ? Text.tr("ui.kind.macro", "Macro") : macro.displayName();
		}

		@Override
		public Item icon() {
			Macro macro = this.macro();
			return macro == null ? Items.BARRIER : macro.displayIcon();
		}

		@Override
		public Component kind() {
			return Text.tr("ui.kind.macro", "Macro");
		}

		@Override
		public boolean available() {
			return this.macro() != null;
		}

		@Override
		public int order() {
			return 3;
		}

		@Override
		public JsonObject write() {
			JsonObject json = typed("macro");
			json.addProperty("id", this.id);
			return json;
		}
	}

	/** Only for pins on Home. */
	record OfFolder(Folder folder) implements PinTarget {
		@Override
		public Component name() {
			return Text.tr("ui.kind.folder", "Folder");
		}

		@Override
		public Item icon() {
			return Items.CHEST;
		}

		@Override
		public Component kind() {
			return Text.tr("ui.kind.folder", "Folder");
		}

		@Override
		public boolean available() {
			return true;
		}

		@Override
		public int order() {
			return -1;
		}

		@Override
		public JsonObject write() {
			JsonObject json = typed("folder");
			json.add("pins", Layout.writePins(this.folder.pins));
			return json;
		}
	}

	private static JsonObject typed(String type) {
		JsonObject json = new JsonObject();
		json.addProperty("type", type);
		return json;
	}

	static PinTarget read(JsonObject json) {
		String type = json.get("type").getAsString();
		return switch (type) {
			case "feature" -> new OfFeature(json.get("id").getAsString(), json.get("ask").getAsBoolean(), json.get("level").getAsInt(), json.get("options").getAsString());
			case "command" -> new OfCommand(json.get("command").getAsString());
			case "page" -> new OfPage(json.get("id").getAsString());
			case "admin" -> new OfTool(json.get("id").getAsString());
			case "macro" -> new OfMacro(json.get("id").getAsString());
			case "folder" -> {
				Folder folder = new Folder();
				folder.pins.addAll(Layout.readPins(json.getAsJsonArray("pins")));
				yield new OfFolder(folder);
			}
			default -> throw new IllegalArgumentException("Unknown kind of pin " + type);
		};
	}
}
