package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.Audience;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.movement.MovementService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** NUL-10: null members that come in waves and attack a player, a group, or whoever is at a place. Nobody leads them, so they go for the closest target by themselves. */
public final class NullRaid {
	private static final int TICKS_PER_SECOND = 20;
	/** Whoever is this close to a place that is attacked is one of the targets from then on. */
	private static final double AT_PLACE = 48;
	/** Further away than this from the place counts as being away. */
	private static final double LEFT_PLACE = 96;
	/** Someone who is away for this long is out, in ticks. */
	private static final int OUT_AFTER = 30 * TICKS_PER_SECOND;
	/** When nobody comes to a place at all, it is over after this. */
	private static final int NOBODY_AFTER = 5 * 60 * TICKS_PER_SECOND;
	/** How far around their target they arrive. */
	private static final int DISTANCE = 12;
	private static final TicketType TICKET = TicketType.ENDER_PEARL;
	private static final int TICKET_RADIUS = 3;

	/**
	 * How a raid goes.
	 *
	 * @param force who comes with every wave
	 * @param boss  if the boss (NUL-15) comes with the last one
	 * @param pause between two waves, in milliseconds
	 */
	public record Plan(int waves, NullForce force, boolean boss, long pause, NullArrival arrival) {
		public static Plan normal(OmenServer omen) {
			Map<NullStyle, Integer> styles = new EnumMap<>(NullStyle.class);
			NullSettings.RAID_STYLES.forEach((style, setting) -> styles.put(style, omen.settings.get(setting)));
			return new Plan(omen.settings.get(NullSettings.RAID_WAVES), new NullForce(omen.settings.get(NullSettings.RAID_SOLDIERS), omen.settings.get(NullSettings.RAID_COMMANDERS), styles),
				omen.settings.get(NullSettings.RAID_BOSS), omen.settings.get(NullSettings.RAID_PAUSE), omen.settings.get(NullSettings.RAID_ARRIVAL));
		}

		/** How many come at once. */
		int size() {
			return this.force.size() + (this.boss ? 1 : 0);
		}
	}

	/** Who is attacked. Exactly one of both is there. */
	public record Goal(@Nullable Audience group, @Nullable Place place) {
	}

	public record Place(ServerLevel level, Vec3 where) {
	}

	private final OmenServer omen;
	private final NullArmy army;
	private final Goal goal;
	private final Plan plan;
	private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
	/** Everyone who is or was a target. */
	private final Set<UUID> targets = new LinkedHashSet<>();
	/** Who died since it started. */
	private final Set<UUID> fallen = new HashSet<>();
	/** For how long targets have been away, in ticks. */
	private final Map<UUID, Integer> away = new HashMap<>();
	private int wave;
	/** How many came with the wave of now. */
	private int came;
	/** When the next wave comes, or -1 while one is here. */
	private long nextAt;
	private int alone;
	private boolean over;

	NullRaid(OmenServer omen, NullArmy army, Goal goal, Plan plan) {
		this.omen = omen;
		this.army = army;
		this.goal = goal;
		this.plan = plan;
		this.nextAt = omen.scheduler.now() + 1;
		this.findTargets();
	}

	// Targets

	private @Nullable ServerPlayer online(UUID id) {
		return this.omen.server.getPlayerList().getPlayer(id);
	}

	/** Whoever joins the group or comes to the place later is a target too. */
	private void findTargets() {
		List<ServerPlayer> found = this.goal.group != null ? this.goal.group.players(this.omen)
			: this.omen.server.getPlayerList().getPlayers().stream().filter(player -> this.isAtPlace(player, AT_PLACE) && isPlaying(player) && !IdentityService.isHidden(player)).toList();
		found.forEach(player -> this.targets.add(player.getUUID()));
	}

	/** Players in creative mode cannot be hurt, so they do not defend a place. */
	private static boolean isPlaying(ServerPlayer player) {
		return !player.isSpectator() && !player.isCreative();
	}

	private boolean isAtPlace(ServerPlayer player, double range) {
		Place place = this.goal.place;
		return place != null && player.level() == place.level && player.position().closerThan(place.where, range);
	}

	boolean hasTargets() {
		return !this.targets.isEmpty();
	}

	/** If someone can be attacked right now. */
	private boolean isThere(@Nullable ServerPlayer player) {
		return player != null && player.isAlive() && !player.isSpectator() && !this.fallen.contains(player.getUUID()) && !this.omen.lives.isOut(player.getUUID())
			&& (this.goal.place == null || this.isAtPlace(player, LEFT_PLACE));
	}

	/** Everyone who can be attacked now and is not hidden. */
	private List<ServerPlayer> there() {
		return this.targets.stream().map(this::online).filter(player -> this.isThere(player) && !IdentityService.isHidden(player)).toList();
	}

	/** Who one of them goes for: the closest one, also in another world. Null when there is nobody right now. */
	@Nullable LivingEntity prey(NullMember member) {
		ServerPlayer body = member.body();
		return this.there().stream()
			.min(Comparator.comparingDouble(target -> body == null || target.level() != body.level() ? Double.MAX_VALUE : target.distanceToSqr(body)))
			.orElse(null);
	}

	/** Who one of them fights, the closest first. */
	List<LivingEntity> enemies(NullMember member) {
		ServerPlayer body = member.body();
		return body == null ? List.of() : this.there().stream().filter(target -> target.level() == body.level())
			.sorted(Comparator.comparingDouble(target -> target.distanceToSqr(body)))
			.map(target -> (LivingEntity) target).toList();
	}

	void died(ServerPlayer player) {
		if (this.targets.contains(player.getUUID())) {
			this.fallen.add(player.getUUID());
		}
	}

	// Going on

	private int alive() {
		return (int) this.army.members().stream().filter(member -> member.raid() == this && this.army.leaderIdOf(member) == null).count();
	}

	void tick() {
		long now = this.omen.scheduler.now();

		if (now % TICKS_PER_SECOND == 0) {
			this.findTargets();
			this.countAway();
			this.keepLoaded();
			this.checkEnd();
		}

		if (this.over) {
			return;
		}

		if (this.nextAt >= 0 && now >= this.nextAt) {
			this.comes();
		} else if (this.nextAt < 0 && this.alive() == 0) {
			if (this.wave >= this.plan.waves) {
				this.end(false);
				return;
			}

			this.nextAt = now + MovementService.ticks(this.plan.pause);
			this.omen.views.changed();
		}

		if (now % TICKS_PER_SECOND == 0) {
			this.showBar();
		}
	}

	private void countAway() {
		for (UUID id : this.targets) {
			if (this.fallen.contains(id)) {
				continue;
			}

			if (this.isThere(this.online(id))) {
				this.away.remove(id);
			} else {
				this.away.merge(id, TICKS_PER_SECOND, Integer::sum);
			}
		}

		this.alone = this.targets.isEmpty() ? this.alone + TICKS_PER_SECOND : 0;
	}

	/** Nobody else keeps a place loaded where no player is. */
	private void keepLoaded() {
		Place place = this.goal.place;

		if (place != null) {
			place.level.getChunkSource().addTicketWithRadius(TICKET, new ChunkPos(BlockPos.containing(place.where)), TICKET_RADIUS);
		}
	}

	private void checkEnd() {
		boolean lost = this.targets.isEmpty() ? this.alone >= NOBODY_AFTER
			: this.targets.stream().allMatch(id -> this.fallen.contains(id) || this.away.getOrDefault(id, 0) >= OUT_AFTER);

		if (lost) {
			this.end(true);
		}
	}

	private void comes() {
		List<ServerPlayer> there = this.there();
		Place place = this.goal.place;

		// They wait until there is someone to attack, and room for them.
		if (place == null && there.isEmpty() || this.army.room() == 0) {
			this.nextAt = this.omen.scheduler.now() + TICKS_PER_SECOND;
			return;
		}

		this.wave++;
		this.nextAt = -1;
		ServerLevel level = place != null ? place.level : there.getFirst().level();
		Vec3 centre = place != null ? place.where : there.getFirst().position();
		// Before the others, so that there is room for it.
		NullMember boss = this.plan.boss && this.wave == this.plan.waves ? this.army.raidBoss(this, level, centre) : null;
		List<NullMember> all = this.army.muster(NullCall.of(this), this.plan.force, level, centre);

		if (boss != null) {
			all.addFirst(boss);
		}

		this.came = all.size();

		for (int i = 0; i < all.size(); i++) {
			// Spread over everyone who is attacked.
			ServerPlayer target = place != null ? null : there.get(i % there.size());
			this.army.send(all.get(i), target == null ? level : target.level(), target == null ? place.where : target.position(), DISTANCE, this.plan.arrival);
		}

		for (ServerPlayer player : there) {
			Announcements.play(player, SoundEvents.RAID_HORN.value(), 1, 0.7F);
			player.sendSystemMessage(Text.bad(this.plan.waves == 1 ? Text.tr("null.raid.comes", "Null is here") : Text.tr("null.raid.wave", "Null is here: wave %s of %s", this.wave, this.plan.waves)));
		}

		this.omen.views.changed();
	}

	// Showing it

	/** Everyone sees it, so nobody is named in it. */
	private Component state() {
		return this.nextAt >= 0
			? Text.tr("null.raid.next", "Null raid: wave %s of %s comes in %s seconds", this.wave + 1, this.plan.waves, Math.max(1, Math.ceilDiv(this.nextAt - this.omen.scheduler.now(), TICKS_PER_SECOND)))
			: Text.tr("null.raid.left", "Null raid: wave %s of %s, %s left", this.wave, this.plan.waves, this.alive());
	}

	private void showBar() {
		this.bar.setName(this.state());
		this.bar.setProgress(this.nextAt >= 0 ? 0 : Math.clamp((float) this.alive() / Math.max(1, this.came), 0, 1));
		Set<ServerPlayer> online = new HashSet<>(this.omen.server.getPlayerList().getPlayers());
		// Someone who died has a new body, and the old one does not get anything anymore.
		List.copyOf(this.bar.getPlayers()).stream().filter(player -> !online.contains(player)).forEach(this.bar::removePlayer);
		online.forEach(this.bar::addPlayer);
		this.omen.views.changed();
	}

	void left(ServerPlayer player) {
		this.bar.removePlayer(player);
	}

	/** Who is attacked. The name of a player is one that everyone reads as they know them. */
	private Component name() {
		if (this.goal.group == null) {
			return Text.tr("null.raid.place", "a place");
		}

		ServerPlayer only = this.goal.group.kind() == Audience.Kind.PLAYER ? this.online(UUID.fromString(this.goal.group.id())) : null;
		return only == null ? this.goal.group.describe() : only.getDisplayName();
	}

	/** For the page of admins. */
	public Component describe() {
		return Component.empty().append(this.state()).append(". ").append(Text.tr("null.raid.targets", "Targets: %s, out: %s", this.targets.size(),
			(int) this.targets.stream().filter(id -> this.fallen.contains(id) || this.away.getOrDefault(id, 0) >= OUT_AFTER).count()));
	}

	void announceStart() {
		this.tellAll(Text.tr("null.raid.started", "A Null raid on %s has started", this.name()));
		this.showBar();
	}

	private void tellAll(Component text) {
		this.omen.server.getPlayerList().broadcastSystemMessage(text.copy().withStyle(ChatFormatting.LIGHT_PURPLE), false);
	}

	// Ending

	private void end(boolean lost) {
		List<ServerPlayer> hear = new ArrayList<>(this.targets.stream().map(this::online).filter(player -> player != null).toList());
		this.tellAll(lost ? Text.tr("null.raid.lost", "The Null raid is over. Null won") : Text.tr("null.raid.won", "The Null raid is over. Null was beaten"));
		hear.forEach(player -> Announcements.play(player, lost ? SoundEvents.WITHER_SPAWN : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7F, 1));
		this.close();
	}

	void stopped() {
		this.tellAll(Text.tr("null.raid.stopped", "The Null raid was stopped"));
		this.close();
	}

	/** Without a word. Who was taken over by the Totem of Null stays with whoever has it. */
	void close() {
		if (this.over) {
			return;
		}

		this.over = true;
		this.bar.removeAllPlayers();
		this.army.raidOver(this);
	}
}
