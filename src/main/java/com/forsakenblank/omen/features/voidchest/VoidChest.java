package com.forsakenblank.omen.features.voidchest;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Pages of storage that a player can open anywhere. The items are in {@link VoidChests}. */
public final class VoidChest extends Tool {
	/** Nobody can have more pages than this. */
	public static final int MOST_PAGES = 30;
	private static final FeatureOption<VoidAction> ACTION = new FeatureOption<>("void_action", "Page, or what to do", VoidActionType.INSTANCE, false);

	private final Setting<Integer> pages = this.setting(Setting.of("pages", new WholeType(1, MOST_PAGES), 20)
		.name("Pages")
		.describe("How many pages of 54 slots there are. Pages above this cannot be opened, but nothing in them is lost."));
	private final Setting<Boolean> depositsHotbar = this.setting(Setting.of("deposit_hotbar", BooleanType.INSTANCE, true)
		.name("Quick deposit takes from the hotbar")
		.describe("Turn this off to keep everything in the hotbar when using quick deposit. Armour and the offhand are never taken."));

	public VoidChest() {
		super(FeatureInfo.of("void_chest", "Void chest", Items.ENDER_CHEST)
			.describe("Your own storage with many pages, anywhere. It can also rename pages, give them an icon, search all of them, and put away everything that matches what is in it.")
			.command("voidchest")
			.option(ACTION));
	}

	public int pages(OmenServer omen, UUID player) {
		return omen.settings.get(this.pages, player);
	}

	@Override
	protected CompletableFuture<Suggestions> suggest(OmenServer omen, ServerPlayer player, SuggestionsBuilder builder) {
		return VoidActionType.suggest(builder, this.pages(omen, player.getUUID()));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		VoidAction action = activation.options().get(ACTION);

		switch (action == null ? new VoidAction.Open(1) : action) {
			case VoidAction.Open open -> this.open(activation, open.page());
			case VoidAction.ShowPages show -> this.showPages(activation);
			case VoidAction.Rename rename -> {
				this.label(activation, rename.page(), label -> label.withName(rename.name()));
				tell(activation, rename.name().isEmpty()
					? Text.tr("void.unnamed", "Page %s has no name anymore.", rename.page())
					: Text.tr("void.renamed", "Page %s is now called %s.", rename.page(), Text.value(rename.name())));
			}
			case VoidAction.SetIcon icon -> {
				this.label(activation, icon.page(), label -> label.withIcon(icon.icon()));
				tell(activation, icon.icon() == null
					? Text.tr("void.no_icon", "Page %s has its normal icon again.", icon.page())
					: Text.tr("void.icon", "The icon of page %s is now %s.", icon.page(), new ItemStack(icon.icon()).getHoverName()));
			}
			case VoidAction.Search search -> this.search(activation, search.text());
			case VoidAction.Deposit deposit -> this.deposit(activation);
		}
	}

	private static void tell(Activation activation, Component message) {
		activation.player().sendSystemMessage(message);
	}

	private void requirePage(Activation activation, int page) throws RefusedException {
		int most = activation.setting(this.pages);

		if (page < 1 || page > most) {
			throw new RefusedException(Text.tr("void.no_page", "Your Void chest has pages 1 to %s.", most));
		}
	}

	private static void requireHands(ServerPlayer player) throws RefusedException {
		if (!hasHands(player)) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}
	}

	private static boolean hasHands(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && !player.hasDisconnected();
	}

	/** Loading takes a moment, and anything can have happened to the player in the meantime. */
	private static boolean canGoOn(Activation activation) {
		ServerPlayer player = activation.player();
		return activation.omen().server.getPlayerList().getPlayer(player.getUUID()) == player && hasHands(player) && activation.omen().features.isStillAllowed(activation);
	}

	/**
	 * Goes on with something that is loaded, and answers where the command came from. Always runs when loading worked, also
	 * when nobody is there anymore, because what was loaded has to be given back.
	 */
	private static <T> void whenLoaded(Activation activation, CompletableFuture<T> loading, Consumer<T> then) {
		boolean[] answered = new boolean[1];
		Runnable answer = activation.omen().console.later(() -> {
			answered[0] = true;

			if (loading.isCompletedExceptionally()) {
				tell(activation, Text.bad(Text.tr("void.failed", "Your Void chest could not be loaded. Nothing in it changed. The server log has the details.")));
			} else {
				then.accept(loading.join());
			}
		});
		loading.whenCompleteAsync((loaded, error) -> {
			try {
				answer.run();

				if (!answered[0] && error == null) {
					then.accept(loaded);
				}
			} catch (RuntimeException e) {
				Omen.LOGGER.error("The Void chest failed for {}", activation.player().getGameProfile().name(), e);
			}
		}, activation.omen().server);
	}

	// Opening

	private void open(Activation activation, int number) throws RefusedException {
		this.requirePage(activation, number);
		requireHands(activation.player());
		VoidChests chests = activation.omen().voidChests;
		UUID owner = activation.player().getUUID();

		whenLoaded(activation, chests.take(owner, number), page -> {
			ServerPlayer player = activation.player();

			if (!canGoOn(activation)) {
				chests.giveBack(owner, page);
				return;
			}

			this.warnAboutBroken(activation, page);
			boolean opened = player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new VoidChestMenu(id, inventory, activation, owner, page),
				title(label(activation.omen(), owner, number), number))).isPresent();

			if (!opened) {
				chests.giveBack(owner, page);
				return;
			}

			player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.ENDER_CHEST_OPEN), SoundSource.PLAYERS,
				player.getX(), player.getY(), player.getZ(), 0.4F, 1, player.getRandom().nextLong()));
		});
	}

	private void warnAboutBroken(Activation activation, VoidPage page) {
		if (page.broken != null) {
			tell(activation, Text.bad(Text.tr("void.broken", "The file of page %s could not be read, so the page is empty. The old file was kept, and an admin can look at it: %s", page.number(), page.broken)));
			page.broken = null;
		}
	}

	private static Component title(PageLabel label, int number) {
		return label.name().isEmpty() ? Text.tr("void.title", "Void chest, page %s", number) : Component.literal(label.name());
	}

	// Pages

	private static PageLabel label(OmenServer omen, UUID owner, int page) {
		return omen.players.get(owner).voidPages.getOrDefault(page, PageLabel.NONE);
	}

	private void label(Activation activation, int page, UnaryOperator<PageLabel> change) throws RefusedException {
		this.requirePage(activation, page);
		PlayerData data = activation.omen().players.get(activation.player().getUUID());
		PageLabel label = change.apply(data.voidPages.getOrDefault(page, PageLabel.NONE));

		if (label.equals(PageLabel.NONE)) {
			data.voidPages.remove(page);
		} else {
			data.voidPages.put(page, label);
		}

		activation.omen().players.changed(data);
		activation.omen().views.changed();
	}

	private void showPages(Activation activation) {
		int most = activation.setting(this.pages);
		tell(activation, Text.title(Text.tr("void.pages", "Your Void chest has %s pages", most)));
		activation.omen().players.get(activation.player().getUUID()).voidPages.forEach((page, label) -> {
			if (page <= most) {
				tell(activation, Component.literal("- ").append(pageLink(label, page)));
			}
		});
	}

	/** The name of a page, which fills in the command for it when clicked. */
	private static MutableComponent pageLink(PageLabel label, int page) {
		Component name = label.name().isEmpty() ? Text.tr("void.page", "Page %s", page) : Text.tr("void.page_named", "Page %s, %s", page, label.name());
		return Text.clickable(Text.muted(name), "/omen use void_chest " + page, Text.tr("click.type", "Click to type this command"));
	}

	// Search

	private void search(Activation activation, String text) {
		OmenServer omen = activation.omen();
		UUID owner = activation.player().getUUID();

		whenLoaded(activation, this.find(omen, owner, text), found -> {
			if (activation.player().hasDisconnected()) {
				return;
			}

			if (found.isEmpty()) {
				tell(activation, Text.tr("void.found_nothing", "There is no %s in your Void chest.", Text.value(text)));
				return;
			}

			tell(activation, Text.title(Text.tr("void.found", "Found in your Void chest")));

			for (VoidSearch.Found item : found) {
				MutableComponent line = Component.literal(item.count() + " x ").append(item.name());

				if (item.inside() != null) {
					line.append(" ").append(Text.tr("void.inside", "in %s", item.inside()));
				}

				tell(activation, line.append(": ").append(pageLink(label(omen, owner, item.page()), item.page())));
			}
		});
	}

	/** Looks through all pages of a player. */
	public CompletableFuture<List<VoidSearch.Found>> find(OmenServer omen, UUID owner, String text) {
		return omen.voidChests.takeAll(owner, this.pages(omen, owner)).thenApplyAsync(pages -> {
			try {
				return VoidSearch.find(pages, text);
			} finally {
				pages.forEach(page -> omen.voidChests.giveBack(owner, page));
			}
		}, omen.server);
	}

	// Quick deposit

	private void deposit(Activation activation) throws RefusedException {
		requireHands(activation.player());
		OmenServer omen = activation.omen();
		UUID owner = activation.player().getUUID();

		whenLoaded(activation, omen.voidChests.takeAll(owner, activation.setting(this.pages)), pages -> {
			try {
				if (canGoOn(activation)) {
					this.deposit(activation, pages);
				}
			} finally {
				pages.forEach(page -> omen.voidChests.giveBack(owner, page));
			}
		});
	}

	/** Items only go to pages that have the same item already. */
	private void deposit(Activation activation, List<VoidPage> pages) {
		ServerPlayer player = activation.player();
		Inventory inventory = player.getInventory();
		int moved = 0;
		int left = 0;

		for (int slot = activation.setting(this.depositsHotbar) ? 0 : Inventory.SELECTION_SIZE; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (stack.isEmpty()) {
				continue;
			}

			List<VoidPage> matching = pages.stream().filter(page -> page.has(stack)).toList();
			int before = stack.getCount();

			if (matching.isEmpty()) {
				continue;
			}

			matching.forEach(page -> page.fillStacks(stack));
			matching.forEach(page -> page.fillEmpty(stack));
			moved += before - stack.getCount();
			left += stack.getCount();

			if (stack.isEmpty()) {
				inventory.setItem(slot, ItemStack.EMPTY);
			}
		}

		if (moved > 0) {
			inventory.setChanged();
			pages.forEach(page -> activation.omen().voidChests.save(player.getUUID(), page));
			activation.omen().storage.saveNow(player);
		}

		if (moved == 0 && left == 0) {
			tell(activation, Text.tr("void.nothing_matches", "Nothing you carry matches what is in your Void chest."));
		} else {
			tell(activation, Text.tr("void.deposited", "Put %s items in your Void chest.", moved));

			if (left > 0) {
				tell(activation, Text.bad(Text.tr("void.deposit_full", "%s items did not fit, because the pages with the same items are full.", left)));
			}
		}
	}
}
