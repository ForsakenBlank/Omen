package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingLayer;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** SWP-02: TNT that falls from the sky on the spot that is looked at. */
public final class OrbitalCannon extends WeaponKind {
	private static final int MOST_RADIUS = 100;
	private static final int MOST_LENGTH = 200;
	/** How far apart TNT lies in a row, in blocks. */
	private static final double ROW_SPACING = 2.5;
	private static final double SHAFT_SPACING = 3;
	/** How many come down together in a scatter shot. */
	private static final int SCATTER_GROUP = 4;

	private final Setting<StrikeShape> shape;
	private final Setting<Integer> amount;
	private final Setting<Integer> rings;
	private final Setting<Integer> size;
	private final Setting<Integer> width;
	private final Setting<Integer> height;
	private final Setting<Long> fuse;
	private final Setting<Integer> gap;
	private final Setting<Double> power;
	private final Setting<Double> damage;
	private final Setting<Boolean> fire;

	public OrbitalCannon() {
		super("orbital", "Orbital strike cannon");
		this.shape = this.what.add(Setting.of("shape", new ChoiceType<>(StrikeShape.class), StrikeShape.NUKE)
			.name("Shape")
			.describe("Nuke: rings that open up and go off from the middle outwards. Stab: a narrow column that digs down to bedrock. Line: a row away from the shooter. Scatter: anywhere in a circle. Changing it also puts the numbers below to what fits to it."));
		this.amount = this.what.add(Setting.of("amount", new WholeType(1, 5000), 400)
			.name("Amount of TNT")
			.describe("How much TNT one shot has. More than the server allows at once comes down later."));
		this.rings = this.what.add(Setting.of("rings", new WholeType(1, 50), 10)
			.name("Rings")
			.describe("How many rings a nuke has. The outer ones have more TNT than the inner ones."));
		this.size = this.what.add(Setting.of("size", new WholeType(1, MOST_LENGTH), 40)
			.name("Radius or length")
			.describe("In blocks. The radius of a nuke or scatter shot, up to 100, and the length of a line, up to 200."));
		this.width = this.what.add(Setting.of("width", new WholeType(1, 30), 5)
			.name("Width")
			.describe("In blocks. How wide a line is, or the shaft of a stab shot."));
		this.height = this.what.add(Setting.of("height", new WholeType(1, 200), 60)
			.name("Height")
			.describe("How many blocks above the target the TNT starts. Higher takes longer to fall. In a cave it starts under the ceiling."));
		this.fuse = this.what.add(Setting.of("fuse", new DurationType(0, TimeUnit.SECONDS.toMillis(30)), 500L)
			.name("Fuse")
			.describe("How long the TNT lies on the ground before it goes off."));
		this.gap = this.what.add(Setting.of("gap", new WholeType(0, 100), 4)
			.name("Ticks between layers")
			.describe("How many ticks lie between two rings, rows or layers. 20 ticks are one second. A higher number is easier for the server."));
		this.power = this.what.add(Setting.of("power", new DecimalType(0, 16), 4.0)
			.name("Explosion power")
			.describe("How strong each explosion is. Normal TNT has 4. Much more than that is slow for the server."));
		this.damage = this.what.add(Setting.of("damage", new DecimalType(0, 20), 1.0)
			.name("Damage multiplier")
			.describe("1 is the normal damage of an explosion, 2 is twice as much, and 0 hurts nobody."));
		this.fire = this.what.add(Setting.of("fire", BooleanType.INSTANCE, false)
			.name("Fire")
			.describe("Leaves fire behind."));
	}

	/** Everything that makes one shape what it is. */
	public void fill(SettingLayer values, StrikeShape shape) {
		put(values, this.shape, shape);
		put(values, this.rings, 10);
		put(values, this.fuse, 500L);
		put(values, this.height, 60);

		switch (shape) {
			case NUKE -> this.fill(values, 400, 40, 5, 4);
			case STAB -> this.fill(values, 120, 40, 1, 1);
			case LINE -> this.fill(values, 120, 60, 5, 2);
			case SCATTER -> this.fill(values, 80, 25, 5, 3);
		}
	}

	private void fill(SettingLayer values, int amount, int size, int width, int gap) {
		put(values, this.amount, amount);
		put(values, this.size, size);
		put(values, this.width, width);
		put(values, this.gap, gap);
	}

	/** Only keeps what is not the default anyway. */
	private static <T> void put(SettingLayer values, Setting<T> setting, T value) {
		if (value.equals(setting.defaultValue())) {
			values.remove(setting);
		} else {
			values.put(setting, value);
		}
	}

	@Override
	protected void check(SavedItem weapon, Setting<?> changed) throws RefusedException {
		if (changed == this.shape) {
			this.fill(weapon.values(), weapon.get(this.shape));
		} else if (weapon.get(this.shape) != StrikeShape.LINE && weapon.get(this.size) > MOST_RADIUS) {
			throw new RefusedException(Text.tr("weapon.radius", "The radius can be at most %s. Only a line can be longer.", MOST_RADIUS));
		}
	}

	@Override
	public boolean matters(SavedItem weapon, Setting<?> setting) {
		StrikeShape shape = weapon.get(this.shape);
		return setting == this.rings ? shape == StrikeShape.NUKE
			: setting == this.size ? shape != StrikeShape.STAB
			: setting == this.width ? shape == StrikeShape.LINE || shape == StrikeShape.STAB
			: super.matters(weapon, setting);
	}

	@Override
	public Component summary(SavedItem weapon) {
		int amount = weapon.get(this.amount);
		return switch (weapon.get(this.shape)) {
			case NUKE -> Text.tr("weapon.nuke", "%s TNT in %s rings, %s blocks around", amount, weapon.get(this.rings), weapon.get(this.size));
			case STAB -> Text.tr("weapon.stab", "%s TNT straight down to bedrock", amount);
			case LINE -> Text.tr("weapon.line", "%s TNT in a row of %s x %s blocks", amount, weapon.get(this.size), weapon.get(this.width));
			case SCATTER -> Text.tr("weapon.scatter", "%s TNT anywhere within %s blocks", amount, weapon.get(this.size));
		};
	}

	@Override
	protected Zone.Size size(SavedItem weapon) {
		double reach = weapon.get(this.power);
		return switch (weapon.get(this.shape)) {
			case NUKE, SCATTER -> new Zone.Size(weapon.get(this.size), 0, reach);
			case STAB -> new Zone.Size(weapon.get(this.width) / 2.0, 0, reach);
			case LINE -> new Zone.Size(weapon.get(this.width) / 2.0, weapon.get(this.size), reach);
		};
	}

	@Override
	protected Salvo load(SavedItem weapon, Aim aim, Zone zone, ServerPlayer shooter) {
		StrikeShape shape = weapon.get(this.shape);
		int amount = weapon.get(this.amount);
		int gap = weapon.get(this.gap);
		RandomSource random = shooter.getRandom();
		List<TntSalvo.Round> rounds = switch (shape) {
			case NUKE -> nuke(aim.place(), amount, weapon.get(this.rings), weapon.get(this.size), gap, random);
			case STAB -> stab(aim.block(), amount, weapon.get(this.width), gap);
			case LINE -> line(zone, amount, gap);
			case SCATTER -> scatter(aim.place(), amount, weapon.get(this.size), gap, random);
		};
		Blast blast = new Blast(weapon.get(this.power).floatValue(), weapon.get(this.damage).floatValue(), weapon.get(this.fire), false);
		return new TntSalvo(rounds, weapon.get(this.height), ticks(weapon.get(this.fuse)), blast, shape == StrikeShape.STAB ? weapon.get(this.width) : 0);
	}

	private static List<TntSalvo.Round> nuke(Vec3 middle, int amount, int rings, double radius, int gap, RandomSource random) {
		List<TntSalvo.Round> rounds = new ArrayList<>();
		// One in the middle, and the others so that they are equally far apart in every ring.
		int parts = rings * (rings - 1) / 2;
		int given = 0;

		for (int ring = 0; ring < rings; ring++) {
			int until = rings == 1 ? amount : 1 + (int) Math.round((amount - 1.0) * ring * (ring + 1) / 2 / parts);
			int count = Math.min(amount, until) - given;
			double distance = rings == 1 ? radius : radius * ring / (rings - 1);
			double turn = random.nextDouble() * Mth.TWO_PI;

			for (int i = 0; i < count; i++) {
				double angle = turn + Mth.TWO_PI * i / count;
				rounds.add(new TntSalvo.Round(ring * gap, middle.x + Math.cos(angle) * distance, middle.z + Math.sin(angle) * distance, true, 0));
			}

			given += count;
		}

		return rounds;
	}

	private static List<TntSalvo.Round> stab(BlockPos block, int amount, int width, int gap) {
		List<TntSalvo.Round> rounds = new ArrayList<>();
		int across = Mth.ceil(width / SHAFT_SPACING);
		int each = across * across;
		int layers = Mth.positiveCeilDiv(amount, each);
		double x = TntSalvo.corner(block.getX(), width);
		double z = TntSalvo.corner(block.getZ(), width);

		for (int i = 0; i < amount; i++) {
			int layer = i / each;
			int place = i % each;
			rounds.add(new TntSalvo.Round(layer * gap, x + (place % across + 0.5) * width / across, z + (place / across + 0.5) * width / across, false, (layer + 1.0) / layers));
		}

		return rounds;
	}

	private static List<TntSalvo.Round> line(Zone zone, int amount, int gap) {
		List<TntSalvo.Round> rounds = new ArrayList<>();
		double width = zone.radius() * 2;
		int across = Math.max(1, (int) Math.round(width / ROW_SPACING));
		int rows = Mth.positiveCeilDiv(amount, across);

		for (int i = 0; i < amount; i++) {
			int row = i / across;
			double aside = (i % across + 0.5) / across * width - width / 2;
			Vec3 place = zone.along(rows == 1 ? 1 : (double) row / (rows - 1)).add(zone.side().scale(aside));
			rounds.add(TntSalvo.Round.at(row * gap, place.x, place.z));
		}

		return rounds;
	}

	private static List<TntSalvo.Round> scatter(Vec3 middle, int amount, double radius, int gap, RandomSource random) {
		List<TntSalvo.Round> rounds = new ArrayList<>();

		for (int i = 0; i < amount; i++) {
			// The root makes it as likely at the edge as in the middle.
			double distance = radius * Math.sqrt(random.nextDouble());
			double angle = random.nextDouble() * Mth.TWO_PI;
			rounds.add(TntSalvo.Round.at(i / SCATTER_GROUP * gap, middle.x + Math.cos(angle) * distance, middle.z + Math.sin(angle) * distance));
		}

		return rounds;
	}
}
