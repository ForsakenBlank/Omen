package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.bot.motion.Motion;
import com.forsakenblank.omen.bot.motion.Need;
import com.forsakenblank.omen.bot.motion.Routine;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Problems;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.items.ItemRules;
import com.forsakenblank.omen.null_army.NullMember;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingLayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** NUL-17: one move that an admin recorded, with its settings. It has a file of its own. Change it through {@link MoveStore}. */
public final class Move implements Savable {
	static final List<UnaryOperator<JsonObject>> UPGRADES = List.of();
	private static final int MILLISECONDS_PER_TICK = 50;
	private static final int HEALTH_PER_HEART = 2;
	private static final int MOST_ITEMS = 40;

	private final OmenServer omen;
	private final String id;
	String name;
	/** All of it, also what is left out at the start and the end. */
	final Motion motion;
	/** What was used in the recording, one of each kind. */
	private final List<ItemStack> items;
	/** How much damage it did in the recording, in half hearts. */
	private final int damage;
	SettingLayer values;
	final JsonFile file;
	private @Nullable Routine routine;

	Move(OmenServer omen, String id, String name, Motion motion, List<ItemStack> items, int damage, SettingLayer values, JsonFile file) {
		this.omen = omen;
		this.id = id;
		this.name = name;
		this.motion = motion;
		this.items = List.copyOf(items);
		this.damage = damage;
		this.values = values;
		this.file = file;
	}

	/** The same with another name, and a file of its own. */
	Move copy(String id, String name, JsonFile file) {
		return new Move(this.omen, id, name, this.motion, this.items, this.damage, this.values.copy(), file);
	}

	public String id() {
		return this.id;
	}

	public String name() {
		return this.name;
	}

	public <T> T get(Setting<T> setting) {
		T value = this.values.get(setting);
		return value == null ? setting.defaultValue() : value;
	}

	/** If it has a value of its own. */
	public boolean isChanged(Setting<?> setting) {
		return this.values.has(setting);
	}

	void changed() {
		this.routine = null;
	}

	/** For the brain of a bot, without what is left out. */
	public Routine routine() {
		if (this.routine == null) {
			int start = ticks(this.get(MoveSettings.CUT_START));
			Motion cut = this.motion.cut(start, this.motion.length() - ticks(this.get(MoveSettings.CUT_END)));
			this.routine = new Routine(this.id, cut, cut.needs(), this.get(MoveSettings.CHANCE) / 100F, ticks(this.get(MoveSettings.PAUSE)), this.get(MoveSettings.DISTANCE_OFF),
				this.get(MoveSettings.HEIGHT_OFF), this.get(MoveSettings.HEALTH) / 100F, this.get(MoveSettings.MIRRORS));
		}

		return this.routine;
	}

	private static int ticks(long milliseconds) {
		return (int) (milliseconds / MILLISECONDS_PER_TICK);
	}

	/** If this one may use it. If it has the items is another question. */
	boolean isFor(NullMember member) {
		return this.get(MoveSettings.ON) && (this.get(MoveSettings.BOTS).contains(member.name())
			|| this.get(MoveSettings.RANKS).contains(MoveRank.of(member)) && this.get(MoveSettings.STYLES).contains(member.style()));
	}

	/** One of what was used in the recording, ready to be given to a bot. */
	ItemStack example(Need need) {
		return this.items.stream().filter(need).findFirst().map(ItemStack::copy).orElseGet(() -> new ItemStack(need.icon()));
	}

	// In words

	/** The most special thing that it needs. */
	public Item icon() {
		Map<Need, Integer> needs = this.routine().needs();
		return needs.keySet().stream().filter(need -> need.is(Items.MACE)).findFirst().or(() -> needs.keySet().stream().filter(need -> !need.isWorn()).findFirst())
			.map(Need::icon).orElse(Items.FEATHER);
	}

	/** What it is like, in one line. */
	public Component describe() {
		Motion shown = this.routine().motion();
		MutableComponent text = Text.tr("move.about", "%s seconds, %s hits, starts %s blocks away", number(shown.length() / (double) Motion.TICKS_PER_SECOND), shown.hits(), number(shown.distance()));

		if (this.damage > 0) {
			text.append(", ").append(Text.tr("move.damage", "%s hearts of damage in the recording", number(this.damage / (double) HEALTH_PER_HEART)));
		}

		return text;
	}

	/** What a bot needs for it. */
	public Component describeNeeds() {
		Map<Need, Integer> needs = this.routine().needs();

		if (needs.isEmpty()) {
			return Text.tr("move.needs_nothing", "nothing");
		}

		MutableComponent text = Component.empty();
		needs.forEach((need, count) -> {
			text.append(text.getSiblings().isEmpty() ? "" : ", ");
			text.append(count == 1 ? need.displayName() : Text.tr("move.need_count", "%s x %s", count, need.displayName()));
		});
		return text;
	}

	static String number(double value) {
		return String.valueOf(Math.round(value * 10) / 10.0).replaceAll("\\.0$", "");
	}

	// Saving

	private static RegistryOps<JsonElement> ops(OmenServer omen) {
		return omen.server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
	}

	private JsonObject write() {
		JsonArray items = new JsonArray();
		// Something that cannot be written is only missing as an example.
		this.items.forEach(stack -> ItemStack.CODEC.encodeStart(ops(this.omen), stack).ifSuccess(items::add));
		JsonObject json = new JsonObject();
		json.addProperty("name", this.name);
		json.addProperty("damage", this.damage);
		json.add("settings", this.values.write());
		json.add("items", items);
		json.add("motion", this.motion.write());
		return json;
	}

	/** The same text as in its file, for using it somewhere else. */
	String text() {
		return JsonFile.text(this.write(), UPGRADES);
	}

	@Override
	public void save() {
		this.file.save(this.write());
	}

	/** Refuses with any exception what is not a move. */
	static Move read(OmenServer omen, JsonObject json, String id, String name, JsonFile file, Problems problems) {
		SettingLayer values = new SettingLayer();
		values.read(json.getAsJsonObject("settings"), MoveSettings.PAGE::find, "the move " + id, problems);
		List<ItemStack> items = new ArrayList<>();

		for (JsonElement element : json.getAsJsonArray("items")) {
			// One that this game does not know is a normal one instead.
			ItemStack.CODEC.parse(ops(omen), element).ifSuccess(stack -> {
				if (items.size() < MOST_ITEMS && !ItemRules.isOmenItem(stack)) {
					items.add(stack.copyWithCount(1));
				}
			});
		}

		return new Move(omen, id, name, Motion.read(json.getAsJsonObject("motion")), items, Math.max(0, json.get("damage").getAsInt()), values, file);
	}
}
