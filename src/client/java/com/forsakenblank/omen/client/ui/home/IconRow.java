package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.ItemPopup;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** An icon that the player can pick, which opens the list of items, and a button for the default one. */
final class IconRow extends Group {
	private static final int HEIGHT = 20;
	private static final int GAP = 4;

	private final Item normal;
	private final UiButton pick = this.add(new UiButton(Component.empty(), () -> UiScreen.show(new ItemPopup(Text.tr("ui.item.title", "Pick an icon"), item ->
		this.set(BuiltInRegistries.ITEM.getKey(item))))));
	private final UiButton reset = this.add(new UiButton(Text.tr("ui.default", "Default"), () -> this.set(null)));
	private @Nullable Identifier icon;

	/** @param normal the default icon */
	IconRow(Item normal, @Nullable Identifier icon) {
		this.normal = normal;
		this.setHeight(HEIGHT);
		this.set(icon);
	}

	/** What was picked, or null for the default icon. */
	@Nullable Identifier icon() {
		return this.icon;
	}

	private void set(@Nullable Identifier id) {
		this.icon = id;
		Item item = id == null ? this.normal : BuiltInRegistries.ITEM.getOptional(id).orElse(this.normal);
		this.pick.picture(Picture.of(item));
		this.pick.setMessage(new ItemStack(item).getHoverName());
		this.reset.active = id != null;
	}

	@Override
	protected void arrange() {
		int resetWidth = this.reset.preferredWidth();
		put(this.pick, this.getX(), this.getY(), this.getWidth() - resetWidth - GAP, HEIGHT);
		put(this.reset, this.getRight() - resetWidth, this.getY(), resetWidth, HEIGHT);
	}
}
