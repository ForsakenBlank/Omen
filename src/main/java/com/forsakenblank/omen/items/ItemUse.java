package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/** Someone uses an Omen item. */
public record ItemUse(OmenServer omen, ServerPlayer player, InteractionHand hand, ItemClick click, ItemTag tag, ItemEntry entry) {
	/** What a use costs. */
	public enum Outcome {
		/** One use. The last one breaks the item. */
		USED,
		/**
		 * One use, and something goes on that the same item can end. An item without uses left stays until that is over, see
		 * {@link OmenItems#ended}.
		 */
		STARTED,
		/** Nothing, such as turning something off. */
		FREE
	}
}
