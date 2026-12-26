package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.items.ItemEntry;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ListType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** NUL-15: what whoever beat the boss gets. Someone who is dead or offline gets it later, so it is in a file until then. */
public final class NullRewards implements Savable {
	private static final int CHECK_EVERY = 20;
	/** More than a setting can have, so that a file from another version still loads. */
	private static final ListType<ItemAmount> ITEMS = ListType.itemAmounts(100);

	private final OmenServer omen;
	private final JsonFile file;
	private final List<Prize> waiting = new ArrayList<>();

	/** @param special what an Omen item is called for commands, or empty */
	private record Prize(UUID player, String boss, List<ItemAmount> items, int levels, String special) {
		private JsonObject write() {
			JsonObject json = new JsonObject();
			json.addProperty("player", this.player.toString());
			json.addProperty("boss", this.boss);
			json.add("items", ITEMS.toJson(this.items));
			json.addProperty("levels", this.levels);
			json.addProperty("omenItem", this.special);
			return json;
		}

		private static Prize read(JsonObject json) throws RefusedException {
			return new Prize(UUID.fromString(json.get("player").getAsString()), json.get("boss").getAsString(), ITEMS.fromJson(json.get("items")), json.get("levels").getAsInt(), json.get("omenItem").getAsString());
		}
	}

	NullRewards(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("null-rewards.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("waiting")) {
					this.waiting.add(Prize.read(element.getAsJsonObject()));
				}
			} catch (RefusedException | RuntimeException e) {
				this.waiting.clear();
				this.file.keepBroken();
			}
		}
	}

	@Override
	public void save() {
		JsonArray all = new JsonArray();
		this.waiting.forEach(prize -> all.add(prize.write()));
		JsonObject json = new JsonObject();
		json.add("waiting", all);
		this.file.save(json);
	}

	/** The boss is dead for good. Call this once for each boss. */
	void beaten(Component boss, List<UUID> winners, List<ServerPlayer> near) {
		if (winners.isEmpty()) {
			this.omen.army.tellEveryone(Text.tr("null.boss.dead", "%s is dead", boss).withStyle(ChatFormatting.GOLD));
			return;
		}

		MutableComponent names = Component.empty();

		for (UUID winner : winners) {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(winner);
			// Everyone reads the name that they know them by.
			names.append(names.getSiblings().isEmpty() ? "" : ", ").append(player == null ? Text.plain(this.omen.players.name(winner)) : player.getDisplayName());
			this.waiting.add(new Prize(winner, boss.getString(), this.omen.settings.get(NullBossSettings.REWARD_ITEMS), this.omen.settings.get(NullBossSettings.REWARD_LEVELS), this.omen.settings.get(NullBossSettings.REWARD_OMEN).trim()));
		}

		this.omen.army.tellEveryone(Text.tr("null.boss.beaten", "%s was beaten by %s", boss, names).withStyle(ChatFormatting.GOLD));
		near.forEach(player -> Announcements.play(player, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8F, 1));
		this.omen.saves.changed(this);
		this.hand();
	}

	void tick() {
		if (!this.waiting.isEmpty() && this.omen.scheduler.now() % CHECK_EVERY == 0) {
			this.hand();
		}
	}

	/** Gives everyone what they wait for who can take it now. It is off the list before, so nobody gets it twice. */
	private void hand() {
		for (Prize prize : List.copyOf(this.waiting)) {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(prize.player);

			// What a dead player gets would be lost.
			if (player != null && player.isAlive() && !player.isSpectator()) {
				this.waiting.remove(prize);
				this.omen.saves.changed(this);
				this.give(player, prize);
			}
		}
	}

	private void give(ServerPlayer player, Prize prize) {
		MutableComponent list = Component.empty();

		for (ItemAmount amount : prize.items) {
			append(list, Text.plain(amount.count() + " x ").append(amount.item().getName()));

			for (int left = amount.count(); left > 0; ) {
				ItemStack stack = new ItemStack(amount.item());
				stack.setCount(Math.min(left, stack.getMaxStackSize()));
				left -= stack.getCount();
				this.omen.items.hand(player, stack);
			}
		}

		if (prize.levels > 0) {
			player.giveExperienceLevels(prize.levels);
			append(list, Text.tr("null.boss.levels", "%s levels", prize.levels));
		}

		ItemEntry special = this.special(prize);

		if (special != null) {
			this.omen.items.give(player, special, 1);
			append(list, special.look().name());
		}

		player.sendSystemMessage(Text.tr("null.boss.reward", "Your reward for beating %s: %s", prize.boss, list.getSiblings().isEmpty() ? Text.tr("dummy.nothing", "nothing") : list).withStyle(ChatFormatting.GOLD));
		Announcements.play(player, SoundEvents.PLAYER_LEVELUP, 1, 0.8F);
	}

	private static void append(MutableComponent list, Component entry) {
		list.append(list.getSiblings().isEmpty() ? "" : ", ").append(entry);
	}

	/** Null when there is none, or when there cannot be one. Admins have to know about that, because the player can do nothing about it. */
	private @Nullable ItemEntry special(Prize prize) {
		if (prize.special.isEmpty()) {
			return null;
		}

		try {
			ItemEntry entry = this.omen.items.require(prize.special);
			this.omen.items.requireRoom(entry, 1);
			return entry;
		} catch (RefusedException e) {
			this.omen.problems.report("The Omen item " + prize.special + " could not be given as the reward for a boss: " + e.reason().getString());
			return null;
		}
	}
}
