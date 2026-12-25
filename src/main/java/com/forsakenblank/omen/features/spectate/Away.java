package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.core.OmenServer;

import com.google.gson.JsonObject;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * How someone was before they started watching, to put them back exactly like that. Also saved, for when the server crashes
 * meanwhile. Health, hunger and effects are not in here, because they stand still while someone watches.
 *
 * @param mode the name of the game mode
 */
public record Away(ResourceKey<Level> world, Vec3 place, float yaw, float pitch, Vec3 speed, double fall, String mode, boolean flying, boolean gliding,
	int air, int fire, int frost) {
	static Away of(ServerPlayer player) {
		return new Away(player.level().dimension(), player.position(), player.getYRot(), player.getXRot(), player.getDeltaMovement(), player.fallDistance,
			player.gameMode().getName(), player.getAbilities().flying, player.isFallFlying(),
			player.getAirSupply(), player.getRemainingFireTicks(), player.getTicksFrozen());
	}

	public GameType gameMode() {
		return GameType.byName(this.mode, GameType.SURVIVAL);
	}

	/** @param withMode false when someone gave the player another game mode meanwhile, which then stays */
	void restore(OmenServer omen, ServerPlayer player, boolean withMode) {
		ServerLevel level = omen.server.getLevel(this.world);

		// First the place and then the game mode, because a spectator can be inside of a wall or above the void.
		if (level == null) {
			player.setCamera(player);
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
		} else {
			omen.movement.teleport(player, level, this.place, this.yaw, this.pitch);
		}

		if (withMode) {
			player.setGameMode(this.gameMode());
			player.getAbilities().flying = this.flying && player.getAbilities().mayfly;
		}

		// Also gives back the normal flying speed.
		player.onUpdateAbilities();
		player.setAirSupply(this.air);
		player.setRemainingFireTicks(this.fire);
		player.setTicksFrozen(this.frost);

		if (level != null) {
			player.setDeltaMovement(this.speed);
			player.fallDistance = this.fall;
			player.connection.send(new ClientboundSetEntityMotionPacket(player));

			if (this.gliding) {
				player.startFallFlying();
			}
		}

		// The player's own game kept counting their time.
		omen.server.getPlayerList().sendActivePlayerEffects(player);
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("world", this.world.identifier().toString());
		json.addProperty("x", this.place.x);
		json.addProperty("y", this.place.y);
		json.addProperty("z", this.place.z);
		json.addProperty("yaw", this.yaw);
		json.addProperty("pitch", this.pitch);
		json.addProperty("speedX", this.speed.x);
		json.addProperty("speedY", this.speed.y);
		json.addProperty("speedZ", this.speed.z);
		json.addProperty("fall", this.fall);
		json.addProperty("mode", this.mode);
		json.addProperty("flying", this.flying);
		json.addProperty("gliding", this.gliding);
		json.addProperty("air", this.air);
		json.addProperty("fire", this.fire);
		json.addProperty("frost", this.frost);
		return json;
	}

	public static Away read(JsonObject json) {
		return new Away(
			ResourceKey.create(Registries.DIMENSION, Identifier.parse(json.get("world").getAsString())),
			new Vec3(json.get("x").getAsDouble(), json.get("y").getAsDouble(), json.get("z").getAsDouble()),
			json.get("yaw").getAsFloat(),
			json.get("pitch").getAsFloat(),
			new Vec3(json.get("speedX").getAsDouble(), json.get("speedY").getAsDouble(), json.get("speedZ").getAsDouble()),
			json.get("fall").getAsDouble(),
			json.get("mode").getAsString(),
			json.get("flying").getAsBoolean(),
			json.get("gliding").getAsBoolean(),
			json.get("air").getAsInt(),
			json.get("fire").getAsInt(),
			json.get("frost").getAsInt());
	}
}
