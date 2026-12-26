package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Choice;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** SWP-03: many blue wither skulls, from the sky or straight ahead. */
public final class SkullCannon extends WeaponKind {
	private static final int HALF_HEARTS = 2;

	private final Setting<From> from;
	private final Setting<Integer> rounds;
	private final Setting<Integer> perTick;
	private final Setting<Double> power;
	private final Setting<Double> hit;
	private final Setting<Integer> speed;
	private final Setting<Integer> spread;
	private final Setting<Integer> height;
	private final Setting<Integer> wither;
	private final Setting<Long> witherTime;
	private final Setting<Boolean> breaksHard;

	/** Where the skulls come from. */
	public enum From implements Choice {
		SKY("From the sky"),
		SHOOTER("From the shooter");

		private final String label;

		From(String label) {
			this.label = label;
		}

		@Override
		public String id() {
			return this.name().toLowerCase(Locale.ROOT);
		}

		@Override
		public String label() {
			return this.label;
		}
	}

	public SkullCannon() {
		super("skulls", "Wither skull cannon", true, new ItemAmount(Items.WITHER_SKELETON_SKULL, 3));
		this.from = this.what.add(Setting.of("from", new ChoiceType<>(From.class), From.SKY)
			.name("Fires")
			.describe("From the sky onto the target, or straight from the shooter in the direction they look. The shooter can turn while it fires."));
		this.rounds = this.what.add(Setting.of("rounds", new WholeType(1, 1000), 100)
			.name("Rounds")
			.describe("How many skulls one shot has."));
		this.perTick = this.what.add(Setting.of("per_tick", new WholeType(1, 50), 5)
			.name("Rounds per tick")
			.describe("How quickly they are fired. 20 ticks are one second."));
		this.power = this.what.add(Setting.of("power", new DecimalType(0, 10), 1.0)
			.name("Explosion power")
			.describe("How strong the explosion of each skull is. The ones of a Wither have 1, and TNT has 4."));
		this.hit = this.what.add(Setting.of("hit_damage", new DecimalType(0, 100), 4.0)
			.name("Damage of a direct hit")
			.describe("In hearts, before armour. The explosion comes on top of it."));
		this.speed = this.what.add(Setting.of("speed", new WholeType(5, 100), 40)
			.name("Speed")
			.describe("In blocks per second."));
		this.spread = this.what.add(Setting.of("spread", new WholeType(0, 100), 6)
			.name("Spread")
			.describe("How many blocks away from the target they can hit. 0 is always the same spot."));
		this.height = this.what.add(Setting.of("height", new WholeType(1, 200), 60)
			.name("Height")
			.describe("How many blocks above the target they start when they come from the sky. In a cave they start under the ceiling."));
		this.wither = this.what.add(Setting.of("wither", new WholeType(0, 10), 2)
			.name("Wither effect")
			.describe("How strong the wither effect of a direct hit is. 2 is Wither II, and 0 is none."));
		this.witherTime = this.what.add(Setting.of("wither_time", new DurationType(0, TimeUnit.MINUTES.toMillis(10)), TimeUnit.SECONDS.toMillis(10))
			.name("Wither time")
			.describe("How long the wither effect lasts."));
		this.breaksHard = this.what.add(Setting.of("breaks_hard", BooleanType.INSTANCE, true)
			.name("Breaks hard blocks")
			.describe("Blue skulls also break blocks such as obsidian, like in Minecraft. Off: they are like any other explosion."));
	}

	@Override
	public boolean matters(SavedItem weapon, Setting<?> setting) {
		return setting == this.height ? weapon.get(this.from) == From.SKY
			: setting == this.witherTime ? weapon.get(this.wither) > 0
			: super.matters(weapon, setting);
	}

	@Override
	public Component summary(SavedItem weapon) {
		int rounds = weapon.get(this.rounds);
		return weapon.get(this.from) == From.SKY
			? Text.tr("weapon.skulls_sky", "%s wither skulls from the sky", rounds)
			: Text.tr("weapon.skulls_shooter", "%s wither skulls straight ahead", rounds);
	}

	@Override
	protected Zone.Size size(SavedItem weapon) {
		return new Zone.Size(weapon.get(this.spread), 0, Math.max(1, weapon.get(this.power)));
	}

	@Override
	protected Salvo load(SavedItem weapon, Aim aim, Zone zone, ItemUse use) {
		return new Skulls(weapon.get(this.from), weapon.get(this.rounds), weapon.get(this.perTick), weapon.get(this.speed) / (double) TICKS_PER_SECOND,
			weapon.get(this.spread), weapon.get(this.height), this.range(weapon), use.player().getEyePosition().distanceTo(aim.place()),
			new Blast(weapon.get(this.power).floatValue(), 1, false, weapon.get(this.breaksHard)),
			new StrikeSkull.Hit((float) (weapon.get(this.hit) * HALF_HEARTS), weapon.get(this.wither), ticks(weapon.get(this.witherTime))));
	}

	private static final class Skulls implements Salvo {
		/** How far in front of the eyes they start. */
		private static final double IN_FRONT = 1.5;
		private static final double UNDER_EYES = 0.3;
		/** Skulls that hit nothing fly this much further than the target. */
		private static final double FURTHER = 32;

		private final From from;
		private final int perTick;
		private final double speed;
		private final double spread;
		private final double height;
		private final double range;
		/** From the shooter to the target. */
		private final double distance;
		private final Blast blast;
		private final StrikeSkull.Hit hit;
		private int left;
		private int waited;

		private Skulls(From from, int rounds, int perTick, double speed, double spread, double height, double range, double distance, Blast blast, StrikeSkull.Hit hit) {
			this.from = from;
			this.left = rounds;
			this.perTick = perTick;
			this.speed = speed;
			this.spread = spread;
			this.height = height;
			this.range = range;
			this.distance = Math.max(1, distance);
			this.blast = blast;
			this.hit = hit;
		}

		@Override
		public boolean fire(Strike strike, int ticks) {
			ServerPlayer shooter = strike.shooter();

			// Nobody holds it anymore.
			if (this.from == From.SHOOTER && (shooter == null || !shooter.isAlive() || shooter.isSpectator() || shooter.level() != strike.level() || FreezeService.isFrozen(shooter))) {
				return true;
			}

			int made = 0;

			while (made < this.perTick && this.left > 0 && strike.hasRoom()) {
				if (this.from == From.SHOOTER) {
					this.shoot(strike, shooter);
				} else if (!this.drop(strike)) {
					break;
				}

				made++;
				this.left--;
			}

			if (made > 0) {
				Vec3 place = this.from == From.SHOOTER ? shooter.position() : strike.target();
				ServerPlayer before = Quiet.enter(this.from == From.SHOOTER ? shooter : null);

				try {
					strike.level().playSound(null, place.x, place.y, place.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1, 0.8F + strike.random().nextFloat() * 0.4F);
				} finally {
					Quiet.leave(before);
				}
			}

			return this.left == 0;
		}

		/** Gives false while the place is not there. */
		private boolean drop(Strike strike) {
			RandomSource random = strike.random();
			double distance = this.spread * Math.sqrt(random.nextDouble());
			double angle = random.nextDouble() * Mth.TWO_PI;
			double x = strike.target().x + Math.cos(angle) * distance;
			double z = strike.target().z + Math.sin(angle) * distance;

			if (!strike.isReady(x, z)) {
				this.waited++;
				// Left out when it never comes.
				return this.waited > Strike.PATIENCE;
			}

			Vec3 start = strike.above(x, z, this.height);
			this.add(strike, start, new Vec3(x - start.x, Math.min(-1, strike.target().y - start.y), z - start.z), this.height * 2 + strike.level().getHeight());
			return true;
		}

		private void shoot(Strike strike, ServerPlayer shooter) {
			RandomSource random = strike.random();
			Vec3 look = shooter.getLookAngle();
			Vec3 side = look.cross(new Vec3(0, 1, 0));
			side = side.lengthSqr() < 0.0001 ? new Vec3(1, 0, 0) : side.normalize();
			Vec3 up = side.cross(look);
			// The spread is meant for the place that was aimed at.
			double aside = this.spread * Math.sqrt(random.nextDouble()) / this.distance;
			double angle = random.nextDouble() * Mth.TWO_PI;
			Vec3 way = look.add(side.scale(Math.cos(angle) * aside)).add(up.scale(Math.sin(angle) * aside));
			this.add(strike, shooter.getEyePosition().add(look.scale(IN_FRONT)).subtract(0, UNDER_EYES, 0), way, this.range + FURTHER);
		}

		private void add(Strike strike, Vec3 start, Vec3 direction, double furthest) {
			strike.add(new StrikeSkull(strike, start, direction, this.speed, this.blast, this.hit), Mth.ceil(furthest / this.speed) + TICKS_PER_SECOND);
		}
	}
}
