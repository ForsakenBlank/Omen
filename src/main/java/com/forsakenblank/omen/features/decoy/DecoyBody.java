package com.forsakenblank.omen.features.decoy;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.mixin.bot.MannequinInvoker;

import com.mojang.authlib.GameProfile;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.scores.PlayerTeam;

import org.jspecify.annotations.Nullable;

/** A copy of a player that needs no bot. To the games of players it is a normal mannequin. It is never saved in the world. */
public final class DecoyBody extends Mannequin {
	/** What is above its head, or null when the player it copies has nothing there either. */
	private final @Nullable Component name;

	DecoyBody(OmenServer omen, ServerPlayer owner) {
		super(EntityType.MANNEQUIN, owner.level());
		GameProfile look = omen.identity.shownProfile(owner);
		MannequinInvoker access = (MannequinInvoker) (Mannequin) this;
		access.omen$setProfile(ResolvableProfile.createResolved(look));
		access.omen$setHideDescription(true);
		this.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) owner.clientInformation().modelCustomisation());
		this.setMainArm(owner.getMainArm());

		// Without a name tag, the name would still show up for whoever points at it.
		this.name = omen.identity.showsNameTag(owner) ? PlayerTeam.formatNameForTeam(owner.getTeam(), Component.literal(look.name())) : null;
		this.hideName(false);

		// The walking speed of a player. Mannequins do not set it from the attribute themselves.
		float speed = (float) owner.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
		this.setSpeed(speed);
	}

	/** While it is inside of smoke, like the name tag of a player. */
	public void hideName(boolean hidden) {
		if (this.name != null) {
			this.setCustomName(hidden ? null : this.name);
			this.setCustomNameVisible(!hidden);
		}
	}

	void move(float forward, boolean sneaking, boolean sprinting) {
		this.zza = forward;
		this.setShiftKeyDown(sneaking);
		this.setPose(sneaking ? Pose.CROUCHING : Pose.STANDING);

		// Every call changes the attribute for speed, and everyone hears of that.
		if (this.isSprinting() != sprinting) {
			this.setSprinting(sprinting);
		}

		this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean asPassenger) {
		return false;
	}
}
