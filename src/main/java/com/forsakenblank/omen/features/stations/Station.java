package com.forsakenblank.omen.features.stations;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Setting;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** A block to work with, such as an anvil, that a player can open anywhere. Each one is a tool with its own permission. */
public class Station extends Tool {
	/** The blocks that count when the player has to carry one. */
	private final List<Item> blocks;
	private final Component title;
	private final Opener opener;
	private final Setting<Boolean> needsBlock = this.setting(Setting.of("needs_block", BooleanType.INSTANCE, false)
		.name("Needs the block")
		.describe("The player has to carry the block to open it, and it closes when they no longer have it."));

	/** Makes the menu, with the same parts as the one of the block. */
	@FunctionalInterface
	interface Opener {
		AbstractContainerMenu open(int id, Inventory inventory, ContainerLevelAccess access, Visit visit);
	}

	/** @param title the text that Minecraft shows above the menu of the block */
	Station(FeatureInfo info, List<Item> blocks, String title, Opener opener) {
		super(info);
		this.blocks = blocks;
		this.title = Component.translatable(title);
		this.opener = opener;
	}

	public static Station crafting() {
		return new Station(info("crafting_table", "Portable crafting table", Items.CRAFTING_TABLE, "craft", "Open a crafting table anywhere."),
			List.of(Items.CRAFTING_TABLE), "container.crafting", StationMenus.Crafting::new);
	}

	public static Station anvil() {
		return new Station(info("anvil", "Portable anvil", Items.ANVIL, "anvil", "Open an anvil anywhere. It never wears out."),
			List.of(Items.ANVIL, Items.CHIPPED_ANVIL, Items.DAMAGED_ANVIL), "container.repair", StationMenus.Anvil::new);
	}

	public static Station grindstone() {
		return new Station(info("grindstone", "Portable grindstone", Items.GRINDSTONE, "grindstone", "Open a grindstone anywhere."),
			List.of(Items.GRINDSTONE), "container.grindstone_title", StationMenus.Grindstone::new);
	}

	public static Station stonecutter() {
		return new Station(info("stonecutter", "Portable stonecutter", Items.STONECUTTER, "stonecutter", "Open a stonecutter anywhere."),
			List.of(Items.STONECUTTER), "container.stonecutter", StationMenus.Stonecutter::new);
	}

	public static Station smithing() {
		return new Station(info("smithing_table", "Portable smithing table", Items.SMITHING_TABLE, "smithing", "Open a smithing table anywhere."),
			List.of(Items.SMITHING_TABLE), "container.upgrade", StationMenus.Smithing::new);
	}

	static FeatureInfo info(String id, String name, Item icon, String command, String description) {
		return FeatureInfo.of(id, name, icon).describe(description).command(command);
	}

	@Override
	protected final void use(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		if (!this.hasBlock(activation)) {
			throw new RefusedException(Text.tr("station.needs_block", "You need to carry %s for this.", this.blocks.getFirst().getName()));
		}

		ContainerLevelAccess here = ContainerLevelAccess.create(player.level(), player.blockPosition());
		Visit visit = new Visit(this, activation, player.level());
		player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> this.opener.open(id, inventory, here, visit), this.title));
	}

	/** True when the setting does not ask for it. */
	private boolean hasBlock(Activation activation) {
		return !activation.setting(this.needsBlock) || activation.player().getInventory().hasAnyMatching(stack -> this.blocks.stream().anyMatch(stack::is));
	}

	/** One time that a player has a station open. Tells if it may stay open. */
	record Visit(Station station, Activation activation, Level level) {
		boolean goesOn() {
			ServerPlayer player = this.activation.player();
			return player.isAlive() && player.level() == this.level && this.station.hasBlock(this.activation) && this.activation.omen().features.isStillAllowed(this.activation);
		}
	}
}
