package com.forsakenblank.omen.client.ui.setting;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.ColourPopup;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.ColourType;

import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

/** A colour that is kept on the server. It can be typed, or picked by clicking on the square. */
public final class ColourField extends Group {
	private static final int GAP = 3;

	private final Supplier<Integer> value;
	private final AbstractWidget square;
	private final ValueField field;

	public ColourField(Component label, Supplier<Integer> value, Consumer<Integer> onChange) {
		this.value = value;
		this.square = this.add(new Square(label, onChange));
		this.field = this.add(new ValueField(label, 20, () -> ColourType.INSTANCE.format(value.get()), typed -> onChange.accept(ColourType.INSTANCE.parse(typed))));
		this.setHeight(UiButton.HEIGHT);
	}

	@Override
	protected void arrange() {
		int size = this.getHeight();
		put(this.square, this.getX(), this.getY(), size, size);
		put(this.field, this.getX() + size + GAP, this.getY(), this.getWidth() - size - GAP, size);
	}

	private final class Square extends UiButton {
		private Square(Component label, Consumer<Integer> onChange) {
			super(label, () -> UiScreen.show(new ColourPopup(onChange::accept)));
			this.hint(Text.tr("ui.colour.title", "Pick a colour"));
		}

		@Override
		protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
			Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
			boolean marked = Draw.showsFocus(this) || this.active && this.isHovered();
			Draw.box(graphics, area, ARGB.opaque(ColourField.this.value.get()), marked ? Theme.text() : Theme.line());
		}
	}
}
