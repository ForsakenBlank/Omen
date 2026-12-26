package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.ShareFolder;
import com.forsakenblank.omen.net.ExportPayload;
import com.forsakenblank.omen.net.SharedFilePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;

/** Moves presets and learned moves between the server and the files on this player's own game. */
public final class FileTransfer {
	private FileTransfer() {
	}

	/** Asks the server for one. It is saved as a file when it comes in. */
	static void export(ShareFolder folder, String id) {
		if (ClientState.connected() && !ClientState.previewing()) {
			ClientPlayNetworking.send(new ExportPayload(folder, id));
		}
	}

	public static void received(SharedFilePayload payload) {
		// It becomes the name of a file, so nothing else can be in it.
		if (!payload.id().matches("[a-z0-9_]+")) {
			return;
		}

		ClientData.IO.supply(() -> payload.folder().write(payload.id(), payload.text())).whenCompleteAsync((file, error) -> {
			if (error == null) {
				Actions.notice(switch (payload.folder()) {
					case PRESETS -> Text.tr("ui.preset.exported", "Saved %s in config/omen/presets on your computer.", Text.value(file));
					case MOVES -> Text.tr("ui.move.exported", "Saved %s in config/omen/moves on your computer.", Text.value(file));
				});
			} else {
				failed(error);
			}
		}, Minecraft.getInstance());
	}

	/** Sends a file to the server, which makes a preset or a move of it. */
	static void importFile(ShareFolder folder, String file) {
		ClientData.IO.supply(() -> folder.read(file)).whenCompleteAsync((text, error) -> {
			if (error != null) {
				failed(error);
			} else if (ClientState.connected() && !ClientState.previewing() && Minecraft.getInstance().getConnection() != null) {
				ClientPlayNetworking.send(new SharedFilePayload(folder, "", text));
			}
		}, Minecraft.getInstance());
	}

	static void failed(Throwable error) {
		Omen.LOGGER.error("Could not use a file", error);
		Actions.notice(Text.bad(Text.tr("ui.preset.failed", "That file could not be used. The log of your game has the details.")));
	}
}
