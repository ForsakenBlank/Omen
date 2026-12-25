package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.KeyBind;
import com.forsakenblank.omen.client.state.KeyCombo;
import com.forsakenblank.omen.client.state.Macro;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.home.AddPopup;
import com.forsakenblank.omen.client.ui.home.BindPopup;
import com.forsakenblank.omen.client.ui.home.MacroPopup;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Every key that the player gave to an ability, command or macro. */
public final class KeysPage extends Tab {
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton add = new UiButton(Text.tr("ui.keys.add", "Add a key"), this::openAddMenu);

	public KeysPage() {
		super(Text.tr("ui.keys.title", "Keys"), Items.TRIPWIRE_HOOK);
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.add);
	}

	private void openAddMenu() {
		Menu.openUnder(List.of(
			MenuItem.of(Text.tr("ui.keys.add_target", "Ability, trait, tool or page..."), () ->
				UiScreen.show(new AddPopup(Text.tr("ui.keys.pick", "What should the key do?"), this::ask))),
			MenuItem.of(Text.tr("ui.keys.add_command", "Command..."), () -> this.ask(new PinTarget.OfCommand(""))),
			MenuItem.of(Text.tr("ui.keys.add_macro", "New macro..."), () -> {
				Macro macro = new Macro();
				UiScreen.show(MacroPopup.ofNew(macro, () -> this.ask(new PinTarget.OfMacro(macro.id()))));
			})), new Area(this.add.getX(), this.add.getY(), this.add.getWidth(), this.add.getHeight()));
	}

	private void ask(PinTarget target) {
		UiScreen.show(new BindPopup(new KeyBind(KeyCombo.NONE, target), true, this::refresh));
	}

	@Override
	public void refresh() {
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.keys.info", "These keys work while no screen is open. The keys of Omen itself, such as %s for this screen and %s to stop macros, are in Minecraft's own controls.",
			OmenKeys.open().getTranslatedKeyMessage(), OmenKeys.stopMacros().getTranslatedKeyMessage())).colour(Theme.textMuted()));

		for (KeyBind bind : ClientData.KEYS) {
			EntryRow row = new EntryRow(bind.target.icon(), bind.target.name(), describe(bind.target));

			if (bind.target instanceof PinTarget.OfMacro of && of.macro() != null) {
				row.button(new UiButton(Text.tr("ui.edit", "Edit"), () -> UiScreen.show(MacroPopup.of(of.macro(), this::refresh))));
			}

			all.add(row
				.button(new UiButton(bind.keys.displayName(), () -> UiScreen.show(new BindPopup(bind, false, this::refresh))).hint(BindPopup.note(bind.keys, bind)))
				.button(new UiButton(Text.tr("ui.remove", "Remove"), () -> {
					ClientData.KEYS.remove(bind);
					ClientData.changed();
					this.refresh();
				})));
		}

		if (ClientData.KEYS.isEmpty()) {
			all.add(new Label(Text.tr("ui.keys.empty", "You have not given a key to anything yet. Press Add a key, or right click a pin on Home.")));
		}

		this.rows.setRows(all);
	}

	/** What kind of thing it is, with its options when it has some. */
	private static Component describe(PinTarget target) {
		return target instanceof PinTarget.OfFeature of && !of.options().isEmpty()
			? Component.empty().append(target.kind()).append(": ").append(of.options())
			: target.kind();
	}

	@Override
	protected void arrange() {
		put(this.rows, this.area());
	}
}
