package com.forsakenblank.omen.rules.tracking;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.storage.ItemTree;

import java.util.UUID;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import org.jspecify.annotations.Nullable;

/** RUL-05: every mace that exists, and the limit for how many there can be. */
public final class Maces extends ItemTracker {
	private static final String TAG = "omen_mace";

	private boolean wasFull;

	public Maces(OmenServer omen) {
		super(omen, "maces.json", "maces");
		this.wasFull = this.isFull();
	}

	// The limit

	/** 0 is no limit. */
	public int limit() {
		return this.omen.settings.get(RuleSettings.MACE_LIMIT);
	}

	/** If no more maces can be crafted. */
	public boolean isFull() {
		return this.limit() > 0 && this.count() >= this.limit();
	}

	public void limitChanged() {
		this.countChanged();
		this.omen.views.changed();
	}

	/** Recipes for a mace are on or off depending on this. */
	@Override
	protected void countChanged() {
		if (this.isFull() != this.wasFull) {
			this.wasFull = this.isFull();
			this.omen.recipes.refresh();
		}
	}

	@Override
	public boolean hasRoomFor(ItemStack stack) {
		return this.limit() == 0 || ItemTree.count(stack, Items.MACE) == 0 || this.count() + ItemTree.count(stack, Items.MACE) <= this.limit();
	}

	// What counts

	@Override
	protected boolean counts(ItemStack stack) {
		return stack.is(Items.MACE);
	}

	@Override
	protected @Nullable UUID idOf(ItemStack stack) {
		return id(stack);
	}

	private static @Nullable UUID id(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : data.copyTag().read(TAG, UUIDUtil.CODEC).orElse(null);
	}

	/** Makes it a mace that nobody has seen yet, for copies that are made from a saved one. */
	public static void takeId(ItemStack stack) {
		if (id(stack) != null) {
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(TAG));
		}
	}

	@Override
	protected UUID giveId(ItemStack stack) {
		UUID id = UUID.randomUUID();
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(TAG, UUIDUtil.CODEC, id));
		return id;
	}

	@Override
	protected AdminTool tool() {
		return AdminTool.MACES;
	}

	@Override
	protected String auditName() {
		return "mace";
	}

	@Override
	protected Component unknown(String id) {
		return Text.tr("mace.unknown", "There is no mace with the ID %s.", id);
	}
}
