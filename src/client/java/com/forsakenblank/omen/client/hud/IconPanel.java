package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.HudPlace;
import com.forsakenblank.omen.client.state.SpectateView;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Small icons next to each other. Those of the watched player, if there is one. */
final class IconPanel implements HudPanel {
	private static final int SIZE = 20;
	private static final int STEP = 22;
	private static final int GAP = STEP - SIZE;
	private static final int MOST_PER_ROW = 8;
	/** The hotbar with an offhand slot next to it. */
	private static final int HOTBAR_HALF = 126;
	/** From here on it is so low that it can be next to the hotbar. */
	private static final double LOW = 0.85;

	private final List<Icon> icons;
	private final int perRow;
	/** The first icon is at the side that this is close to, and the others grow away from it. */
	private final boolean fromRight;
	private final boolean fromBottom;

	private IconPanel(List<Icon> icons, HudPlace place, int screenWidth) {
		this.icons = icons;
		int besideHotbar = (int) ((screenWidth / 2 - HOTBAR_HALF) / (STEP * place.factor()));
		this.perRow = place.y() > LOW ? Math.clamp(besideHotbar, 1, MOST_PER_ROW) : MOST_PER_ROW;
		this.fromRight = place.x() > 0.5;
		this.fromBottom = place.y() > 0.5;
	}

	/**
	 * One icon.
	 *
	 * @param waiting it cannot be used right now
	 * @param level   in the top left corner, or empty
	 * @param charges in the top right corner, or empty
	 * @param time    in the bottom right corner, or empty
	 */
	private record Icon(Item item, boolean on, boolean waiting, String level, String charges, String time) {
		private static Icon of(Feature feature, ClientState.Status status) {
			boolean waiting = !status.on() && (status.cooldownLeft() > 0 || status.maxCharges() > 0 && status.chargesLeft() == 0);
			long time = status.on() ? status.timeLeft() : status.cooldownLeft();
			return new Icon(feature.icon(), status.on(), waiting,
				status.on() && feature.levels() > 1 ? String.valueOf(status.level()) : "",
				status.maxCharges() > 0 ? String.valueOf(status.chargesLeft()) : "",
				time > 0 ? Times.brief(time) : "");
		}
	}

	/** Abilities that are on, and macros that are running. Null when there is nothing to show. */
	static @Nullable HudPanel active(HudPlace place, int screenWidth) {
		List<Icon> icons = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			ClientState.Status status = status(feature);

			if (isActive(feature, status)) {
				icons.add(Icon.of(feature, status));
			}
		}

		for (MacroRunner.Run run : MacroRunner.running()) {
			icons.add(new Icon(run.macro().displayIcon(), true, false, "", run.progress(), run.timeLeft() > 0 ? Times.brief(run.timeLeft()) : ""));
		}

		return icons.isEmpty() ? null : new IconPanel(icons, place, screenWidth);
	}

	/** What is on cooldown or has used charges. Null when there is nothing to show. */
	static @Nullable HudPanel cooldowns(HudPlace place, int screenWidth) {
		List<Icon> icons = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			ClientState.Status status = status(feature);

			if (!isActive(feature, status) && (status.cooldownLeft() > 0 || status.chargesLeft() < status.maxCharges())) {
				icons.add(Icon.of(feature, status));
			}
		}

		return icons.isEmpty() ? null : new IconPanel(icons, place, screenWidth);
	}

	/** Something to see while moving it around. */
	static HudPanel sample(boolean active, HudPlace place, int screenWidth) {
		return new IconPanel(active
			? List.of(new Icon(Items.ENDER_EYE, true, false, "2", "", "45s"), new Icon(Items.SPYGLASS, true, false, "1", "", ""))
			: List.of(new Icon(Items.ENDER_PEARL, false, true, "", "", "12s"), new Icon(Items.FEATHER, false, false, "", "2", "")), place, screenWidth);
	}

	private static ClientState.Status status(Feature feature) {
		return SpectateView.watched() == null ? ClientState.status(feature) : SpectateView.status(feature);
	}

	/** Traits are always on, so only their cooldown and charges are worth showing. */
	private static boolean isActive(Feature feature, ClientState.Status status) {
		return status.on() && !(feature instanceof Trait);
	}

	@Override
	public int width() {
		return Math.min(this.icons.size(), this.perRow) * STEP - GAP;
	}

	@Override
	public int height() {
		return Math.ceilDiv(this.icons.size(), this.perRow) * STEP - GAP;
	}

	@Override
	public void draw(GuiGraphics graphics) {
		for (int i = 0; i < this.icons.size(); i++) {
			int x = i % this.perRow * STEP;
			int y = i / this.perRow * STEP;
			draw(graphics, this.icons.get(i), new Area(this.fromRight ? this.width() - SIZE - x : x, this.fromBottom ? this.height() - SIZE - y : y, SIZE, SIZE));
		}
	}

	private static void draw(GuiGraphics graphics, Icon icon, Area area) {
		Draw.box(graphics, area, Theme.hud(), icon.on ? Theme.accent() : Theme.line());
		Draw.icon(graphics, icon.item, area.x() + 2, area.y() + 2);

		if (icon.waiting) {
			graphics.fill(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, Theme.unavailable());
		}

		Draw.text(graphics, Text.plain(icon.level), area.x() + 2, area.y() + 2, SIZE, Theme.accent());
		Draw.rightText(graphics, Text.plain(icon.charges), area.right() - 1, area.y() + 2, SIZE, Theme.textMuted());
		Draw.rightText(graphics, Text.plain(icon.time), area.right() - 1, area.bottom() - Draw.TEXT_HEIGHT - 1, SIZE, Theme.text());
	}
}
