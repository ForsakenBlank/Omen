package com.forsakenblank.omen.client.ui.setting;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.pick.Entries;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Debuff;
import com.forsakenblank.omen.feature.DebuffType;
import com.forsakenblank.omen.setting.Choice;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.RegistryType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/** Fills in one debuff: what it is, how bad it is, and when it happens. */
final class DebuffPopup extends Popup {
	private static final int WIDTH = 260;
	private static final int MAX_LENGTH = 20;
	private static final int DEFAULT_DURATION = 10_000;

	private final Consumer<Debuff> onSave;
	private final TextField strength = new TextField(Text.tr("ui.debuff.strength", "How much"), MAX_LENGTH);
	private final TextField duration = new TextField(Text.tr("ui.debuff.duration", "How long"), MAX_LENGTH)
		.placeholder(Text.tr("ui.debuff.duration_hint", "Such as 10s or 1m30s"));
	private Form form = new Form();
	private Debuff.Type type;
	private Debuff.When when;
	private @Nullable Item item;
	private @Nullable MobEffect effect;

	/** @param debuff what is filled in at the start */
	DebuffPopup(Debuff debuff, Consumer<Debuff> onSave) {
		super(Text.tr("ui.debuff.title", "Debuff"), WIDTH);
		this.onSave = onSave;
		this.type = debuff.type();
		this.when = debuff.when();
		this.item = debuff.item();
		this.effect = debuff.effect();
		this.strength.setQuietly(String.valueOf(debuff.strength()));
		this.duration.setQuietly(DurationType.text(debuff.duration() == 0 ? DEFAULT_DURATION : debuff.duration()));
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
		this.rebuild();
	}

	/** Another kind of debuff needs other fields. */
	private void rebuild() {
		this.remove(this.form);
		this.form = this.add(new Form());

		Component typeLabel = Text.tr("ui.debuff.type", "Takes or gives");
		this.form.row(typeLabel, new Dropdown<>(typeLabel, List.of(Debuff.Type.values()), this.type, Choice::displayName, picked -> {
			this.type = picked;
			this.rebuild();
		}));

		switch (this.type) {
			case ITEM -> this.form.row(Text.tr("ui.debuff.item", "Item"), this.pickButton(RegistryType.ITEM, this.item, picked -> this.item = picked));
			case EFFECT -> this.form.row(Text.tr("ui.debuff.effect", "Effect"), this.pickButton(RegistryType.EFFECT, this.effect, picked -> this.effect = picked));
			case HUNGER, HEALTH, XP -> {
			}
		}

		this.form.row(switch (this.type) {
			case HUNGER -> Text.tr("ui.debuff.hunger", "Hunger points, 20 is the whole bar");
			case HEALTH -> Text.tr("ui.debuff.health", "Half hearts");
			case XP -> Text.tr("ui.debuff.xp", "XP levels");
			case ITEM -> Text.tr("ui.debuff.items", "How many");
			case EFFECT -> Text.tr("ui.debuff.level", "Effect level");
		}, this.strength);

		if (this.type == Debuff.Type.EFFECT) {
			this.form.row(this.duration.getMessage(), this.duration);
		}

		Component whenLabel = Text.tr("ui.debuff.when", "When");
		this.form.row(whenLabel, new Dropdown<>(whenLabel, List.of(Debuff.When.values()), this.when, Choice::displayName, picked -> this.when = picked));
		this.problem(null);
	}

	private <T> UiButton pickButton(RegistryType<T> registry, @Nullable T now, Consumer<T> onPick) {
		Component title = registry == RegistryType.ITEM ? Text.tr("ui.debuff.pick_item", "Pick an item") : Text.tr("ui.debuff.pick_effect", "Pick an effect");
		Component text = now == null ? Text.tr("ui.debuff.pick", "Pick...") : Entries.name(registry, now);
		UiButton button = new UiButton(text, () -> Entries.pick(registry, title, picked -> {
			onPick.accept(picked);
			this.rebuild();
		}));
		return now == null ? button : button.picture(Entries.picture(now));
	}

	@Override
	protected void confirm() {
		try {
			Debuff debuff = this.read();
			this.close();
			this.onSave.accept(debuff);
		} catch (RefusedException e) {
			this.problem(e.reason());
		}
	}

	/** Puts it together the way it is typed, because reading that checks everything. */
	private Debuff read() throws RefusedException {
		List<String> words = new ArrayList<>(List.of(this.type.id()));

		if (this.type == Debuff.Type.ITEM) {
			words.add(RegistryType.ITEM.format(picked(this.item)));
		} else if (this.type == Debuff.Type.EFFECT) {
			words.add(RegistryType.EFFECT.format(picked(this.effect)));
		}

		words.add(oneWord(this.strength));

		if (this.type == Debuff.Type.EFFECT) {
			words.add(oneWord(this.duration));
		}

		words.add(this.when.id());
		return DebuffType.INSTANCE.parse(String.join(" ", words));
	}

	private static <T> T picked(@Nullable T value) throws RefusedException {
		if (value == null) {
			throw new RefusedException(Text.tr("ui.debuff.nothing_picked", "Pick what it is first."));
		}

		return value;
	}

	private static String oneWord(TextField field) {
		String typed = field.getValue().replace(" ", "");
		return typed.isEmpty() ? "?" : typed;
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
