package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;

import java.util.List;
import java.util.stream.Stream;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/**
 * A kind of which admins make as many as they like, each with settings of its own. The settings are defined once on
 * {@link #page}, and the commands and the page in the UI are made from that.
 */
public abstract class SavedKind extends ItemKind {
	/** Is not one of the pages of the server, because every saved item has its own values. */
	protected final SettingPage page;
	/** The settings of the kind itself. Comes first on the page. */
	protected final SettingGroup what;
	public final ItemSettings common;

	/** @param item what the items are made of when nothing else is picked */
	protected SavedKind(String id, String name, Item item) {
		super(id, name);
		this.page = SettingPage.saved(id + "_item", name);
		this.what = this.page.group("what", "What it does");
		this.common = new ItemSettings(this.page, item);
	}

	public final SettingPage page() {
		return this.page;
	}

	/** Where they are kept. */
	public abstract ItemStore store(OmenServer omen);

	@Override
	public final Stream<SavedItem> entries(OmenServer omen) {
		return this.store(omen).all().stream().filter(item -> item.kind() == this);
	}

	/** What it does, in lines for the lore. */
	public abstract List<Component> describe(SavedItem item);

	/** What it does, in one line for lists. */
	public abstract Component summary(SavedItem item);

	/** Checks a change that was just made, and puts right what does not fit to it anymore. Nothing is changed when this refuses. */
	protected void check(SavedItem item, Setting<?> changed) throws RefusedException {
	}

	/** If a setting does anything with the values that the item has now. The page in the UI only shows these. */
	public boolean matters(SavedItem item, Setting<?> setting) {
		return true;
	}

	/** See {@link ItemEntry#uses}. */
	protected int uses(SavedItem item) {
		return item.get(this.common.uses);
	}

	/** See {@link ItemEntry#cooldown}. */
	protected long cooldown(SavedItem item) {
		return 0;
	}
}
