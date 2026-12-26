package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** SWP-10: lightning where someone looks, and many more bolts around that spot. */
public final class LightningStorm extends WeaponKind {
	private static final int HALF_HEARTS = 2;
	private static final int PERCENT = 100;

	private final Setting<Integer> strikes;
	private final Setting<Integer> perSecond;
	private final Setting<Integer> radius;
	private final Setting<Double> damage;
	private final Setting<Boolean> fire;
	private final Setting<Integer> hunts;

	public LightningStorm() {
		super("lightning_storm", "Lightning storm", false, new ItemAmount(Items.LIGHTNING_ROD, 8));
		this.strikes = this.what.add(Setting.of("strikes", new WholeType(1, 500), 40)
			.name("Strikes")
			.describe("How many bolts one shot has. The first one always hits the spot itself."));
		this.perSecond = this.what.add(Setting.of("per_second", new WholeType(1, 100), 10)
			.name("Strikes per second")
			.describe("How quickly they come."));
		this.radius = this.what.add(Setting.of("radius", new WholeType(0, 60), 12)
			.name("Radius")
			.describe("How many blocks away from the target they can hit."));
		this.damage = this.what.add(Setting.of("damage", new DecimalType(0, 100), 2.5)
			.name("Damage of one strike")
			.describe("In hearts, before armour, for everyone within 3 blocks. Lightning in Minecraft has 2.5. Someone who was just hurt is safe from the next hits for half a second."));
		this.fire = this.what.add(Setting.of("fire", BooleanType.INSTANCE, true)
			.name("Sets fire")
			.describe("Leaves fire on the ground and burns whoever is hit. Arenas where building is off are safe."));
		this.hunts = this.what.add(Setting.of("hunts", new WholeType(0, PERCENT), 25)
			.name("Strikes that hunt someone")
			.describe("How many of 100 bolts go for a player or mob in the area, instead of a random spot. Someone who is hidden or in smoke is never picked."));
	}

	@Override
	public Component summary(SavedItem weapon) {
		return Text.tr("weapon.lightning", "%s lightning bolts within %s blocks", weapon.get(this.strikes), weapon.get(this.radius));
	}

	@Override
	protected Zone.Size size(SavedItem weapon) {
		return new Zone.Size(weapon.get(this.radius), 0, 3);
	}

	@Override
	protected Salvo load(SavedItem weapon, Aim aim, Zone zone, ItemUse use) {
		return new Storm(weapon.get(this.strikes), weapon.get(this.perSecond), weapon.get(this.radius), (float) (weapon.get(this.damage) * HALF_HEARTS), weapon.get(this.fire), weapon.get(this.hunts));
	}

	private static final class Storm implements Salvo {
		/** Longer than a bolt stays by itself. */
		private static final int LIFE = TICKS_PER_SECOND * 2;
		/** From how high above the target the ground is looked for. */
		private static final double ABOVE = 40;
		private static final double BELOW = 80;
		/** How far above and below the target someone can be hunted. */
		private static final double HUNT_HEIGHT = 24;

		private final int strikes;
		private final int perSecond;
		private final double radius;
		private final float damage;
		private final boolean fire;
		private final int hunts;
		private int made;
		private int waited;

		private Storm(int strikes, int perSecond, double radius, float damage, boolean fire, int hunts) {
			this.strikes = strikes;
			this.perSecond = perSecond;
			this.radius = radius;
			this.damage = damage;
			this.fire = fire;
			this.hunts = hunts;
		}

		@Override
		public boolean fire(Strike strike, int ticks) {
			int due = (int) Math.min(this.strikes, 1 + (long) ticks * this.perSecond / TICKS_PER_SECOND);

			while (this.made < due && strike.hasRoom()) {
				Vec3 place = this.made == 0 ? strike.target() : this.pick(strike);

				if (strike.isReady(place.x, place.z)) {
					strike.add(new StrikeBolt(strike, place, this.damage, this.fire), LIFE);
				} else if (++this.waited <= Strike.PATIENCE) {
					break;
				}

				this.made++;
			}

			return this.made >= this.strikes;
		}

		private Vec3 pick(Strike strike) {
			RandomSource random = strike.random();
			Vec3 target = strike.target();

			if (random.nextInt(PERCENT) < this.hunts) {
				List<LivingEntity> prey = strike.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(target, this.radius * 2, HUNT_HEIGHT * 2, this.radius * 2),
					entity -> entity.canBeSeenByAnyone() && entity.position().subtract(target).horizontalDistance() <= this.radius && strike.mayHurt(entity));

				if (!prey.isEmpty()) {
					return prey.get(random.nextInt(prey.size())).position();
				}
			}

			double distance = this.radius * Math.sqrt(random.nextDouble());
			double angle = random.nextDouble() * Mth.TWO_PI;
			double x = target.x + Math.cos(angle) * distance;
			double z = target.z + Math.sin(angle) * distance;
			return strike.isReady(x, z) ? ground(strike, x, z) : new Vec3(x, target.y, z);
		}

		/** On the ground, or on the floor of a cave. */
		private static Vec3 ground(Strike strike, double x, double z) {
			Vec3 from = strike.above(x, z, ABOVE);
			BlockHitResult hit = strike.level().clip(new ClipContext(from, from.subtract(0, ABOVE + BELOW, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
			return hit.getType() == HitResult.Type.MISS ? new Vec3(from.x, strike.target().y, from.z) : hit.getLocation();
		}
	}
}
