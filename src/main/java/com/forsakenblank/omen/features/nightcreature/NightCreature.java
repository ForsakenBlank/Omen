package com.forsakenblank.omen.features.nightcreature;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Stronger and faster at night, weaker and slower in direct sunlight. The time of day of the world counts, also when it is
 * locked. Shade, rain, the Nether and the End change nothing.
 */
public final class NightCreature extends Trait {
	private static final Identifier MODIFIER = Omen.id("night_creature");
	private static final double PERCENT = 100;
	private static final int DAY = 24000;
	private static final int DAY_ENDS = 12000;
	private static final int NIGHT_STARTS = 13000;
	private static final int NIGHT_ENDS = 23000;
	/** How often the speed follows the light, in ticks. */
	private static final int INTERVAL = 10;

	private enum Light {
		NIGHT, SUN, OTHER
	}

	private final List<Setting<Integer>> damage = List.of(this.damage(1, 10), this.damage(2, 20), this.damage(3, 30));
	private final List<Setting<Integer>> speed = List.of(this.speed(1, 5), this.speed(2, 10), this.speed(3, 15));
	private final Setting<Integer> sunDamage = this.setting(Setting.of("sun_damage", new WholeType(0, 100), 10)
		.name("Less damage in the sun")
		.describe("How much less damage the player does in direct sunlight, as a percentage."));
	private final Setting<Integer> sunSpeed = this.setting(Setting.of("sun_speed", new WholeType(0, 90), 5)
		.name("Less speed in the sun")
		.describe("How much slower the player is in direct sunlight, as a percentage."));

	public NightCreature() {
		super(FeatureInfo.of("night_creature", "Night Creature", Items.PHANTOM_MEMBRANE)
			.describe("Stronger and faster at night, weaker and slower in direct sunlight.")
			.levels(3, 3));
	}

	private Setting<Integer> damage(int level, int percent) {
		return this.setting(Setting.of("damage_" + level, new WholeType(0, 1000), percent)
			.name("Damage at night at level " + level)
			.describe("How much more damage the player does at night, as a percentage."));
	}

	private Setting<Integer> speed(int level, int percent) {
		return this.setting(Setting.of("speed_" + level, new WholeType(0, 500), percent)
			.name("Speed at night at level " + level)
			.describe("How much faster the player is at night, as a percentage."));
	}

	private static Light light(ServerPlayer player) {
		Level level = player.level();

		if (level.dimension() == Level.NETHER || level.dimension() == Level.END || !level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime()) {
			return Light.OTHER;
		}

		long time = Math.floorMod(level.getDayTime(), (long) DAY);

		if (time >= NIGHT_STARTS && time < NIGHT_ENDS) {
			return Light.NIGHT;
		}

		boolean sun = time < DAY_ENDS && !level.isRaining() && level.canSeeSky(BlockPos.containing(player.getEyePosition()));
		return sun ? Light.SUN : Light.OTHER;
	}

	/** The damage of a hit by this player. */
	public float raise(ServerPlayer player, float amount) {
		OmenServer omen = OmenServer.get();
		int level = omen == null ? 0 : omen.features.traitLevel(player, this);

		if (level == 0) {
			return amount;
		}

		double percent = switch (light(player)) {
			case NIGHT -> omen.settings.get(this.damage.get(level - 1), player.getUUID());
			case SUN -> -omen.settings.get(this.sunDamage, player.getUUID());
			case OTHER -> 0;
		};
		return (float) (amount * (1 + percent / PERCENT));
	}

	@Override
	protected void apply(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();
		AttributeInstance attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);

		if (omen == null || attribute == null) {
			return;
		}

		double percent = switch (light(player)) {
			case NIGHT -> omen.settings.get(this.speed.get(level - 1), player.getUUID());
			case SUN -> -omen.settings.get(this.sunSpeed, player.getUUID());
			case OTHER -> 0;
		};
		AttributeModifier now = attribute.getModifier(MODIFIER);

		if (percent == 0) {
			attribute.removeModifier(MODIFIER);
		} else if (now == null || now.amount() != percent / PERCENT) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, percent / PERCENT, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	@Override
	protected void tick(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();

		if (omen != null && omen.scheduler.now() % INTERVAL == 0) {
			this.apply(player, level);
		}
	}

	/** Debuffs every second only count while the night makes them stronger. */
	@Override
	protected boolean busy(ServerPlayer player) {
		return light(player) == Light.NIGHT;
	}

	@Override
	protected void remove(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);

		if (attribute != null) {
			attribute.removeModifier(MODIFIER);
		}
	}
}
