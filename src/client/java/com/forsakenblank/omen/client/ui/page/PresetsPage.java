package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PickPopup;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Choice;
import com.forsakenblank.omen.setting.PresetFiles;

import java.nio.file.Files;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.world.item.Items;

/** Settings presets: switch with one click, make them of the settings as they are now, and move them as files. */
public final class PresetsPage extends ViewPage<View.Presets> {
	private final RowList rows = this.add(new RowList(Text.tr("ui.preset.none", "There are no presets yet. Save current keeps all settings as they are now under a name.")));
	private final UiButton save = new UiButton(Text.tr("ui.preset.save", "Save current"), () ->
		UiScreen.show(TextPopup.name(Text.tr("ui.preset.new", "New preset"), "", name -> Console.run("/omen preset save " + name))))
		.hint(Text.tr("ui.preset.save.hint", "Make a preset of all settings as they are now"));
	private final UiButton importButton = new UiButton(Text.tr("ui.preset.import", "Import"), () -> UiScreen.show(new ImportPopup()))
		.hint(Text.tr("ui.preset.import.hint", "Make a preset of a file on your computer"));

	public PresetsPage() {
		super(AdminTool.PRESETS.displayName(), AdminTool.PRESETS.icon(), View.Presets.class);
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.PRESETS.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.save, this.importButton);
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.PRESETS, "", 1);
	}

	@Override
	protected void show(View.Presets view) {
		this.rows.setRows(view.presets().stream().map(this::row).toList());
	}

	private EntryRow row(View.PresetInfo preset) {
		boolean inUse = preset.differences() == 0;
		UiButton use = new UiButton(Text.tr("ui.preset.use", "Switch"), () -> Console.run("/omen preset use " + preset.id()))
			.look(UiButton.Look.PRIMARY)
			.hint(Text.tr("ui.preset.use.hint", "Change all settings to the ones in this preset"));
		use.active = !inUse;
		// The menu opens under the button, which only has a place later.
		UiButton[] more = new UiButton[1];
		more[0] = new UiButton(Text.tr("ui.preset.more", "More"), () -> Menu.openUnder(this.menu(preset),
			new Area(more[0].getX(), more[0].getY(), more[0].getWidth(), more[0].getHeight())));
		return new EntryRow(AdminTool.PRESETS.icon(), Text.plain(preset.name()), inUse
			? Text.tr("ui.preset.in_use", "In use now")
			: Text.tr("ui.preset.differences", "Switching changes %s settings", preset.differences()))
			.on(() -> inUse)
			.button(use)
			.button(more[0]);
	}

	private List<MenuItem> menu(View.PresetInfo preset) {
		return List.of(
			MenuItem.of(Text.tr("ui.preset.export", "Export to a file"), () -> PresetTransfer.export(preset.id())),
			MenuItem.of(Text.tr("ui.rename", "Rename"), () -> UiScreen.show(TextPopup.name(Text.tr("ui.rename", "Rename"), preset.name(),
				name -> Console.run("/omen preset rename " + preset.id() + " " + name)))),
			MenuItem.of(Text.tr("ui.preset.update", "Replace with current settings"), () -> Actions.confirm(
				Text.tr("ui.preset.update", "Replace with current settings"),
				Text.tr("ui.preset.ask_update", "Put the settings as they are now in %s? What is in it now is lost.", preset.name()),
				Text.tr("ui.preset.replace", "Replace"),
				() -> Console.run("/omen preset update " + preset.id()))),
			MenuItem.of(Text.tr("ui.delete", "Delete"), () -> Actions.confirm(
				Text.tr("ui.preset.delete", "Delete preset"),
				Text.tr("ui.preset.ask_delete", "Delete the preset %s? The settings that are in use do not change.", preset.name()),
				Text.tr("ui.delete", "Delete"),
				() -> Console.run("/omen preset delete " + preset.id()))));
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}

	/** The files in {@code config/omen/presets} on this computer. */
	private static final class ImportPopup extends PickPopup<String> {
		private ImportPopup() {
			super(Text.tr("ui.preset.import_title", "Import a preset from config/omen/presets"), false, List.of(), PresetTransfer::importFile);
			this.button(new UiButton(Text.tr("ui.preset.folder", "Open folder"), ImportPopup::openFolder));
			this.button(new UiButton(Text.tr("ui.audit.reload", "Reload"), this::load));
			this.load();
		}

		private void load() {
			ClientData.IO.supply(PresetFiles::list).whenCompleteAsync((files, error) -> {
				if (error != null) {
					PresetTransfer.failed(error);
					return;
				}

				this.setChoices(files.stream().map(file -> Choice.of(file, Text.plain(file), "", Picture.of(Items.PAPER))).toList());
				this.problem(files.isEmpty() ? Text.tr("ui.preset.no_files", "There are no files yet. Put them in the folder.") : null);
			}, Minecraft.getInstance());
		}

		private static void openFolder() {
			ClientData.IO.supply(() -> Files.createDirectories(PresetFiles.folder())).whenCompleteAsync((folder, error) -> {
				if (error == null) {
					Util.getPlatform().openPath(folder);
				} else {
					PresetTransfer.failed(error);
				}
			}, Minecraft.getInstance());
		}
	}
}
