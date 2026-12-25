package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.console.CommandLine;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.RunPayload;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** The part of a popup for what a pin or key does: the command, or the level and options of a feature. */
public final class TargetFields {
	/** In the list of levels: ask every time. */
	private static final int ASK = -1;

	private final PinTarget target;

	// Only for commands.
	private @Nullable TextField command;

	// Only for features.
	private int level;
	private @Nullable OptionFields options;

	/** @param when the label of the choice between the levels */
	public TargetFields(Form form, PinTarget target, Component when) {
		this.target = target;

		if (target instanceof PinTarget.OfCommand of) {
			this.command = commandField(of.command());
			form.row(this.command.getMessage(), this.command);
		} else if (target instanceof PinTarget.OfFeature of && of.feature() != null) {
			this.addFeature(form, of, of.feature(), when);
		}
	}

	/** A field for any command, with autocomplete. */
	static TextField commandField(String command) {
		TextField field = new TextField(Text.tr("ui.pin.command", "Command"), RunPayload.MAX_LENGTH)
			.placeholder(Text.tr("ui.pin.command_hint", "Such as time set day"))
			.suggest(CommandLine::suggest, false);
		field.setQuietly(command);
		return field;
	}

	/** What was typed in a field for a command. */
	static String readCommand(TextField field) throws RefusedException {
		String typed = field.getValue().trim();

		if (typed.isEmpty() || typed.equals("/")) {
			throw new RefusedException(Text.tr("ui.pin.no_command", "Type the command that this should run."));
		}

		return typed;
	}

	private void addFeature(Form form, PinTarget.OfFeature of, Feature feature, Component when) {
		this.level = of.ask() ? ASK : of.level();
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
			form.row(when, new Dropdown<>(when, levels, this.level, choice -> levelName(feature, choice), choice -> this.level = choice));
		}

		this.options = new OptionFields(form, feature, of.options());

		if (!feature.options().isEmpty()) {
			form.wide(new Label(Text.tr("ui.pin.options_hint", "Asking each time also asks for these.")).colour(Theme.textMuted()));
		}
	}

	private static Component levelName(Feature feature, int choice) {
		return switch (choice) {
			case ASK -> Text.tr("ui.pin.ask", "Ask me each time");
			case 0 -> feature.levels() == 1 ? Text.tr("ui.pin.use", "Use it") : Text.tr("ui.pin.default_level", "Default level");
			default -> feature.nameWithLevel(choice);
		};
	}

	/** The field to start in, or null when there is none. */
	public @Nullable TextField first() {
		return this.command;
	}

	/** What was filled in. */
	public PinTarget read() throws RefusedException {
		if (this.command != null) {
			return new PinTarget.OfCommand(readCommand(this.command));
		}

		if (this.target instanceof PinTarget.OfFeature of && this.options != null) {
			boolean ask = this.level == ASK;
			return new PinTarget.OfFeature(of.id(), ask, ask ? 0 : this.level, ask ? "" : this.options.read(true));
		}

		return this.target;
	}
}
