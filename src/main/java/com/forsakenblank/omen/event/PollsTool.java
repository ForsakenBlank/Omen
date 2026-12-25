package com.forsakenblank.omen.event;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Tool;

import java.util.List;

import net.minecraft.world.item.Items;

/** Shows the polls that a player can vote in. With Omen there is a page for it. */
public final class PollsTool extends Tool {
	public PollsTool() {
		super(FeatureInfo.of("polls", "Polls", Items.PAPER)
			.describe("See what is being asked, and vote.")
			.forEveryone()
			.withoutLives()
			.command("polls"));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		Polls polls = activation.omen().polls;
		List<Poll> open = polls.all().stream().filter(poll -> poll.isOpen() && polls.isFor(poll, activation.player())).toList();

		if (open.isEmpty()) {
			throw new RefusedException(Text.tr("poll.none", "There is no open poll for you right now."));
		}

		open.forEach(poll -> polls.ask(activation.player(), poll));
	}
}
