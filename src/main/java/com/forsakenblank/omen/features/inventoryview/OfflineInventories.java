package com.forsakenblank.omen.features.inventoryview;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.mixin.storage.PlayerListAccessor;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.storage.LevelResource;

/** The files of offline players that someone looks at. Everyone who looks at the same player gets the same object. */
public final class OfflineInventories {
	private static final int RETRY_INTERVAL = 200;

	private final OmenServer omen;
	private final Map<UUID, OfflineItems> open = new HashMap<>();

	public OfflineInventories(OmenServer omen) {
		this.omen = omen;
		omen.scheduler.every(RETRY_INTERVAL, () -> List.copyOf(this.open.values()).stream().filter(items -> items.users == 0).forEach(this::tidy));
	}

	/** Has to be let go of afterwards. */
	OfflineItems open(NameAndId owner) throws RefusedException {
		OfflineItems items = this.open.get(owner.id());

		if (items == null) {
			CompoundTag content = ((PlayerListAccessor) this.omen.server.getPlayerList()).omen$getPlayerData().load(owner)
				.orElseThrow(() -> new RefusedException(Text.tr("inventory.never_joined", "%s never played here, or their file cannot be read.", owner.name())));
			items = new OfflineItems(this, owner, this.omen.server.getWorldPath(LevelResource.PLAYER_DATA_DIR), content,
				this.omen.server.registryAccess().createSerializationContext(NbtOps.INSTANCE));
			this.open.put(owner.id(), items);
		}

		items.users++;
		return items;
	}

	boolean isOpen(OfflineItems items) {
		return this.open.get(items.owner().id()) == items;
	}

	void letGo(OfflineItems items) {
		items.users--;

		if (items.users == 0) {
			this.tidy(items);
		}
	}

	/** What could not be written stays here, and is tried again until it works. */
	private void tidy(OfflineItems items) {
		items.save();

		if (!items.isDirty()) {
			this.open.remove(items.owner().id(), items);
		}
	}

	/** The server stops. */
	public void flush() {
		this.open.values().forEach(OfflineItems::save);
	}

	/** This player joins, and their file is read right after this. */
	public void joining(UUID player) {
		OfflineItems items = this.open.get(player);

		if (items == null) {
			return;
		}

		for (ServerPlayer viewer : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
			if (viewer.containerMenu instanceof InventoryViewMenu menu && menu.storage() == items) {
				viewer.closeContainer();
				// Does not say why, because someone hidden may be joining.
				viewer.displayClientMessage(Text.tr("inventory.closed", "The inventory of %s had to be closed. Open it again in a moment.", items.owner().name()), true);
			}
		}

		// Also when an earlier try did not work.
		items.save();
		this.open.remove(player);
	}

	void warn(String problem) {
		Omen.LOGGER.error("Could not completely save an item of an offline player: {}", problem);
	}

	void failed(OfflineItems items, IOException error) {
		Omen.LOGGER.error("Could not save the items of {}. They stay in memory and are tried again", items.owner().name(), error);

		if (!items.reported) {
			items.reported = true;
			this.omen.problems.report("Could not save the changed inventory of " + items.owner().name()
				+ ", who is offline. It is tried again until it works. Do not stop the server before that. Is the disk full?");
		}
	}
}
