package com.forsakenblank.omen.client.ui.setting;

import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.Entries;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Row;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Debuff;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.RegistryType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Shows and changes the debuffs of a feature. Every feature with debuffs uses this, through its settings page. */
public final class DebuffEditor extends Group implements Row {
	private static final int LINE_HEIGHT = UiButton.HEIGHT + 2;
	private static final Debuff FIRST = new Debuff(Debuff.Type.HUNGER, Debuff.When.ON_USE, 2, 0, null, null);

	private final Supplier<List<Debuff>> value;
	private final Consumer<List<Debuff>> onChange;
	private final UiButton add;
	private List<AbstractWidget> lines = List.of();

	public DebuffEditor(Supplier<List<Debuff>> value, Consumer<List<Debuff>> onChange) {
		this.value = value;
		this.onChange = onChange;
		this.add = new UiButton(Text.tr("ui.debuff.add", "Add a debuff"), () -> UiScreen.show(new DebuffPopup(FIRST, debuff -> this.change(list -> list.add(debuff)))));
		this.refresh();
	}

	/** The debuffs changed. The list that this is in has to be arranged again afterwards. */
	public void refresh() {
		List<AbstractWidget> lines = new ArrayList<>();
		List<Debuff> debuffs = this.value.get();

		for (int i = 0; i < debuffs.size(); i++) {
			lines.add(new Line(debuffs.get(i), i));
		}

		lines.add(this.add);
		this.lines = lines;
		this.setChildren(lines);
	}

	private void change(Consumer<List<Debuff>> change) {
		List<Debuff> list = new ArrayList<>(this.value.get());
		change.accept(list);
		this.onChange.accept(list);
	}

	@Override
	public int heightFor(int width) {
		return this.lines.size() * LINE_HEIGHT;
	}

	@Override
	protected void arrange() {
		int y = this.getY();

		for (AbstractWidget line : this.lines) {
			put(line, this.getX(), y, line == this.add ? Math.min(this.getWidth(), this.add.preferredWidth()) : this.getWidth(), UiButton.HEIGHT);
			y += LINE_HEIGHT;
		}
	}

	/** Such as "Slowness 2 for 10s". */
	private static Component describe(Debuff debuff) {
		int strength = debuff.strength();
		return switch (debuff.type()) {
			case HUNGER -> Text.tr("ui.debuff.takes_hunger", "Takes %s hunger points", strength);
			case HEALTH -> Text.tr("ui.debuff.takes_health", "Takes %s half hearts", strength);
			case XP -> Text.tr("ui.debuff.takes_xp", "Takes %s XP levels", strength);
			case ITEM -> Text.tr("ui.debuff.takes_items", "Takes %s x %s", strength, Entries.name(RegistryType.ITEM, Objects.requireNonNull(debuff.item())));
			case EFFECT -> Text.tr("ui.debuff.gives_effect", "%s %s for %s",
				Entries.name(RegistryType.EFFECT, Objects.requireNonNull(debuff.effect())), strength, DurationType.text(debuff.duration()));
		};
	}

	private static Picture picture(Debuff debuff) {
		return switch (debuff.type()) {
			case HUNGER -> Picture.of(Items.ROTTEN_FLESH);
			case HEALTH -> Picture.of(Items.REDSTONE);
			case XP -> Picture.of(Items.EXPERIENCE_BOTTLE);
			case ITEM -> Picture.of(Objects.requireNonNull(debuff.item()));
			case EFFECT -> Picture.of(Objects.requireNonNull(debuff.effect()));
		};
	}

	/** One debuff with its buttons. */
	private final class Line extends Group {
		private static final int GAP = 3;

		private final Picture picture;
		private final Component text;
		private final UiButton edit;
		private final UiButton remove;

		private Line(Debuff debuff, int index) {
			this.picture = picture(debuff);
			this.text = Component.empty().append(describe(debuff)).append(Text.muted(Component.literal(", ").append(debuff.when().displayName())));
			this.edit = this.add(new UiButton(Text.tr("ui.edit", "Edit"), () ->
				UiScreen.show(new DebuffPopup(debuff, changed -> DebuffEditor.this.change(list -> replace(list, index, debuff, changed))))));
			this.remove = this.add(new UiButton(Text.tr("ui.remove", "Remove"), () -> DebuffEditor.this.change(list -> list.remove(debuff))));
		}

		/** Someone else can have changed the list while the popup was open. */
		private static void replace(List<Debuff> list, int index, Debuff old, Debuff changed) {
			int place = index < list.size() && list.get(index).equals(old) ? index : list.indexOf(old);

			if (place < 0) {
				list.add(changed);
			} else {
				list.set(place, changed);
			}
		}

		@Override
		protected void arrange() {
			int removeWidth = this.remove.preferredWidth();
			int editWidth = this.edit.preferredWidth();
			put(this.remove, this.getRight() - removeWidth, this.getY(), removeWidth, UiButton.HEIGHT);
			put(this.edit, this.remove.getX() - GAP - editWidth, this.getY(), editWidth, UiButton.HEIGHT);
		}

		@Override
		protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
			this.picture.draw(graphics, this.getX(), this.getY());
			int textX = this.getX() + Draw.ICON_SIZE + GAP;
			Draw.text(graphics, this.text, textX, this.getY() + 4, this.edit.getX() - textX - GAP, Theme.text());
		}
	}
}
