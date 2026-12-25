package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.Form;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.moderation.Punishments;
import com.forsakenblank.omen.setting.DurationType;

import java.util.List;

import net.minecraft.network.chat.Component;

/** Warns, mutes, kicks or bans someone, with a reason and a time. */
final class PunishPopup extends Popup {
	private static final int WIDTH = 270;
	private static final int MAX_NAME_LENGTH = 40;
	private static final int MAX_TIME_LENGTH = 20;

	private final Form form = this.add(new Form());
	private final TextField player;
	private final TextField time;
	private final TextField reason;
	private Kind kind;

	enum Kind {
		WARN("warn", Text.tr("ui.punish.warn", "Warn"), false),
		MUTE("mute", Text.tr("ui.punish.mute", "Mute"), true),
		KICK("kick", Text.tr("ui.punish.kick", "Kick"), false),
		BAN("ban", Text.tr("ui.punish.ban", "Ban"), true);

		private final String command;
		private final Component label;
		private final boolean timed;

		Kind(String command, Component label, boolean timed) {
			this.command = command;
			this.label = label;
			this.timed = timed;
		}

		Component label() {
			return this.label;
		}
	}

	/** @param player a name or UUID, or empty to ask for it */
	PunishPopup(Kind kind, String player) {
		super(Text.tr("ui.punish.title", "Punish a player"), WIDTH);
		this.kind = kind;
		Component what = Text.tr("ui.punish.what", "What");
		this.form.row(what, new Dropdown<>(what, List.of(Kind.values()), kind, Kind::label, picked -> {
			this.kind = picked;
			this.changed();
		}));
		Component who = Text.tr("ui.audit.player", "Player");
		this.player = this.form.row(who, new TextField(who, MAX_NAME_LENGTH));
		this.player.setQuietly(player);
		Component length = Text.tr("ui.punish.time", "How long");
		this.time = this.form.row(length, new TextField(length, MAX_TIME_LENGTH));
		this.time.setQuietly("1h");
		Component why = Text.tr("ui.punish.reason", "Reason");
		this.reason = this.form.row(why, new TextField(why, Punishments.MAX_REASON));
		this.form.wide(new Label(Text.tr("ui.punish.note", "A time such as 10m, 2h or 7d, or forever. It only counts for muting and banning. The player sees the reason.")).colour(Theme.textMuted()));
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.punish.do", "Do it"), this::confirm).look(UiButton.Look.DANGER));
		this.changed();
	}

	private void changed() {
		Group.enable(this.time, this.kind.timed);
	}

	@Override
	protected void confirm() {
		try {
			String name = this.player.getValue().trim();
			String why = this.reason.getValue().trim();

			if (name.isEmpty() || name.contains(" ")) {
				throw new RefusedException(Text.tr("ui.player.none", "Pick a player or type a name."));
			}

			if (this.kind == Kind.WARN && why.isEmpty()) {
				throw new RefusedException(Text.tr("punish.no_reason", "A warning needs a reason."));
			}

			long length = this.kind.timed ? Punishments.time(this.time.getValue().trim()) : 0;
			this.close();
			Console.run("/omen " + this.kind.command + " " + name
				+ (!this.kind.timed ? "" : " " + (length == 0 ? Punishments.FOREVER : DurationType.text(length)))
				+ (why.isEmpty() ? "" : " " + why));
		} catch (RefusedException e) {
			this.problem(e.reason());
		}
	}

	@Override
	protected void opened() {
		this.focus(this.form, this.player.getValue().isEmpty() ? this.player : this.reason);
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
