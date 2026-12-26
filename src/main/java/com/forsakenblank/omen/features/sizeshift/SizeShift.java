package com.forsakenblank.omen.features.sizeshift;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.hearts.MaxHearts;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/**
 * Smaller or bigger until it is turned off, with a bit less or more health. The size changes within half a second, and only
 * as far as there is room. The changes of size and health are not saved with the player.
 */
public final class SizeShift extends Ability {
	private static final double SMALLEST = 0.0625;
	private static final double BIGGEST = 16;
	private static final FeatureOption<Double> SIZE = new FeatureOption<>("size", "Size at level 3, such as 1.5", new DecimalType(SMALLEST, BIGGEST), false);
	private static final Identifier SCALE = Omen.id("size_shift");
	private static final Identifier HEALTH = Omen.id("size_shift_health");
	private static final int ANY_SIZE = 3;
	/** Half a second. */
	private static final int TICKS = 10;
	/** How much too big is still close enough, when looking for room. */
	private static final double STEP = 0.05;
	private static final double EDGE = 1.0E-3;
	private static final double PERCENT = 100;
	/** Size and hearts, with straight lines between them. */
	private static final double[][] HEARTS = {{0.25, -3}, {0.5, -2}, {0.75, -1}, {1, 0}, {1.5, 1}, {2, 2}, {3, 4}};

	private final Setting<Double> first = this.size("size_1", 0.75, "Size at level 1", "How big level 1 makes someone. 1 is normal.");
	private final Setting<Double> second = this.size("size_2", 0.5, "Size at level 2", "How big level 2 makes someone. 1 is normal.");
	private final Setting<Double> third = this.size("size_3", 2.0, "Size at level 3 without a number", "How big level 3 makes someone who gives no size.");
	private final Setting<Double> least = this.setting(Setting.of("smallest", new DecimalType(SMALLEST, 1), 0.25)
		.name("Smallest size")
		.describe("The smallest size that can be picked at level 3."));
	private final Setting<Double> most = this.setting(Setting.of("largest", new DecimalType(1, BIGGEST), 3.0)
		.name("Largest size")
		.describe("The largest size that can be picked at level 3."));
	private final Setting<Integer> strength = this.setting(Setting.of("health_change", new WholeType(0, 1000), 100)
		.name("Health change")
		.describe("How strongly the health follows the size, as a percentage. At 100, half size is 2 hearts less, and 3 times is 4 more. 0 changes nothing."));

	/** The size that the last check found. */
	private final Map<UUID, Double> planned = new HashMap<>();
	private final Map<UUID, Resize> resizing = new HashMap<>();

	private static final class Resize {
		private final ServerPlayer player;
		private final double target;
		private final double step;
		private boolean told;

		private Resize(ServerPlayer player, double from, double target) {
			this.player = player;
			this.target = target;
			this.step = (target - from) / TICKS;
		}
	}

	public SizeShift() {
		super(FeatureInfo.of("size_shift", "Size Shift", Items.PUFFERFISH)
			.describe("Shrink or grow. 1: three quarters. 2: half. 3: any size from a quarter to 3 times. Smaller is weaker, bigger is tougher.")
			.levels(3, 3)
			.command("size")
			.option(SIZE), true);
	}

	private Setting<Double> size(String key, double size, String name, String description) {
		return this.setting(Setting.of(key, new DecimalType(SMALLEST, BIGGEST), size)
			.name(name)
			.describe(description));
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		Double picked = activation.options().get(SIZE);

		if (picked != null && activation.level() < ANY_SIZE) {
			throw new RefusedException(Text.tr("size.level", "Only level 3 can be given a size."));
		}

		double wanted;

		if (activation.level() < ANY_SIZE) {
			wanted = activation.setting(activation.level() == 1 ? this.first : this.second);
		} else if (picked == null) {
			wanted = activation.setting(this.third);
		} else {
			double smallest = activation.setting(this.least);
			double largest = activation.setting(this.most);

			if (picked < smallest || picked > largest) {
				DecimalType format = new DecimalType(SMALLEST, BIGGEST);
				throw new RefusedException(Text.tr("size.range", "The size has to be from %s to %s.", format.format(smallest), format.format(largest)));
			}

			wanted = picked;
		}

		double now = factor(player);

		if (wanted > now) {
			double fits = wanted;

			while (fits > now + STEP && !fits(player, now, fits)) {
				fits -= STEP;
			}

			if (!fits(player, now, fits) || fits < wanted && fits <= now + STEP) {
				throw new RefusedException(Text.tr("size.no_room", "There is no room to grow here."));
			}

			wanted = fits;
		}

		this.planned.put(player.getUUID(), wanted);
	}

	@Override
	protected void start(Activation activation) {
		ServerPlayer player = activation.player();
		Double size = this.planned.get(player.getUUID());

		if (size != null) {
			this.setHealth(player, hearts(size) * activation.setting(this.strength) / PERCENT);
			this.resizing.put(player.getUUID(), new Resize(player, factor(player), size));
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		ServerPlayer player = activation.player();

		switch (reason) {
			// The next start goes on from here.
			case REPLACED -> {
			}
			// Nobody can see it, so there is nothing to wait for.
			case DEATH, LOGOUT, SERVER_STOP, RESPAWNED -> {
				this.resizing.remove(player.getUUID());
				this.setHealth(player, 0);
				setScale(player, 1);
			}
			default -> {
				this.setHealth(player, 0);
				this.resizing.put(player.getUUID(), new Resize(player, factor(player), 1));
			}
		}
	}

	@Override
	protected void forget(UUID player) {
		this.planned.remove(player);
		this.resizing.remove(player);
	}

	/** Call this while the game starts. */
	public void registerRules() {
		ServerTickEvents.END_SERVER_TICK.register(server -> this.tickSizes());
	}

	private void tickSizes() {
		if (this.resizing.isEmpty()) {
			return;
		}

		Iterator<Resize> changes = this.resizing.values().iterator();

		while (changes.hasNext()) {
			Resize change = changes.next();
			ServerPlayer player = change.player;

			if (player.isRemoved() || player.isDeadOrDying()) {
				changes.remove();
				continue;
			}

			double from = factor(player);
			double next = change.step >= 0 ? Math.min(change.target, from + change.step) : Math.max(change.target, from + change.step);

			// A step that is nearly nothing would never arrive.
			if (change.step == 0 || Math.abs(change.target - next) < EDGE) {
				next = change.target;
			}

			if (next > from && !fits(player, from, next)) {
				if (change.target == 1) {
					// Turned off where there is no room. It grows as soon as there is.
					if (!change.told) {
						change.told = true;
						player.displayClientMessage(Text.tr("size.waiting", "You grow back when there is room."), true);
					}
				} else {
					changes.remove();
					this.stopAt(player, from);
				}

				continue;
			}

			setScale(player, next);

			if (next == change.target) {
				changes.remove();
			}
		}
	}

	/** Something came in the way while growing. The health follows the size that was reached. */
	private void stopAt(ServerPlayer player, double size) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			this.setHealth(player, hearts(size) * omen.settings.get(this.strength, player.getUUID()) / PERCENT);
		}
	}

	private static double hearts(double size) {
		int next = 1;

		// The outer lines go on beyond the last points.
		while (next < HEARTS.length - 1 && size > HEARTS[next][0]) {
			next++;
		}

		double[] low = HEARTS[next - 1];
		double[] high = HEARTS[next];
		return low[1] + (size - low[0]) * (high[1] - low[1]) / (high[0] - low[0]);
	}

	/** How much bigger Omen makes the player right now. */
	private static double factor(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.SCALE);
		AttributeModifier now = attribute == null ? null : attribute.getModifier(SCALE);
		return now == null ? 1 : 1 + now.amount();
	}

	private static void setScale(ServerPlayer player, double factor) {
		AttributeInstance attribute = player.getAttribute(Attributes.SCALE);

		if (attribute == null) {
			return;
		}

		if (factor == 1) {
			attribute.removeModifier(SCALE);
		} else {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(SCALE, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static boolean fits(ServerPlayer player, double now, double factor) {
		EntityDimensions dimensions = player.getDimensions(player.getPose()).scale((float) (factor / now));
		AABB body = dimensions.makeBoundingBox(player.position()).deflate(EDGE);
		return player.level().noBlockCollision(player, body);
	}

	/** Changes the hearts. The same share of health stays, so that growing never heals. */
	private void setHealth(ServerPlayer player, double hearts) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);

		if (attribute == null) {
			return;
		}

		// In half hearts.
		double amount = Math.round(hearts * 2);
		AttributeModifier now = attribute.getModifier(HEALTH);

		if (amount == (now == null ? 0 : now.amount())) {
			return;
		}

		float share = player.getHealth() / player.getMaxHealth();

		if (amount == 0) {
			attribute.removeModifier(HEALTH);
		} else {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(HEALTH, amount, AttributeModifier.Operation.ADD_VALUE));
		}

		MaxHearts.refresh(player);

		if (player.isAlive()) {
			player.setHealth(share * player.getMaxHealth());
		}

		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.lives.expectHearts(player);
		}
	}
}
