package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.net.SmokePayload;

import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The fog inside of smoke. The server says where the clouds are that this player cannot see through. */
public final class SmokeView {
	/** The fog gets thick within one block around the edge. */
	private static final double EDGE = 0.5;
	private static final int COLOUR = 0x4A4A4E;

	private static SmokePayload shown = SmokePayload.NOTHING;

	private SmokeView() {
	}

	public static void received(SmokePayload payload) {
		shown = payload;
	}

	public static void clear() {
		shown = SmokePayload.NOTHING;
	}

	/**
	 * The fog at one place.
	 *
	 * @param thickness from 0 to 1
	 * @param sight     how many blocks far someone can see in it
	 */
	public record Fog(float thickness, float sight) {
		private static final Fog NONE = new Fog(0, 0);

		public boolean isThere() {
			return this.thickness > 0;
		}

		/** What a distance of normal fog becomes. */
		public float shorten(float distance, float to) {
			return Math.min(distance, Mth.lerp(this.thickness, Math.max(to, Math.min(distance, to * 16)), to));
		}

		public float tint(float normal, int shift) {
			return Mth.lerp(this.thickness, normal, (COLOUR >> shift & 0xFF) / 255F);
		}
	}

	/** The fog for a camera. Looking at yourself from behind does not help to see out of the smoke. */
	public static Fog at(Camera camera) {
		if (shown.clouds().isEmpty()) {
			return Fog.NONE;
		}

		Fog there = at(camera.position());
		Fog here = camera.entity() == null ? Fog.NONE : at(camera.entity().getEyePosition());
		return here.thickness > there.thickness ? here : there;
	}

	/** The thickest one at a place. */
	private static Fog at(Vec3 eyes) {
		Fog result = Fog.NONE;

		for (SmokePayload.Cloud cloud : shown.clouds()) {
			float thickness = (float) Mth.clamp((cloud.radius() + EDGE - cloud.centre().distanceTo(eyes)) / (2 * EDGE), 0, 1);

			if (thickness > result.thickness) {
				result = new Fog(thickness, cloud.sight());
			}
		}

		return result;
	}
}
