package com.forsakenblank.omen.client.ui.setting;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.Entries;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ItemAmountType;
import com.forsakenblank.omen.setting.ListType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Changes a list, such as items that are ignored. Nothing changes until Save. */
final class ListPopup<E> extends Popup {
	private static final int WIDTH = 270;
	private static final int HEIGHT = 190;

	private final Component title;
	private final ListType<E> type;
	private final Consumer<List<E>> onSave;
	private final List<E> entries;
	private final RowList rows = this.add(new RowList(Text.tr("ui.list.empty", "There is nothing in this list.")));

	ListPopup(Component title, ListType<E> type, List<E> entries, Consumer<List<E>> onSave) {
		super(title, WIDTH);
		this.title = title;
		this.type = type;
		this.onSave = onSave;
		this.entries = new ArrayList<>(entries);
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
		this.button(new UiButton(Text.tr("ui.list.add", "Add"), this::add));
		this.button(new UiButton(Text.tr("ui.save", "Save"), this::confirm).look(UiButton.Look.PRIMARY));
		this.refresh();
	}

	private void refresh() {
		this.problem(null);
		this.rows.setRows(this.entries.stream().map(EntryLine::new).toList());
	}

	private void add() {
		Entries.pick(this.type.entry, this.title, entry -> this.change(() -> this.type.add(this.entries, this.type.entry.format(entry))));
	}

	@FunctionalInterface
	private interface Change<E> {
		List<E> run() throws RefusedException;
	}

	private void change(Change<E> change) {
		try {
			List<E> changed = change.run();
			this.entries.clear();
			this.entries.addAll(changed);
			this.refresh();
		} catch (RefusedException e) {
			this.problem(e.reason());
		}
	}

	@Override
	protected void confirm() {
		this.close();
		this.onSave.accept(List.copyOf(this.entries));
	}

	@Override
	protected int contentHeight(int width) {
		return HEIGHT;
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.rows, area);
	}

	/** One entry, with its picture and a button to take it out. */
	private final class EntryLine extends Group {
		private static final int GAP = 3;

		private final Component name;
		private final @Nullable Picture picture;
		private final @Nullable UiButton amount;
		private final UiButton remove;

		private EntryLine(E entry) {
			this.name = Entries.name(ListPopup.this.type.entry, entry);
			this.picture = Entries.picture(entry);
			this.amount = entry instanceof ItemAmount item ? this.add(new UiButton(Text.plain("x " + item.count()), () -> this.askAmount(entry, item))) : null;
			this.remove = this.add(new UiButton(Text.tr("ui.remove", "Remove"), () -> {
				ListPopup.this.entries.remove(entry);
				ListPopup.this.refresh();
			}));
			this.setHeight(UiButton.HEIGHT + 2);
		}

		@SuppressWarnings("unchecked")
		private void askAmount(E entry, ItemAmount item) {
			UiScreen.show(new TextPopup(this.name, Text.tr("ui.list.amount", "How many"), String.valueOf(item.count()), 6, typed -> {
				int count = ItemAmountType.COUNT.parse(typed);
				ListPopup.this.entries.set(ListPopup.this.entries.indexOf(entry), (E) new ItemAmount(item.item(), count));
				ListPopup.this.refresh();
			}));
		}

		@Override
		protected void arrange() {
			int width = this.remove.preferredWidth();
			put(this.remove, this.getRight() - width, this.getY() + 1, width, UiButton.HEIGHT);

			if (this.amount != null) {
				put(this.amount, this.remove.getX() - GAP - this.amount.preferredWidth(), this.getY() + 1, this.amount.preferredWidth(), UiButton.HEIGHT);
			}
		}

		@Override
		protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
			int textX = this.getX() + 2;

			if (this.picture != null) {
				this.picture.draw(graphics, this.getX(), this.getY() + 1);
				textX += Draw.ICON_SIZE + GAP;
			}

			int right = this.amount == null ? this.remove.getX() : this.amount.getX();
			Draw.text(graphics, this.name, textX, this.getY() + 5, right - textX - GAP, Theme.text());
		}
	}
}
