package com.forsakenblank.omen.core;

import java.util.function.Consumer;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.server.level.ServerPlayer;

/** Connects Omen to the start, ticks and end of a server and its players. */
public final class OmenLifecycle {
	private OmenLifecycle() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTING.register(OmenServer::start);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> with(OmenServer::stopping));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> with(OmenServer::close));
		ServerLifecycleEvents.BEFORE_SAVE.register((server, flush, force) -> with(omen -> {
			omen.saves.flush();
			omen.blocks.flush();
			omen.blockLog.flush();
		}));
		ServerTickEvents.END_SERVER_TICK.register(server -> with(OmenServer::tick));

		ServerPlayerEvents.JOIN.register(player -> with(omen -> omen.joined(player)));
		ServerPlayerEvents.LEAVE.register(player -> with(omen -> omen.left(player)));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> with(omen -> omen.respawned(oldPlayer, newPlayer, alive)));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) {
				with(omen -> omen.died(player));
			}
		});
	}

	private static void with(Consumer<OmenServer> action) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			action.accept(omen);
		}
	}
}
