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
import com.forsakenblank.omen.setting.Counted;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.EffectAmount;
import com.forsakenblank.omen.setting.EnchantmentCap;
import com.forsakenblank.omen.setting.EnchantmentLevel;
import com.forsakenblank.omen.setting.ListType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Changes a list, such as items that are ignored. Nothing changes until Save. */
public final class ListPopup<E> extends Popup {
	private static final int WIDTH = 270;
	private static final int HEIGHT = 190;

	private final Component title;
	private final ListType<E> type;
	private final Consumer<List<E>> onSave;
	private final List<E> entries;
	private final RowList rows = this.add(new RowList(Text.tr("ui.list.empty", "There is nothing in this list.")));

	public ListPopup(Component title, ListType<E> type, List<E> entries, Consumer<List<E>> onSave) {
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
		List<EntryLine> lines = new ArrayList<>();

		for (int place = 0; place < this.entries.size(); place++) {
			lines.add(new EntryLine(place, this.entries.get(place)));
		}

		this.rows.setRows(lines);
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

		/** @param place in the list, because some lists can have the same entry twice */
		private EntryLine(int place, E entry) {
			this.name = Entries.name(ListPopup.this.type.entry, entry);
			this.picture = Entries.picture(entry);
			this.amount = switch (entry) {
				case Counted<?> counted -> this.add(new UiButton(amountText(counted), () -> this.askAmount(place, entry, counted)));
				case EffectAmount effect -> this.add(new UiButton(amountText(effect), () -> this.askEffect(place, effect)));
				default -> null;
			};
			this.remove = this.add(new UiButton(Text.tr("ui.remove", "Remove"), () -> {
				ListPopup.this.entries.remove(place);
				ListPopup.this.refresh();
			}));
			this.setHeight(UiButton.HEIGHT + 2);
		}

		private static Component amountText(Counted<?> entry) {
			if (entry instanceof EnchantmentLevel) {
				return Text.tr("ui.list.level", "Level %s", entry.count());
			}

			if (!(entry instanceof EnchantmentCap)) {
				return Text.plain("x " + entry.count());
			}

			return entry.count() == 0 ? Text.tr("ui.list.banned", "Banned") : Text.tr("ui.list.level", "Level %s", entry.count());
		}

		private static Component amountText(EffectAmount effect) {
			return effect.time() == 0
				? Text.tr("ui.list.effect_always", "Level %s, no end", effect.strength())
				: Text.tr("ui.list.effect", "Level %s, %s", effect.strength(), DurationType.text(effect.time()));
		}

		@SuppressWarnings("unchecked")
		private void askEffect(int place, EffectAmount effect) {
			UiScreen.show(new EffectPopup(this.name, effect, changed -> {
				ListPopup.this.entries.set(place, (E) changed);
				ListPopup.this.refresh();
			}));
		}

		@SuppressWarnings("unchecked")
		private void askAmount(int place, E entry, Counted<?> counted) {
			Component label = switch (entry) {
				case EnchantmentCap cap -> Text.tr("ui.list.highest", "Highest level, 0 bans it");
				case EnchantmentLevel level -> Text.tr("ui.list.item_level", "Level, up to 255");
				default -> Text.tr("ui.list.amount", "How many");
			};
			UiScreen.show(new TextPopup(this.name, label, String.valueOf(counted.count()), 6, typed -> {
				int count = counted.countType().parse(typed);
				ListPopup.this.entries.set(place, (E) counted.withCount(count));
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
