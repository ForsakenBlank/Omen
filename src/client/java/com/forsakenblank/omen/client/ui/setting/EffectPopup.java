package com.forsakenblank.omen.client.ui.setting;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.EffectAmount;
import com.forsakenblank.omen.setting.EffectAmountType;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;

/** Asks how strong a potion effect is and how long it lasts. */
final class EffectPopup extends Popup {
	private static final int WIDTH = 240;
	private static final int MAX_LENGTH = 20;

	private final EffectAmount effect;
	private final Consumer<EffectAmount> onSave;
	private final Form form = this.add(new Form());
	private final TextField strength;
	private final TextField time;

	EffectPopup(Component title, EffectAmount effect, Consumer<EffectAmount> onSave) {
		super(title, WIDTH);
		this.effect = effect;
		this.onSave = onSave;
		Component strengthLabel = Text.tr("ui.debuff.level", "Effect level");
		this.strength = this.form.row(strengthLabel, new TextField(strengthLabel, MAX_LENGTH));
		this.strength.setQuietly(String.valueOf(effect.strength()));
		Component timeLabel = Text.tr("ui.effect.time", "How long, 0s for no end");
		this.time = this.form.row(timeLabel, new TextField(timeLabel, MAX_LENGTH));
		this.time.setQuietly(EffectAmountType.TIME.format(effect.time()));
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
	}

	@Override
	protected void confirm() {
		try {
			this.onSave.accept(new EffectAmount(this.effect.effect(), EffectAmountType.STRENGTH.parse(this.strength.getValue()), EffectAmountType.TIME.parse(this.time.getValue())));
			this.close();
		} catch (RefusedException e) {
			this.problem(e.reason());
		}
	}

	@Override
	protected void opened() {
		this.focus(this.form, this.strength);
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
