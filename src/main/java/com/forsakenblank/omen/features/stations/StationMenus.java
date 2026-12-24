package com.forsakenblank.omen.features.stations;

import com.forsakenblank.omen.storage.OmenMenu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;

/** The menus of Minecraft, without a block that has to be near. Closing them gives back what lies in them, the same as always. */
final class StationMenus {
	private StationMenus() {
	}

	static final class Crafting extends CraftingMenu implements OmenMenu {
		private final Station.Visit visit;

		Crafting(int id, Inventory inventory, ContainerLevelAccess access, Station.Visit visit) {
			super(id, inventory, access);
			this.visit = visit;
		}

		@Override
		public boolean stillValid(Player player) {
			return this.visit.goesOn();
		}
	}

	static final class Anvil extends AnvilMenu implements OmenMenu {
		private final Station.Visit visit;

		Anvil(int id, Inventory inventory, ContainerLevelAccess access, Station.Visit visit) {
			super(id, inventory, access);
			this.visit = visit;
		}

		@Override
		public boolean stillValid(Player player) {
			return this.visit.goesOn();
		}
	}

	static final class Grindstone extends GrindstoneMenu implements OmenMenu {
		private final Station.Visit visit;

		Grindstone(int id, Inventory inventory, ContainerLevelAccess access, Station.Visit visit) {
			super(id, inventory, access);
			this.visit = visit;
		}

		@Override
		public boolean stillValid(Player player) {
			return this.visit.goesOn();
		}
	}

	static final class Stonecutter extends StonecutterMenu implements OmenMenu {
		private final Station.Visit visit;

		Stonecutter(int id, Inventory inventory, ContainerLevelAccess access, Station.Visit visit) {
			super(id, inventory, access);
			this.visit = visit;
		}

		@Override
		public boolean stillValid(Player player) {
			return this.visit.goesOn();
		}
	}

	static final class Smithing extends SmithingMenu implements OmenMenu {
		private final Station.Visit visit;

		Smithing(int id, Inventory inventory, ContainerLevelAccess access, Station.Visit visit) {
			super(id, inventory, access);
			this.visit = visit;
		}

		@Override
		public boolean stillValid(Player player) {
			return this.visit.goesOn();
		}
	}
}
