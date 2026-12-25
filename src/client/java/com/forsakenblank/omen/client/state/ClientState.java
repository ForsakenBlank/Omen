package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.Handshake;
import com.forsakenblank.omen.net.HelloPayload;
import com.forsakenblank.omen.net.PreviewPayload;
import com.forsakenblank.omen.setting.Setting;

import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/** What the server told this player about themselves. Empty when the server does not have Omen. */
public final class ClientState {
	private static final int MILLISECONDS_PER_TICK = 50;
	private static final AccessPayload NO_ACCESS = new AccessPayload(false, List.of(), List.of(), false, List.of());
	private static final ActivityPayload NO_ACTIVITY = new ActivityPayload(false, List.of(), Map.of(), List.of(), 0);

	private static volatile @Nullable HelloPayload server;
	private static volatile AccessPayload access = NO_ACCESS;
	private static volatile ActivityPayload activity = NO_ACTIVITY;
	private static volatile long activityReceived;
	private static volatile int activityTicks;
	/** While someone else's screen is shown, or null. */
	private static volatile @Nullable PreviewPayload preview;

	private ClientState() {
	}

	/**
	 * How a feature is doing right now.
	 *
	 * @param level        the level that is on, or 0
	 * @param timeLeft     milliseconds until it turns off by itself, or -1 without a time limit
	 * @param cooldownLeft milliseconds until it can be used again
	 * @param maxCharges   0 without charges
	 */
	public record Status(boolean on, int level, long timeLeft, long cooldownLeft, int chargesLeft, int maxCharges) {
		public static final long NO_LIMIT = -1;
	}

	/** If the server has a version of Omen that works with this one. */
	public static boolean connected() {
		HelloPayload hello = server;
		return hello != null && hello.protocol() == Handshake.PROTOCOL;
	}

	/**
	 * What the interface shows. During a preview this is what the previewed player has, so what the player's own game
	 * does must use {@link #ownAccess()}. A new object every time something in it changed.
	 */
	public static AccessPayload access() {
		PreviewPayload shown = preview;
		return shown == null ? access : shown.access();
	}

	/** What this player really has. */
	public static AccessPayload ownAccess() {
		return access;
	}

	/** What the interface shows for a feature, or null when they do not have it. */
	public static AccessPayload.@Nullable FeatureAccess access(String feature) {
		return find(access(), feature);
	}

	public static AccessPayload.@Nullable FeatureAccess ownAccess(String feature) {
		return find(access, feature);
	}

	private static AccessPayload.@Nullable FeatureAccess find(AccessPayload from, String feature) {
		for (AccessPayload.FeatureAccess found : from.features()) {
			if (found.id().equals(feature)) {
				return found;
			}
		}

		return null;
	}

	/** If the interface shows this settings page or admin tool. */
	public static boolean has(String node) {
		return access().nodes().contains(node);
	}

	/** Nothing is on in a preview. */
	public static ActivityPayload activity() {
		return preview == null ? activity : NO_ACTIVITY;
	}

	public static ActivityPayload ownActivity() {
		return activity;
	}

	public static Status status(Feature feature) {
		if (preview != null) {
			return status(feature, NO_ACTIVITY, 0, 0, access(feature.id()));
		}

		return ownStatus(feature);
	}

	public static Status ownStatus(Feature feature) {
		return status(feature, activity, Util.getMillis() - activityReceived, activityTicks, ownAccess(feature.id()));
	}

	/** The screen of someone else that is shown now, or null. */
	public static @Nullable PreviewPayload preview() {
		return preview;
	}

	public static boolean previewing() {
		return preview != null;
	}

	public static void startPreview(PreviewPayload payload) {
		preview = payload;
	}

	public static void endPreview() {
		preview = null;
	}

	/**
	 * How a feature is doing according to what the server told a while ago, also about another player.
	 *
	 * @param age    how long ago that was, in milliseconds
	 * @param ticks  the same without the time that the world stood still
	 * @param access to know how fast charges come back. Null when that is not known
	 */
	static Status status(Feature feature, ActivityPayload now, long age, int ticks, AccessPayload.@Nullable FeatureAccess access) {
		boolean on = false;
		int level = now.traits().getOrDefault(feature.id(), 0);
		long timeLeft = Status.NO_LIMIT;

		if (level > 0) {
			on = true;
		}

		for (ActivityPayload.Active active : now.active()) {
			if (active.feature().equals(feature.id())) {
				on = true;
				level = active.level();
				timeLeft = active.ticksLeft() < 0 ? Status.NO_LIMIT : Math.max(0, active.ticksLeft() - ticks) * MILLISECONDS_PER_TICK;
			}
		}

		for (ActivityPayload.Limit limit : now.limits()) {
			if (limit.feature().equals(feature.id())) {
				return new Status(on, level, timeLeft, Math.max(0, limit.cooldownLeft() - age), charges(feature, limit, age, access), limit.maxCharges());
			}
		}

		return new Status(on, level, timeLeft, 0, 0, 0);
	}

	/** The server does not send anything when a charge comes back, so that is worked out here. */
	private static int charges(Feature feature, ActivityPayload.Limit limit, long age, AccessPayload.@Nullable FeatureAccess found) {
		if (limit.chargesLeft() >= limit.maxCharges() || age < limit.nextCharge()) {
			return limit.chargesLeft();
		}

		long refill = found == null || feature.limits() == null ? 0 : value(found, feature.limits().chargeRefill);
		long back = 1 + (refill <= 0 ? 0 : (age - limit.nextCharge()) / refill);
		return (int) Math.min(limit.maxCharges(), limit.chargesLeft() + back);
	}

	/** The value of a setting that counts for this player. */
	public static <T> T value(AccessPayload.FeatureAccess feature, Setting<T> setting) {
		String text = feature.settings().get(setting.key());

		try {
			return text == null ? setting.defaultValue() : setting.type().parse(text);
		} catch (RefusedException e) {
			return setting.defaultValue();
		}
	}

	/** Called on the network thread while joining. */
	public static void setServer(HelloPayload hello) {
		server = hello;
	}

	public static void setAccess(AccessPayload payload) {
		access = payload;
	}

	public static void setActivity(ActivityPayload payload) {
		activity = payload;
		activityReceived = Util.getMillis();
		activityTicks = 0;
	}

	/** Time limits count in ticks, which stand still while a singleplayer world is paused. */
	public static void tick(Minecraft minecraft) {
		if (!minecraft.isPaused()) {
			activityTicks++;
		}
	}

	public static void clear() {
		server = null;
		access = NO_ACCESS;
		activity = NO_ACTIVITY;
		preview = null;
	}
}
