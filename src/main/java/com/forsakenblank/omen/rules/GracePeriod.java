package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonObject;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;

import org.jspecify.annotations.Nullable;

/** RUL-10: for a while, players cannot hurt each other. The time only runs while the server does. */
public final class GracePeriod implements Savable {
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	/** How often the time that is left is saved, in ticks. */
	private static final int SAVE_INTERVAL = 600;

	private final OmenServer omen;
	private final JsonFile file;
	private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
	/** In ticks. 0 when there is none. */
	private long left;
	private long whole;

	public GracePeriod(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("grace.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				this.left = json.get("left").getAsLong();
				this.whole = Math.max(this.left, json.get("whole").getAsLong());
			} catch (RuntimeException e) {
				this.left = 0;
				this.file.keepBroken();
			}
		}
	}

	/** Call this while the game starts. */
	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			ServerPlayer attacker = playerBehind(source.getEntity());

			if (attacker == null || !protects(attacker, victim)) {
				return true;
			}

			attacker.displayClientMessage(Text.bad(Text.tr("grace.no_fighting", "Grace period: players cannot hurt each other yet.")), true);
			return false;
		});
	}

	public boolean isOn() {
		return this.left > 0;
	}

	/** In milliseconds. */
	public long left() {
		return this.left * MILLISECONDS_PER_TICK;
	}

	/** Whose fault something is, also when a wolf or an arrow did it. */
	private static @Nullable ServerPlayer playerBehind(@Nullable Entity entity) {
		return switch (entity) {
			case ServerPlayer player -> player;
			case Projectile projectile -> projectile.getOwner() instanceof ServerPlayer player ? player : null;
			case AreaEffectCloud cloud -> cloud.getOwner() instanceof ServerPlayer player ? player : null;
			case OwnableEntity pet -> pet.getRootOwner() instanceof ServerPlayer player ? player : null;
			case null, default -> null;
		};
	}

	private static boolean protects(ServerPlayer attacker, LivingEntity victim) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen != null && omen.grace.isOn() && victim instanceof ServerPlayer && victim != attacker;
	}

	/** Poison and other bad effects of a potion that another player threw are damage too. */
	public static boolean stopsEffect(LivingEntity victim, MobEffectInstance effect, @Nullable Entity source) {
		if (source == null || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) {
			return false;
		}

		ServerPlayer attacker = playerBehind(source);
		return attacker != null && protects(attacker, victim);
	}

	/** Also starts over when there is one already. */
	public void start(Actor actor, long milliseconds) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.GRACE);
		String before = this.isOn() ? DurationType.secondsLeft(this.left()) + " left" : "off";
		this.whole = Math.max(TICKS_PER_SECOND, milliseconds / MILLISECONDS_PER_TICK);
		this.left = this.whole;
		this.changed();
		this.omen.audit.record(actor, "grace period start", "everyone", before, DurationType.text(milliseconds));

		if (this.omen.settings.get(RuleSettings.GRACE_POPUP)) {
			Announcements.title(this.omen,
				Text.tr("grace.started", "Grace period").withStyle(ChatFormatting.GREEN),
				Text.tr("grace.started.under", "Players cannot hurt each other for %s", DurationType.text(milliseconds)),
				SoundEvents.PLAYER_LEVELUP, 1);
		}
	}

	public void stop(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.GRACE);

		if (!this.isOn()) {
			throw new RefusedException(Text.tr("grace.not_on", "There is no grace period right now."));
		}

		this.omen.audit.record(actor, "grace period stop", "everyone", DurationType.secondsLeft(this.left()) + " left", "off");
		this.end();
	}

	private void end() {
		this.left = 0;
		this.changed();

		if (this.omen.settings.get(RuleSettings.GRACE_POPUP)) {
			Announcements.title(this.omen,
				Text.tr("grace.ended", "Grace period is over").withStyle(ChatFormatting.RED),
				Text.tr("grace.ended.under", "Players can hurt each other again"),
				SoundEvents.RAID_HORN.value(), 1);
		}
	}

	private void changed() {
		this.omen.saves.changed(this);
		this.omen.views.changed();
		this.showBar();
	}

	public void tick() {
		if (!this.isOn()) {
			return;
		}

		this.left--;

		if (this.left == 0) {
			this.end();
			return;
		}

		if (this.left % TICKS_PER_SECOND == 0) {
			this.showBar();
			// The page in the UI counts along.
			this.omen.views.changed();
		}

		if (this.left % SAVE_INTERVAL == 0) {
			this.omen.saves.changed(this);
		}
	}

	private void showBar() {
		if (!this.isOn()) {
			this.bar.removeAllPlayers();
			return;
		}

		this.bar.setName(Text.tr("grace.bar", "Grace period: %s", DurationType.secondsLeft(this.left())));
		this.bar.setProgress(Math.clamp((float) this.left / this.whole, 0, 1));
		Set<ServerPlayer> online = new HashSet<>(this.omen.server.getPlayerList().getPlayers());
		// Someone who died has a new body, and the old one does not get anything anymore.
		List.copyOf(this.bar.getPlayers()).stream().filter(player -> !online.contains(player)).forEach(this.bar::removePlayer);
		online.forEach(this.bar::addPlayer);
	}

	public void left(ServerPlayer player) {
		this.bar.removePlayer(player);
	}

	/** Keeps the exact time. */
	public void stopping() {
		if (this.isOn()) {
			this.omen.saves.changed(this);
		}
	}

	@Override
	public void save() {
		JsonObject json = new JsonObject();
		json.addProperty("left", this.left);
		json.addProperty("whole", this.whole);
		this.file.save(json);
	}
}
