package com.forsakenblank.omen.client.ui.pick;

import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.Choice;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

/** Picks a player who is online, or any other player by typing their name. */
public final class PlayerPopup extends PickPopup<String> {
	public PlayerPopup(Component title, Consumer<String> onPick) {
		super(title, false, online(), onPick);
		this.search.placeholder(Text.tr("ui.player.search", "Search, or type any name"));
		this.button(new UiButton(Text.tr("ui.player.typed", "Use this name"), this::confirm).look(UiButton.Look.PRIMARY));
	}

	private static List<Choice<String>> online() {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		return connection == null ? List.of() : connection.getOnlinePlayers().stream()
			.map(player -> player.getProfile())
			.sorted(Comparator.comparing(GameProfile::name, String.CASE_INSENSITIVE_ORDER))
			.map(profile -> Choice.of(profile.name(), Text.plain(profile.name()), "", Picture.ofPlayer(profile.id())))
			.toList();
	}

	/** Takes exactly what was typed, because the player does not have to be in the list. */
	@Override
	protected void confirm() {
		String typed = this.search.getValue().trim();

		if (typed.isEmpty() || typed.contains(" ")) {
			this.problem(Text.tr("ui.player.none", "Pick a player or type a name."));
		} else {
			this.pick(typed);
		}
	}
}
