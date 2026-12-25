package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PlayerPopup;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.network.chat.Component;

/** What the pages for events have in common. */
final class EventFields {
	static final DurationType TIME = new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(30));
	private static final ChoiceType<LifeColour> COLOURS = new ChoiceType<>(LifeColour.class);

	private EventFields() {
	}

	/** Picks who something is for, and remembers it. */
	static final class Who {
		private static final View.GroupInfo PLAYER = new View.GroupInfo("", Text.tr("ui.loadout.player", "A player..."));

		private View.GroupInfo picked;
		private final List<View.GroupInfo> groups;

		Who(List<View.GroupInfo> groups) {
			this.groups = new ArrayList<>(groups);
			this.picked = groups.isEmpty() ? new View.GroupInfo("all", Text.tr("audience.all", "Everyone")) : groups.getFirst();
			this.groups.add(PLAYER);
		}

		/** As it goes in a command. */
		String id() {
			return this.picked.id();
		}

		Dropdown<View.GroupInfo> field() {
			return new Dropdown<>(label(), this.groups, this.picked, View.GroupInfo::name, this::pick).follow(() -> this.picked);
		}

		static Component label() {
			return Text.tr("ui.event.who", "For whom");
		}

		private void pick(View.GroupInfo group) {
			if (group == PLAYER) {
				UiScreen.show(new PlayerPopup(Text.tr("ui.loadout.pick_player", "Which player?"), name -> this.picked = new View.GroupInfo(name, Text.plain(name))));
			} else {
				this.picked = group;
			}
		}
	}

	static LifeColour colour(String id) {
		try {
			return COLOURS.parse(id);
		} catch (RefusedException e) {
			return LifeColour.WHITE;
		}
	}

	static Component colourName(LifeColour colour) {
		return colour.displayName().copy().withStyle(colour.formatting());
	}

	static Dropdown<LifeColour> colours(Supplier<LifeColour> now, Consumer<LifeColour> onChange) {
		return new Dropdown<>(Text.tr("ui.event.colour", "Colour"), COLOURS.choices, now.get(), EventFields::colourName, onChange).follow(now);
	}

	/** Checks a time that was typed, and writes it the way commands read it. */
	static String time(String typed) throws RefusedException {
		return DurationType.text(TIME.parse(typed));
	}

	/** Checks that something was typed. */
	static String required(String typed) throws RefusedException {
		String clean = typed.trim();

		if (clean.isEmpty()) {
			throw new RefusedException(Text.tr("ui.event.empty", "Type a text first."));
		}

		return clean;
	}
}
