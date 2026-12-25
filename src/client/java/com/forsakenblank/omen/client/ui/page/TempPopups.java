package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PickPopup;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.world.item.Items;

/** Gives a role or ability for a time: first what, then how long. */
final class TempPopups {
	private static final DurationType LENGTH = new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(365));

	private TempPopups() {
	}

	/** @param player their name or UUID, as it goes in a command */
	static void give(String player, List<View.RoleTag> roles) {
		List<PickPopup.Choice<String[]>> choices = new ArrayList<>();

		if (ClientState.has(AdminTool.ROLES.node())) {
			roles.stream().filter(role -> !role.id().equals(Role.DEFAULT)).forEach(role -> choices.add(PickPopup.Choice.of(
				new String[] {"role", role.id(), ""}, Text.tr("temp.role", "the role %s", role.displayName()), role.id(), Picture.of(Items.NAME_TAG))));
		}

		if (ClientState.has(AdminTool.ACCESS.node())) {
			for (Feature feature : FeatureRegistry.all()) {
				if (feature instanceof Tool) {
					continue;
				}

				choices.add(PickPopup.Choice.of(new String[] {"give", feature.id(), ""}, feature.name(), feature.id(), Picture.of(feature.icon())));

				for (int level = 1; feature.levels() > 1 && level <= feature.levels(); level++) {
					choices.add(PickPopup.Choice.of(new String[] {"give", feature.id(), String.valueOf(level)},
						feature.nameWithLevel(level), feature.id(), Picture.of(feature.icon())));
				}
			}
		}

		UiScreen.show(new PickPopup<>(Text.tr("ui.temp.what", "Give what?"), false, choices, what -> askTime(player, what)));
	}

	/** Asks how long, for someone who was picked already. */
	static void askTime(String player, String[] what) {
		UiScreen.show(new TextPopup(Text.tr("ui.temp.how_long", "For how long?"), Text.tr("ui.temp.time", "Time"), "10m", 20, typed -> {
			long time = LENGTH.parse(typed.trim());
			Console.run("/omen temp " + what[0] + " " + player + " " + what[1] + " " + DurationType.text(time) + (what[2].isEmpty() ? "" : " " + what[2]));
		}));
	}
}
