package com.forsakenblank.omen.identity;

import net.minecraft.network.chat.Component;

/** What a player pretends to be. */
public sealed interface Disguise {
	/** What it is called, such as "Cow" or the name of a player. */
	Component name();

	record AsMob(MobShape shape) implements Disguise {
		@Override
		public Component name() {
			return this.shape.type().getDescription();
		}
	}

	record AsPlayer(Persona persona) implements Disguise {
		@Override
		public Component name() {
			return Component.literal(this.persona.name());
		}
	}
}
