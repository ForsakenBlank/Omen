package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.ExportPayload;
import com.forsakenblank.omen.net.PresetFilePayload;
import com.forsakenblank.omen.setting.PresetFiles;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;

/** Moves presets between the server and the files on this player's own game. */
public final class PresetTransfer {
	private PresetTransfer() {
	}

	/** Asks the server for a preset. It is saved as a file when it comes in. */
	static void export(String preset) {
		if (ClientState.connected() && !ClientState.previewing()) {
			ClientPlayNetworking.send(new ExportPayload(preset));
		}
	}

	public static void received(PresetFilePayload payload) {
		// It becomes the name of a file, so nothing else can be in it.
		if (!payload.id().matches("[a-z0-9_]+")) {
			return;
		}

		ClientData.IO.supply(() -> PresetFiles.write(payload.id(), payload.text())).whenCompleteAsync((file, error) -> {
			if (error == null) {
				Actions.notice(Text.tr("ui.preset.exported", "Saved %s in config/omen/presets on your computer.", Text.value(file)));
			} else {
				failed(error);
			}
		}, Minecraft.getInstance());
	}

	/** Sends a file to the server, which makes a preset of it. */
	static void importFile(String file) {
		ClientData.IO.supply(() -> PresetFiles.read(file)).whenCompleteAsync((text, error) -> {
			if (error != null) {
				failed(error);
			} else if (ClientState.connected() && !ClientState.previewing() && Minecraft.getInstance().getConnection() != null) {
				ClientPlayNetworking.send(new PresetFilePayload("", text));
			}
		}, Minecraft.getInstance());
	}

	static void failed(Throwable error) {
		Omen.LOGGER.error("Could not use a preset file", error);
		Actions.notice(Text.bad(Text.tr("ui.preset.failed", "That file could not be used. The log of your game has the details.")));
	}
}
