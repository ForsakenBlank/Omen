package com.forsakenblank.omen.client.ui;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.home.AskPopup;
import com.forsakenblank.omen.client.ui.layer.ConfirmPopup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.setting.SettingPage;

import net.minecraft.network.chat.Component;

/** What happens when something is pressed in a tab or on Home. Everything runs as a command, so the console shows it. */
public final class Actions {
	private Actions() {
	}

	/** Uses a feature, or turns it off when it is on like this already. Level 0 is the default level. */
	public static void use(Feature feature, int level, String options) {
		String typed = options.trim();
		int sent = level;

		// Options that start with a number would be read as the level.
		if (level == 0 && !typed.isEmpty()) {
			sent = defaultLevel(feature);
		}

		Console.run("/omen use " + feature.id() + (sent == 0 ? "" : " " + sent) + (typed.isEmpty() ? "" : " " + typed));
	}

	/** The level the server picks when none is given. */
	private static int defaultLevel(Feature feature) {
		AccessPayload.FeatureAccess access = ClientState.access(feature.id());
		return access == null || Levels.has(access.levels(), feature.defaultLevel()) ? feature.defaultLevel() : Levels.highest(access.levels());
	}

	public static void openPage(SettingPage page) {
		if (UiScreen.current() instanceof OmenScreen screen) {
			screen.showConsole();
			Console.run("/omen settings " + page.id());
		}
	}

	public static void openTool(AdminTool tool) {
		if (!(UiScreen.current() instanceof OmenScreen screen)) {
			return;
		}

		switch (tool) {
			case PANIC -> UiScreen.show(panicPopup());
			case AUDIT -> {
				screen.showConsole();
				Console.run("/" + tool.command());
			}
			case ROLES, ACCESS, LOCKDOWN, USE_FOR -> {
				screen.showConsole();
				screen.fillConsole("/" + tool.command() + " ");
			}
		}
	}

	private static ConfirmPopup panicPopup() {
		if (ClientState.activity().held()) {
			return new ConfirmPopup(AdminTool.PANIC.displayName(), Text.tr("ui.panic.held", "Abilities are disabled for everyone right now. Allow them again?"))
				.choice(Text.tr("ui.panic.release", "Allow again"), UiButton.Look.PRIMARY, () -> Console.run("/omen panic release"));
		}

		return new ConfirmPopup(AdminTool.PANIC.displayName(),
			Text.tr("ui.panic.ask", "Turn off every ability for everyone and make everyone visible again? With hold, nobody can use abilities until you allow it again."))
			.choice(Text.tr("ui.panic.hold", "Off and hold"), UiButton.Look.DANGER, () -> Console.run("/omen panic hold"))
			.choice(Text.tr("ui.panic.off", "Turn off"), UiButton.Look.DANGER, () -> Console.run("/omen panic"));
	}

	public static void run(Pin pin) {
		if (!pin.target.available()) {
			notice(Text.bad(Text.tr("ui.pin.unavailable", "You cannot use this here.")));
			return;
		}

		switch (pin.target) {
			case PinTarget.OfFeature target -> {
				Feature feature = target.feature();

				if (feature != null && target.ask()) {
					UiScreen.show(new AskPopup(feature));
				} else if (feature != null) {
					use(feature, target.level(), target.options());
				}
			}
			case PinTarget.OfCommand target -> Console.run(target.command());
			case PinTarget.OfPage target -> {
				if (target.page() != null) {
					openPage(target.page());
				}
			}
			case PinTarget.OfTool target -> {
				if (target.tool() != null) {
					openTool(target.tool());
				}
			}
		}
	}

	public static void notice(Component message) {
		UiScreen screen = UiScreen.current();

		if (screen != null) {
			screen.notice(message);
		}
	}
}
