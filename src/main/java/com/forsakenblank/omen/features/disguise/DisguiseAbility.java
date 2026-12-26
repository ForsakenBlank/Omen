package com.forsakenblank.omen.features.disguise;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.Disguise;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.MobShape;
import com.forsakenblank.omen.identity.Persona;
import com.forsakenblank.omen.identity.SkinService;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Makes a player look like a mob or another player. Nothing is saved with the player, so they are normal again after a crash. */
public final class DisguiseAbility extends Ability {
	private static final int MAX_MOBS = 256;
	private static final int ANY_MOB = 2;
	private static final int PLAYERS = 3;
	private static final int TICKS_BETWEEN_LOOKS = 10;
	private static final FeatureOption<DisguiseTarget> TARGET = new FeatureOption<>("disguise_target", "Mob or player", DisguiseTargetType.INSTANCE, true);

	private final Setting<List<EntityType<?>>> allowedMobs = this.setting(Setting.of("allowed_mobs", ListType.entities(MAX_MOBS), List.<EntityType<?>>of())
		.name("Allowed mobs")
		.describe("Only these mobs can be picked. Empty is every mob."));
	private final Setting<Boolean> endsWhenHit = this.setting(Setting.of("ends_when_hit", BooleanType.INSTANCE, true)
		.name("Ends when hit")
		.describe("A hit from another player ends levels 1 and 2. It never ends level 3."));

	/** Disguises that were already put on while their player was joining. */
	private final Map<UUID, Disguise> joining = new HashMap<>();
	/** Players whose skin is still being looked up. */
	private final Set<UUID> waiting = new HashSet<>();

	public DisguiseAbility() {
		super(FeatureInfo.of("disguise", "Disguise", Items.CREEPER_HEAD)
			.describe("Look like something else. 1: peaceful mobs. 2: also hostile mobs. 3: also other players, with their name and skin.")
			.levels(3, 3)
			.command("disguise")
			.option(TARGET), true);
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		DisguiseTarget target = target(activation);
		EntityType<?> mob = target.mob();

		if (mob == null) {
			if (activation.level() < PLAYERS) {
				throw new RefusedException(Text.tr("disguise.no_players", "There is no mob called %s, and only level 3 can look like a player.", target.player()));
			}

			if (activation.player().getGameProfile().name().equalsIgnoreCase(target.player())) {
				throw new RefusedException(Text.tr("disguise.self", "You already look like yourself."));
			}

			return;
		}

		if (activation.level() < ANY_MOB && !mob.getCategory().isFriendly()) {
			throw new RefusedException(Text.tr("disguise.hostile", "Level 1 cannot look like hostile mobs, and %s is one.", mob.getDescription()));
		}

		List<EntityType<?>> allowed = activation.setting(this.allowedMobs);

		if (!allowed.isEmpty() && !allowed.contains(mob)) {
			throw new RefusedException(Text.tr("disguise.not_allowed", "Looking like this is not allowed: %s.", mob.getDescription()));
		}

		if (!mob.isEnabled(activation.player().level().enabledFeatures())) {
			throw new RefusedException(Text.tr("disguise.disabled", "This world does not have this mob: %s.", mob.getDescription()));
		}
	}

	private static DisguiseTarget target(Activation activation) {
		return Objects.requireNonNull(activation.options().get(TARGET));
	}

	@Override
	protected void joining(Activation activation) {
		Disguise disguise = this.create(activation);
		this.joining.put(activation.player().getUUID(), disguise);
		activation.omen().identity.setDisguise(activation.player().getUUID(), disguise);
	}

	@Override
	protected void start(Activation activation) {
		UUID id = activation.player().getUUID();
		Activation other = activation.omen().features.active(id, Features.NULL_DISGUISE);

		// First, because it takes off whatever disguise is on.
		if (other != null) {
			activation.omen().features.stop(other, StopReason.REPLACED);
		}

		Disguise ready = this.joining.remove(id);
		activation.omen().identity.setDisguise(id, ready == null ? this.create(activation) : ready);
	}

	private Disguise create(Activation activation) {
		DisguiseTarget target = target(activation);

		if (target.mob() != null) {
			return new Disguise.AsMob(Objects.requireNonNull(MobShape.create(activation.player(), target.mob())));
		}

		SkinService.Skin skin = activation.omen().identity.skins.find(target.player());

		if (skin == null) {
			this.waiting.add(activation.player().getUUID());
			return new Disguise.AsPlayer(new Persona(UUID.randomUUID(), target.player(), null, true));
		}

		return new Disguise.AsPlayer(new Persona(UUID.randomUUID(), skin.name(), skin.textures(), true));
	}

	/** Puts the skin on once it is there. */
	@Override
	protected void tick(Activation activation) {
		ServerPlayer player = activation.player();
		UUID id = player.getUUID();

		if (!this.waiting.contains(id) || activation.omen().scheduler.now() % TICKS_BETWEEN_LOOKS != 0) {
			return;
		}

		IdentityService identity = activation.omen().identity;
		String name = target(activation).player();
		SkinService.Skin skin = identity.skins.find(name);

		if (skin != null && IdentityService.disguise(player) instanceof Disguise.AsPlayer as) {
			this.waiting.remove(id);
			identity.setDisguise(id, new Disguise.AsPlayer(new Persona(as.persona().id(), skin.name(), skin.textures(), true)));
		} else if (identity.skins.isMissing(name)) {
			this.waiting.remove(id);
			player.sendSystemMessage(Text.tr("disguise.no_skin", "The skin of %s could not be found, so you have a default one.", name));
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		this.forget(activation.player().getUUID());
		activation.omen().identity.setDisguise(activation.player().getUUID(), null);
	}

	@Override
	protected void forget(UUID player) {
		this.waiting.remove(player);
		this.joining.remove(player);
	}

	/** Call this while the game starts. */
	public void registerRules() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> this.damaged(victim, source));
	}

	private void damaged(LivingEntity victim, DamageSource source) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !(victim instanceof ServerPlayer player) || !(source.getEntity() instanceof Player attacker) || attacker == player) {
			return;
		}

		Activation disguise = omen.features.active(player.getUUID(), this);

		if (disguise != null && disguise.level() < PLAYERS && disguise.setting(this.endsWhenHit)) {
			omen.features.stop(disguise, StopReason.BROKEN);
		}
	}
}
