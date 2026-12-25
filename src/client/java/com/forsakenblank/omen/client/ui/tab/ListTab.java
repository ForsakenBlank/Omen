package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.home.Pins;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** A tab that is a list of things the player has access to. */
public abstract class ListTab extends Tab {
	private final RowList list;

	ListTab(Component name, Item icon, Component emptyText) {
		super(name, icon);
		this.list = this.add(new RowList(emptyText));
	}

	protected abstract List<? extends AbstractWidget> rows();

	@Override
	public void refresh() {
		this.list.setRows(this.rows());
	}

	@Override
	protected final void arrange() {
		put(this.list, this.area());
	}

	/** A button that gives this a star, or takes it away. */
	static UiButton starButton(PinTarget target) {
		return new UiButton(Text.plain(Draw.STAR), () -> Actions.star(target))
			.selected(() -> Quick.isFavourite(target))
			.hint(Text.tr("ui.star.hint", "Show this at the top of Home, or take it away from there"));
	}

	/** A button that puts this on Home. */
	public static UiButton pinButton(PinTarget target) {
		return new UiButton(Text.tr("ui.pin", "Pin"), () -> {
			if (ClientState.previewing()) {
				Actions.notice(Text.bad(Text.tr("ui.preview.view_only", "This is a preview. Nothing can be changed here.")));
				return;
			}

			Pins.add(target);
			Actions.notice(Text.tr("ui.pinned", "%s is now on Home. Right click it there to change it.", target.name()));
		}).hint(Text.tr("ui.pin.hint", "Put this on Home"));
	}
}
