package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.weapon.Formation;

import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** SWP-11: a picture of one formation from above, with its name under it. Drawn from the same places where the TNT comes down. */
final class FormationTile extends AbstractButton {
	static final int NAME_HEIGHT = 14;
	/** Enough to see what it looks like. */
	private static final int MOST_DOTS = 600;
	/** Always the same, so that the picture does not change while someone looks at it. */
	private static final long SEED = 7;
	private static final int GRASS = 0xFF3A5528;
	private static final int DARK_GRASS = 0xFF334B23;
	private static final int TNT = 0xFFFF6B4A;
	private static final int MARGIN = 3;

	private final BooleanSupplier selected;
	private final Runnable action;
	private final Formation formation;
	private List<Formation.Spot> spots = List.of();
	/** How many blocks there are from the middle to the edge of the picture. */
	private double seen = 1;

	FormationTile(Formation formation, BooleanSupplier selected, Runnable action) {
		super(0, 0, 0, 0, Component.empty().append(formation.displayName()));
		this.formation = formation;
		this.selected = selected;
		this.action = action;
	}

	/** Shows it with the settings of the weapon. All pictures have the same scale, so that it is clear which one is larger. */
	void show(int amount, int rings, int radius) {
		this.spots = this.formation.places(Math.min(MOST_DOTS, amount), rings, radius, RandomSource.create(SEED));
		this.seen = Math.max(1, Formation.DOUBLE_RINGS.reach(radius));
	}

	/** Clicking it does not take the keyboard away from anything. */
	@Override
	public boolean shouldTakeFocusAfterInteraction() {
		return false;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		this.action.run();
	}

	@Override
	protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		boolean chosen = this.selected.getAsBoolean();
		int border = Draw.showsFocus(this) ? Theme.text() : chosen ? Theme.accent() : this.isHovered() ? Theme.textMuted() : Theme.line();
		Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
		Area picture = area.cutBottom(NAME_HEIGHT);
		Draw.box(graphics, picture, GRASS, border);
		this.drawGrass(graphics, picture.inset(1));
		this.drawSpots(graphics, picture);

		Area name = new Area(area.x(), picture.bottom() - 1, area.width(), area.bottom() - picture.bottom() + 1);
		Draw.box(graphics, name, this.isHovered() ? Theme.hover() : Theme.button(), border);

		if (chosen) {
			Area inside = name.inset(1);
			graphics.fill(inside.x(), inside.y(), inside.right(), inside.bottom(), Theme.accentSoft());
		}

		Draw.centredText(graphics, this.getMessage(), name.x() + name.width() / 2, name.y() + (name.height() - Draw.TEXT_HEIGHT) / 2 + 1, name.width() - 4, Theme.text());
	}

	/** Some darker spots, always at the same places. */
	private void drawGrass(GuiGraphics graphics, Area area) {
		RandomSource random = RandomSource.create(SEED + this.formation.ordinal());

		for (int i = 0; i < area.width() * area.height() / 60; i++) {
			int x = area.x() + random.nextInt(Math.max(1, area.width() - 1));
			int y = area.y() + random.nextInt(Math.max(1, area.height() - 1));
			graphics.fill(x, y, x + 2, y + 1, DARK_GRASS);
		}
	}

	private void drawSpots(GuiGraphics graphics, Area picture) {
		double scale = (Math.min(picture.width(), picture.height()) / 2.0 - MARGIN) / this.seen;
		double middleX = picture.x() + picture.width() / 2.0;
		double middleY = picture.y() + picture.height() / 2.0;

		for (Formation.Spot spot : this.spots) {
			int x = Mth.floor(middleX + spot.x() * scale);
			int y = Mth.floor(middleY + spot.z() * scale);
			graphics.fill(x, y, x + 1, y + 1, TNT);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
