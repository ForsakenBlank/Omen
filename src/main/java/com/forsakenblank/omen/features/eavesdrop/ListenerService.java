package com.forsakenblank.omen.features.eavesdrop;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.movement.MovementService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Every listener that is somewhere now. Sounds near one are played around its owner, as if they stood where the listener
 * is. What someone hidden does is never heard.
 */
public final class ListenerService {
	private static final int CHECK_EVERY = 20;
	/** The level events in this range are only sounds. Jukeboxes are left out, because their music goes on until it is stopped. */
	private static final int FIRST_SOUND = 1000;
	private static final int LAST_SOUND = 1099;

	private final OmenServer omen;
	/** The oldest first. */
	private final List<Listener> listeners = new ArrayList<>();
	private final RandomSource random = RandomSource.create();

	public ListenerService(OmenServer omen) {
		this.omen = omen;
	}

	/** @param endsAt 0 without an end */
	record Listener(Activation activation, int number, GlobalPos place, int range, long endsAt) {
		UUID owner() {
			return this.activation.player().getUUID();
		}

		Vec3 middle() {
			return Vec3.atCenterOf(this.place.pos());
		}

		boolean hears(ResourceKey<Level> world, Vec3 sound) {
			return this.place.dimension().equals(world) && this.middle().closerThan(sound, this.range);
		}
	}

	static void register() {
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, chat) -> said(sender, message, chat));
		ServerMessageEvents.COMMAND_MESSAGE.register((message, source, chat) -> {
			// Such as /me and /say.
			if (source.getEntity() instanceof ServerPlayer sender) {
				said(sender, message, chat);
			}
		});
	}

	private static void said(ServerPlayer sender, PlayerChatMessage message, ChatType.Bound chat) {
		OmenServer omen = OmenServer.get();

		if (omen != null && !omen.listeners.listeners.isEmpty()) {
			omen.listeners.heardChat(sender, chat.decorate(message.decoratedContent()));
		}
	}

	// Placing and removing

	@Nullable Listener find(ServerPlayer owner, BlockPos block) {
		GlobalPos place = GlobalPos.of(owner.level().dimension(), block);
		return this.of(owner.getUUID()).stream().filter(listener -> listener.place.equals(place)).findFirst().orElse(null);
	}

	private List<Listener> of(UUID owner) {
		return this.listeners.stream().filter(listener -> listener.owner().equals(owner)).toList();
	}

	int count(UUID owner) {
		return this.of(owner).size();
	}

	/** The listener of someone who has exactly one. */
	@Nullable Listener only(UUID owner) {
		List<Listener> own = this.of(owner);
		return own.size() == 1 ? own.getFirst() : null;
	}

	/** Gives its number. */
	int place(Activation activation, BlockPos block, int most) {
		ServerPlayer owner = activation.player();
		List<Listener> own = this.of(owner.getUUID());

		for (Listener old : own.subList(0, Math.max(0, own.size() + 1 - most))) {
			this.remove(old);
			owner.sendSystemMessage(Text.muted(Text.tr("eavesdrop.replaced", "Listener %s made room for the new one.", old.number)));
		}

		Set<Integer> taken = new HashSet<>();
		this.of(owner.getUUID()).forEach(listener -> taken.add(listener.number));
		int number = 1;

		while (taken.contains(number)) {
			number++;
		}

		long time = activation.setting(Features.EAVESDROP.lasts);
		this.listeners.add(new Listener(activation, number, GlobalPos.of(owner.level().dimension(), block.immutable()), Features.EAVESDROP.range(activation),
			time == 0 ? 0 : this.omen.scheduler.now() + MovementService.ticks(time)));
		return number;
	}

	void remove(Listener listener) {
		this.listeners.remove(listener);
	}

	/** Gives how many there were. */
	int clear(UUID owner) {
		List<Listener> own = this.of(owner);
		this.listeners.removeAll(own);
		return own.size();
	}

	public void tick() {
		if (this.listeners.isEmpty() || this.omen.scheduler.now() % CHECK_EVERY != 0) {
			return;
		}

		for (Listener listener : List.copyOf(this.listeners)) {
			if (listener.endsAt != 0 && this.omen.scheduler.now() >= listener.endsAt) {
				this.end(listener, Text.tr("eavesdrop.ran_out", "Listener %s ran out.", listener.number));
			} else if (!this.omen.features.isStillAllowed(listener.activation)) {
				this.end(listener, Text.tr("eavesdrop.lost", "Listener %s is gone.", listener.number));
			} else if (this.isBroken(listener)) {
				this.end(listener, Text.tr("eavesdrop.broken", "The block with listener %s is gone, and the listener with it.", listener.number));
			}
		}
	}

	private boolean isBroken(Listener listener) {
		ServerLevel level = this.omen.server.getLevel(listener.place.dimension());
		return level == null || level.isLoaded(listener.place.pos()) && level.getBlockState(listener.place.pos()).isAir();
	}

	private void end(Listener listener, Component message) {
		this.remove(listener);
		ServerPlayer owner = this.omen.server.getPlayerList().getPlayer(listener.owner());

		if (owner != null) {
			owner.sendSystemMessage(message);
		}
	}

	// Hearing

	/**
	 * Something is sent to everyone near a place.
	 *
	 * @param cause who does not get it, because their own game does it already
	 * @param reach how far it can be heard
	 */
	public void sent(@Nullable Entity cause, Vec3 place, double reach, ResourceKey<Level> world, Packet<?> packet) {
		if (this.listeners.isEmpty()) {
			return;
		}

		switch (packet) {
			case ClientboundSoundPacket sound -> this.heard(cause, place, reach, world, sound.getSound(), sound.getSource(), sound.getVolume(), sound.getPitch(), sound.getSeed());
			case ClientboundSoundEntityPacket sound -> this.heard(cause, place, reach, world, sound.getSound(), sound.getSource(), sound.getVolume(), sound.getPitch(), sound.getSeed());
			case ClientboundLevelEventPacket event when event.getType() == LevelEvent.PARTICLES_DESTROY_BLOCK -> {
				SoundType sound = Block.stateById(event.getData()).getSoundType();
				this.heard(cause, Vec3.atCenterOf(event.getPos()), reach, world, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound.getBreakSound()), SoundSource.BLOCKS,
					(sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F, this.random.nextLong());
			}
			case ClientboundLevelEventPacket event when event.getType() >= FIRST_SOUND && event.getType() <= LAST_SOUND
				&& event.getType() != LevelEvent.SOUND_PLAY_JUKEBOX_SONG && event.getType() != LevelEvent.SOUND_STOP_JUKEBOX_SONG -> {
				Vec3 middle = Vec3.atCenterOf(event.getPos());
				this.forListeners(cause, middle, reach, world, (owner, moved) ->
					owner.connection.send(new ClientboundLevelEventPacket(event.getType(), BlockPos.containing(moved), event.getData(), false)));
			}
			default -> {
			}
		}
	}

	/** Explosions have a packet of their own. */
	public void exploded(ServerLevel level, Vec3 place, Holder<SoundEvent> sound) {
		if (!this.listeners.isEmpty()) {
			float pitch = (1 + (this.random.nextFloat() - this.random.nextFloat()) * 0.2F) * 0.7F;
			this.heard(null, place, sound.value().getRange(4), level.dimension(), sound, SoundSource.BLOCKS, 4, pitch, this.random.nextLong());
		}
	}

	private void heard(@Nullable Entity cause, Vec3 place, double reach, ResourceKey<Level> world, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed) {
		this.forListeners(cause, place, reach, world, (owner, moved) ->
			owner.connection.send(new ClientboundSoundPacket(sound, source, moved.x, moved.y, moved.z, volume, pitch, seed)));
	}

	@FunctionalInterface
	private interface Play {
		/** @param place where it has to come from, for someone who hears it through a listener */
		void at(ServerPlayer owner, Vec3 place);
	}

	/** Everyone hears a sound once, also with several listeners near it, and not at all when they hear it themselves. */
	private void forListeners(@Nullable Entity cause, Vec3 sound, double reach, ResourceKey<Level> world, Play play) {
		Set<UUID> done = new HashSet<>();

		for (Listener listener : this.listeners) {
			if (!listener.hears(world, sound) || !listener.middle().closerThan(sound, reach) || !done.add(listener.owner())) {
				continue;
			}

			ServerPlayer owner = this.omen.server.getPlayerList().getPlayer(listener.owner());
			boolean hearsItself = owner != null && (owner == cause || owner.level().dimension().equals(world) && owner.position().closerThan(sound, reach));

			if (owner != null && !hearsItself && !Quiet.hidesFrom(owner, cause)) {
				play.at(owner, owner.getEyePosition().add(sound.subtract(listener.middle())));
			}
		}
	}

	/** Only from players that the owner may know about, because this tells where they are. */
	private void heardChat(ServerPlayer sender, Component text) {
		Set<UUID> done = new HashSet<>();

		for (Listener listener : this.listeners) {
			if (listener.owner().equals(sender.getUUID()) || !listener.hears(sender.level().dimension(), sender.position()) || !done.add(listener.owner())) {
				continue;
			}

			ServerPlayer owner = this.omen.server.getPlayerList().getPlayer(listener.owner());

			if (owner != null && this.omen.identity.mayKnow(owner, sender) && !this.omen.possess.conceals(owner, sender) && this.omen.dead.mayRead(owner, sender)
				&& listener.activation.setting(Features.EAVESDROP.hearsChat)) {
				owner.sendSystemMessage(Text.muted(Text.tr("eavesdrop.chat", "[Listener %s] %s", listener.number, text)));
			}
		}
	}
}
