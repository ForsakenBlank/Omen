package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.home.Pins;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** A tab that is a list of things the player has access to. */
abstract class ListTab extends Tab {
	private final EntryList list;

	ListTab(Component name, Item icon, Component emptyText) {
		super(name, icon);
		this.list = this.add(new EntryList(emptyText));
	}

	protected abstract List<EntryRow> rows();

	@Override
	public final void refresh() {
		this.list.setRows(this.rows());
	}

	@Override
	protected final void arrange() {
		put(this.list, this.area());
	}

	/** A button that puts this on Home. */
	static UiButton pinButton(PinTarget target) {
		return new UiButton(Text.tr("ui.pin", "Pin"), () -> {
			Pins.add(target);
			Actions.notice(Text.tr("ui.pinned", "%s is now on Home. Right click it there to change it.", target.name()));
		}).hint(Text.tr("ui.pin.hint", "Put this on Home"));
	}
}
