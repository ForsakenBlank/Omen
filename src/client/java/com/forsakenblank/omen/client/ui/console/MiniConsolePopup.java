package com.forsakenblank.omen.client.ui.console;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.HudPart;
import com.forsakenblank.omen.client.state.Side;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.Slider;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.List;

import net.minecraft.network.chat.Component;

/** Settings of the mini command line. Everything changes right away. */
final class MiniConsolePopup extends Popup {
	private static final int WIDTH = 250;

	private final Form form = this.add(new Form());
	private final Runnable onChange;

	MiniConsolePopup(Runnable onChange) {
		super(Text.tr("ui.mini.title", "Mini command line"), WIDTH);
		this.onChange = onChange;

		Component side = Text.tr("ui.mini.side", "On Home");
		this.form.row(side, new Dropdown<>(side, List.of(Side.values()), ClientData.consoleSide, Side::displayName, value -> {
			ClientData.consoleSide = value;
			this.changed();
		}));

		Component hud = Text.tr("ui.mini.hud", "On the game screen");
		this.form.row(hud, new Toggle(hud, () -> ClientData.hud(HudPart.CONSOLE).shown, value -> {
			ClientData.hud(HudPart.CONSOLE).shown = value;
			this.changed();
		}));

		Component lines = Text.tr("ui.mini.lines", "Lines of output");
		this.form.row(lines, new Slider(lines, ClientData.MIN_LINES, ClientData.MAX_LINES, ClientData.consoleLines, value -> {
			ClientData.consoleLines = value;
			this.changed();
		}));

		this.form.wide(new Label(Text.tr("ui.mini.key", "While playing, press %s to type a command.", OmenKeys.commandLine().getTranslatedKeyMessage())).colour(Theme.textMuted()));
		this.button(new UiButton(Text.tr("ui.done", "Done"), this::close).look(UiButton.Look.PRIMARY));
	}

	private void changed() {
		ClientData.changed();
		this.onChange.run();
	}

	@Override
	protected int contentHeight(int width) {
		return this.form.heightFor(width);
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.form, area);
	}
}
