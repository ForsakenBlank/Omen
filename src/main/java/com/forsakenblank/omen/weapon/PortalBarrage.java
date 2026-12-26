package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.portal.Portal;
import com.forsakenblank.omen.portal.PortalField;
import com.forsakenblank.omen.portal.PortalSpot;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** SWP-14: nether portals open all around the spot that is looked at, and shoot TNT minecarts at it. */
public final class PortalBarrage extends WeaponKind {
	/** How far away from the target the closest ones are: this part of the radius, but not more than the number of blocks below. In narrow places less. */
	private static final double INNER = 0.35;
	private static final double CLOSEST = 8;
	private static final int UNEVEN = 12;
	private static final float TURNED = 15;
	private static final double SMALLEST = 0.5;
	/** How often it is tried to find room for a first portal, before the use is refused. */
	private static final int ROOM_TRIES = 3;

	private final Setting<Integer> portals;
	private final Setting<Integer> radius;
	private final Setting<Integer> height;
	private final Setting<Integer> carts;
	private final Setting<Integer> gap;
	private final Setting<Integer> speed;
	private final Setting<Integer> spread;
	private final Setting<Double> power;
	private final Setting<Double> damage;
	private final Setting<Boolean> fire;

	public PortalBarrage() {
		super("portal_barrage", "Portal barrage", Items.FISHING_ROD, new Shared(true, true, true, TimeUnit.SECONDS.toMillis(2), "How long it takes until the portals open.",
			List.of(new ItemAmount(Items.TNT, 64), new ItemAmount(Items.OBSIDIAN, 10))));
		this.portals = this.what.add(Setting.of("portals", new WholeType(1, 60), 20)
			.name("Portals")
			.describe("How many portals open. They are scattered around the target and never overlap, so fewer open where there is not enough room."));
		this.radius = this.what.add(Setting.of("radius", new WholeType(6, 60), 24)
			.name("Radius")
			.describe("How many blocks away from the target the portals can be."));
		this.height = this.what.add(Setting.of("height", new WholeType(0, 60), 14)
			.name("Height")
			.describe("How many blocks above the target the highest portals hang. 0 puts all of them on the ground."));
		this.carts = this.what.add(Setting.of("carts", new WholeType(1, 100), 12)
			.name("Minecarts from each portal")
			.describe("How many TNT minecarts every portal shoots. More than the server allows at once come later."));
		this.gap = this.what.add(Setting.of("gap", new WholeType(1, 100), 8)
			.name("Ticks between two minecarts")
			.describe("How long every portal waits between two shots. 20 ticks are one second. A higher number is easier for the server."));
		this.speed = this.what.add(Setting.of("speed", new WholeType(5, 100), 30)
			.name("Speed")
			.describe("How fast the minecarts fly, in blocks per second."));
		this.spread = this.what.add(Setting.of("spread", new WholeType(0, 60), 8)
			.name("Spread")
			.describe("How many blocks away from the target the minecarts come down. A higher number destroys a larger area, and a lower one digs deeper."));
		this.power = this.what.add(Setting.of("power", new DecimalType(0, 16), 6.0)
			.name("Explosion power")
			.describe("How strong each explosion is. Normal TNT has 4. Much more than that is slow for the server."));
		this.damage = this.what.add(Setting.of("damage", new DecimalType(0, 20), 1.0)
			.name("Damage multiplier")
			.describe("1 is the normal damage of an explosion, 2 is twice as much, and 0 hurts nobody."));
		this.fire = this.what.add(Setting.of("fire", BooleanType.INSTANCE, false)
			.name("Fire")
			.describe("Leaves fire behind."));
	}

	@Override
	public Component summary(SavedItem weapon) {
		return Text.tr("weapon.portals", "%s portals that shoot %s TNT minecarts each", weapon.get(this.portals), weapon.get(this.carts));
	}

	@Override
	protected Zone.Size size(SavedItem weapon) {
		return new Zone.Size(Math.max(weapon.get(this.radius), weapon.get(this.spread)), 0, weapon.get(this.power));
	}

	private PortalField field(SavedItem weapon, Vec3 target) {
		int radius = weapon.get(this.radius);
		return new PortalField(target, Math.min(CLOSEST, radius * INNER), radius, weapon.get(this.height), UNEVEN, TURNED, SMALLEST);
	}

	/** Without room for a single portal, the use would only be lost. */
	@Override
	protected Aim aim(ServerPlayer player, SavedItem weapon) throws RefusedException {
		Aim aim = super.aim(player, weapon);
		OmenServer omen = OmenServer.get();
		boolean room = omen == null;

		for (int tries = 0; tries < ROOM_TRIES && !room; tries++) {
			room = omen.portals.find(player.level(), this.field(weapon, aim.place()), player.getRandom()) != null;
		}

		if (!room) {
			throw new RefusedException(Text.tr("weapon.no_portals", "There is no room for portals around that place."));
		}

		return aim;
	}

	@Override
	protected Salvo load(SavedItem weapon, Aim aim, Zone zone, ItemUse use) {
		return new Barrage(this.field(weapon, aim.place()), weapon.get(this.portals), weapon.get(this.carts), weapon.get(this.gap), weapon.get(this.speed) / (double) TICKS_PER_SECOND,
			weapon.get(this.spread), new Blast(weapon.get(this.power).floatValue(), weapon.get(this.damage).floatValue(), weapon.get(this.fire), false));
	}

	/** One portal with the carts that it still has to shoot. */
	private static final class Gun {
		private final Portal portal;
		private int left;
		/** The tick of its next shot, or -1 until it is open. */
		private int next = -1;
		private int waited;

		private Gun(Portal portal, int carts) {
			this.portal = portal;
			this.left = carts;
		}
	}

	private static final class Barrage implements Salvo {
		/** How long it takes until all of them are open. */
		private static final int OPENING = 40;
		/** How often more than wanted a place is looked for, when some were not found. */
		private static final int CHANCES = 2;
		/** Longer than any flight. */
		private static final int LIFE = TICKS_PER_SECOND * 20;
		/** A portal goes by itself when it was forgotten. Nobody can shoot for longer than this. */
		private static final int LONGEST = TICKS_PER_SECOND * 60 * 15;
		/** How far in front of a portal a cart starts, and how low, because it is counted from its bottom. */
		private static final double IN_FRONT = 0.6;
		private static final double CART_HEIGHT = 0.35;
		private static final int SOUNDS_PER_TICK = 2;

		private final PortalField field;
		private final int portals;
		private final int carts;
		private final int gap;
		private final double speed;
		private final double spread;
		private final Blast blast;
		private final List<Gun> guns = new ArrayList<>();
		private int opened;
		private int tried;

		private Barrage(PortalField field, int portals, int carts, int gap, double speed, double spread, Blast blast) {
			this.field = field;
			this.portals = portals;
			this.carts = carts;
			this.gap = gap;
			this.speed = speed;
			this.spread = spread;
			this.blast = blast;
		}

		@Override
		public boolean fire(Strike strike, int ticks) {
			boolean opens = this.opened < this.portals && this.tried < this.portals * CHANCES;

			if (opens) {
				this.open(strike, ticks);
			}

			int sounds = 0;

			for (Gun gun : List.copyOf(this.guns)) {
				if (gun.left > 0 && gun.portal.isOpen() && this.shoot(strike, gun, ticks) && sounds++ < SOUNDS_PER_TICK) {
					Vec3 place = gun.portal.spot().centre();
					strike.level().playSound(null, place.x, place.y, place.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 3, 0.5F + strike.random().nextFloat() * 0.2F);
				}

				if (gun.left <= 0 || gun.portal.isGone()) {
					strike.omen().portals.close(gun.portal);
					this.guns.remove(gun);
				}
			}

			return !opens && this.guns.isEmpty();
		}

		/** One after the other, and not all in the same tick. */
		private void open(Strike strike, int ticks) {
			int due = (int) Math.min(this.portals * CHANCES, 1 + (long) ticks * this.portals / OPENING);

			while (this.tried < due && this.opened < this.portals) {
				this.tried++;
				PortalSpot spot = strike.omen().portals.find(strike.level(), this.field, strike.random());

				if (spot != null) {
					this.opened++;
					this.guns.add(new Gun(strike.omen().portals.open(strike.level(), spot, LONGEST), this.carts));
				}
			}
		}

		/** Gives false when it is not time for the next one yet. */
		private boolean shoot(Strike strike, Gun gun, int ticks) {
			RandomSource random = strike.random();

			if (gun.next < 0) {
				// So that they do not all shoot at once.
				gun.next = ticks + random.nextInt(this.gap);
			}

			if (ticks < gun.next || !strike.hasRoom()) {
				return false;
			}

			PortalSpot spot = gun.portal.spot();
			Vec3 start = spot.centre().add(spot.front().scale(IN_FRONT)).subtract(0, CART_HEIGHT, 0);

			if (!strike.isReady(start.x, start.z)) {
				if (++gun.waited > Strike.PATIENCE) {
					gun.left = 0;
				}

				return false;
			}

			double distance = this.spread * Math.sqrt(random.nextDouble());
			double angle = random.nextDouble() * Mth.TWO_PI;
			Vec3 goal = strike.target().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
			strike.add(new StrikeCart(strike, start, goal, this.speed, this.blast), LIFE);
			gun.left--;
			gun.next = ticks + this.gap;
			return true;
		}

		@Override
		public void ended(Strike strike, boolean stopped) {
			this.guns.forEach(gun -> strike.omen().portals.close(gun.portal));
			this.guns.clear();
		}
	}
}
