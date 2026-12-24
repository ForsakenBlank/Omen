package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.console.CommandLine;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.ItemPopup;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.RunPayload;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** The settings of a pin: its name, its icon, and what it does. Nothing changes until Save. */
final class PinPopup extends Popup {
	private static final int WIDTH = 270;
	/** In the list of levels: ask every time. */
	private static final int ASK = -1;

	private final Pin pin;
	private final boolean isNew;
	private final Runnable onSave;
	private final Form form = this.add(new Form());
	private final TextField name = new TextField(Text.tr("ui.pin.name", "Name"), Pin.MAX_NAME_LENGTH);
	private @Nullable Identifier customIcon;

	// Only for commands.
	private @Nullable TextField command;

	// Only for features.
	private int level;
	private @Nullable OptionFields options;

	/** @param isNew if the pin is not on Home yet. It is added when saving */
	PinPopup(Pin pin, boolean isNew, Runnable onSave) {
		super(isNew ? Text.tr("ui.pin.new_command", "New command") : Text.tr("ui.pin.title", "Pin settings"), WIDTH);
		this.pin = pin;
		this.isNew = isNew;
		this.onSave = onSave;
		this.customIcon = pin.customIcon;

		if (pin.target instanceof PinTarget.OfCommand target) {
			Component label = Text.tr("ui.pin.command", "Command");
			this.command = this.form.row(label, new TextField(label, RunPayload.MAX_LENGTH)
				.placeholder(Text.tr("ui.pin.command_hint", "Such as time set day"))
				.suggest(CommandLine::suggest, false));
			this.command.setQuietly(target.command());
		} else if (pin.target instanceof PinTarget.OfFeature target && target.feature() != null) {
			this.addFeature(target, target.feature());
		}

		this.name.setQuietly(pin.customName);
		this.name.placeholder(isNew ? Text.tr("ui.pin.name_command", "Same as the command") : pin.target.name());
		this.form.row(this.name.getMessage(), this.name);
		this.form.row(Text.tr("ui.pin.icon", "Icon"), new IconRow());

		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.save", "Save"), this::save).look(UiButton.Look.PRIMARY));
	}

	private void addFeature(PinTarget.OfFeature target, Feature feature) {
		this.level = target.ask() ? ASK : target.level();
		boolean canAsk = feature.levels() > 1 || !feature.options().isEmpty();

		if (canAsk) {
			List<Integer> levels = new ArrayList<>(List.of(0));

			if (feature.levels() > 1) {
				levels.addAll(AskPopup.levels(feature));
			}

			// Keep what was chosen, also when the player cannot use it on this server.
			if (this.level > 0 && !levels.contains(this.level)) {
				levels.add(this.level);
			}

			levels.add(ASK);
			Component label = Text.tr("ui.pin.default", "When clicked");
			this.form.row(label, new Dropdown<>(label, levels, this.level, choice -> levelName(feature, choice), choice -> this.level = choice));
		}

		this.options = new OptionFields(this.form, feature, target.options());

		if (!feature.options().isEmpty()) {
			this.form.wide(new Label(Text.tr("ui.pin.options_hint", "Asking each time also asks for these.")).colour(Theme.textMuted()));
		}
	}

	private static Component levelName(Feature feature, int choice) {
		return switch (choice) {
			case ASK -> Text.tr("ui.pin.ask", "Ask me each time");
			case 0 -> feature.levels() == 1 ? Text.tr("ui.pin.use", "Use it") : Text.tr("ui.pin.default_level", "Default level");
			default -> feature.nameWithLevel(choice);
		};
	}

	@Override
	protected void confirm() {
		this.save();
	}

	private void save() {
		try {
			this.pin.target = this.readTarget();
		} catch (RefusedException e) {
			this.problem(e.reason());
			return;
		}

		this.pin.customName = this.name.getValue().trim();
		this.pin.customIcon = this.customIcon;

		if (this.isNew) {
			ClientData.PINS.add(this.pin);
		}

		ClientData.changed();
		this.close();
		this.onSave.run();
	}

	private PinTarget readTarget() throws RefusedException {
		if (this.command != null) {
			String typed = this.command.getValue().trim();

			if (typed.isEmpty() || typed.equals("/")) {
				throw new RefusedException(Text.tr("ui.pin.no_command", "Type the command that this should run."));
			}

			return new PinTarget.OfCommand(typed);
		}

		if (this.pin.target instanceof PinTarget.OfFeature target && this.options != null) {
			boolean ask = this.level == ASK;
			return new PinTarget.OfFeature(target.id(), ask, ask ? 0 : this.level, ask ? "" : this.options.read(true));
		}

		return this.pin.target;
	}

	@Override
	protected void opened() {
		this.focus(this.form, this.command == null ? this.name : this.command);
	}

	@Override
	protected int contentHeight(int width) {
		return this.form.heightFor(width);
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.form, area);
	}

	/** The icon, which opens the list of items, and a button for the default one. */
	private final class IconRow extends Group {
		private static final int HEIGHT = 20;
		private static final int GAP = 4;

		private final UiButton pick = this.add(new UiButton(Component.empty(), () -> UiScreen.show(new ItemPopup(Text.tr("ui.item.title", "Pick an icon"), item ->
			this.set(BuiltInRegistries.ITEM.getKey(item))))));
		private final UiButton reset = this.add(new UiButton(Text.tr("ui.default", "Default"), () -> this.set(null)));

		private IconRow() {
			this.setHeight(HEIGHT);
			this.set(PinPopup.this.customIcon);
		}

		private void set(@Nullable Identifier id) {
			PinPopup.this.customIcon = id;
			Item item = id == null ? PinPopup.this.pin.target.icon() : BuiltInRegistries.ITEM.getOptional(id).orElseGet(PinPopup.this.pin.target::icon);
			this.pick.picture(Picture.of(item));
			this.pick.setMessage(new ItemStack(item).getHoverName());
			this.reset.active = id != null;
		}

		@Override
		protected void arrange() {
			int resetWidth = this.reset.preferredWidth();
			put(this.pick, this.getX(), this.getY(), this.getWidth() - resetWidth - GAP, HEIGHT);
			put(this.reset, this.getRight() - resetWidth, this.getY(), resetWidth, HEIGHT);
		}
	}
}
