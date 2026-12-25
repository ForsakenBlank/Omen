package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.setting.DebuffEditor;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Debuff;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.permission.Levels;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** Everything about the player's own abilities as text: what is on, cooldowns, charges, roles, levels and debuffs. */
final class DebugPanel implements HudPanel {
	private static final int PADDING = 3;
	private static final int MIN_WIDTH = 120;
	private static final int MAX_WIDTH = 240;
	/** How often the text is made again, in milliseconds. */
	private static final long INTERVAL = 200;
	private static final Component SEPARATOR = Component.literal(", ");

	private static DebugPanel last = new DebugPanel(0, List.of());
	private static long madeAt;

	private final int width;
	private final List<FormattedCharSequence> lines;

	private DebugPanel(int width, List<FormattedCharSequence> lines) {
		this.width = width;
		this.lines = lines;
	}

	static HudPanel now(int screenWidth) {
		int width = Mth.clamp(screenWidth / 3, MIN_WIDTH, MAX_WIDTH);
		long time = Util.getMillis();

		if (width != last.width || time - madeAt > INTERVAL) {
			madeAt = time;
			last = new DebugPanel(width, text().stream().flatMap(line -> Draw.font().split(line, width - 2 * PADDING).stream()).toList());
		}

		return last;
	}

	private static List<Component> text() {
		List<Component> text = new ArrayList<>();
		text.add(Text.tr("ui.debug.title", "Omen debug").withColor(Theme.accent()));

		if (!ClientState.connected()) {
			text.add(Text.bad(Text.tr("ui.not_connected", "This server does not have the same Omen")));
			return text;
		}

		List<Component> active = new ArrayList<>();
		List<Component> traits = new ArrayList<>();
		List<Component> cooldowns = new ArrayList<>();
		List<Component> charges = new ArrayList<>();
		List<Component> levels = new ArrayList<>();
		List<Component> debuffs = new ArrayList<>();
		boolean everything = true;

		for (Feature feature : FeatureRegistry.all()) {
			AccessPayload.FeatureAccess access = ClientState.ownAccess(feature.id());
			int allowed = access == null ? Levels.NONE : access.levels() & Levels.upTo(feature.levels());
			everything &= allowed == Levels.upTo(feature.levels());

			if (access == null) {
				continue;
			}

			ClientState.Status status = ClientState.ownStatus(feature);
			levels.add(feature.levels() == 1 ? feature.name() : Text.tr("feature.with_level", "%s %s", feature.name(), Levels.format(allowed)));

			if (status.on()) {
				Component name = feature.nameWithLevel(status.level());
				(feature instanceof Trait ? traits : active).add(status.timeLeft() < 0 ? name : Text.tr("ui.debug.time", "%s (%s left)", name, Times.brief(status.timeLeft())));

				if (feature.debuffs() != null) {
					for (Debuff debuff : ClientState.value(access, feature.debuffs())) {
						debuffs.add(Text.tr("ui.debug.debuff", "%s: %s (%s)", feature.name(), DebuffEditor.describe(debuff), debuff.when().displayName()));
					}
				}
			}

			if (status.cooldownLeft() > 0) {
				cooldowns.add(Text.tr("ui.debug.cooldown", "%s %s", feature.name(), Times.brief(status.cooldownLeft())));
			}

			if (status.maxCharges() > 0) {
				charges.add(Text.tr("ui.debug.charge", "%s %s/%s", feature.name(), status.chargesLeft(), status.maxCharges()));
			}
		}

		List<Component> roles = new ArrayList<>();

		if (ClientState.ownAccess().owner()) {
			roles.add(Text.tr("ui.debug.owner", "Owner"));
		}

		for (AccessPayload.OwnRole role : ClientState.ownAccess().roles()) {
			roles.add(role.temporary() ? Text.tr("ui.debug.temporary", "%s (for a time)", role.displayName()) : role.displayName());
		}

		line(text, Text.tr("ui.debug.roles", "Roles"), roles);
		line(text, Text.tr("ui.debug.levels", "Levels"), everything ? List.of(Text.tr("ui.debug.everything", "every level of everything")) : levels);
		line(text, Text.tr("ui.debug.active", "Active"), active);
		line(text, Text.tr("ui.debug.traits", "Traits"), traits);
		line(text, Text.tr("ui.debug.cooldowns", "Cooldowns"), cooldowns);
		line(text, Text.tr("ui.debug.charges", "Charges"), charges);
		line(text, Text.tr("ui.debug.debuffs", "Debuffs"), debuffs);

		if (ClientState.ownActivity().held()) {
			text.add(Text.bad(Text.tr("ui.debug.held", "The panic button is held, so abilities are off for everyone.")));
		}

		return text;
	}

	private static void line(List<Component> text, Component name, List<Component> values) {
		text.add(Component.empty().append(Text.muted(name)).append(Text.muted(Component.literal(": ")))
			.append(values.isEmpty() ? Text.tr("ui.debug.none", "none") : ComponentUtils.formatList(values, SEPARATOR)));
	}

	@Override
	public int width() {
		return this.width;
	}

	@Override
	public int height() {
		return 2 * PADDING + this.lines.size() * Draw.LINE_HEIGHT - 1;
	}

	@Override
	public void draw(GuiGraphics graphics) {
		graphics.fill(0, 0, this.width, this.height(), Theme.hud());
		int y = PADDING;

		for (FormattedCharSequence line : this.lines) {
			graphics.drawString(Draw.font(), line, PADDING, y, Theme.text());
			y += Draw.LINE_HEIGHT;
		}
	}
}
