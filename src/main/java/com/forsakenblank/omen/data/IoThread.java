package com.forsakenblank.omen.data;

import com.forsakenblank.omen.Omen;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** A thread that reads and writes files. Work runs in the order it was given. */
public final class IoThread {
	private static final int CLOSE_SECONDS = 30;

	private final ExecutorService executor;

	public IoThread(String name) {
		this.executor = Executors.newSingleThreadExecutor(task -> {
			Thread thread = new Thread(task, name);
			thread.setDaemon(true);
			return thread;
		});
	}

	public void run(String what, Task task) {
		this.executor.execute(() -> {
			try {
				task.run();
			} catch (Exception e) {
				Omen.LOGGER.error("Omen could not {}", what, e);
			}
		});
	}

	public <T> CompletableFuture<T> supply(Callable<T> task) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				return task.call();
			} catch (Exception e) {
				throw new CompletionException(e);
			}
		}, this.executor);
	}

	/** Finishes all waiting work, then stops the thread. */
	public void close() {
		this.executor.shutdown();

		try {
			if (!this.executor.awaitTermination(CLOSE_SECONDS, TimeUnit.SECONDS)) {
				Omen.LOGGER.error("Omen could not finish writing its files within {} seconds", CLOSE_SECONDS);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	@FunctionalInterface
	public interface Task {
		void run() throws Exception;
	}
}
