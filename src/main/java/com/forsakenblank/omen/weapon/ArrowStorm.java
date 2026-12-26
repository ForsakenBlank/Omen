package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.Vec3;

/** SWP-09: hundreds of arrows that rain on the spot that is looked at. */
public final class ArrowStorm extends WeaponKind {
	private static final int HALF_HEARTS = 2;
	private static final int MOST_POTIONS = 20;

	private final Setting<Integer> arrows;
	private final Setting<Integer> perTick;
	private final Setting<Integer> radius;
	private final Setting<Integer> height;
	private final Setting<Integer> speed;
	private final Setting<Double> damage;
	private final Setting<Boolean> burning;
	private final Setting<List<Potion>> tips;

	public ArrowStorm() {
		super("arrow_storm", "Arrow storm", false, new ItemAmount(Items.ARROW, 64));
		this.arrows = this.what.add(Setting.of("arrows", new WholeType(1, 2000), 300)
			.name("Arrows")
			.describe("How many arrows one shot has."));
		this.perTick = this.what.add(Setting.of("per_tick", new WholeType(1, 50), 15)
			.name("Arrows per tick")
			.describe("How quickly they come. 20 ticks are one second."));
		this.radius = this.what.add(Setting.of("radius", new WholeType(0, 60), 12)
			.name("Radius")
			.describe("How many blocks away from the target they can land."));
		this.height = this.what.add(Setting.of("height", new WholeType(1, 200), 40)
			.name("Height")
			.describe("How many blocks above the target they start. In a cave they start under the ceiling."));
		this.speed = this.what.add(Setting.of("speed", new WholeType(5, 100), 40)
			.name("Speed")
			.describe("In blocks per second. They get faster while they fall."));
		this.damage = this.what.add(Setting.of("damage", new DecimalType(0.5, 100), 3.0)
			.name("Damage of one arrow")
			.describe("In hearts, before armour. As always in Minecraft, someone who was just hurt is safe from the next hits for half a second."));
		this.burning = this.what.add(Setting.of("burning", BooleanType.INSTANCE, false)
			.name("Burning arrows")
			.describe("They set fire to whoever they hit, and light TNT and campfires."));
		this.tips = this.what.add(Setting.of("tips", new ListType<>("potion_list", RegistryType.POTION, MOST_POTIONS, potion -> potion), List.<Potion>of())
			.name("Tipped arrows")
			.describe("Every arrow has one of these potions, picked at random. Without any they are normal arrows."));
	}

	@Override
	public Component summary(SavedItem weapon) {
		return Text.tr("weapon.arrows", "%s arrows within %s blocks", weapon.get(this.arrows), weapon.get(this.radius));
	}

	@Override
	protected Zone.Size size(SavedItem weapon) {
		return new Zone.Size(weapon.get(this.radius), 0, 1);
	}

	@Override
	protected Salvo load(SavedItem weapon, Aim aim, Zone zone, ItemUse use) {
		// Each arrow makes its own copy.
		List<ItemStack> items = weapon.get(this.tips).stream()
			.map(potion -> PotionContents.createItemStack(Items.TIPPED_ARROW, BuiltInRegistries.POTION.wrapAsHolder(potion))).toList();
		return new Rain(weapon.get(this.arrows), weapon.get(this.perTick), weapon.get(this.radius), weapon.get(this.height), weapon.get(this.speed) / (double) TICKS_PER_SECOND,
			weapon.get(this.damage) * HALF_HEARTS, weapon.get(this.burning), items.isEmpty() ? List.of(new ItemStack(Items.ARROW)) : items);
	}

	private static final class Rain implements Salvo {
		/** Longer than any fall, together with the time in the ground. */
		private static final int LIFE = TICKS_PER_SECOND * 15;
		/** How crooked they fall, so that they do not all look the same. */
		private static final double SLANT = 0.06;
		private static final int SOUND_EVERY = 3;

		private final int perTick;
		private final double radius;
		private final double height;
		private final double speed;
		private final double damage;
		private final boolean burning;
		private final List<ItemStack> items;
		private int left;
		private int waited;

		private Rain(int arrows, int perTick, double radius, double height, double speed, double damage, boolean burning, List<ItemStack> items) {
			this.left = arrows;
			this.perTick = perTick;
			this.radius = radius;
			this.height = height;
			this.speed = speed;
			this.damage = damage;
			this.burning = burning;
			this.items = items;
		}

		@Override
		public boolean fire(Strike strike, int ticks) {
			for (int made = 0; made < this.perTick && this.left > 0 && strike.hasRoom(); made++) {
				RandomSource random = strike.random();
				double distance = this.radius * Math.sqrt(random.nextDouble());
				double angle = random.nextDouble() * Mth.TWO_PI;
				double x = strike.target().x + Math.cos(angle) * distance;
				double z = strike.target().z + Math.sin(angle) * distance;

				if (strike.isReady(x, z)) {
					Vec3 way = new Vec3(random.triangle(0, SLANT), -1, random.triangle(0, SLANT)).scale(this.speed);
					ItemStack item = this.items.get(random.nextInt(this.items.size()));
					strike.add(new StrikeArrow(strike, strike.above(x, z, this.height), way, item, this.damage, this.burning), LIFE);
				} else if (++this.waited <= Strike.PATIENCE) {
					break;
				}

				this.left--;
			}

			if (ticks % SOUND_EVERY == 0) {
				Vec3 target = strike.target();
				strike.level().playSound(null, target.x, target.y, target.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 2, 0.8F + strike.random().nextFloat() * 0.4F);
			}

			return this.left == 0;
		}
	}
}
