package com.forsakenblank.omen.client.console;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.HudPart;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.ConsolePayload;
import com.forsakenblank.omen.net.RunPayload;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.SignableCommand;
import net.minecraft.util.Util;

/** Runs commands for the whole interface, and catches what the server answers. */
public final class Console {
	/** How long messages count as an answer when the server cannot tell which ones are. */
	private static final long GUESS_TIME = 1500;
	/** In case the end of an answer never comes. */
	private static final long ANSWER_TIME = 5000;

	/** Until when messages from the server are the answer to a console command. */
	private static long answerUntil;
	private static long guessUntil;
	private static boolean firstOfAnswer;

	private Console() {
	}

	public static void register() {
		ClientReceiveMessageEvents.ALLOW_GAME.register(Console::received);
		// Commands that were typed in chat.
		ClientSendMessageEvents.COMMAND.register(Quick::sent);
		ClientPlayNetworking.registerGlobalReceiver(ConsolePayload.TYPE, (payload, context) -> {
			answerUntil = payload.start() ? Util.getMillis() + ANSWER_TIME : 0;
			// Not everything that is answered here was a command, such as importing a file.
			firstOfAnswer |= payload.start();
		});
	}

	/** The player left the world. */
	public static void clear() {
		answerUntil = 0;
		guessUntil = 0;
		ConsoleLog.clear();
	}

	/** Runs what was typed in a console. */
	public static void type(String typed) {
		if (!typed.isBlank()) {
			ClientData.addHistory(typed.trim());
			run(typed);
		}
	}

	/** Runs a command, with or without a slash. What it answers goes to the console. */
	public static void run(String typed) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		String command = CommandLine.command(typed);

		if (connection == null) {
			return;
		}

		if (ClientState.previewing()) {
			UiScreen screen = UiScreen.current();

			if (screen != null) {
				screen.notice(Text.bad(Text.tr("ui.preview.view_only", "This is a preview. Nothing can be changed here.")));
			}

			return;
		}

		ConsoleLog.add(ConsoleLog.Kind.COMMAND, Text.plain(command));
		firstOfAnswer = true;
		Component problem = CommandLine.problem(connection, command);

		if (problem != null) {
			answer(ConsoleLog.Kind.PROBLEM, Text.bad(problem));
			sayInGame(Text.bad(problem));
			return;
		}

		Quick.sent(command);

		if (ClientState.connected() && command.length() <= RunPayload.MAX_LENGTH && !isClientCommand(command)
			&& !SignableCommand.hasSignableArguments(connection.getCommands().parse(command, connection.getSuggestionsProvider()))) {
			ClientPlayNetworking.send(new RunPayload(command));
		} else {
			// Chat messages have to be signed, which only Minecraft's own way of sending commands does.
			guessUntil = Util.getMillis() + GUESS_TIME;
			connection.sendCommand(command);
		}
	}

	/** For keys and macros. What is wrong with their commands would be seen nowhere without a console. */
	private static void sayInGame(Component message) {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.screen == null && !ClientData.hud(HudPart.CONSOLE).shown && minecraft.player != null) {
			minecraft.player.displayClientMessage(message, false);
		}
	}

	/** Commands of other mods that never go to the server. */
	private static boolean isClientCommand(String command) {
		CommandDispatcher<FabricClientCommandSource> commands = ClientCommandManager.getActiveDispatcher();
		return commands != null && commands.getRoot().getChild(command.split(" ", 2)[0]) != null;
	}

	/** Gives false when the message was shown here and does not have to go to chat too. */
	private static boolean received(Component message, boolean actionBar) {
		long now = Util.getMillis();
		UiScreen screen = UiScreen.current();
		boolean certain = now < answerUntil;

		if (certain || now < guessUntil) {
			answer(ConsoleLog.Kind.OUTPUT, message);
		} else if (actionBar && screen != null) {
			// It would be hard to see behind the screen.
			screen.notice(message);
		}

		if (actionBar || !certain || screen == null && !ClientData.hud(HudPart.CONSOLE).shown) {
			return true;
		}

		Minecraft.getInstance().getNarrator().saySystemChatQueued(message);
		return false;
	}

	private static void answer(ConsoleLog.Kind kind, Component message) {
		ConsoleLog.add(kind, message);
		UiScreen screen = UiScreen.current();

		if (screen != null && !screen.showsConsole()) {
			if (firstOfAnswer) {
				screen.notice(message);
			} else {
				screen.moreNotice();
			}
		}

		firstOfAnswer = false;
	}
}
