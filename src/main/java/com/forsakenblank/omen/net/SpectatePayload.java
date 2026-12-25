package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.item.ItemStack;

/** What the overlay shows about the player who is watched. Empty when nobody is. */
public record SpectatePayload(Optional<Watched> watched) implements CustomPacketPayload {
	public static final int NO_LIVES = -1;
	public static final ActivityPayload NO_ACTIVITY = new ActivityPayload(false, List.of(), Map.of(), List.of(), 0);
	public static final SpectatePayload NOTHING = new SpectatePayload(Optional.empty());
	public static final Type<SpectatePayload> TYPE = new Type<>(Omen.id("spectate"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SpectatePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.optional(Watched.CODEC), SpectatePayload::watched,
		SpectatePayload::new);

	@Override
	public Type<SpectatePayload> type() {
		return TYPE;
	}

	/** Items have to be compared in their own way. */
	public boolean sameAs(SpectatePayload other, boolean withActivity) {
		if (this.watched.isEmpty() || other.watched.isEmpty()) {
			return this.watched.isEmpty() && other.watched.isEmpty();
		}

		Watched one = this.watched.get();
		Watched two = other.watched.get();
		return one.name.equals(two.name) && one.note.equals(two.note) && one.stats.sameAs(two.stats) && (!withActivity || one.activity.equals(two.activity));
	}

	/**
	 * @param name     the name that the viewer knows them by
	 * @param note     shown instead of the stats, such as while they are dead
	 * @param activity what they have on and on cooldown
	 */
	public record Watched(String name, Optional<Component> note, Stats stats, ActivityPayload activity) {
		private static final StreamCodec<RegistryFriendlyByteBuf, Watched> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, Watched::name,
			ComponentSerialization.TRUSTED_OPTIONAL_STREAM_CODEC, Watched::note,
			Stats.CODEC, Watched::stats,
			ActivityPayload.CODEC, Watched::activity,
			Watched::new);
	}

	/** @param lives {@link #NO_LIVES} when there is nothing to show */
	public record Stats(Health health, Food food, int armour, Hotbar hotbar, int lives) {
		private static final StreamCodec<RegistryFriendlyByteBuf, Stats> CODEC = StreamCodec.composite(
			Health.CODEC, Stats::health,
			Food.CODEC, Stats::food,
			ByteBufCodecs.VAR_INT, Stats::armour,
			Hotbar.CODEC, Stats::hotbar,
			ByteBufCodecs.VAR_INT, Stats::lives,
			Stats::new);

		private boolean sameAs(Stats other) {
			return this.health.equals(other.health) && this.food.equals(other.food) && this.armour == other.armour && this.lives == other.lives
				&& this.hotbar.sameAs(other.hotbar);
		}
	}

	/** All in half hearts. */
	public record Health(float now, float most, float golden, Hearts look) {
		private static final StreamCodec<ByteBuf, Health> CODEC = StreamCodec.composite(
			ByteBufCodecs.FLOAT, Health::now,
			ByteBufCodecs.FLOAT, Health::most,
			ByteBufCodecs.FLOAT, Health::golden,
			Hearts.CODEC, Health::look,
			Health::new);
	}

	public enum Hearts {
		NORMAL,
		POISONED,
		WITHERED,
		FROZEN;

		private static final StreamCodec<ByteBuf, Hearts> CODEC = ByteBufCodecs.idMapper(
			ByIdMap.continuous(Hearts::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Hearts::ordinal);
	}

	/** @param sick if they have the hunger effect */
	public record Food(int level, boolean sick) {
		private static final StreamCodec<ByteBuf, Food> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Food::level,
			ByteBufCodecs.BOOL, Food::sick,
			Food::new);
	}

	/** @param rightHanded decides on which side the offhand is */
	public record Hotbar(int selected, List<ItemStack> items, ItemStack offhand, boolean rightHanded) {
		private static final StreamCodec<RegistryFriendlyByteBuf, Hotbar> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Hotbar::selected,
			ItemStack.OPTIONAL_LIST_STREAM_CODEC, Hotbar::items,
			ItemStack.OPTIONAL_STREAM_CODEC, Hotbar::offhand,
			ByteBufCodecs.BOOL, Hotbar::rightHanded,
			Hotbar::new);

		private boolean sameAs(Hotbar other) {
			return this.selected == other.selected && this.rightHanded == other.rightHanded && ItemStack.matches(this.offhand, other.offhand)
				&& ItemStack.listMatches(this.items, other.items);
		}
	}
}
