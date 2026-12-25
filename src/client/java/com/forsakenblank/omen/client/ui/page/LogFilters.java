package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.client.ui.widget.ValueField;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.moderation.blocks.LogQuery;
import com.forsakenblank.omen.setting.WholeType;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Fields next to each other that choose what is shown of the block logs: the player, the time, and maybe the radius. */
final class LogFilters extends Group {
	private static final int GAP = 4;
	private static final int MAX_NAME_LENGTH = 40;
	private static final int MAX_TIME_LENGTH = 20;
	private static final WholeType RADIUS = new WholeType(0, ModerationSettings.WIDEST);

	private final ValueField playerField;
	private final ValueField timeField;
	private final @Nullable ValueField radiusField;
	private String player = "";
	private String time = "";
	private String radius = "16";

	/** @param onChange runs after something was filled in */
	LogFilters(boolean withRadius, Runnable onChange) {
		Component who = Text.tr("ui.audit.player", "Player");
		this.playerField = this.add(new ValueField(who, MAX_NAME_LENGTH, () -> this.player, typed -> {
			if (typed.trim().contains(" ")) {
				throw new RefusedException(Text.tr("ui.player.none", "Pick a player or type a name."));
			}

			this.player = typed.trim();
			onChange.run();
		}));
		this.playerField.placeholder(Text.tr("ui.blocklog.player", "Player, or everyone"));
		Component when = Text.tr("ui.blocklog.time.label", "Time");
		this.timeField = this.add(new ValueField(when, MAX_TIME_LENGTH, () -> this.time, typed -> {
			if (!typed.isBlank()) {
				LogQuery.TIME.parse(typed);
			}

			this.time = typed.trim();
			onChange.run();
		}));
		this.timeField.placeholder(Text.tr("ui.blocklog.time", "Last 1h, or any time"));

		if (!withRadius) {
			this.radiusField = null;
			return;
		}

		Component far = Text.tr("ui.blocklog.radius", "Radius");
		this.radiusField = this.add(new ValueField(far, 4, () -> this.radius, typed -> {
			this.radius = String.valueOf(RADIUS.parse(typed));
			onChange.run();
		}));
		this.radiusField.placeholder(far);
	}

	String player() {
		return this.player;
	}

	/** In milliseconds, or 0 for any time. */
	long time() {
		try {
			return this.time.isEmpty() ? 0 : LogQuery.TIME.parse(this.time);
		} catch (RefusedException e) {
			return 0;
		}
	}

	int radius() {
		return Integer.parseInt(this.radius);
	}

	@Override
	protected void arrange() {
		int radiusWidth = this.radiusField == null ? 0 : 40;
		int width = (this.getWidth() - (this.radiusField == null ? GAP : 2 * GAP + radiusWidth)) / 2;
		put(this.playerField, this.getX(), this.getY(), width, UiButton.HEIGHT);
		put(this.timeField, this.getX() + width + GAP, this.getY(), width, UiButton.HEIGHT);

		if (this.radiusField != null) {
			put(this.radiusField, this.getX() + 2 * (width + GAP), this.getY(), radiusWidth, UiButton.HEIGHT);
		}
	}
}
