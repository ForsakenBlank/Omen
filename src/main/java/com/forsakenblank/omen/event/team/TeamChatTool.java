package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.setting.TextType;

import net.minecraft.world.item.Items;

/** Writes to the team, or switches the normal chat over to it. */
public final class TeamChatTool extends Tool {
	private static final FeatureOption<String> MESSAGE = new FeatureOption<>("message", "Message", new TextType(200), false);

	public TeamChatTool() {
		super(FeatureInfo.of("team_chat", "Team chat", Items.WRITABLE_BOOK)
			.describe("Write to your team only. Without a message, everything you write in chat goes to your team until you use it again.")
			.option(MESSAGE)
			.forEveryone()
			.withoutLives()
			.command("teamchat"));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		String message = activation.options().get(MESSAGE);
		TeamChat chat = activation.omen().teamChat;

		if (message != null && !message.isBlank()) {
			chat.say(activation.player(), message);
		} else {
			activation.player().sendSystemMessage(chat.toggle(activation.player())
				? Text.tr("teamchat.on", "Everything you write in chat goes to your team now. Use the same command to stop.")
				: Text.tr("adminchat.off", "What you write in chat goes to everyone again."));
		}
	}
}
