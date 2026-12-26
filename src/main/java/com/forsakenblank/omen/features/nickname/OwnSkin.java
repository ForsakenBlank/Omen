package com.forsakenblank.omen.features.nickname;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.permission.Levels;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** NUL-11: the skin of any account, that players pick for themselves. Works like {@link Nickname}. */
public final class OwnSkin extends Tool {
	private static final int LOOK_EVERY = 20;
	private static final int LOOKS = 30;
	private static final FeatureOption<String> ACCOUNT = new FeatureOption<>("skin_account", "Name of an account, or reset", OwnName.ACCOUNT, true);

	public OwnSkin() {
		super(FeatureInfo.of("skin", "Skin", Items.PLAYER_HEAD)
			.describe("Look like the skin of any account. It stays until you reset it.")
			.command("skin")
			.option(ACCOUNT));
	}

	/** The account whose skin a player has right now, or an empty text. */
	public String of(OmenServer omen, ServerPlayer player) {
		String account = omen.players.get(player.getUUID()).skin;
		return account.isEmpty() || omen.permissions.levels(player.getUUID(), this) == Levels.NONE ? "" : account;
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();
		String account = Objects.requireNonNull(activation.options().get(ACCOUNT));

		if (account.isEmpty() || account.equalsIgnoreCase(player.getGameProfile().name())) {
			set(omen, player, "");
			player.sendSystemMessage(Text.tr("skin.reset", "You have your own skin again."));
			return;
		}

		if (omen.identity.skins.isMissing(account)) {
			throw missing(account);
		}

		set(omen, player, account);

		if (omen.identity.skins.find(account) != null) {
			tellFound(player, account);
		} else {
			player.sendSystemMessage(Text.tr("skin.looking", "Looking for the skin of %s...", account));
			this.waitFor(omen, player.getUUID(), account, LOOKS);
		}
	}

	private static RefusedException missing(String account) {
		return new RefusedException(Text.tr("skin.missing", "The skin of %s could not be found.", account));
	}

	private static void tellFound(ServerPlayer player, String account) {
		player.sendSystemMessage(Text.tr("skin.set", "Others see you with the skin of %s now.", Text.value(account)));
	}

	/** It is put on by itself as soon as it is there. This only tells them what came of it. */
	private void waitFor(OmenServer omen, UUID id, String account, int looks) {
		omen.scheduler.after(LOOK_EVERY, () -> {
			ServerPlayer player = omen.server.getPlayerList().getPlayer(id);

			if (player == null || !omen.players.get(id).skin.equals(account)) {
				return;
			}

			if (omen.identity.skins.isMissing(account)) {
				set(omen, player, "");
				player.sendSystemMessage(Text.bad(missing(account).reason()));
			} else if (omen.identity.skins.find(account) != null) {
				tellFound(player, account);
			} else if (looks > 1) {
				this.waitFor(omen, id, account, looks - 1);
			}
		});
	}

	private static void set(OmenServer omen, ServerPlayer player, String account) {
		PlayerData data = omen.players.get(player.getUUID());

		if (data.skin.equals(account)) {
			return;
		}

		omen.audit.record(Actor.of(player), "skin", player.getGameProfile().name(), data.skin, account);
		data.skin = account;
		omen.players.changed(data);
		omen.identity.changed();
	}
}
