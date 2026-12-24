package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.Cell;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.ListView;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;

/** Everything this player can pin, except for commands. */
final class AddPopup extends Popup {
	private static final int WIDTH = 240;
	private static final int ROW_HEIGHT = 20;
	private static final int MAX_ROWS = 9;

	private final List<PinTarget> targets = targets();
	private final TargetList list;

	AddPopup(Cell cell, Runnable onAdd) {
		super(Text.tr("ui.add.title", "What do you want to pin?"), WIDTH);
		this.list = this.add(new TargetList(target -> {
			ClientData.PINS.add(new Pin(target, cell));
			ClientData.changed();
			this.close();
			onAdd.run();
		}));
		this.list.setEntries(this.targets);
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
	}

	private static List<PinTarget> targets() {
		List<PinTarget> targets = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			targets.add(PinTarget.OfFeature.of(feature));
		}

		for (SettingPage page : SettingRegistry.pages()) {
			targets.add(new PinTarget.OfPage(page.id()));
		}

		for (AdminTool tool : AdminTool.values()) {
			targets.add(new PinTarget.OfTool(tool.id()));
		}

		return targets.stream().filter(PinTarget::available)
			.sorted(Comparator.comparingInt(PinTarget::order).thenComparing(target -> target.name().getString(), String.CASE_INSENSITIVE_ORDER))
			.toList();
	}

	@Override
	protected int contentHeight(int width) {
		return Math.clamp(this.targets.size(), 1, MAX_ROWS) * ROW_HEIGHT;
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.list, area);
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		super.drawBack(graphics, mouseX, mouseY);

		if (this.targets.isEmpty()) {
			Draw.text(graphics, Text.tr("ui.add.nothing", "You do not have access to anything yet."), this.list.getX(), this.list.getY() + 5, this.list.getWidth(), Theme.textMuted());
		}
	}

	private static final class TargetList extends ListView<PinTarget> {
		private static final int KIND_WIDTH = 60;

		private TargetList(Consumer<PinTarget> onPick) {
			super(ROW_HEIGHT, PinTarget::name, onPick);
		}

		@Override
		protected void drawEntry(GuiGraphics graphics, PinTarget target, Area area, boolean pointed) {
			drawRow(graphics, area, pointed);
			Draw.icon(graphics, target.icon(), area.x() + 2, area.y() + 2);
			int textX = area.x() + Draw.ICON_SIZE + 7;
			Draw.text(graphics, target.name(), textX, area.y() + 6, area.right() - textX - KIND_WIDTH - 8, Theme.text());
			Draw.rightText(graphics, target.kind(), area.right() - 4, area.y() + 6, KIND_WIDTH, Theme.textMuted());
		}
	}
}
