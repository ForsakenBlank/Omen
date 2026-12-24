package com.forsakenblank.omen.core;

import com.forsakenblank.omen.Omen;

import java.util.Comparator;
import java.util.PriorityQueue;

/** Runs things later on the server thread. */
public final class Scheduler {
	private final PriorityQueue<Task> tasks = new PriorityQueue<>(Comparator.comparingLong((Task task) -> task.due).thenComparingLong(task -> task.order));
	private long now;
	private long nextOrder;

	/** Ticks since the server started. Stands still while a singleplayer world is paused. */
	public long now() {
		return this.now;
	}

	public Task after(int ticks, Runnable action) {
		return this.add(ticks, 0, action);
	}

	public Task every(int ticks, Runnable action) {
		return this.add(ticks, ticks, action);
	}

	private Task add(int ticks, int repeat, Runnable action) {
		Task task = new Task(this.now + Math.max(1, ticks), this.nextOrder++, repeat, action);
		this.tasks.add(task);
		return task;
	}

	void tick() {
		this.now++;

		while (!this.tasks.isEmpty() && this.tasks.peek().due <= this.now) {
			Task task = this.tasks.poll();

			if (task.cancelled) {
				continue;
			}

			try {
				task.action.run();
			} catch (RuntimeException e) {
				Omen.LOGGER.error("A scheduled Omen task failed", e);
			}

			if (task.repeat > 0 && !task.cancelled) {
				task.due = this.now + task.repeat;
				this.tasks.add(task);
			}
		}
	}

	public static final class Task {
		private long due;
		private final long order;
		private final int repeat;
		private final Runnable action;
		private boolean cancelled;

		private Task(long due, long order, int repeat, Runnable action) {
			this.due = due;
			this.order = order;
			this.repeat = repeat;
			this.action = action;
		}

		public void cancel() {
			this.cancelled = true;
		}
	}
}
