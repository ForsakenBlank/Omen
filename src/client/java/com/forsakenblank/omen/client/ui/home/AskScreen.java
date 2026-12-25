package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.ui.layer.Layer;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.feature.Feature;

import net.minecraft.client.gui.GuiGraphics;

/** Asks for the level and options of a feature over the game, after its key was pressed. Closes with the popup. */
public final class AskScreen extends UiScreen {
	private final Feature feature;
	private boolean asked;

	public AskScreen(Feature feature) {
		super(feature.name());
		this.feature = feature;
	}

	@Override
	protected Layer createBase() {
		return new Layer() {
			@Override
			protected void arrange(int width, int height) {
			}
		};
	}

	@Override
	protected void init() {
		super.init();
		show(new AskPopup(this.feature));
		this.asked = true;
	}

	@Override
	public void tick() {
		super.tick();

		if (this.asked && !this.hasPopups()) {
			this.onClose();
		}
	}

	/** There is nowhere to type here. */
	@Override
	protected void fillConsole(String command) {
	}

	/** The game stays visible. */
	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
	}
}
