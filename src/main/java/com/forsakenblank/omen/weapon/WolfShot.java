package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemUse;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.null_army.NullSight;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.EffectAmount;
import com.forsakenblank.omen.setting.EffectAmountType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/** SWP-13: calls a pack of angry wolves in armour that hunt whoever is looked at. */
public final class WolfShot extends WeaponKind {
	private static final int HALF_HEARTS = 2;
	private static final int MOST_EFFECTS = 10;
	/** Around the target, for the circle and for what stays loaded. */
	private static final double RADIUS = 8;

	private final Setting<Integer> wolves;
	private final Setting<Long> stay;
	private final Setting<Double> health;
	private final Setting<Double> damage;
	private final Setting<Boolean> armour;
	private final Setting<Integer> armourStrength;
	private final Setting<List<EffectAmount>> effects;

	public WolfShot() {
		super("wolf_shot", "Wolf shot", Items.FISHING_ROD,
			new Shared(true, true, false, false, TimeUnit.SECONDS.toMillis(2), "How long it takes until the wolves appear.", List.of(new ItemAmount(Items.BONE, 16))));
		this.wolves = this.what.add(Setting.of("wolves", new WholeType(1, 50), 8)
			.name("Wolves")
			.describe("How many wolves come. They hunt the player or mob that was aimed at. Aimed at a place, they hunt the closest player or hostile mob there, and after that whoever their user looks at."));
		this.stay = this.what.add(Setting.of("stay", new DurationType(TimeUnit.SECONDS.toMillis(5), TimeUnit.MINUTES.toMillis(10)), TimeUnit.MINUTES.toMillis(1))
			.name("How long they stay")
			.describe("After this they vanish in smoke."));
		this.health = this.what.add(Setting.of("health", new DecimalType(0.5, 500), 10.0)
			.name("Health")
			.describe("In hearts. A wild wolf in Minecraft has 4, and a tamed one 20."));
		this.damage = this.what.add(Setting.of("damage", new DecimalType(0, 100), 2.0)
			.name("Damage of one bite")
			.describe("In hearts, before armour. Strength comes on top of it."));
		this.armour = this.what.add(Setting.of("armour", BooleanType.INSTANCE, true)
			.name("Armour")
			.describe("They wear wolf armour, which takes all of the damage until it breaks."));
		this.armourStrength = this.what.add(Setting.of("armour_strength", new WholeType(1, 10000), 64)
			.name("Strength of the armour")
			.describe("How much damage the armour takes until it breaks, in half hearts. In Minecraft that is 64."));
		this.effects = this.what.add(Setting.of("effects", EffectAmountType.list(MOST_EFFECTS), defaults())
			.name("Effects")
			.describe("Potion effects that every wolf has from the start, each with a strength and a time. A time of 0s lasts as long as the wolf is there."));
	}

	private static List<EffectAmount> defaults() {
		long time = TimeUnit.MINUTES.toMillis(1);
		return List.of(
			new EffectAmount(MobEffects.SPEED, 2, time),
			new EffectAmount(MobEffects.STRENGTH, 1, time),
			new EffectAmount(MobEffects.FIRE_RESISTANCE, 1, time));
	}

	@Override
	public boolean matters(SavedItem weapon, Setting<?> setting) {
		return setting == this.armourStrength ? weapon.get(this.armour) : super.matters(weapon, setting);
	}

	@Override
	public Component summary(SavedItem weapon) {
		return Text.tr("weapon.wolves", "%s wolves that hunt for %s", weapon.get(this.wolves), DurationType.text(weapon.get(this.stay)));
	}

	@Override
	protected Zone.Size size(SavedItem weapon) {
		return new Zone.Size(RADIUS, 0, 0);
	}

	@Override
	protected void playUse(SavedItem weapon, ServerPlayer player) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, player.getSoundSource(), 1, 0.5F);
	}

	/** Someone who is looked at is the target, also when there is nothing but sky behind them. */
	@Override
	protected Aim aim(ServerPlayer player, SavedItem weapon) throws RefusedException {
		LivingEntity prey = NullSight.anyone(player, this.range(weapon));
		return prey == null ? super.aim(player, weapon) : new Aim(Aim.Kind.HIT, prey.position(), prey.blockPosition());
	}

	@Override
	protected Salvo load(SavedItem weapon, Aim aim, Zone zone, ItemUse use) {
		StrikeWolf.Build build = new StrikeWolf.Build(weapon.get(this.health) * HALF_HEARTS, weapon.get(this.damage) * HALF_HEARTS,
			weapon.get(this.armour) ? weapon.get(this.armourStrength) : 0, weapon.get(this.effects));
		return new WolfPack(weapon.get(this.wolves), ticks(weapon.get(this.stay)), build, NullSight.anyone(use.player(), this.range(weapon)));
	}
}
