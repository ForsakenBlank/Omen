package com.forsakenblank.omen.moderation;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.log.PunishmentEntry;
import com.forsakenblank.omen.log.PunishmentLog;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import org.jspecify.annotations.Nullable;

/** MOD-05: warnings, mutes, kicks and bans. Bans go in Minecraft's own list, so that they also work without Omen. */
public final class Punishments {
	/** A time of 0 means that it does not end by itself. */
	public static final DurationType TIME = new DurationType(1000, 3650L * 24 * 60 * 60 * 1000);
	public static final String FOREVER = "forever";
	public static final int MAX_REASON = 200;

	public final PunishmentLog log;
	private final OmenServer omen;

	public Punishments(OmenServer omen) {
		this.omen = omen;
		this.log = new PunishmentLog(omen);
	}

	/** Call this while the game starts. */
	public static void register() {
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, chat) -> {
			OmenServer omen = OmenServer.get();

			if (omen == null || !omen.punishments.isMuted(sender.getUUID())) {
				return true;
			}

			sender.sendSystemMessage(Text.bad(omen.punishments.muteMessage(sender.getUUID())));
			return false;
		});
	}

	/** Reads a time such as 10m, or "forever". */
	public static long time(String typed) throws RefusedException {
		return typed.equalsIgnoreCase(FOREVER) ? 0 : TIME.parse(typed);
	}

	// What counts now

	/** The mute of a player, or null when they can chat. */
	public @Nullable Mute mute(UUID player) {
		Mute mute = this.omen.players.get(player).mute;
		return mute == null || mute.isOver() || this.omen.permissions.isOwner(player) ? null : mute;
	}

	public boolean isMuted(UUID player) {
		return this.mute(player) != null;
	}

	public Component muteMessage(UUID player) {
		Mute mute = this.mute(player);

		if (mute == null) {
			return Component.empty();
		}

		MutableComponent text = mute.until() == 0
			? Text.tr("punish.muted", "You are muted and cannot chat.")
			: Text.tr("punish.muted_for", "You are muted and cannot chat for %s.", DurationType.secondsLeft(Math.max(0, mute.until() - System.currentTimeMillis())));
		return withReason(text, mute.reason());
	}

	/** The ban of a player by an admin, or null. A ban for being out of lives is something else. */
	public @Nullable UserBanListEntry ban(NameAndId player) {
		UserBanListEntry entry = this.bans().get(player);
		boolean over = entry != null && entry.getExpires() != null && entry.getExpires().before(new Date());
		return entry == null || over || LivesService.isOwnBan(entry) ? null : entry;
	}

	private UserBanList bans() {
		return this.omen.server.getPlayerList().getBans();
	}

	private static Component withReason(Component text, String reason) {
		return reason.isEmpty() ? text : Component.empty().append(text).append(" ").append(Text.tr("punish.reason", "Reason: %s", reason));
	}

	// Punishing

	private void requireCan(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PUNISH);

		if (this.omen.permissions.isOwner(target.id())) {
			throw new RefusedException(Text.tr("punish.owner", "The owner cannot be warned, muted, kicked or banned."));
		}

		if (actor.is(target.id())) {
			throw new RefusedException(Text.tr("punish.self", "You cannot do this to yourself."));
		}
	}

	private @Nullable ServerPlayer online(NameAndId target) {
		return this.omen.server.getPlayerList().getPlayer(target.id());
	}

	private void record(Actor actor, PunishmentEntry.Kind kind, NameAndId target, long length, String reason, String action, String before, String after) {
		this.log.record(new PunishmentEntry(Instant.now().truncatedTo(ChronoUnit.SECONDS), kind, target.id().toString(), target.name(), actor.name(), length, reason));
		this.omen.audit.record(actor, action, target.name(), before, after + (reason.isEmpty() ? "" : (after.isEmpty() ? "" : ", ") + "reason: " + reason));
	}

	private static String lengthText(long length) {
		return length == 0 ? FOREVER : DurationType.text(length);
	}

	/** Someone who is not here gets it when they join. */
	public void warn(Actor actor, NameAndId target, String reason) throws RefusedException {
		this.requireCan(actor, target);

		if (reason.isBlank()) {
			throw new RefusedException(Text.tr("punish.no_reason", "A warning needs a reason."));
		}

		ServerPlayer player = this.online(target);

		if (player == null) {
			PlayerData data = this.omen.players.get(target.id());
			data.warnings.add(reason);
			this.omen.players.changed(data);
		} else {
			showWarning(player, reason);
		}

		this.record(actor, PunishmentEntry.Kind.WARN, target, 0, reason, "warn", "", "");
	}

	private static void showWarning(ServerPlayer player, String reason) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 80, 15));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(reason)));
		player.connection.send(new ClientboundSetTitleTextPacket(Text.tr("punish.warned.title", "Warning").withStyle(ChatFormatting.RED)));
		player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.ANVIL_LAND), SoundSource.MASTER,
			player.getX(), player.getY(), player.getZ(), 0.6F, 1, player.getRandom().nextLong()));
		player.sendSystemMessage(Text.bad(Text.tr("punish.warned", "You got a warning from an admin: %s", reason)));
	}

	/** @param length in milliseconds, or 0 when it does not end by itself */
	public void mute(Actor actor, NameAndId target, long length, String reason) throws RefusedException {
		this.requireCan(actor, target);
		String before = this.isMuted(target.id()) ? "muted" : "can chat";
		PlayerData data = this.omen.players.get(target.id());
		data.mute = new Mute(actor.name(), reason, length == 0 ? 0 : System.currentTimeMillis() + length);
		this.omen.players.changed(data);
		this.record(actor, PunishmentEntry.Kind.MUTE, target, length, reason, "mute", before, lengthText(length));
		ServerPlayer player = this.online(target);

		if (player != null) {
			player.sendSystemMessage(Text.bad(this.muteMessage(target.id())));
		}
	}

	public void unmute(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PUNISH);

		if (!this.isMuted(target.id())) {
			throw new RefusedException(Text.tr("punish.not_muted", "%s is not muted.", target.name()));
		}

		if (actor.is(target.id())) {
			throw new RefusedException(Text.tr("punish.self", "You cannot do this to yourself."));
		}

		PlayerData data = this.omen.players.get(target.id());
		data.mute = null;
		this.omen.players.changed(data);
		this.record(actor, PunishmentEntry.Kind.UNMUTE, target, 0, "", "unmute", "muted", "can chat");
		ServerPlayer player = this.online(target);

		if (player != null) {
			player.sendSystemMessage(Text.tr("punish.unmuted_you", "You can chat again."));
		}
	}

	public void kick(Actor actor, NameAndId target, String reason) throws RefusedException {
		this.requireCan(actor, target);
		ServerPlayer player = this.online(target);

		if (player == null || !this.omen.identity.mayKnow(actor.player(), player)) {
			throw new RefusedException(Text.tr("player.offline", "%s is not online.", target.name()));
		}

		this.record(actor, PunishmentEntry.Kind.KICK, target, 0, reason, "kick", "", "");
		player.connection.disconnect(withReason(Text.tr("punish.kicked", "You were kicked by an admin."), reason));
	}

	/** @param length in milliseconds, or 0 when it does not end by itself */
	public void ban(Actor actor, NameAndId target, long length, String reason) throws RefusedException {
		this.requireCan(actor, target);
		String before = this.ban(target) == null ? "not banned" : "banned";
		Date until = length == 0 ? null : new Date(System.currentTimeMillis() + length);
		// Without a reason, Minecraft shows its own text for that.
		this.bans().add(new UserBanListEntry(target, new Date(), actor.name(), until, reason.isEmpty() ? null : reason));
		this.record(actor, PunishmentEntry.Kind.BAN, target, length, reason, "ban", before, lengthText(length));
		ServerPlayer player = this.online(target);

		if (player != null) {
			player.connection.disconnect(withReason(length == 0
				? Text.tr("punish.banned", "You are banned from this server.")
				: Text.tr("punish.banned_for", "You are banned from this server for %s.", DurationType.text(length)), reason));
		}
	}

	public void unban(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.PUNISH);

		if (this.ban(target) == null) {
			UserBanListEntry entry = this.bans().get(target);
			throw new RefusedException(entry != null && LivesService.isOwnBan(entry)
				? Text.tr("punish.lives_ban", "%s is banned because they are out of lives. Give them a life instead.", target.name())
				: Text.tr("punish.not_banned", "%s is not banned.", target.name()));
		}

		this.bans().remove(target);
		this.record(actor, PunishmentEntry.Kind.UNBAN, target, 0, "", "unban", "banned", "not banned");
	}

	public void joined(ServerPlayer player) {
		PlayerData data = this.omen.players.get(player.getUUID());

		if (data.mute != null && data.mute.isOver()) {
			data.mute = null;
			this.omen.players.changed(data);
		}

		if (!data.warnings.isEmpty()) {
			List.copyOf(data.warnings).forEach(reason -> showWarning(player, reason));
			data.warnings.clear();
			this.omen.players.changed(data);
		}
	}

	// For showing it

	/** One line of the history in words. */
	public static Component describe(PunishmentEntry entry) {
		String name = entry.targetName();
		String by = entry.by();
		Component what = switch (entry.kind()) {
			case WARN -> Text.tr("punish.log.warn", "%s was warned by %s", name, by);
			case MUTE -> entry.length() == 0
				? Text.tr("punish.log.mute", "%s was muted by %s until someone ends it", name, by)
				: Text.tr("punish.log.mute_for", "%s was muted by %s for %s", name, by, DurationType.text(entry.length()));
			case KICK -> Text.tr("punish.log.kick", "%s was kicked by %s", name, by);
			case BAN -> entry.length() == 0
				? Text.tr("punish.log.ban", "%s was banned by %s until someone ends it", name, by)
				: Text.tr("punish.log.ban_for", "%s was banned by %s for %s", name, by, DurationType.text(entry.length()));
			case UNMUTE -> Text.tr("punish.log.unmute", "%s was unmuted by %s", name, by);
			case UNBAN -> Text.tr("punish.log.unban", "%s was unbanned by %s", name, by);
		};
		return entry.reason().isEmpty() ? what : Component.empty().append(what).append(": " + entry.reason());
	}
}
