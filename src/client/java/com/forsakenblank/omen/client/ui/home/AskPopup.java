package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.permission.Levels;

import java.util.List;

/** Asks for the level and options of a feature, and then uses it. */
public final class AskPopup extends Popup {
	private static final int WIDTH = 220;

	private final Feature feature;
	private final Form form = this.add(new Form());
	private final OptionFields options;

	public AskPopup(Feature feature) {
		super(feature.name(), WIDTH);
		this.feature = feature;
		this.options = new OptionFields(this.form, feature, "");

		if (ClientState.status(feature).on()) {
			this.form.wide(new UiButton(Text.tr("ui.ask.off", "Turn off"), () -> {
				this.close();
				Actions.use(feature, 0, "");
			}).look(UiButton.Look.DANGER));
		}

		for (int level : levels(feature)) {
			this.form.wide(new UiButton(feature.levels() == 1 ? Text.tr("ui.use", "Use") : feature.nameWithLevel(level), () -> this.use(level)));
		}

		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
	}

	/** The levels this player can use. */
	public static List<Integer> levels(Feature feature) {
		AccessPayload.FeatureAccess access = ClientState.access(feature.id());
		return access == null ? List.of() : Levels.list(access.levels() & Levels.upTo(feature.levels()));
	}

	private void use(int level) {
		try {
			String typed = this.options.read(true);
			this.close();
			Actions.use(this.feature, level, typed);
		} catch (RefusedException e) {
			this.problem(e.reason());
		}
	}

	@Override
	protected void opened() {
		TextField first = this.options.first();

		if (first != null) {
			this.focus(this.form, first);
		}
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
