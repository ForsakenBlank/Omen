package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;
import com.forsakenblank.omen.weapon.Aim;
import com.forsakenblank.omen.weapon.Salvo;
import com.forsakenblank.omen.weapon.Strike;
import com.forsakenblank.omen.weapon.Zone;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** SWP-04 and NUL-05: a goat horn. A moment after it was blown, null members appear around whoever did it, out of dark smoke. */
public final class NullHorn extends NullCaller {
	/** How far away a goat horn can be heard, as the volume of its sound. */
	private static final float LOUD = 16;
	private static final int SMOKE_EVERY = 3;

	private final Setting<Integer> distance;
	private final Setting<HornSound> sound;

	public NullHorn() {
		super("null_horn", "Null horn", Items.GOAT_HORN, new Shared(false, false, false, TimeUnit.SECONDS.toMillis(3), "How long it takes until they appear.", List.of(new ItemAmount(Items.ECHO_SHARD, 8))));
		this.distance = this.what.add(Setting.of("distance", new WholeType(2, 32), 5)
			.name("Distance")
			.describe("How many blocks around the user they appear."));
		this.sound = this.what.add(Setting.of("sound", new ChoiceType<>(HornSound.class), HornSound.DREAM)
			.name("Horn sound")
			.describe("Which of the goat horns of Minecraft it sounds like."));
	}

	@Override
	public Component summary(SavedItem horn) {
		return Text.tr("null.horn.summary", "Calls %s soldiers and %s commanders to you", this.soldiers(horn), this.commanders(horn));
	}

	@Override
	protected Zone.Size size(SavedItem horn) {
		return new Zone.Size(horn.get(this.distance), 0, 0);
	}

	@Override
	protected void playUse(SavedItem horn, ServerPlayer player) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(horn.get(this.sound).ordinal()), SoundSource.RECORDS, LOUD, 1);
	}

	@Override
	protected Salvo load(SavedItem horn, Aim aim, Zone zone, ItemUse use) {
		return new Blow(use.omen(), this.call(horn, use), this.soldiers(horn), this.commanders(horn), horn.get(this.distance));
	}

	private static final class Blow extends NullSalvo {
		private final int distance;

		private Blow(OmenServer omen, NullCall call, int soldiers, int commanders, int distance) {
			super(omen, call, soldiers, commanders);
			this.distance = distance;
		}

		/** Where whoever blew it is now, or where they did when they are gone. */
		private static Vec3 centre(Strike strike) {
			ServerPlayer player = strike.shooter();
			return player != null && player.isAlive() && player.level() == strike.level() ? player.position() : strike.target();
		}

		@Override
		public void waits(Strike strike, int age) {
			if (age % SMOKE_EVERY != 0) {
				return;
			}

			ServerPlayer before = Quiet.enter(strike.shooter());

			try {
				Vec3 centre = centre(strike);
				strike.level().sendParticles(ParticleTypes.LARGE_SMOKE, centre.x, centre.y + 0.2, centre.z, 6, this.distance / 2.0, 0.1, this.distance / 2.0, 0.01);
			} finally {
				Quiet.leave(before);
			}
		}

		@Override
		public boolean fire(Strike strike, int ticks) {
			this.omen.army.expectNoMore(this);
			this.omen.army.summon(this.call, this.soldiers, this.commanders, strike.level(), centre(strike), this.distance, true);
			return true;
		}
	}
}
