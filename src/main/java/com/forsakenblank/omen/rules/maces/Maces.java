package com.forsakenblank.omen.rules.maces;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.event.team.EventTeam;
import com.forsakenblank.omen.event.team.TeamChest;
import com.forsakenblank.omen.features.decoy.DecoyBody;
import com.forsakenblank.omen.features.voidchest.VoidPage;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.rules.ItemLimits;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.storage.ItemTree;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import org.jspecify.annotations.Nullable;

/**
 * RUL-05: knows how many maces there are, and where each one was last seen.
 *
 * <p>Places that are not loaded cannot be searched. So every mace gets a hidden ID, and is noticed wherever it shows up: in
 * containers that change or get loaded, in entities that appear, and in what players have. A mace that is not where it should
 * be anymore is searched for in everything that is loaded. When it is nowhere, it is gone. When that was wrong, for example
 * because of a crash, it counts again as soon as it is seen.
 */
public final class Maces implements Savable {
	private static final String TAG = "omen_mace";
	private static final int CHECK_INTERVAL = 20;
	/** How many checks in a row have to fail until a mace is gone. */
	private static final int MOST_MISSED = 3;
	/** Where Minecraft starts counting the chest of a donkey or llama. */
	private static final int HORSE_INVENTORY = 500;

	private final OmenServer omen;
	private final JsonFile file;
	private final Map<UUID, Mace> maces = new LinkedHashMap<>();
	/** Blocks whose contents changed since the last tick. */
	private final Map<ServerLevel, LongSet> changedBlocks = new HashMap<>();
	/** Entities that appeared since the last tick. */
	private final Set<Entity> newEntities = new LinkedHashSet<>();
	/** Containers that are not in the world, such as pages of Void chests, that changed since the last tick. */
	private final Map<Container, MacePlace> changedContainers = new IdentityHashMap<>();
	private boolean wasFull;

	public Maces(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("maces.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement element : json.getAsJsonArray("maces")) {
					JsonObject mace = element.getAsJsonObject();
					UUID id = UUID.fromString(mace.get("id").getAsString());
					this.maces.put(id, new Mace(id, MacePlace.read(mace.getAsJsonObject("place")), mace.get("seen").getAsLong()));
				}
			} catch (RuntimeException e) {
				this.maces.clear();
				this.file.keepBroken();
			}
		}

		this.wasFull = this.isFull();
		omen.scheduler.every(CHECK_INTERVAL, this::check);
	}

	/** Call this while the game starts. */
	public static void register() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((block, level) -> blockChanged(level, block.getBlockPos()));
		// What is in the blocks of a chunk is not always there yet when they are loaded one by one.
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> chunk.getBlockEntities().keySet().forEach(pos -> blockChanged(level, pos)));
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> with(maces -> maces.unloading(level, chunk)));
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> with(maces -> maces.appeared(entity)));
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> with(maces -> maces.disappeared(entity)));
	}

	private static void with(Consumer<Maces> action) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen != null) {
			action.accept(omen.maces);
		}
	}

	// The limit

	public int count() {
		return this.maces.size();
	}

	public Collection<Mace> all() {
		return Collections.unmodifiableCollection(this.maces.values());
	}

	/** 0 is no limit. */
	public int limit() {
		return this.omen.settings.get(RuleSettings.MACE_LIMIT);
	}

	/** If no more maces can be crafted. */
	public boolean isFull() {
		return this.limit() > 0 && this.count() >= this.limit();
	}

	public void limitChanged() {
		this.fullChanged();
		this.omen.views.changed();
	}

	/** Recipes for a mace are on or off depending on this. */
	private void fullChanged() {
		if (this.isFull() != this.wasFull) {
			this.wasFull = this.isFull();
			this.omen.recipes.refresh();
		}
	}

	private void changed() {
		this.omen.saves.changed(this);
		this.omen.views.changed();
		this.fullChanged();
	}

	/** For a mace that is in a place that does not exist anymore, so that it can never be seen or missed there. */
	public Mace forget(Actor actor, String id) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MACES);
		List<Mace> found = this.maces.values().stream().filter(mace -> mace.id().toString().startsWith(id.toLowerCase(Locale.ROOT))).toList();

		if (found.size() != 1) {
			throw new RefusedException(Text.tr("mace.unknown", "There is no mace with the ID %s.", id));
		}

		Mace mace = found.getFirst();
		this.maces.remove(mace.id());
		this.changed();
		this.omen.audit.record(actor, "mace forgotten", mace.shortId(), this.describe(mace).getString(), "");
		return mace;
	}

	public Component describe(Mace mace) {
		MacePlace place = mace.place;

		if (place.kind() == MacePlace.Kind.TEAM_CHEST) {
			EventTeam team = this.teamOf(place);
			return place.describe(team == null ? "?" : team.name());
		}

		return place.describe(place.kind().ofPlayer() && place.holder() != null ? this.omen.players.name(place.holder()) : "");
	}

	/** Null when the team was deleted. */
	private @Nullable EventTeam teamOf(MacePlace place) {
		return this.omen.teams.all().stream().filter(team -> team.chest().equals(place.holder())).findFirst().orElse(null);
	}

	// Seeing maces

	private static @Nullable UUID idOf(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : data.copyTag().read(TAG, UUIDUtil.CODEC).orElse(null);
	}

	/** Makes it a mace that nobody has seen yet, for copies that are made from a saved one. */
	public static void takeId(ItemStack stack) {
		if (idOf(stack) != null) {
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(TAG));
		}
	}

	private static UUID giveId(ItemStack stack) {
		UUID id = UUID.randomUUID();
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(TAG, UUIDUtil.CODEC, id));
		return id;
	}

	private static boolean hasMace(ItemStack stack) {
		boolean[] found = new boolean[1];
		ItemTree.visit(stack, (content, inside) -> found[0] |= content.is(Items.MACE));
		return found[0];
	}

	private static boolean hasMace(ItemStack stack, UUID id) {
		boolean[] found = new boolean[1];
		ItemTree.visit(stack, (content, inside) -> found[0] |= content.is(Items.MACE) && id.equals(idOf(content)));
		return found[0];
	}

	/**
	 * Notes every mace in a stack, and gives it an ID when it has none.
	 *
	 * @param here the IDs that were found in this place already. The same one twice is a copy, for example from creative mode
	 * @return if something in the stack changed
	 */
	private boolean look(ItemStack stack, MacePlace place, Set<UUID> here) {
		if (stack.isEmpty() || !hasMace(stack)) {
			return false;
		}

		boolean[] needsId = new boolean[1];
		Set<UUID> noted = new HashSet<>();
		ItemTree.visit(stack, (found, inside) -> {
			if (found.is(Items.MACE)) {
				UUID id = idOf(found);

				if (id == null || here.contains(id) || noted.contains(id) || this.isCopy(id, place)) {
					needsId[0] = true;
				} else {
					noted.add(id);
					this.note(id, inside == null ? place : place.inside(inside.getItem().getDescriptionId()));
				}
			}
		});

		here.addAll(noted);

		if (!needsId[0]) {
			return false;
		}

		String outside = stack.is(Items.MACE) ? place.inside() : stack.getItem().getDescriptionId();
		return ItemTree.edit(stack, found -> {
			// The first one with each ID keeps it.
			if (!found.is(Items.MACE) || noted.remove(idOf(found))) {
				return false;
			}

			UUID id = giveId(found);
			here.add(id);
			this.note(id, place.inside(outside));
			return true;
		});
	}

	/** If the mace with this ID still is somewhere else, so that this one is a copy of it. */
	private boolean isCopy(UUID id, MacePlace place) {
		Mace known = this.maces.get(id);
		return known != null && !known.place.isSame(place) && this.isThere(known) == Search.FOUND;
	}

	private void note(UUID id, MacePlace place) {
		Mace mace = this.maces.get(id);
		long now = System.currentTimeMillis();

		if (mace == null) {
			this.maces.put(id, new Mace(id, place, now));
			this.changed();
			return;
		}

		mace.seen = now;
		mace.missed = 0;

		if (!mace.place.equals(place)) {
			mace.place = place;
			this.changed();
		}
	}

	private static void eachItem(Container container, Consumer<ItemStack> action) {
		// Looking into a chest that nobody opened yet would fill it.
		if (container instanceof RandomizableContainer chest && chest.getLootTable() != null
			|| container instanceof ContainerEntity cart && cart.getContainerLootTable() != null) {
			return;
		}

		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			action.accept(container.getItem(slot));
		}
	}

	private void lookIn(Container container, MacePlace place, Set<UUID> here) {
		boolean[] changed = new boolean[1];
		eachItem(container, stack -> changed[0] |= this.look(stack, place, here));

		if (changed[0]) {
			container.setChanged();
		}
	}

	// Blocks

	/** Something about a block with contents changed. Very common, so it is only remembered here. */
	public static void blockChanged(ServerLevel level, BlockPos pos) {
		with(maces -> maces.changedBlocks.computeIfAbsent(level, any -> new LongOpenHashSet()).add(pos.asLong()));
	}

	private static @Nullable BlockEntity blockAt(ServerLevel level, BlockPos pos) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		return chunk == null ? null : chunk.getBlockEntity(pos);
	}

	private void lookAt(ServerLevel level, BlockPos pos) {
		BlockEntity block = blockAt(level, pos);

		if (block instanceof Container container) {
			this.lookIn(container, MacePlace.ofBlock(level, pos, block.getBlockState()), new HashSet<>());
		}
	}

	private void unloading(ServerLevel level, LevelChunk chunk) {
		LongSet changed = this.changedBlocks.get(level);

		if (changed == null || changed.isEmpty()) {
			return;
		}

		for (BlockEntity block : List.copyOf(chunk.getBlockEntities().values())) {
			if (changed.remove(block.getBlockPos().asLong()) && block instanceof Container container) {
				this.lookIn(container, MacePlace.ofBlock(level, block.getBlockPos(), block.getBlockState()), new HashSet<>());
			}
		}
	}

	// Entities

	private void appeared(Entity entity) {
		if (!(entity instanceof Player)) {
			this.newEntities.add(entity);
		}
	}

	/** Only remembers where it was. When it is really gone, the mace is missed there. */
	private void disappeared(Entity entity) {
		Entity.RemovalReason reason = entity.getRemovalReason();

		if (!(entity instanceof Player) && (reason == null || reason.shouldSave())) {
			this.newEntities.remove(entity);
			this.lookIn(entity);
		}
	}

	private static boolean isFake(Entity entity) {
		// What bots and decoys hold only looks real, and never drops.
		return entity instanceof Player || entity instanceof DecoyBody || BotService.isBot(entity);
	}

	private void lookIn(Entity entity) {
		if (isFake(entity)) {
			return;
		}

		MacePlace.Kind kind = entity instanceof ItemEntity ? MacePlace.Kind.GROUND : entity instanceof ItemFrame ? MacePlace.Kind.FRAME : MacePlace.Kind.ENTITY;
		MacePlace place = new MacePlace(kind, entity.level().dimension(), entity.blockPosition().immutable(), entity.getUUID(), 0, entity.getType().getDescriptionId(), "");
		Set<UUID> here = new HashSet<>();

		eachItem(entity, stack -> this.look(stack, place, here));
	}

	/** Everything that an entity holds, wears or carries. */
	private static void eachItem(Entity entity, Consumer<ItemStack> action) {
		switch (entity) {
			case ItemEntity item -> action.accept(item.getItem());
			case ItemFrame frame -> action.accept(frame.getItem());
			case ContainerEntity container -> eachItem(container, action);
			case LivingEntity living -> {
				for (EquipmentSlot slot : EquipmentSlot.VALUES) {
					action.accept(living.getItemBySlot(slot));
				}

				if (living instanceof InventoryCarrier carrier) {
					eachItem(carrier.getInventory(), action);
				}

				if (living instanceof AbstractHorse horse) {
					for (int slot = 0; slot < horse.getInventorySize(); slot++) {
						SlotAccess access = horse.getSlot(HORSE_INVENTORY + slot);

						if (access != null) {
							action.accept(access.get());
						}
					}
				}
			}
			default -> {
				// Item displays, and whatever else has one item.
				SlotAccess access = entity.getSlot(0);

				if (access != null) {
					action.accept(access.get());
				}
			}
		}
	}

	// Players

	/** Everything of one player. What lies in a workbench is still theirs. */
	private void lookAt(ServerPlayer player) {
		Set<UUID> here = new HashSet<>();
		MacePlace inventory = MacePlace.ofPlayer(MacePlace.Kind.INVENTORY, player.getUUID(), 0);
		this.lookIn(player.getInventory(), inventory, here);
		eachLoose(player, stack -> this.look(stack, inventory, here));
		this.lookIn(player.getEnderChestInventory(), MacePlace.ofPlayer(MacePlace.Kind.ENDER_CHEST, player.getUUID(), 0), new HashSet<>());
	}

	/** What is on the cursor, or in a workbench that gives everything back when it closes. */
	private static void eachLoose(ServerPlayer player, Consumer<ItemStack> action) {
		action.accept(player.containerMenu.getCarried());

		for (Slot slot : player.containerMenu.slots) {
			if (ItemLimits.isInput(player.containerMenu, slot, player)) {
				action.accept(slot.getItem());
			}
		}
	}

	/** A player crafted something. Counts it right away, before anyone else can craft one. */
	public static void crafted(ServerPlayer player, ItemStack result) {
		with(maces -> {
			MacePlace place = MacePlace.ofPlayer(MacePlace.Kind.INVENTORY, player.getUUID(), 0);
			maces.tagNew(result, place);
			player.getInventory().getNonEquipmentItems().forEach(stack -> maces.tagNew(stack, place));
			maces.tagNew(player.getInventory().getItem(Inventory.SLOT_OFFHAND), place);
			maces.tagNew(player.containerMenu.getCarried(), place);
		});
	}

	/** A crafter made something. */
	public static void crafted(ServerLevel level, BlockPos crafter, ItemStack result) {
		with(maces -> maces.tagNew(result, MacePlace.ofBlock(level, crafter, level.getBlockState(crafter))));
	}

	private void tagNew(ItemStack stack, MacePlace place) {
		if (stack.is(Items.MACE) && idOf(stack) == null) {
			this.note(giveId(stack), place);
		}
	}

	public void joined(ServerPlayer player) {
		this.lookAt(player);
	}

	/** Before they are gone, to remember what they had. */
	public void left(ServerPlayer player) {
		this.lookAt(player);
		Entity vehicle = player.getRootVehicle();

		// What someone rides alone, such as a donkey with a chest, leaves and comes back together with them.
		if (vehicle != player && vehicle.hasExactlyOnePlayerPassenger()) {
			for (Entity entity : vehicle.getPassengersAndSelf().toList()) {
				if (!isFake(entity)) {
					MacePlace place = MacePlace.ofPlayer(MacePlace.Kind.INVENTORY, player.getUUID(), 0).inside(entity.getType().getDescriptionId());
					Set<UUID> here = new HashSet<>();
					eachItem(entity, stack -> this.look(stack, place, here));
				}
			}
		}
	}

	/** The server stops, and nobody leaves before that. */
	public void stopping() {
		this.omen.server.getPlayerList().getPlayers().forEach(this::lookAt);
		// Also keeps when each one was seen.
		this.omen.saves.changed(this);
	}

	// Containers that are not in the world

	/** One was loaded, or something in it changed. Everything that keeps items in its own way has to call this. */
	public static void containerChanged(Container container, MacePlace place) {
		with(maces -> maces.changedContainers.put(container, place));
	}

	// Checking

	/** Goes through what changed in this tick. Comes at the end of it, when nothing is on its way anymore. */
	public void tick() {
		if (!this.changedBlocks.isEmpty()) {
			Map<ServerLevel, LongSet> blocks = Map.copyOf(this.changedBlocks);
			this.changedBlocks.clear();
			blocks.forEach((level, all) -> all.forEach(pos -> this.lookAt(level, BlockPos.of(pos))));
		}

		if (!this.newEntities.isEmpty()) {
			List<Entity> entities = List.copyOf(this.newEntities);
			this.newEntities.clear();
			entities.stream().filter(entity -> !entity.isRemoved()).forEach(this::lookIn);
		}

		if (!this.changedContainers.isEmpty()) {
			Map<Container, MacePlace> containers = new IdentityHashMap<>(this.changedContainers);
			this.changedContainers.clear();
			containers.forEach((container, place) -> this.lookIn(container, place, new HashSet<>()));
		}
	}

	private enum Search {
		FOUND,
		NOT_FOUND,
		/** The place is not loaded, or its player is not here. */
		UNKNOWN
	}

	private Search isThere(Mace mace) {
		MacePlace place = mace.place;
		boolean[] found = new boolean[1];
		Consumer<ItemStack> look = stack -> found[0] |= hasMace(stack, mace.id());

		switch (place.kind()) {
			case INVENTORY, ENDER_CHEST -> {
				ServerPlayer player = this.omen.server.getPlayerList().getPlayer(place.holder());

				if (player == null) {
					return Search.UNKNOWN;
				}

				if (place.kind() == MacePlace.Kind.ENDER_CHEST) {
					eachItem(player.getEnderChestInventory(), look);
				} else {
					eachItem(player.getInventory(), look);
					eachLoose(player, look);
				}
			}
			case VOID_CHEST -> {
				VoidPage page = this.omen.voidChests.loaded(place.holder(), place.page());

				if (page == null) {
					return Search.UNKNOWN;
				}

				eachItem(page, look);
			}
			case TEAM_CHEST -> {
				TeamChest chest = this.omen.teamChests.loaded(place.holder());

				if (chest != null) {
					eachItem(chest, look);
				} else if (this.teamOf(place) != null) {
					return Search.UNKNOWN;
				}
			}
			case CONTAINER -> {
				ServerLevel level = this.omen.server.getLevel(place.world());

				if (level == null || level.getChunkSource().getChunkNow(place.pos().getX() >> 4, place.pos().getZ() >> 4) == null) {
					return Search.UNKNOWN;
				}

				if (blockAt(level, place.pos()) instanceof Container container) {
					eachItem(container, look);
				}
			}
			case FRAME, GROUND, ENTITY -> {
				ServerLevel level = this.omen.server.getLevel(place.world());
				Entity entity = level == null ? null : level.getEntity(place.holder());

				if (entity != null && !entity.isRemoved()) {
					eachItem(entity, look);
				} else if (level == null || !level.isPositionEntityTicking(place.pos()) || !level.areEntitiesLoaded(ChunkPos.asLong(place.pos()))) {
					return Search.UNKNOWN;
				}
			}
		}

		return found[0] ? Search.FOUND : Search.NOT_FOUND;
	}

	/** Runs every second. */
	private void check() {
		// What moved in this tick is not missing.
		this.tick();
		this.omen.server.getPlayerList().getPlayers().forEach(this::lookAt);
		List<Mace> missing = new ArrayList<>();

		for (Mace mace : List.copyOf(this.maces.values())) {
			switch (this.isThere(mace)) {
				case FOUND -> this.stillThere(mace);
				case NOT_FOUND -> missing.add(mace);
				case UNKNOWN -> {
				}
			}
		}

		if (missing.isEmpty()) {
			return;
		}

		missing.forEach(mace -> mace.missed++);

		// It went somewhere that nothing told about, such as into the hands of a zombie.
		if (missing.stream().anyMatch(mace -> mace.missed == 1 || mace.missed == MOST_MISSED)) {
			this.searchEntities();
		}

		List<Mace> gone = missing.stream().filter(mace -> mace.missed >= MOST_MISSED).toList();

		if (!gone.isEmpty()) {
			gone.forEach(mace -> this.maces.remove(mace.id()));
			this.changed();
		}
	}

	private void stillThere(Mace mace) {
		MacePlace place = mace.place;
		mace.seen = System.currentTimeMillis();
		mace.missed = 0;

		// They move.
		if (place.kind().ofEntity()) {
			this.lookIn(this.omen.server.getLevel(place.world()).getEntity(place.holder()));
		}
	}

	/** Only when a mace is missing, because it goes through every entity that is loaded. */
	private void searchEntities() {
		for (ServerLevel level : this.omen.server.getAllLevels()) {
			List<Entity> entities = new ArrayList<>();
			level.getAllEntities().forEach(entities::add);
			entities.forEach(this::lookIn);
		}
	}

	/** If someone could go there and see it right now. */
	public boolean isSeenNow(Mace mace) {
		return mace.missed == 0 && this.isThere(mace) == Search.FOUND;
	}

	@Override
	public void save() {
		JsonArray all = new JsonArray();
		this.maces.values().forEach(mace -> {
			JsonObject json = new JsonObject();
			json.addProperty("id", mace.id().toString());
			json.add("place", mace.place.write());
			json.addProperty("seen", mace.seen);
			all.add(json);
		});
		JsonObject json = new JsonObject();
		json.add("maces", all);
		this.file.save(json);
	}
}
