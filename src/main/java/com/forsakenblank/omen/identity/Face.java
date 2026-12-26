package com.forsakenblank.omen.identity;

import java.util.Objects;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * How one player looks to another.
 *
 * @param hidden  the other player's game is not told that they exist
 * @param persona the name and skin that are shown, or null for the real ones
 * @param mob     what their body looks like, or null for a player
 * @param listing how they are in the player list
 * @param nameTag if their name is above their head
 * @param veiled  without armour, held items and particles
 * @param seen    the other player sees through a cloak
 * @param note    goes behind their name in the player list, for players who see through things
 */
public record Face(boolean hidden, @Nullable Persona persona, @Nullable MobShape mob, Listing listing, boolean nameTag, boolean veiled, boolean seen, @Nullable Component note) {
	/** Nothing is different. */
	public static final Face REAL = new Face(false, null, null, Listing.SHOWN, true, false, false, null);
	static final Face HIDDEN = new Face(true, null, null, Listing.OFF, false, true, false, null);

	enum Listing {
		SHOWN,
		/** Someone is in the list, but not who. */
		ANONYMOUS,
		OFF
	}

	/** If the list has Minecraft's own entry of this player. */
	boolean hasRealEntry() {
		return !this.hidden && this.persona == null && this.listing == Listing.SHOWN;
	}

	/** The name that someone has like this. */
	String nameOf(ServerPlayer target) {
		return this.persona == null ? target.getScoreboardName() : this.persona.name();
	}

	/** Games cannot show a player without an entry. Who is not in the list gets one that is not shown, but only while they are near. */
	boolean hasNearEntry() {
		return !this.hidden && this.mob == null && this.listing != Listing.SHOWN;
	}

	/** If the player list is the same, apart from the note. */
	boolean sameEntry(Face other) {
		return this.hidden == other.hidden && this.listing == other.listing && Objects.equals(this.persona, other.persona);
	}

	/** If their body and their entry in the player list are the same. The name tag goes with teams, and does not count here. */
	boolean sameLook(Face other) {
		return this.sameEntry(other) && this.mob == other.mob && this.veiled == other.veiled && this.seen == other.seen;
	}

	Face withoutNote() {
		return this.note == null ? this : new Face(this.hidden, this.persona, this.mob, this.listing, this.nameTag, this.veiled, this.seen, null);
	}
}
