package com.forsakenblank.omen.features.voidchest;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.data.IoThread;
import com.forsakenblank.omen.data.NbtFile;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.IntStream;

import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import org.jspecify.annotations.Nullable;

/**
 * Loads pages of Void chests when they are used, and saves them. Everything that uses a page has to give it back. A page
 * stays loaded until nobody uses it and its file is really written, so nothing is lost when the disk is full.
 */
public final class VoidChests {
	private static final int RETRY_INTERVAL = 200;

	private final OmenServer omen;
	/** Not the one of everything else, where reading a long log could hold up saving items. */
	private final IoThread io = new IoThread("Omen Void chests");
	private final Map<Key, Held> pages = new HashMap<>();

	private record Key(UUID owner, int number) {
	}

	/** A page that is loaded or on its way. */
	private static final class Held {
		private final CompletableFuture<VoidPage> page;
		private int users;
		private int writing;
		private boolean reported;

		private Held(CompletableFuture<VoidPage> page) {
			this.page = page;
		}
	}

	public VoidChests(OmenServer omen) {
		this.omen = omen;
		omen.scheduler.every(RETRY_INTERVAL, this::retry);
	}

	/** What did not reach the disk before. */
	private void retry() {
		for (Map.Entry<Key, Held> entry : List.copyOf(this.pages.entrySet())) {
			if (entry.getValue().users == 0 && entry.getValue().writing == 0) {
				this.tidy(entry.getKey(), entry.getValue());
			}
		}
	}

	private Path file(Key key) {
		return this.omen.folder.resolve("voidchest").resolve(key.owner.toString()).resolve(key.number + ".nbt");
	}

	private DynamicOps<Tag> ops() {
		return this.omen.server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
	}

	/** Loads a page, or gives the one that is loaded already. It has to be given back, unless this fails. */
	CompletableFuture<VoidPage> take(UUID owner, int number) {
		Key key = new Key(owner, number);
		Held held = this.pages.get(key);

		if (held == null) {
			Path file = this.file(key);
			// Reading comes after everything that is still being written.
			held = new Held(this.io.supply(() -> NbtFile.read(file)).thenApplyAsync(read -> this.loaded(key, read), this.omen.server));
			this.pages.put(key, held);
			Held added = held;
			held.page.whenCompleteAsync((page, error) -> {
				if (error != null) {
					Omen.LOGGER.error("Could not load page {} of the Void chest of {}", number, owner, error);
					this.pages.remove(key, added);
				}
			}, this.omen.server);
		}

		held.users++;
		return held.page;
	}

	private VoidPage loaded(Key key, NbtFile.Result read) {
		if (read.broken() != null) {
			this.omen.problems.report("Could not read page " + key.number + " of the Void chest of " + this.omen.players.name(key.owner)
				+ ". It was kept as voidchest/" + key.owner + "/" + read.broken() + " and the page is empty instead.");
		}

		VoidPage page = new VoidPage(key.owner, key.number, read.content(), read.broken(), this.ops());
		page.tellTrackers();
		return page;
	}

	/** A page that is in memory right now, or null. Only for looking, because it can go away at any moment. */
	public @Nullable VoidPage loaded(UUID owner, int number) {
		Held held = this.pages.get(new Key(owner, number));
		return held == null || !held.page.isDone() || held.page.isCompletedExceptionally() ? null : held.page.join();
	}

	/** The first so many pages, or none at all when one of them cannot be loaded. All of them have to be given back. */
	CompletableFuture<List<VoidPage>> takeAll(UUID owner, int count) {
		List<CompletableFuture<VoidPage>> loading = IntStream.rangeClosed(1, count).mapToObj(number -> this.take(owner, number)).toList();

		return CompletableFuture.allOf(loading.toArray(CompletableFuture[]::new)).handleAsync((nothing, error) -> {
			if (error != null) {
				loading.stream().filter(page -> !page.isCompletedExceptionally()).forEach(page -> this.giveBack(owner, page.join()));
				throw new CompletionException(error);
			}

			List<VoidPage> pages = new ArrayList<>();
			loading.forEach(page -> pages.add(page.join()));
			return pages;
		}, this.omen.server);
	}

	/** Saves it when it changed, and forgets it when nobody else uses it. */
	void giveBack(UUID owner, VoidPage page) {
		Key key = new Key(owner, page.number());
		Held held = this.pages.get(key);
		held.users--;
		this.tidy(key, held);
	}

	void save(UUID owner, VoidPage page) {
		Key key = new Key(owner, page.number());
		this.write(key, this.pages.get(key), page);
	}

	private void write(Key key, Held held, VoidPage page) {
		if (!page.dirty) {
			return;
		}

		CompoundTag content = page.write(this.ops());
		Path file = this.file(key);
		page.dirty = false;
		held.writing++;

		this.io.supply(() -> {
			try {
				NbtFile.write(file, content);
				return true;
			} catch (Exception e) {
				Omen.LOGGER.error("Could not save {}. It stays in memory and is tried again", file, e);
				return false;
			}
		}).thenAcceptAsync(done -> {
			held.writing--;

			if (!done) {
				page.dirty = true;

				if (!held.reported) {
					held.reported = true;
					this.omen.problems.report("Could not save page " + key.number + " of the Void chest of " + this.omen.players.name(key.owner)
						+ ". It is tried again until it works. Do not stop the server before that. Is the disk full?");
				}

				return;
			}

			held.reported = false;

			if (held.users == 0 && held.writing == 0) {
				this.tidy(key, held);
			}
		}, this.omen.server);
	}

	/** Lets go of a page that nobody uses, but not before everything in it is in the file. */
	private void tidy(Key key, Held held) {
		if (held.users > 0 || !held.page.isDone() || held.page.isCompletedExceptionally()) {
			return;
		}

		this.write(key, held, held.page.join());

		if (held.writing == 0) {
			this.pages.remove(key, held);
		}
	}

	/** Writes everything that is not on its way to a file yet. */
	public void flush() {
		this.pages.forEach((key, held) -> {
			if (held.page.isDone() && !held.page.isCompletedExceptionally()) {
				this.write(key, held, held.page.join());
			}
		});
	}

	/** The last chance for what is not in a file yet. */
	public void close() {
		this.flush();
		this.io.close();
	}
}
