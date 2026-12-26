package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;
import com.forsakenblank.omen.weapon.Aim;
import com.forsakenblank.omen.weapon.Salvo;
import com.forsakenblank.omen.weapon.Strike;
import com.forsakenblank.omen.weapon.Zone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** SWP-05 and NUL-06: a fishing rod. Ender pearls fall down where its user looks, with a null member in each one. */
public final class NullRod extends NullCaller {
	private static final int PEARLS_PER_TICK = 2;
	/** A pearl that did not land after this is gone, in ticks. */
	private static final int LONGEST_FALL = 400;

	private final Setting<Integer> height;
	private final Setting<Integer> spread;

	public NullRod() {
		super("null_rod", "Null rod", Items.FISHING_ROD, new Shared(true, false, false, TimeUnit.SECONDS.toMillis(3), "How long it takes until the pearls start to fall.", List.of(new ItemAmount(Items.ENDER_PEARL, 16))));
		this.height = this.what.add(Setting.of("height", new WholeType(1, 200), 40)
			.name("Height")
			.describe("How many blocks above the target the pearls start. In a cave they start under the ceiling."));
		this.spread = this.what.add(Setting.of("spread", new WholeType(0, 50), 6)
			.name("Spread")
			.describe("How many blocks away from the target they can land."));
	}

	@Override
	public Component summary(SavedItem rod) {
		return Text.tr("null.rod.summary", "%s soldiers and %s commanders fall from the sky", this.soldiers(rod), this.commanders(rod));
	}

	@Override
	protected Zone.Size size(SavedItem rod) {
		return new Zone.Size(rod.get(this.spread), 0, 1);
	}

	@Override
	protected void playUse(SavedItem rod, ServerPlayer player) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, player.getSoundSource(), 1, 0.5F);
	}

	/** A player who is looked at is the target, also when there is nothing but sky behind them. */
	@Override
	protected Aim aim(ServerPlayer player, SavedItem rod) throws RefusedException {
		ServerPlayer target = NullSight.player(player, this.range(rod));

		if (target == null) {
			return super.aim(player, rod);
		}

		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.army.requireCanCall(player, this.soldiers(rod) + this.commanders(rod));
		}

		return new Aim(Aim.Kind.HIT, target.position(), target.blockPosition());
	}

	@Override
	protected Salvo load(SavedItem rod, Aim aim, Zone zone, ItemUse use) {
		return new Drop(use.omen(), this.call(rod, use), this.soldiers(rod), this.commanders(rod), rod.get(this.height), rod.get(this.spread), NullSight.player(use.player(), this.range(rod)));
	}

	private static final class Drop extends NullSalvo {
		private final int height;
		private final int spread;
		private final @Nullable ServerPlayer target;
		private final List<NullMember> all = new ArrayList<>();
		/** Who has no pearl yet. */
		private final Deque<NullMember> left = new ArrayDeque<>();
		private int waited;

		private Drop(OmenServer omen, NullCall call, int soldiers, int commanders, int height, int spread, @Nullable ServerPlayer target) {
			super(omen, call, soldiers, commanders);
			this.height = height;
			this.spread = spread;
			this.target = target;
		}

		@Override
		public boolean fire(Strike strike, int ticks) {
			if (ticks == 0) {
				this.omen.army.expectNoMore(this);
				this.all.addAll(this.omen.army.muster(this.call, this.soldiers, this.commanders, strike.level(), strike.target()));
				this.all.forEach(member -> member.hunt(this.target));
				this.left.addAll(this.all);
			}

			for (int i = 0; i < PEARLS_PER_TICK && !this.left.isEmpty() && strike.hasRoom(); i++) {
				RandomSource random = strike.random();
				double distance = this.spread * Math.sqrt(random.nextDouble());
				double angle = random.nextDouble() * Mth.TWO_PI;
				double x = strike.target().x + Math.cos(angle) * distance;
				double z = strike.target().z + Math.sin(angle) * distance;

				if (!strike.isReady(x, z) && ++this.waited <= Strike.PATIENCE) {
					break;
				}

				Vec3 start = strike.above(x, z, this.height);
				NullMember member = this.left.poll();
				// Dead already, or sent away.
				if (this.omen.army.isHere(member)) {
					strike.add(this.omen.army.pearl(member, strike.level(), start), LONGEST_FALL);
				}
			}

			return this.left.isEmpty();
		}

		@Override
		public void ended(Strike strike, boolean stopped) {
			super.ended(strike, stopped);

			if (stopped) {
				this.all.forEach(this.omen.army::cancel);
			}
		}
	}
}
