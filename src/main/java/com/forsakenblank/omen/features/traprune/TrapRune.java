package com.forsakenblank.omen.features.traprune;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jspecify.annotations.Nullable;

/** ABL-19: hides a rune on a block, which sets off once when someone steps on it. What it does is in {@link Rune}. */
public final class TrapRune extends Ability {
	private static final FeatureOption<RuneEffect> EFFECT = new FeatureOption<>("rune_effect", "Effect", new ChoiceType<>(RuneEffect.class), false);

	private final List<Setting<Integer>> counts = List.of(this.count(1, 1), this.count(2, 3), this.count(3, 5));
	private final Setting<Long> lasts = this.setting(Setting.of("lasts", new DurationType(TimeUnit.SECONDS.toMillis(5), TimeUnit.DAYS.toMillis(1)), TimeUnit.MINUTES.toMillis(10))
		.name("Lasts")
		.describe("How long a rune stays when nobody steps on it. A restart of the server takes all of them away."));
	final Setting<RuneSight> seenBy = this.setting(Setting.of("seen_by", new ChoiceType<>(RuneSight.class), RuneSight.OWNER)
		.name("Who sees it")
		.describe("Who gets the small ring of particles. Nobody else's game is told that there is a rune."));
	final Setting<Boolean> mobs = this.setting(Setting.of("mobs", BooleanType.INSTANCE, false)
		.name("Mobs set it off")
		.describe("If it also works on mobs, and not only on players."));
	final Setting<Integer> slowStrength = this.strength("slow_strength", "Slow: strength", 4);
	final Setting<Long> slowTime = this.time("slow_time", "Slow: time", 5);
	final Setting<Long> glowTime = this.time("glow_time", "Glow: time", 10);
	final Setting<Integer> alarmRange = this.setting(Setting.of("alarm_range", new WholeType(16, 256), 64)
		.name("Alarm: range")
		.describe("How many blocks away the bell can be heard."));
	final Setting<Integer> poisonStrength = this.strength("poison_strength", "Poison: strength", 2);
	final Setting<Long> poisonTime = this.time("poison_time", "Poison: time", 6);
	final Setting<Double> launchPower = this.setting(Setting.of("launch_power", new DecimalType(0.2, 5), 1.2)
		.name("Launch: strength")
		.describe("How strongly someone is thrown up. 1.2 is about 8 blocks high."));
	final Setting<Double> explosionPower = this.setting(Setting.of("explosion_power", new DecimalType(0.5, 10), 2.0)
		.name("Explosion: strength")
		.describe("TNT has 4, and a creeper 3. It never breaks blocks."));

	public TrapRune() {
		super(FeatureInfo.of("trap_rune", "Trap Rune", Items.ENCHANTING_TABLE)
			.describe("Hide a rune on the block you look at. 1: slow, glow or alarm. 2: also poison and launch. 3: also a small explosion.")
			.levels(3, 3)
			.command("rune")
			.option(EFFECT), false);
	}

	private Setting<Integer> count(int level, int runes) {
		return this.setting(Setting.of("runes_" + level, new WholeType(1, 50), runes)
			.name("Runes at level " + level)
			.describe("How many runes someone can have at once. The oldest one goes away for a new one."));
	}

	private Setting<Integer> strength(String key, String name, int strength) {
		return this.setting(Setting.of(key, new WholeType(1, 10), strength)
			.name(name)
			.describe("The level of the potion effect."));
	}

	private Setting<Long> time(String key, String name, int seconds) {
		return this.setting(Setting.of(key, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(10)), TimeUnit.SECONDS.toMillis(seconds))
			.name(name)
			.describe("How long the potion effect lasts."));
	}

	private static RuneEffect effect(Activation activation) {
		return Objects.requireNonNullElse(activation.options().get(EFFECT), RuneEffect.SLOW);
	}

	/** The block that someone looks at and can reach. */
	private static @Nullable BlockPos target(ServerPlayer player) {
		HitResult hit = player.pick(player.blockInteractionRange(), 0, false);
		return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : null;
	}

	/** The middle of the top of a block, or null when nobody can stand on it. */
	private static @Nullable Vec3 top(ServerLevel level, BlockPos pos) {
		VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
		BlockPos above = pos.above();

		if (shape.isEmpty() || !level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
			return null;
		}

		return new Vec3(pos.getX() + 0.5, pos.getY() + shape.max(Direction.Axis.Y), pos.getZ() + 0.5);
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		RuneEffect effect = effect(activation);

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		if (effect.level() > activation.level()) {
			throw new RefusedException(Text.tr("rune.level", "%s needs level %s.", effect.displayName(), effect.level()));
		}

		BlockPos block = target(player);

		if (block == null) {
			throw new RefusedException(Text.tr("rune.no_block", "Look at a block close to you, and try again."));
		}

		Vec3 top = top(player.level(), block);

		if (top == null) {
			throw new RefusedException(Text.tr("rune.no_step", "Nobody can step on this block."));
		}

		// Only about their own. Someone else's rune here stays a secret.
		if (activation.omen().areas.of(Rune.class, player.getUUID()).stream().anyMatch(rune -> rune.isOn(player.level(), block))) {
			throw new RefusedException(Text.tr("rune.already", "You already have a rune here."));
		}

		activation.omen().arenas.requireWorksAt(player, top, this);
	}

	@Override
	protected void start(Activation activation) {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();
		BlockPos block = target(player);
		Vec3 top = block == null ? null : top(player.level(), block);

		if (top == null) {
			return;
		}

		int most = activation.setting(this.counts.get(activation.level() - 1));
		List<Rune> own = omen.areas.of(Rune.class, player.getUUID());
		own.stream().limit(Math.max(0, own.size() + 1 - most)).forEach(rune -> omen.areas.end(rune, Area.End.REPLACED));
		Rune rune = new Rune(activation, player.level(), block, top, effect(activation), activation.setting(this.lasts));
		omen.areas.add(rune);
		rune.reveal();
		player.displayClientMessage(Text.tr("rune.placed", "Rune placed: %s. You have %s of %s.", effect(activation).displayName(),
			omen.areas.of(Rune.class, player.getUUID()).size(), most), true);
	}

	@Override
	protected boolean takeBack(OmenServer omen, ServerPlayer player, StopReason reason) {
		return omen.areas.takeBack(Rune.class, player, reason);
	}
}
