package com.forsakenblank.omen.event;

import com.forsakenblank.omen.setting.Choice;

import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import org.jspecify.annotations.Nullable;

/** The sounds that go with titles and countdowns. All of them are from Minecraft. */
public enum EventSound implements Choice {
	NONE("No sound", () -> null),
	PLING("Pling", () -> SoundEvents.NOTE_BLOCK_PLING.value()),
	BELL("Bell", () -> SoundEvents.NOTE_BLOCK_BELL.value()),
	HAT("Click", () -> SoundEvents.NOTE_BLOCK_HAT.value()),
	LEVEL_UP("Level up", () -> SoundEvents.PLAYER_LEVELUP),
	ORB("Experience orb", () -> SoundEvents.EXPERIENCE_ORB_PICKUP),
	HORN("Raid horn", () -> SoundEvents.RAID_HORN.value()),
	THUNDER("Thunder", () -> SoundEvents.LIGHTNING_BOLT_THUNDER),
	DRAGON("Dragon", () -> SoundEvents.ENDER_DRAGON_GROWL),
	WITHER("Wither", () -> SoundEvents.WITHER_SPAWN),
	FIREWORK("Firework", () -> SoundEvents.FIREWORK_ROCKET_LARGE_BLAST),
	CHALLENGE("Challenge done", () -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE);

	private final String label;
	/** Asked for later, because the sounds of Minecraft are not ready while mods load. */
	private final Supplier<@Nullable SoundEvent> sound;

	EventSound(String label, Supplier<@Nullable SoundEvent> sound) {
		this.label = label;
		this.sound = sound;
	}

	public @Nullable SoundEvent sound() {
		return this.sound.get();
	}

	@Override
	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public String label() {
		return this.label;
	}
}
