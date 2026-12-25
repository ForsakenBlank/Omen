package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.world.item.Items;

/** The admin tools that the player has, under a heading for each section. */
public final class AdminTab extends ListTab {
	public AdminTab() {
		super(Text.tr("ui.tab.admin", "Admin"), Items.SHIELD, Text.tr("ui.admin.empty", "You do not have access to any admin tools."));
	}

	private static List<AdminTool> tools() {
		return Arrays.stream(AdminTool.values()).filter(tool -> tool.hasPage() && ClientState.has(tool.node())).toList();
	}

	@Override
	public boolean visible() {
		return !tools().isEmpty();
	}

	@Override
	protected List<AbstractWidget> rows() {
		List<AbstractWidget> rows = new ArrayList<>();

		for (AdminTool.Section section : AdminTool.Section.values()) {
			List<AdminTool> tools = tools().stream().filter(tool -> tool.section() == section).toList();

			if (!tools.isEmpty()) {
				rows.add(new Heading(section.displayName()));
				tools.forEach(tool -> rows.add(row(tool)));
			}
		}

		return rows;
	}

	private static EntryRow row(AdminTool tool) {
		if (tool == AdminTool.SEE_HIDDEN) {
			return new EntryRow(tool.icon(), tool.displayName(), tool.description())
				.on(() -> ClientState.access().seesHidden())
				.button(new Toggle(tool.displayName(), () -> ClientState.access().seesHidden(), on -> Console.run("/omen seehidden " + (on ? "on" : "off"))), Toggle.WIDTH)
				.button(starButton(new PinTarget.OfTool(tool.id())))
				.button(pinButton(new PinTarget.OfTool(tool.id())));
		}

		UiButton open = new UiButton(Text.tr("ui.open", "Open"), () -> Actions.openTool(tool));
		return new EntryRow(tool.icon(), tool.displayName(), tool.description())
			.button(tool == AdminTool.PANIC ? open.look(UiButton.Look.DANGER) : open)
			.button(starButton(new PinTarget.OfTool(tool.id())))
			.button(pinButton(new PinTarget.OfTool(tool.id())));
	}
}
