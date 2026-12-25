package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.HudPart;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.UiScale;
import com.forsakenblank.omen.client.ui.hud.HudEditorScreen;
import com.forsakenblank.omen.client.ui.setting.ColourField;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.Dropdown;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.FieldRow;
import com.forsakenblank.omen.client.ui.widget.Heading;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.Slider;
import com.forsakenblank.omen.client.ui.widget.Toggle;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** How Omen looks and works for this player. Everything here is only on their own game, and changes right away. */
public final class InterfacePage extends Tab {
	private static final int SOLID = 100;

	private final RowList rows = this.add(new RowList(Component.empty()));

	public InterfacePage() {
		super(title(), Items.PAINTING);
	}

	public static Component title() {
		return Text.tr("ui.interface.title", "Interface");
	}

	@Override
	public void refresh() {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Heading(Text.tr("ui.theme.title", "Theme"), new UiButton(Text.tr("ui.theme.reset", "Reset theme"), this::resetTheme)));

		Component accent = Text.tr("ui.theme.accent", "Accent colour");
		all.add(new FieldRow(accent, new ColourField(accent, () -> ClientData.accent, colour -> {
			ClientData.accent = colour;
			ClientData.changed();
		})));

		Component clear = Text.tr("ui.theme.transparency", "Transparency in percent");
		all.add(new FieldRow(clear, new Slider(clear, 0, SOLID - ClientData.MIN_OPACITY, SOLID - ClientData.opacity, value -> {
			ClientData.opacity = SOLID - value;
			ClientData.changed();
		}).follow(() -> SOLID - ClientData.opacity)));

		Component scale = Text.tr("ui.theme.scale", "Size of this screen");
		List<Integer> scales = IntStream.rangeClosed(ClientData.SAME_SCALE, Math.max(UiScale.largest(), ClientData.uiScale)).boxed().toList();
		all.add(new FieldRow(scale, new Dropdown<>(scale, scales, ClientData.uiScale, InterfacePage::scaleName, InterfacePage::setScale).follow(() -> ClientData.uiScale)));

		all.add(new Heading(Text.tr("ui.interface.keys", "Keys")));
		all.add(new EntryRow(Items.TRIPWIRE_HOOK, Text.tr("ui.keys.title", "Keys"), Text.tr("ui.keys.description", "Give a key to any ability, level, command or macro."))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Actions.open(new KeysPage()))));

		all.add(new Heading(Text.tr("ui.interface.hud", "On the game screen")));
		all.add(new EntryRow(Items.ITEM_FRAME, Text.tr("ui.hud.editor", "HUD editor"), Text.tr("ui.hud.editor.description", "Drag what Omen shows on the game screen to another place, and make it larger or smaller."))
			.button(new UiButton(Text.tr("ui.open", "Open"), () -> Minecraft.getInstance().setScreen(new HudEditorScreen()))));

		for (HudPart part : HudPart.values()) {
			Component name = part == HudPart.DEBUG && !OmenKeys.debug().isUnbound()
				? Text.tr("ui.hud.with_key", "%s (%s)", part.displayName(), OmenKeys.debug().getTranslatedKeyMessage())
				: part.displayName();
			all.add(toggle(name, () -> ClientData.hud(part).shown, shown -> ClientData.hud(part).shown = shown));
		}

		all.add(new Heading(Text.tr("ui.tab.home", "Home"), new UiButton(Text.tr("ui.quick.clear", "Clear recent"), () -> {
			Quick.clearRecent();
			Actions.notice(Text.tr("ui.quick.cleared", "What you used last is forgotten. Stars stay."));
		})));
		all.add(toggle(Text.tr("ui.quick.show", "Show recent and favourites"), () -> ClientData.quickStrip, shown -> ClientData.quickStrip = shown));
		this.rows.setRows(all);
	}

	private static FieldRow toggle(Component name, BooleanSupplier state, Consumer<Boolean> onChange) {
		return new FieldRow(name, new Toggle(name, state, value -> {
			onChange.accept(value);
			ClientData.changed();
		}));
	}

	private static Component scaleName(int scale) {
		return scale == ClientData.SAME_SCALE ? Text.tr("ui.theme.same_scale", "Same as Minecraft") : Text.tr("ui.theme.scale_of", "GUI scale %s", scale);
	}

	private static void setScale(int scale) {
		ClientData.uiScale = scale;
		ClientData.changed();
		UiScale.changed();
	}

	private void resetTheme() {
		ClientData.accent = ClientData.DEFAULT_ACCENT;
		ClientData.opacity = ClientData.DEFAULT_OPACITY;
		setScale(ClientData.SAME_SCALE);
	}

	@Override
	protected void arrange() {
		put(this.rows, this.area());
	}
}
