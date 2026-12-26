package com.forsakenblank.omen.features.nulldisguise;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.Disguise;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.Persona;
import com.forsakenblank.omen.null_army.NullRank;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.Setting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** NUL-11: look like a null member, with a made up name and the black skin. It is a disguise like the others, so nobody can have two of them. */
public final class NullDisguise extends Ability {
	private static final int TICKS_BETWEEN_LOOKS = 20;
	private static final FeatureOption<NullRank> RANK = new FeatureOption<>("null_rank", "Soldier or commander", new ChoiceType<>(NullRank.class), false);

	private final Setting<Boolean> endsWhenHit = this.setting(Setting.of("ends_when_hit", BooleanType.INSTANCE, false)
		.name("Ends when hit")
		.describe("If a hit from another player ends it."));
	private final Setting<Boolean> spared = this.setting(Setting.of("spared", BooleanType.INSTANCE, true)
		.name("Null members believe it")
		.describe("Null members do not attack someone who looks like one of them, also not when they are told to, until they hit a null member or its leader first."));

	/** Disguises that were already put on while their player was joining. */
	private final Map<UUID, Disguise> joining = new HashMap<>();
	/** Who gave themselves away to null members. */
	private final Set<UUID> known = new HashSet<>();

	public NullDisguise() {
		super(FeatureInfo.of("null_disguise", "Null disguise", Items.WITHER_SKELETON_SKULL)
			.describe("Look like a null member, with a new name every time and a black skin.")
			.command("nulldisguise")
			.option(RANK), true);
	}

	@Override
	protected void joining(Activation activation) {
		Disguise disguise = create(activation);
		this.joining.put(activation.player().getUUID(), disguise);
		activation.omen().identity.setDisguise(activation.player().getUUID(), disguise);
	}

	@Override
	protected void start(Activation activation) {
		UUID id = activation.player().getUUID();
		Activation other = activation.omen().features.active(id, Features.DISGUISE);

		// First, because it takes off whatever disguise is on.
		if (other != null) {
			activation.omen().features.stop(other, StopReason.REPLACED);
		}

		this.known.remove(id);
		Disguise ready = this.joining.remove(id);
		activation.omen().identity.setDisguise(id, ready == null ? create(activation) : ready);
	}

	private static Disguise create(Activation activation) {
		OmenServer omen = activation.omen();
		NullRank rank = activation.options().get(RANK);
		String name = omen.army.newName(rank == null ? NullRank.SOLDIER : rank);
		return new Disguise.AsPlayer(new Persona(UUID.randomUUID(), name, omen.army.skin(), true, true));
	}

	/** The skin for games without Omen can come later, or be another one after a change of the settings. */
	@Override
	protected void tick(Activation activation) {
		OmenServer omen = activation.omen();

		if (omen.scheduler.now() % TICKS_BETWEEN_LOOKS != 0) {
			return;
		}

		if (IdentityService.disguise(activation.player()) instanceof Disguise.AsPlayer as && !Objects.equals(as.persona().skin(), omen.army.skin())) {
			omen.identity.setDisguise(activation.player().getUUID(), new Disguise.AsPlayer(as.persona().withSkin(omen.army.skin())));
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		this.forget(activation.player().getUUID());
		activation.omen().identity.setDisguise(activation.player().getUUID(), null);
	}

	@Override
	protected void forget(UUID player) {
		this.joining.remove(player);
		this.known.remove(player);
	}

	/** Someone hit a null member or its leader. If they look like a null member, the others know better now. */
	public void provoke(ServerPlayer player) {
		if (looksLikeOne(player)) {
			this.known.add(player.getUUID());
		}
	}

	/** If null members leave someone alone because they look like one of them. */
	public boolean isTakenForOne(OmenServer omen, @Nullable Entity entity) {
		return entity instanceof ServerPlayer player && looksLikeOne(player) && !this.known.contains(player.getUUID()) && omen.settings.get(this.spared, player.getUUID());
	}

	private static boolean looksLikeOne(ServerPlayer player) {
		return IdentityService.disguise(player) instanceof Disguise.AsPlayer as && as.persona().black();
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

		if (disguise != null && disguise.setting(this.endsWhenHit)) {
			omen.features.stop(disguise, StopReason.BROKEN);
		}
	}
}
