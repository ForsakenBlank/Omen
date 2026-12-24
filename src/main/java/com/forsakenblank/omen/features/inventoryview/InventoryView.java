package com.forsakenblank.omen.features.inventoryview;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.setting.ChoiceType;

import java.util.Objects;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Items;

/** Opens the inventory or Ender Chest of any player, also when they are offline. */
public final class InventoryView extends Tool {
	private static final FeatureOption<String> TARGET = new FeatureOption<>("inventory_target", "Player", TargetType.INSTANCE, true);
	private static final FeatureOption<ViewPart> PART = new FeatureOption<>("inventory_part", "Inventory or ender", new ChoiceType<>(ViewPart.class), false);

	public InventoryView() {
		super(FeatureInfo.of("inventory_view", "Inventory view", Items.CHEST)
			.describe("See and change what another player carries, wears and has in their Ender Chest, also when they are offline. Every change goes in the audit log.")
			.command("invsee")
			.option(TARGET)
			.option(PART));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		OmenServer omen = activation.omen();
		ServerPlayer viewer = activation.player();
		NameAndId target = omen.players.find(Objects.requireNonNull(activation.options().get(TARGET)));
		ViewPart part = Objects.requireNonNullElse(activation.options().get(PART), ViewPart.INVENTORY);

		if (!viewer.isAlive()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		// The same slots twice in one screen would double items.
		if (part == ViewPart.INVENTORY && target.id().equals(viewer.getUUID())) {
			throw new RefusedException(Text.tr("inventory.own", "That is your own inventory. Your Ender Chest works."));
		}

		ServerPlayer player = omen.server.getPlayerList().getPlayer(target.id());
		ViewedItems items;

		if (player == null) {
			items = omen.offlineItems.open(target);
		} else if (player.isAlive()) {
			items = new OnlineItems(omen, player);
		} else {
			throw new RefusedException(Text.tr("inventory.dead", "%s is dead right now. Try again after they respawn.", target.name()));
		}

		boolean readOnly = omen.permissions.isOwner(target.id()) && !omen.permissions.isOwner(viewer.getUUID());
		boolean opened = viewer.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new InventoryViewMenu(id, inventory, activation, items, part, readOnly),
			InventoryViewMenu.title(part, target.name()))).isPresent();

		if (!opened) {
			items.letGo();
		} else if (readOnly) {
			viewer.sendSystemMessage(Text.muted(Text.tr("inventory.read_only", "You can only look, because nobody else can change anything about the owner.")));
		}
	}
}
