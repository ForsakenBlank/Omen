package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.pick.PickPopup;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.ShareFolder;

import java.nio.file.Files;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.Items;

/** The files in one of the folders of {@code config/omen} on this computer. */
final class ImportPopup extends PickPopup<String> {
	private final ShareFolder folder;

	ImportPopup(ShareFolder folder, Component title) {
		super(title, false, List.of(), file -> FileTransfer.importFile(folder, file));
		this.folder = folder;
		this.button(new UiButton(Text.tr("ui.preset.folder", "Open folder"), this::openFolder));
		this.button(new UiButton(Text.tr("ui.audit.reload", "Reload"), this::load));
		this.load();
	}

	private void load() {
		ClientData.IO.supply(this.folder::list).whenCompleteAsync((files, error) -> {
			if (error != null) {
				FileTransfer.failed(error);
				return;
			}

			this.setChoices(files.stream().map(file -> Choice.of(file, Text.plain(file), "", Picture.of(Items.PAPER))).toList());
			this.problem(files.isEmpty() ? Text.tr("ui.preset.no_files", "There are no files yet. Put them in the folder.") : null);
		}, Minecraft.getInstance());
	}

	private void openFolder() {
		ClientData.IO.supply(() -> Files.createDirectories(this.folder.path())).whenCompleteAsync((folder, error) -> {
			if (error == null) {
				Util.getPlatform().openPath(folder);
			} else {
				FileTransfer.failed(error);
			}
		}, Minecraft.getInstance());
	}
}
