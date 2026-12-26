package com.forsakenblank.omen.client.ui;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Macro;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.home.AskPopup;
import com.forsakenblank.omen.client.ui.home.FolderPage;
import com.forsakenblank.omen.client.ui.layer.ConfirmPopup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.page.AccessPage;
import com.forsakenblank.omen.client.ui.page.AdminChatPage;
import com.forsakenblank.omen.client.ui.page.AdminConsolePage;
import com.forsakenblank.omen.client.ui.page.ArenasPage;
import com.forsakenblank.omen.client.ui.page.AuditPage;
import com.forsakenblank.omen.client.ui.page.BlockLogPage;
import com.forsakenblank.omen.client.ui.page.BorderPage;
import com.forsakenblank.omen.client.ui.page.DummiesPage;
import com.forsakenblank.omen.client.ui.page.FlagsPage;
import com.forsakenblank.omen.client.ui.page.FreezePage;
import com.forsakenblank.omen.client.ui.page.GracePage;
import com.forsakenblank.omen.client.ui.page.ItemsPage;
import com.forsakenblank.omen.client.ui.page.LivesPage;
import com.forsakenblank.omen.client.ui.page.LoadoutsPage;
import com.forsakenblank.omen.client.ui.page.LockdownPage;
import com.forsakenblank.omen.client.ui.page.MacesPage;
import com.forsakenblank.omen.client.ui.page.MovesPage;
import com.forsakenblank.omen.client.ui.page.NullPage;
import com.forsakenblank.omen.client.ui.page.OwnRecipesPage;
import com.forsakenblank.omen.client.ui.page.PlayersPage;
import com.forsakenblank.omen.client.ui.page.PollsPage;
import com.forsakenblank.omen.client.ui.page.PresetsPage;
import com.forsakenblank.omen.client.ui.page.PunishmentsPage;
import com.forsakenblank.omen.client.ui.page.ReplaysPage;
import com.forsakenblank.omen.client.ui.page.RoleDrawPage;
import com.forsakenblank.omen.client.ui.page.RolesPage;
import com.forsakenblank.omen.client.ui.page.RollbackPage;
import com.forsakenblank.omen.client.ui.page.ScoreboardPage;
import com.forsakenblank.omen.client.ui.page.SettingsPage;
import com.forsakenblank.omen.client.ui.page.SnapshotsPage;
import com.forsakenblank.omen.client.ui.page.TeamsPage;
import com.forsakenblank.omen.client.ui.page.TitlesPage;
import com.forsakenblank.omen.client.ui.page.WeaponsPage;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.setting.Setting;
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

		if (!feature.takesLevel()) {
			sent = 0;
		}

		Console.run("/omen use " + feature.id() + (sent == 0 ? "" : " " + sent) + (typed.isEmpty() ? "" : " " + typed));
	}

	/** The level the server picks when none is given. */
	private static int defaultLevel(Feature feature) {
		AccessPayload.FeatureAccess access = ClientState.access(feature.id());
		return access == null || Levels.has(access.levels(), feature.defaultLevel()) ? feature.defaultLevel() : Levels.highest(access.levels());
	}

	/** Opens a page on top of what is shown now. Escape goes back. */
	public static void open(Tab page) {
		if (UiScreen.current() instanceof OmenScreen screen) {
			screen.open(page);
		}
	}

	/** Goes back from a page to where it was opened. */
	public static void back() {
		if (UiScreen.current() instanceof OmenScreen screen) {
			screen.back();
		}
	}

	/** Gives everything its place again, after the buttons at the top of a page changed. */
	public static void rearrange() {
		if (UiScreen.current() instanceof OmenScreen screen) {
			screen.rearrange();
		}
	}

	/** Asks if the player is sure about something that takes things away. */
	public static void confirm(Component title, Component question, Component yes, Runnable action) {
		UiScreen.show(new ConfirmPopup(title, question).choice(yes, UiButton.Look.DANGER, action));
	}

	public static void openPage(SettingPage page) {
		open(new SettingsPage(page));
	}

	/** Opens the page of a setting, and scrolls to it. */
	public static void openSetting(Setting<?> setting) {
		SettingsPage page = new SettingsPage(setting.page());
		open(page);
		page.reveal(setting);
	}

	public static void openTool(AdminTool tool) {
		Quick.used(new PinTarget.OfTool(tool.id()));

		switch (tool) {
			case PLAYERS -> open(new PlayersPage());
			case ROLES -> open(new RolesPage());
			case ACCESS -> open(AccessPage.empty());
			case LOCKDOWN -> open(new LockdownPage());
			case PANIC -> UiScreen.show(panicPopup());
			case PRESETS -> open(new PresetsPage());
			case AUDIT -> open(new AuditPage());
			case BOTS -> open(new DummiesPage());
			case LIVES, REVEAL -> open(new LivesPage());
			case REPLAY -> open(new ReplaysPage());
			case ITEMS -> open(new ItemsPage());
			case WEAPONS -> open(new WeaponsPage());
			case FIRE_WEAPONS, NULL_EVERYONE -> {
				// Only a permission, so it is not in any list.
			}
			case RECIPES -> open(new OwnRecipesPage());
			case MACES -> open(new MacesPage());
			case NULL -> open(new NullPage());
			case MOVES -> open(new MovesPage());
			case GRACE -> open(new GracePage());
			case BORDER -> open(new BorderPage());
			case FREEZE -> open(new FreezePage());
			case PUNISH -> open(new PunishmentsPage(""));
			case BLOCK_LOG -> open(new BlockLogPage());
			case ROLLBACK -> open(new RollbackPage());
			case CHEAT_FLAGS -> open(new FlagsPage());
			case ADMIN_CHAT -> open(new AdminChatPage());
			case LOADOUTS -> open(new LoadoutsPage());
			case TEAMS -> open(new TeamsPage());
			case ARENAS -> open(new ArenasPage());
			case TITLES -> open(new TitlesPage());
			case SCOREBOARD -> open(new ScoreboardPage());
			case ROLE_DRAW -> open(new RoleDrawPage());
			case SNAPSHOTS -> open(new SnapshotsPage());
			case POLLS -> open(new PollsPage());
			case PREVIEW -> UiScreen.show(new PlayerPopup(AdminTool.PREVIEW.displayName(), player -> Console.run("/omen preview player " + player)));
			case CONSOLE -> open(new AdminConsolePage());
			case SEE_HIDDEN -> Console.run("/omen seehidden");
			case USE_FOR -> {
				if (UiScreen.current() instanceof OmenScreen screen) {
					screen.fillConsole("/omen usefor ");
				}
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
		if (pin.target instanceof PinTarget.OfFolder folder) {
			open(new FolderPage(pin, folder.folder()));
		} else {
			run(pin.target);
		}
	}

	public static void run(PinTarget what) {
		if (!what.available()) {
			notice(Text.bad(Text.tr("ui.pin.unavailable", "You cannot use this here.")));
			return;
		}

		switch (what) {
			case PinTarget.OfFeature target -> {
				Feature feature = target.feature();

				if (feature != null && target.ask()) {
					UiScreen.show(new AskPopup(feature));
				} else if (feature != null) {
					use(feature, target.level(), target.options());
				}
			}
			case PinTarget.OfCommand target -> {
				Quick.used(target);
				Console.run(target.command());
			}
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
			case PinTarget.OfMacro target -> {
				Macro macro = target.macro();

				if (macro != null) {
					Quick.used(target);
					MacroRunner.toggle(macro);
				}
			}
			case PinTarget.OfFolder target -> {
				// Only a pin knows the name of its folder, so this goes through the other way of running.
			}
		}
	}

	/** Gives something a star, or takes it away. */
	public static void star(PinTarget target) {
		if (ClientState.previewing()) {
			notice(Text.bad(Text.tr("ui.preview.view_only", "This is a preview. Nothing can be changed here.")));
		} else if (!Quick.toggleFavourite(target)) {
			notice(Text.bad(Text.tr("ui.star.full", "There are too many stars. Take one away first.")));
		} else if (Quick.isFavourite(target)) {
			notice(Text.tr("ui.star.added", "%s has a star now. It is at the top of Home.", target.name()));
		} else {
			notice(Text.tr("ui.star.removed", "%s has no star any more.", target.name()));
		}
	}

	public static void notice(Component message) {
		UiScreen screen = UiScreen.current();

		if (screen != null) {
			screen.notice(message);
		}
	}
}
