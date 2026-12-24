package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/** The settings of the server that the player may change. */
public final class SettingsTab extends ListTab {
	public SettingsTab() {
		super(Text.tr("ui.tab.settings", "Server settings"), Items.COMPARATOR, Text.tr("ui.settings.empty", "You do not have access to any server settings."));
	}

	/** The settings of a feature are with the feature. */
	private static List<SettingPage> pages() {
		return SettingRegistry.pages().stream().filter(page -> !page.ofFeature() && ClientState.has(Nodes.settings(page))).toList();
	}

	@Override
	public boolean visible() {
		return !pages().isEmpty();
	}

	@Override
	protected List<EntryRow> rows() {
		return pages().stream().map(page -> new EntryRow(PinTarget.OfPage.iconOf(page), page.name(), contents(page))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.openPage(page)))
			.button(pinButton(new PinTarget.OfPage(page.id())))).toList();
	}

	/** The names of the settings on a page. */
	private static Component contents(SettingPage page) {
		MutableComponent names = Component.empty();

		for (Setting<?> setting : page.settings()) {
			names.append(names.getSiblings().isEmpty() ? "" : ", ").append(setting.name());
		}

		return names;
	}
}
