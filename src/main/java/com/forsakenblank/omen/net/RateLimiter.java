package com.forsakenblank.omen.net;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Stops a client from flooding the server. Allows a short burst, then a steady number per second. */
public final class RateLimiter {
	private final double burst;
	private final double perSecond;
	private final Map<UUID, Bucket> buckets = new HashMap<>();

	public RateLimiter(int burst, int perSecond) {
		this.burst = burst;
		this.perSecond = perSecond;
	}

	/** If this player may send another one now. */
	public boolean allow(UUID player) {
		long now = System.nanoTime();
		Bucket bucket = this.buckets.computeIfAbsent(player, id -> new Bucket(this.burst, now));
		double seconds = (double) (now - bucket.updated) / TimeUnit.SECONDS.toNanos(1);
		bucket.left = Math.min(this.burst, bucket.left + seconds * this.perSecond);
		bucket.updated = now;

		if (bucket.left < 1) {
			return false;
		}

		bucket.left--;
		return true;
	}

	void forget(UUID player) {
		this.buckets.remove(player);
	}

	private static final class Bucket {
		private double left;
		private long updated;

		private Bucket(double left, long updated) {
			this.left = left;
			this.updated = updated;
		}
	}
}
