package com.forsakenblank.omen.features.smokebomb;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** ABL-14: throws a cloud of smoke. What it does to those inside, and to those who look at it, is in {@link SmokeService}. */
public final class SmokeBomb extends Ability {
	/** How deep it falls after the throw, when nothing is in the way. */
	private static final double DEEPEST_FALL = 24;
	/** So that it does not lie in the wall that it hit. */
	private static final double OFF_THE_WALL = 0.25;
	/** How far above the ground the middle of the cloud is, at most. */
	private static final double ABOVE_GROUND = 1;
	private static final double TRAIL_STEP = 0.8;

	private final List<Setting<Integer>> sizes = List.of(this.size(1, 3), this.size(2, 5), this.size(3, 7));
	private final List<Setting<Long>> times = List.of(this.time(1, 6), this.time(2, 10), this.time(3, 15));
	private final Setting<Integer> range = this.setting(Setting.of("range", new WholeType(1, 64), 16)
		.name("Throw distance")
		.describe("How many blocks far it can be thrown. While sneaking, it is dropped at the feet."));
	final Setting<Double> sight = this.setting(Setting.of("sight", new DecimalType(1, 16), 2.0)
		.name("Sight inside")
		.describe("How many blocks far someone inside can see. With Omen it is thick fog. Without Omen it is the blindness effect, which is always the same."));
	final Setting<Boolean> seesThrough = this.setting(Setting.of("sees_through", BooleanType.INSTANCE, false)
		.name("User and team see through it")
		.describe("The smoke does nothing to the eyes of whoever threw it and their team. They also keep seeing who is inside."));

	public SmokeBomb() {
		super(FeatureInfo.of("smoke_bomb", "Smoke Bomb", Items.FIREWORK_STAR)
			.describe("Throw a cloud of smoke, or drop it at your feet while sneaking. Nobody finds who is inside, and whoever is inside hardly sees anything.")
			.levels(3, 3)
			.command("smoke"), false);
	}

	private Setting<Integer> size(int level, int blocks) {
		return this.setting(Setting.of("radius_" + level, new WholeType(1, 16), blocks)
			.name("Radius at level " + level)
			.describe("How many blocks the smoke reaches from its middle."));
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Time at level " + level)
			.describe("How long the smoke stays."));
	}

	/** Where it lands. */
	private Vec3 landing(Activation activation) {
		ServerPlayer player = activation.player();

		if (player.isShiftKeyDown()) {
			return player.position();
		}

		Vec3 from = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		HitResult hit = clip(player, from, from.add(look.scale(activation.setting(this.range))));
		Vec3 place = hit.getLocation();

		if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
			place = place.add(block.getDirection().getUnitVec3().scale(OFF_THE_WALL));
		}

		HitResult ground = clip(player, place, place.add(0, -DEEPEST_FALL, 0));
		return ground.getType() == HitResult.Type.MISS ? place : ground.getLocation();
	}

	private static HitResult clip(ServerPlayer player, Vec3 from, Vec3 to) {
		return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		activation.omen().arenas.requireWorksAt(player, this.landing(activation), this);
	}

	@Override
	protected void start(Activation activation) {
		ServerPlayer player = activation.player();
		Vec3 place = this.landing(activation);
		int radius = activation.setting(this.sizes.get(activation.level() - 1));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.7F, 0.5F);
		trail(player, place);
		Vec3 centre = place.add(0, Math.min(ABOVE_GROUND, radius / 3.0), 0);
		Smoke smoke = new Smoke(activation, player.level(), centre, radius, activation.setting(this.times.get(activation.level() - 1)));
		activation.omen().areas.add(smoke);
		// A cloud is there for everyone, whoever threw it.
		Quiet.asNobody(() -> player.level().playSound(null, centre.x, centre.y, centre.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.5F, 0.6F));
	}

	private static void trail(ServerPlayer player, Vec3 to) {
		Vec3 from = player.getEyePosition();
		Vec3 way = to.subtract(from);
		int steps = (int) (way.length() / TRAIL_STEP);

		for (int i = 1; i < steps; i++) {
			Vec3 place = from.add(way.scale((double) i / steps));
			player.level().sendParticles(ParticleTypes.SMOKE, place.x, place.y, place.z, 2, 0.05, 0.05, 0.05, 0.005);
		}
	}

	@Override
	protected boolean takeBack(OmenServer omen, ServerPlayer player, StopReason reason) {
		return omen.areas.takeBack(Smoke.class, player, reason);
	}
}
