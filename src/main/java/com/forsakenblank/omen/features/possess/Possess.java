package com.forsakenblank.omen.features.possess;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;
import com.forsakenblank.omen.weapon.Explosive;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** ABL-13: goes inside of a mob and controls it. Who is inside of what is in {@link PossessService}, and how it works in {@link Possession}. */
public final class Possess extends Ability {
	private static final int MAX_MOBS = 256;
	private static final int HOSTILE = 2;
	private static final int LARGE = 3;
	/** In blocks. A ravager has 8 of them, an iron golem 5, and a horse or polar bear 3. */
	private static final double LARGE_VOLUME = 4;
	private static final float AIM = 0.3F;

	private final Setting<Integer> range = this.setting(Setting.of("range", new WholeType(1, 64), 10)
		.name("Range")
		.describe("How many blocks away the mob can be."));
	private final List<Setting<Long>> times = List.of(this.time(1, 20), this.time(2, 40), this.time(3, 60));
	final Setting<Double> heartsLost = this.setting(Setting.of("hearts_lost", new DecimalType(0, 100), 3.0)
		.name("Hearts lost when the mob dies")
		.describe("How many hearts the player loses when the mob dies while they are inside. They always keep half a heart."));
	private final Setting<List<EntityType<?>>> banned = this.setting(Setting.of("banned_mobs", ListType.entities(MAX_MOBS), List.<EntityType<?>>of(EntityType.WARDEN))
		.name("Mobs that are not allowed")
		.describe("Nobody can go inside of these. The Ender Dragon and the Wither never work."));

	public Possess() {
		super(FeatureInfo.of("possess", "Possess", Items.SOUL_LANTERN)
			.describe("Go inside the mob you look at and control it. 1: peaceful mobs. 2: also hostile mobs. 3: also large mobs. Hold sneak to get out.")
			.levels(3, 3)
			.needsClient()
			.command("possess"), true);
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Time at level " + level)
			.describe("How long the player can stay inside."));
	}

	@Override
	protected long ownTime(Activation activation) {
		return activation.setting(this.times.get(activation.level() - 1));
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator() || player.isSleeping()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		Mob mob = this.target(activation);

		if (mob == null) {
			throw new RefusedException(Text.tr("possess.nobody", "Look at a mob that is at most %s blocks away.", activation.setting(this.range)));
		}

		Component refusal = this.refusal(activation, mob);

		if (refusal != null) {
			throw new RefusedException(refusal);
		}

		activation.omen().arenas.requireWorksAt(player, mob.position(), this);
		activation.omen().arenas.requireMove(player, player.position(), mob.position());
	}

	/** The mob that a player looks at, with nothing in between. */
	private @Nullable Mob target(Activation activation) {
		ServerPlayer player = activation.player();
		Vec3 from = player.getEyePosition();
		Vec3 way = player.getLookAngle().scale(activation.setting(this.range));
		HitResult wall = player.level().clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, from, wall.getLocation(),
			player.getBoundingBox().expandTowards(way).inflate(1), entity -> isSeen(activation.omen(), player, entity), AIM);
		// One that somebody is in already must not be told apart from nothing at all. The same goes for a player who only looks like a mob.
		return hit != null && hit.getEntity() instanceof Mob mob && !PossessService.isPossessed(mob) ? mob : null;
	}

	/** Someone who is hidden must not be in the way, because that would tell that they are here. */
	private static boolean isSeen(OmenServer omen, ServerPlayer player, Entity entity) {
		return entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator()
			&& !(entity instanceof ServerPlayer other && !omen.identity.mayKnow(player, other)) && !omen.smoke.isBetween(player, entity);
	}

	/** Why nobody can go inside of a mob, or only with a higher level. Null when it works. */
	private @Nullable Component refusal(Activation activation, Mob mob) {
		Component name = mob.getType().getDescription();

		if (mob.hasCustomName()) {
			return Text.tr("possess.has_name", "A mob with a name tag cannot be possessed.");
		}

		if (mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Explosive || mob.isNoAi() || activation.setting(this.banned).contains(mob.getType())) {
			return Text.tr("possess.banned", "This mob cannot be possessed: %s.", name);
		}

		if (mob instanceof OwnableEntity pet && pet.getOwnerReference() != null && !pet.getOwnerReference().getUUID().equals(activation.player().getUUID())) {
			return Text.tr("possess.pet", "This one belongs to somebody else.");
		}

		if (mob.isVehicle()) {
			return Text.tr("possess.ridden", "Somebody is riding on this one.");
		}

		if (activation.level() < LARGE && isLarge(mob)) {
			return Text.tr("possess.large", "Only level 3 works on mobs as large as this one: %s.", name);
		}

		if (activation.level() < HOSTILE && !mob.getType().getCategory().isFriendly()) {
			return Text.tr("possess.hostile", "Level 1 only works on peaceful mobs, and %s is not one.", name);
		}

		return null;
	}

	/** By its real size, and not by one that something gave it. Small slimes and young camels are not large. A Warden is thin, but counts too. */
	private static boolean isLarge(Mob mob) {
		double scale = mob.getScale();
		double width = mob.getBbWidth() / scale;
		return width * width * mob.getBbHeight() / scale >= LARGE_VOLUME || mob instanceof Warden;
	}

	@Override
	protected void start(Activation activation) {
		ServerPlayer player = activation.player();
		Mob mob = this.target(activation);

		try {
			if (mob == null) {
				throw new RefusedException(Text.tr("possess.nobody", "Look at a mob that is at most %s blocks away.", activation.setting(this.range)));
			}

			activation.omen().possess.enter(activation, mob);
		} catch (RefusedException e) {
			player.sendSystemMessage(Text.bad(e.reason()));
			activation.omen().features.stop(activation, StopReason.BROKEN);
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		activation.omen().possess.leave(activation.player());
	}
}
