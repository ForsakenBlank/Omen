package com.forsakenblank.omen.rules.tracking;

import com.forsakenblank.omen.core.Text;

import java.util.Locale;
import java.util.UUID;

import com.google.gson.JsonObject;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

/**
 * Where a mace or a super weapon is.
 *
 * @param world  null for what a player has
 * @param pos    null for what a player has
 * @param holder the player who has it, or the entity it is in. Null for a block
 * @param page   the page of a Void chest, or 0
 * @param what   the text key of the block or entity, or empty
 * @param inside the text key of the box or bundle around it, or empty
 */
public record TrackedPlace(Kind kind, @Nullable ResourceKey<Level> world, @Nullable BlockPos pos, @Nullable UUID holder, int page, String what, String inside) {
	public enum Kind {
		INVENTORY,
		ENDER_CHEST,
		VOID_CHEST,
		/** The holder is the ID of the chest and not a player. */
		TEAM_CHEST,
		CONTAINER,
		FRAME,
		GROUND,
		/** Any other entity, such as a zombie, an armour stand or a minecart with a chest. */
		ENTITY;

		/** If a player has it, and not a place in the world. */
		public boolean ofPlayer() {
			return this == INVENTORY || this == ENDER_CHEST || this == VOID_CHEST;
		}

		boolean ofEntity() {
			return this == FRAME || this == GROUND || this == ENTITY;
		}
	}

	/** @param page of a Void chest, or 0. Also for the chest of a team, which then takes the place of the player */
	public static TrackedPlace ofPlayer(Kind kind, UUID player, int page) {
		return new TrackedPlace(kind, null, null, player, page, "", "");
	}

	/** @param state given along, because asking the world for it could load the place again while it is unloading */
	static TrackedPlace ofBlock(Level level, BlockPos pos, BlockState state) {
		return new TrackedPlace(Kind.CONTAINER, level.dimension(), pos.immutable(), null, 0, state.getBlock().getDescriptionId(), "");
	}

	TrackedPlace inside(String key) {
		return new TrackedPlace(this.kind, this.world, this.pos, this.holder, this.page, this.what, key);
	}

	/** If this is the same thing, however far it moved. */
	boolean isSame(TrackedPlace other) {
		return this.kind == other.kind && this.page == other.page
			&& (this.holder != null ? this.holder.equals(other.holder) : this.world == other.world && this.pos != null && this.pos.equals(other.pos));
	}

	/** @param player the name of the player, for what a player has, or of the team */
	public Component describe(String player) {
		MutableComponent text = switch (this.kind) {
			case INVENTORY -> Text.tr("mace.inventory", "Inventory of %s", player);
			case ENDER_CHEST -> Text.tr("mace.ender_chest", "Ender Chest of %s", player);
			case VOID_CHEST -> Text.tr("mace.void_chest", "Void chest of %s, page %s", player, this.page);
			case TEAM_CHEST -> Text.tr("mace.team_chest", "Chest of the team %s", player);
			case FRAME -> Text.tr("mace.frame", "Item frame at %s", this.coordinates());
			case GROUND -> Text.tr("mace.ground", "On the ground at %s", this.coordinates());
			case CONTAINER, ENTITY -> Text.tr("mace.in_world", "%s at %s", Component.translatable(this.what), this.coordinates());
		};
		return this.inside.isEmpty() ? text : text.append(", ").append(Text.tr("void.inside", "in %s", Component.translatable(this.inside)));
	}

	private String coordinates() {
		return this.pos == null || this.world == null
			? "?"
			: this.pos.getX() + " " + this.pos.getY() + " " + this.pos.getZ() + ", " + this.world.identifier().toShortString();
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("kind", this.kind.name().toLowerCase(Locale.ROOT));

		if (this.world != null && this.pos != null) {
			json.addProperty("world", this.world.identifier().toString());
			json.addProperty("x", this.pos.getX());
			json.addProperty("y", this.pos.getY());
			json.addProperty("z", this.pos.getZ());
		}

		if (this.holder != null) {
			json.addProperty("holder", this.holder.toString());
		}

		json.addProperty("page", this.page);
		json.addProperty("what", this.what);
		json.addProperty("inside", this.inside);
		return json;
	}

	static TrackedPlace read(JsonObject json) {
		boolean inWorld = json.has("world");
		return new TrackedPlace(
			Kind.valueOf(json.get("kind").getAsString().toUpperCase(Locale.ROOT)),
			inWorld ? ResourceKey.create(Registries.DIMENSION, Identifier.parse(json.get("world").getAsString())) : null,
			inWorld ? new BlockPos(json.get("x").getAsInt(), json.get("y").getAsInt(), json.get("z").getAsInt()) : null,
			json.has("holder") ? UUID.fromString(json.get("holder").getAsString()) : null,
			json.get("page").getAsInt(),
			json.get("what").getAsString(),
			json.get("inside").getAsString());
	}
}
