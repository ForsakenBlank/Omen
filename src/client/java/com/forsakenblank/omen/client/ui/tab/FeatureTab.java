package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.client.ui.home.AskPopup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.page.FeaturePages;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.feature.Trait;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** The abilities and tools, or the traits, that the player has. */
public final class FeatureTab extends ListTab {
	private static final int LEVEL_WIDTH = 18;

	private final boolean traits;

	private FeatureTab(boolean traits, Component name, Item icon, Component emptyText) {
		super(name, icon, emptyText);
		this.traits = traits;
	}

	public static FeatureTab abilities() {
		return new FeatureTab(false, Text.tr("ui.tab.abilities", "Abilities"), Items.ENDER_EYE,
			Text.tr("ui.abilities.empty", "This version of Omen has no abilities or tools."));
	}

	public static FeatureTab traits() {
		return new FeatureTab(true, Text.tr("ui.tab.traits", "Traits"), Items.FEATHER,
			Text.tr("ui.traits.empty", "This version of Omen has no traits."));
	}

	private List<Feature> features() {
		return FeatureRegistry.all().stream()
			.filter(feature -> feature instanceof Trait == this.traits && ClientState.access(feature.id()) != null)
			.toList();
	}

	/** The owner has access to everything, so they always see it. */
	@Override
	public boolean visible() {
		return ClientState.access().owner() || !this.features().isEmpty();
	}

	@Override
	protected List<EntryRow> rows() {
		return this.features().stream().map(FeatureTab::row).toList();
	}

	private static EntryRow row(Feature feature) {
		EntryRow row = new EntryRow(feature.icon(), feature.name(), feature.description())
			.on(() -> ClientState.status(feature).on())
			.state(() -> state(feature));

		if (feature instanceof Trait) {
			row.button(new Toggle(feature.name(), () -> ClientState.status(feature).on(), on -> Actions.use(feature, 0, "")), Toggle.WIDTH);
		}

		Supplier<Tab> page = FeaturePages.of(feature);

		if (page != null) {
			row.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(page.get())));
		} else if (!feature.options().isEmpty()) {
			row.button(new UiButton(Text.tr("ui.use_more", "Use..."), () -> UiScreen.show(new AskPopup(feature))));
		} else if (feature.levels() > 1) {
			for (int level : AskPopup.levels(feature)) {
				row.button(new UiButton(Text.plain(String.valueOf(level)), () -> Actions.use(feature, level, ""))
					.selected(() -> ClientState.status(feature).on() && ClientState.status(feature).level() == level)
					.hint(feature.nameWithLevel(level)), LEVEL_WIDTH);
			}
		} else if (!(feature instanceof Trait)) {
			row.button(new UiButton(Text.tr("ui.use", "Use"), () -> Actions.use(feature, 0, "")).selected(() -> ClientState.status(feature).on()));
		}

		if (!feature.page().settings().isEmpty()) {
			row.button(new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(feature.page())));
		}

		return row.button(starButton(PinTarget.OfFeature.of(feature))).button(pinButton(PinTarget.OfFeature.of(feature)));
	}

	/** How it is doing right now, or null when there is nothing to say. */
	private static @Nullable Component state(Feature feature) {
		ClientState.Status status = ClientState.status(feature);
		MutableComponent text = Component.empty();

		if (status.on()) {
			text.append(feature.levels() == 1 ? Text.tr("ui.on", "On") : Text.tr("ui.on_level", "On, level %s", status.level()));

			if (status.timeLeft() >= 0) {
				text.append(", ").append(Text.tr("ui.time_left", "%s left", Times.brief(status.timeLeft())));
			}
		} else if (status.cooldownLeft() > 0) {
			text.append(Text.tr("ui.ready_in", "Ready in %s", Times.brief(status.cooldownLeft())));
		} else if (feature instanceof Trait) {
			text.append(Text.tr("ui.off", "Off"));
		} else if (feature instanceof Tool || status.maxCharges() == 0) {
			return null;
		}

		if (status.maxCharges() > 0) {
			text.append(text.getSiblings().isEmpty() ? "" : ", ").append(Text.tr("ui.charges", "%s of %s charges", status.chargesLeft(), status.maxCharges()));
		}

		return text;
	}
}
