package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.movement.MovementService;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * NUL-15: the fight against one named commander. The commander itself is a {@link NullMember} with this fight as its boss, and
 * goes into stasis between two phases. This knows the phases, the bar at the top, and who has to get the reward.
 */
public final class NullBoss {
	private static final int HEALTH_PER_HEART = 2;
	private static final int TICKS_PER_SECOND = 20;
	private static final int SHOW_EVERY = 5;
	/** From how far away players see the bar. */
	private static final double SEEN_FROM = 96;

	private final OmenServer omen;
	private final NullArmy army;
	/** The raid that it came with, or null when it came by itself. */
	private final @Nullable NullRaid raid;
	/** How it fights in each phase. */
	private final List<NullStyle> phases;
	private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
	/** The half hearts that each player took off. */
	private final Map<UUID, Float> damage = new HashMap<>();
	private @Nullable UUID lastHitter;
	private @Nullable NullMember member;
	/** Starting at 0. */
	private int phase;
	/** For how long no player has been near, in ticks. */
	private int alone;
	private boolean over;

	NullBoss(OmenServer omen, NullArmy army, @Nullable NullRaid raid) {
		this.omen = omen;
		this.army = army;
		this.raid = raid;
		List<NullStyle> wanted = omen.settings.get(NullBossSettings.PHASES);
		this.phases = wanted.isEmpty() ? List.of(NullStyle.BASIC) : wanted;
	}

	void begins(NullMember member) {
		this.member = member;
		this.army.tellEveryone(Text.tr("null.boss.comes", "%s has come", this.name()).withStyle(ChatFormatting.DARK_PURPLE));
		this.near().forEach(player -> Announcements.play(player, SoundEvents.WITHER_SPAWN, 0.8F, 0.7F));
		this.show();
	}

	private MutableComponent name() {
		return Text.plain(this.member == null ? "" : this.member.name());
	}

	/** Its body while it can be fought and followed, or null. */
	@Nullable ServerPlayer body() {
		ServerPlayer body = this.member == null ? null : this.member.body();
		return body == null || !body.isAlive() ? null : body;
	}

	// Phases

	NullStyle style() {
		return this.phases.get(this.phase);
	}

	/** If it comes back once more after this phase. */
	boolean hasNext() {
		return this.phase + 1 < this.phases.size();
	}

	/** This phase is beaten. Gives how it fights in the next one. */
	NullStyle next(ServerPlayer body) {
		this.phase++;
		Component text = Text.bad(this.hasNext() ? Text.tr("null.boss.next", "Phase %s of %s is next", this.phase + 1, this.phases.size()) : Text.tr("null.boss.last", "The last phase is next"));

		for (ServerPlayer player : this.near()) {
			Announcements.play(player, SoundEvents.WITHER_HURT, 0.8F, 0.6F);
			player.displayClientMessage(text, true);
		}

		this.omen.views.changed();
		return this.style();
	}

	/** Gives its body the health of a boss, and what it has in the last phase. */
	void prepare(ServerPlayer body) {
		AttributeInstance health = body.getAttribute(Attributes.MAX_HEALTH);

		if (health != null) {
			health.setBaseValue(this.omen.settings.get(NullBossSettings.HEARTS) * HEALTH_PER_HEART);
		}

		if (!this.hasNext()) {
			this.omen.settings.get(NullBossSettings.EFFECTS).forEach(effect -> body.addEffect(effect.create()));
		}
	}

	// Who it fights

	private static boolean isPlaying(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && !player.isCreative() && !IdentityService.isHidden(player);
	}

	/** Every player who is near one of its side or near the boss itself, the closest first. */
	List<LivingEntity> enemies(NullMember one) {
		ServerPlayer body = one.body();

		if (body == null) {
			return List.of();
		}

		double range = this.omen.settings.get(NullBossSettings.RANGE);
		Vec3 centre = this.place();
		return this.omen.server.getPlayerList().getPlayers().stream()
			.filter(player -> player.level() == body.level() && isPlaying(player) && (player.closerThan(body, range) || player.position().closerThan(centre, range)) && !this.army.spares(one, player))
			.sorted(Comparator.comparingDouble(player -> player.distanceToSqr(body)))
			.map(player -> (LivingEntity) player).toList();
	}

	/** Where it is, or where it comes back. */
	private Vec3 place() {
		ServerPlayer body = this.body();
		return body != null ? body.position() : this.member == null ? Vec3.ZERO : this.member.post();
	}

	private List<ServerPlayer> near() {
		Vec3 centre = this.place();
		return this.member == null ? List.of()
			: this.omen.server.getPlayerList().getPlayers().stream().filter(player -> player.level() == this.member.level() && player.position().closerThan(centre, SEEN_FROM)).toList();
	}

	/** A player hurt it, also with their null members, pets or wolves. */
	void hit(ServerPlayer player, float damage) {
		this.damage.merge(player.getUUID(), damage, Float::sum);
		this.lastHitter = player.getUUID();
	}

	// Ticking

	void tick() {
		if (this.over || this.member == null) {
			return;
		}

		// Not right when it happens, because the hit is not over then.
		if (this.member.wasKilled()) {
			this.gone();
			return;
		}

		long now = this.omen.scheduler.now();

		if (now % SHOW_EVERY == 0) {
			this.show();
		}

		if (now % TICKS_PER_SECOND == 0) {
			long leaves = this.omen.settings.get(NullBossSettings.LEAVES);
			this.alone = this.near().isEmpty() ? this.alone + TICKS_PER_SECOND : 0;

			if (this.raid == null && leaves > 0 && this.alone >= MovementService.ticks(leaves)) {
				this.army.leave(this.member);
			}
		}
	}

	private void show() {
		ServerPlayer body = this.body();
		long away = this.member == null ? 0 : this.member.secondsAway();
		Component phase = this.phases.size() == 1 ? this.name() : Text.tr("null.boss.phase", "%s, phase %s of %s", this.name(), this.phase + 1, this.phases.size());
		this.bar.setName(away > 0 ? Text.tr("null.boss.returns", "%s comes back in %s seconds", this.name(), away) : phase);
		this.bar.setProgress(body == null ? 0 : Math.clamp(body.getHealth() / body.getMaxHealth(), 0, 1));
		this.bar.setColor(this.hasNext() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
		List<ServerPlayer> near = this.near();
		// Someone who died has a new body, and the old one does not get anything anymore.
		List.copyOf(this.bar.getPlayers()).stream().filter(player -> !near.contains(player)).forEach(this.bar::removePlayer);
		near.forEach(this.bar::addPlayer);
	}

	void left(ServerPlayer player) {
		this.bar.removePlayer(player);
	}

	/** For the page of admins. */
	public Component describe() {
		ServerPlayer body = this.body();
		return Text.tr("null.boss.state", "%s: phase %s of %s (%s), %s of %s hearts", this.name(), this.phase + 1, this.phases.size(), this.style().displayName(),
			body == null ? 0 : (int) Math.ceil(body.getHealth() / HEALTH_PER_HEART), this.omen.settings.get(NullBossSettings.HEARTS));
	}

	// The end

	/** It is gone for good, dead or not. Only the first call counts, so there is never more than one reward. */
	void gone() {
		if (this.over || this.member == null) {
			return;
		}

		this.over = true;
		this.bar.removeAllPlayers();
		// Whoever kills it while it leaves did not beat all of its phases.
		boolean beaten = this.member.wasKilled() && !this.hasNext() && !this.member.isLeaving() && !this.member.isDoomed();

		if (beaten) {
			this.army.rewards.beaten(this.name(), this.winners(), this.near());
		} else {
			this.army.tellEveryone(Text.tr("null.boss.gone", "%s is gone, and nobody beat it", this.name()).withStyle(ChatFormatting.GRAY));
		}

		this.army.bossOver(this);
	}

	private List<UUID> winners() {
		List<UUID> all = this.damage.entrySet().stream().sorted(Map.Entry.<UUID, Float>comparingByValue().reversed()).map(Map.Entry::getKey).toList();
		return switch (this.omen.settings.get(NullBossSettings.WINNER)) {
			case EVERYONE -> all;
			case LAST_HIT -> this.lastHitter == null ? List.of() : List.of(this.lastHitter);
			case MOST_DAMAGE -> all.stream().limit(1).toList();
		};
	}

	/** Without a word, because the world closes. */
	void close() {
		this.over = true;
		this.bar.removeAllPlayers();
	}
}
