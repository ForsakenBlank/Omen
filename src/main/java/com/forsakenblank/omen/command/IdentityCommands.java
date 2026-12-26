package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.NameSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingScope;

import java.util.List;
import java.util.UUID;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** {@code /omen identity} and {@code /omen seehidden} */
final class IdentityCommands {
	private static final String PLAYER = "player";
	private static final String VALUE = "value";

	private IdentityCommands() {
	}

	/** Short forms of the settings on the names page, for one player. */
	static LiteralArgumentBuilder<CommandSourceStack> identity() {
		return Commands.literal("identity")
			.requires(CommandTools.visible((omen, actor) -> canChange(omen, actor) || omen.permissions.allowed(actor, AdminTool.SEE_HIDDEN.node())))
			.then(CommandTools.player(PLAYER)
				.executes(CommandTools.run(IdentityCommands::info))
				.then(change("name", NameSettings.SHOWN_NAME))
				.then(change("skin", NameSettings.SHOWN_SKIN))
				.then(change("offlist", NameSettings.OFF_LIST))
				.then(change("hidetag", NameSettings.HIDE_NAME_TAGS))
				.then(Commands.literal("reset").requires(CommandTools.visible(IdentityCommands::canChange))
					.executes(CommandTools.admin(IdentityCommands::reset))));
	}

	private static boolean canChange(OmenServer omen, Actor actor) {
		return omen.permissions.allowed(actor, Nodes.settings(NameSettings.PAGE));
	}

	private static <T> LiteralArgumentBuilder<CommandSourceStack> change(String name, Setting<T> setting) {
		return Commands.literal(name).requires(CommandTools.visible(IdentityCommands::canChange))
			.then(CommandTools.rest(VALUE)
				.suggests((context, builder) -> setting.type().suggest(builder))
				.executes(CommandTools.admin(call -> {
					NameAndId target = call.player(PLAYER);
					T value = setting.type().parse(call.text(VALUE));
					call.omen().settings.set(call.actor(), setting, new SettingScope.OfPlayer(target.id(), target.name()), value);
					call.reply(Text.tr("setting.changed", "%s is now %s%s.", setting.name(), Text.value(setting.type().format(value)),
						Text.tr("setting.for_player", " for %s", target.name())));
				})));
	}

	private static void reset(CommandCall call) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		int count = call.omen().settings.reset(call.actor(), NameSettings.PAGE.settings(), new SettingScope.OfPlayer(target.id(), target.name()));
		call.reply(Text.tr("identity.reset", "Reset %s settings about the name and looks of %s.", count, target.name()));
	}

	private static void info(CommandCall call) throws RefusedException {
		OmenServer omen = call.omen();
		NameAndId target = call.player(PLAYER);
		ServerPlayer player = omen.server.getPlayerList().getPlayer(target.id());
		call.reply(Text.title(Text.tr("identity.title", "Identity of %s", target.name())));

		// Whether someone is cloaked or disguised is only for those who can see it anyway.
		if (omen.identity.seesThrough(call.actor())) {
			Component look = player == null ? null : omen.identity.describe(player);
			call.reply(CommandTools.line(Text.tr("identity.info_now", "Right now"), player == null ? Text.tr("identity.info_offline", "not online")
				: look == null ? Text.tr("identity.info_real", "looks like themselves")
				: look));

			PlayerData data = omen.players.get(target.id());
			call.reply(CommandTools.line(Features.NICKNAME.name(), picked(data.nickname)));
			call.reply(CommandTools.line(Features.SKIN.name(), picked(data.skin)));
		}

		if (canChange(omen, call.actor())) {
			for (Setting<?> setting : List.of(NameSettings.SHOWN_NAME, NameSettings.SHOWN_SKIN, NameSettings.OFF_LIST, NameSettings.ANONYMOUS_LIST, NameSettings.HIDE_NAME_TAGS, NameSettings.HIDE_COORDINATES)) {
				call.reply(CommandTools.line(setting.name(), value(omen, setting, target.id())));
			}
		}
	}

	/** What they picked for themselves with /nick and /skin. */
	private static Component picked(String name) {
		return name.isEmpty() ? Text.muted(Text.tr("none", "none")) : Text.value(name);
	}

	private static <T> Component value(OmenServer omen, Setting<T> setting, UUID player) {
		return Text.value(setting.type().format(omen.settings.get(setting, player)));
	}

	static LiteralArgumentBuilder<CommandSourceStack> seeHidden() {
		return Commands.literal("seehidden").requires(CommandTools.has(AdminTool.SEE_HIDDEN))
			.executes(CommandTools.run(call -> setSeeHidden(call, !call.omen().players.get(call.actor().requirePlayer().getUUID()).seesHidden)))
			.then(Commands.literal("on").executes(CommandTools.run(call -> setSeeHidden(call, true))))
			.then(Commands.literal("off").executes(CommandTools.run(call -> setSeeHidden(call, false))));
	}

	private static void setSeeHidden(CommandCall call, boolean on) throws RefusedException {
		call.omen().identity.setSeesHidden(call.actor().requirePlayer(), on);
		call.reply(on
			? Text.tr("identity.sees", "You see everyone as they really are, also when they are cloaked or disguised.")
			: Text.tr("identity.sees_not", "You see what everyone else sees. Cloaked and disguised players are hidden from you too."));
	}
}
