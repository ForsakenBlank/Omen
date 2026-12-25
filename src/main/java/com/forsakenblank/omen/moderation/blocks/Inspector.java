package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.log.BlockEntry;
import com.forsakenblank.omen.log.LogArea;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.net.InspectPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import org.jspecify.annotations.Nullable;

/** MOD-02: admins who look up blocks by clicking on them. While it is on, their clicks change nothing. */
public final class Inspector {
	public static final int CHAT_LINES = 8;
	/** Holding the button down sends many clicks. */
	private static final int CLICK_TICKS = 8;

	private final OmenServer omen;
	private final Set<UUID> inspecting = new HashSet<>();
	private final Map<UUID, Long> clicked = new HashMap<>();
	private long changes;

	public Inspector(OmenServer omen) {
		this.omen = omen;
	}

	/** Call this while the game starts, before everything else that listens for clicks. */
	public static void register() {
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!(player instanceof ServerPlayer admin) || !isInspecting(admin)) {
				return InteractionResult.PASS;
			}

			if (hand == InteractionHand.MAIN_HAND) {
				OmenServer.get().inspector.click(admin, hit.getBlockPos(), hit.getDirection());
			}

			admin.containerMenu.sendAllDataToRemote();
			return InteractionResult.FAIL;
		});
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (!(player instanceof ServerPlayer admin) || !isInspecting(admin)) {
				return InteractionResult.PASS;
			}

			OmenServer.get().inspector.click(admin, pos, direction);
			return InteractionResult.FAIL;
		});
		// Buckets do not count as using the block.
		UseItemCallback.EVENT.register((player, world, hand) -> {
			if (!(player instanceof ServerPlayer admin) || !isInspecting(admin)) {
				return InteractionResult.PASS;
			}

			admin.containerMenu.sendAllDataToRemote();
			return InteractionResult.FAIL;
		});
	}

	public static boolean isInspecting(ServerPlayer player) {
		OmenServer omen = OmenServer.get();
		return omen != null && omen.inspector.isOn(player) && !FreezeService.isFrozen(player);
	}

	public boolean isOn(ServerPlayer player) {
		return this.inspecting.contains(player.getUUID()) && this.omen.permissions.allowed(Actor.of(player), AdminTool.BLOCK_LOG.node());
	}

	/** Goes up whenever someone switches it on or off. */
	public long changes() {
		return this.changes;
	}

	public void set(ServerPlayer player, boolean on) throws RefusedException {
		this.omen.permissions.require(Actor.of(player), AdminTool.BLOCK_LOG);

		if (on) {
			this.inspecting.add(player.getUUID());
		} else {
			this.inspecting.remove(player.getUUID());
		}

		this.changes++;
		this.omen.views.changed();
	}

	public void left(UUID player) {
		this.inspecting.remove(player);
		this.clicked.remove(player);
	}

	/** While sneaking, it is about the free place in front of the block, to find out what was there. */
	private void click(ServerPlayer admin, BlockPos pos, Direction side) {
		long now = this.omen.scheduler.now();
		Long last = this.clicked.put(admin.getUUID(), now);

		if (last != null && now - last < CLICK_TICKS) {
			return;
		}

		ServerLevel level = admin.level();
		BlockPos place = admin.isSecondaryUseActive() ? pos.relative(side) : pos;
		LogQuery query = new LogQuery(level.dimension(), place.immutable(), LogQuery.ONLY_BLOCK, "", 0);

		if (this.omen.handshake.hasOmen(admin.getUUID())) {
			ServerPlayNetworking.send(admin, new InspectPayload(titleOf(level, place), query.write()));
			return;
		}

		UUID id = admin.getUUID();
		boolean reveals = this.reveals(Actor.of(admin));
		this.find(query, reveals, 0, CHAT_LINES + 1).whenCompleteAsync((entries, error) -> {
			ServerPlayer reader = this.omen.server.getPlayerList().getPlayer(id);

			if (reader == null) {
				return;
			}

			if (error != null) {
				Omen.LOGGER.error("Could not read the block log", error);
				reader.sendSystemMessage(Text.bad(failed()));
				return;
			}

			reader.sendSystemMessage(Text.title(titleOf(level, place)));

			if (entries.isEmpty()) {
				reader.sendSystemMessage(Text.muted(nothing()));
			}

			entries.stream().limit(CHAT_LINES).forEach(entry -> reader.sendSystemMessage(Component.empty()
				.append(Text.muted(Text.plain(ago(entry.time()) + " "))).append(BlockTexts.describe(entry, reveals))));

			if (entries.size() > CHAT_LINES) {
				String more = "/omen blocklog at " + place.getX() + " " + place.getY() + " " + place.getZ() + " page:2";
				reader.sendSystemMessage(Text.clickable(Text.muted(Text.tr("audit.next", "Older entries: %s", Text.value(more))), more, Text.tr("click.type", "Click to type this command")));
			}
		}, this.omen.server);
	}

	private static Component titleOf(ServerLevel level, BlockPos pos) {
		return Text.tr("blocklog.title", "%s at %s", level.getBlockState(pos).getBlock().getName(), pos.getX() + " " + pos.getY() + " " + pos.getZ());
	}

	public static Component failed() {
		return Text.tr("blocklog.failed", "The block log could not be read. The server log has the details.");
	}

	public static Component nothing() {
		return Text.tr("blocklog.nothing", "Nothing was logged here.");
	}

	/** How long ago something was, in one or two units. */
	public static String ago(long time) {
		long seconds = Math.max(0, (System.currentTimeMillis() - time) / 1000);

		if (seconds < 60) {
			return seconds + "s";
		}

		if (seconds < 3600) {
			return seconds / 60 + "m";
		}

		return seconds < 86400 ? seconds / 3600 + "h" + seconds % 3600 / 60 + "m" : seconds / 86400 + "d" + seconds % 86400 / 3600 + "h";
	}

	/** If someone may know who did something while they were hidden or disguised. */
	public boolean reveals(Actor actor) {
		return this.omen.permissions.allowed(actor, AdminTool.REVEAL.node());
	}

	/** Newest first. Of a double chest, both halves count. */
	public CompletableFuture<List<BlockEntry>> find(LogQuery query, boolean reveals, int skip, int limit) {
		BlockPos other = query.radius() == LogQuery.ONLY_BLOCK ? this.otherHalf(query) : null;

		if (other == null) {
			return this.omen.blockLog.page(query.area(), query.filter(reveals), skip, limit);
		}

		LogQuery second = new LogQuery(query.world(), other, query.radius(), query.player(), query.time());
		LogArea area = LogArea.around(query.world(), query.pos(), 1, query.area().since());
		return this.omen.blockLog.page(area, query.filter(reveals).or(second.filter(reveals)), skip, limit);
	}

	private @Nullable BlockPos otherHalf(LogQuery query) {
		ServerLevel level = this.omen.server.getLevel(query.world());

		if (level == null || level.getChunkSource().getChunkNow(query.pos().getX() >> 4, query.pos().getZ() >> 4) == null) {
			return null;
		}

		BlockState state = level.getBlockState(query.pos());
		return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
			? query.pos().relative(ChestBlock.getConnectedDirection(state)) : null;
	}
}
