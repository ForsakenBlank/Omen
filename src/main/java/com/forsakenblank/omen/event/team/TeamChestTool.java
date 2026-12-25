package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Tool;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Opens the chest that a team shares. */
public final class TeamChestTool extends Tool {
	public TeamChestTool() {
		super(FeatureInfo.of("team_chest", "Team chest", Items.CHEST)
			.describe("Open the chest that your team shares, wherever you are.")
			.forEveryone()
			.command("teamchest"));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		Teams teams = activation.omen().teams;
		EventTeam team = teams.of(player.getUUID());

		if (team == null) {
			throw new RefusedException(Text.tr("team.none", "You are not in a team."));
		}

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		activation.omen().teamChests.open(player, team, () -> teams.of(player.getUUID()) == team && activation.omen().features.isStillAllowed(activation));
	}
}
