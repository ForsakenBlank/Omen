package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Layout;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Switches between the layouts of Home, and makes, renames and deletes them. */
final class Layouts {
	private static final int MOST = 30;

	private Layouts() {
	}

	/** @param onChange what to do after Home shows something else */
	static List<MenuItem> menu(Runnable onChange) {
		Layout shown = ClientData.layout();
		List<MenuItem> items = new ArrayList<>();

		for (Layout layout : ClientData.layouts()) {
			items.add(MenuItem.choice(Text.plain(layout.name), layout == shown, () -> {
				ClientData.show(layout);
				onChange.run();
			}));
		}

		if (ClientData.layouts().size() < MOST) {
			items.add(MenuItem.of(Text.tr("ui.layout.new", "New layout..."), () -> ask(Text.tr("ui.layout.new_title", "New layout"), "", null, name -> {
				ClientData.show(new Layout(name));
				onChange.run();
			})));
			items.add(MenuItem.of(Text.tr("ui.layout.copy", "Copy this layout..."), () -> ask(Text.tr("ui.layout.copy_title", "Copy layout"), "", null, name -> {
				ClientData.show(shown.copy(name));
				onChange.run();
			})));
		}

		items.add(MenuItem.of(Text.tr("ui.layout.rename", "Rename this layout..."), () -> ask(Text.tr("ui.layout.rename_title", "Rename layout"), shown.name, shown, name -> {
			shown.name = name;
			ClientData.changed();
			onChange.run();
		})));

		if (ClientData.layouts().size() > 1) {
			items.add(MenuItem.of(Text.tr("ui.layout.delete", "Delete this layout..."), () -> Actions.confirm(
				Text.tr("ui.layout.delete_title", "Delete layout"),
				Text.tr("ui.layout.ask_delete", "Delete the layout %s with everything on it?", shown.name),
				Text.tr("ui.delete", "Delete"),
				() -> {
					ClientData.remove(shown);
					onChange.run();
				})));
		}

		return items;
	}

	/** @param renamed the layout that may keep its own name */
	private static void ask(Component title, String text, @Nullable Layout renamed, Consumer<String> onSave) {
		UiScreen.show(new TextPopup(title, Text.tr("ui.name", "Name"), text, Layout.MAX_NAME_LENGTH, typed -> {
			String name = typed.trim();

			if (name.isEmpty()) {
				throw new RefusedException(Text.tr("ui.layout.no_name", "Type a name, such as Admin or Building."));
			}

			if (ClientData.layouts().stream().anyMatch(layout -> layout != renamed && layout.name.equalsIgnoreCase(name))) {
				throw new RefusedException(Text.tr("ui.layout.taken", "There is a layout called %s already.", name));
			}

			onSave.accept(name);
		}));
	}
}
