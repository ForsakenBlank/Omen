package com.forsakenblank.omen.identity;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.scores.PlayerTeam;

import org.jspecify.annotations.Nullable;

/**
 * Changes names in chat and other messages into what the reader knows a player as. A name in a message can be found by the
 * tooltip with the player's ID that Minecraft puts on it.
 */
final class SpokenNames {
	private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz_";
	private static final int RANDOM_LENGTH = 20;
	private static final String DEATH = "death.";
	private static final String ADVANCEMENT = "chat.type.advancement.";
	private static final Set<String> JOIN_AND_LEAVE = Set.of("multiplayer.player.joined", "multiplayer.player.joined.renamed", "multiplayer.player.left");

	private final IdentityService identity;
	private final RandomSource random = RandomSource.create();
	/** The last hidden name, so that one message has the same random name for everyone who gets it. */
	private @Nullable Component lastHidden;
	private Component lastRandom = Component.empty();

	SpokenNames(IdentityService identity) {
		this.identity = identity;
	}

	/** If this message only says that someone is here, and the reader may not know that. */
	boolean givesAway(ServerPlayer reader, Component message) {
		if (!(message.getContents() instanceof TranslatableContents text) || text.getArgs().length == 0
			|| !JOIN_AND_LEAVE.contains(text.getKey()) && !text.getKey().startsWith(ADVANCEMENT)) {
			return false;
		}

		UUID player = text.getArgs()[0] instanceof Component name ? playerIn(name) : null;
		return player != null && !player.equals(reader.getUUID()) && this.identity.face(reader, player).hidden();
	}

	/** Changes the names in a message. Gives the same message when there is nothing to change. */
	Component inMessage(ServerPlayer reader, Component message) {
		return this.change(reader, message, false, false);
	}

	/** Changes the name of who wrote something. Writers see their own name the way everyone else does, so that they know. */
	Component ofWriter(ServerPlayer reader, Component name) {
		return this.change(reader, name, true, false);
	}

	/**
	 * @param own    if the reader's own name changes too
	 * @param killer if it is about who killed someone
	 */
	private Component change(ServerPlayer reader, Component text, boolean own, boolean killer) {
		UUID player = playerIn(text);

		if (player != null) {
			return this.name(reader, text, player, own, killer);
		}

		ComponentContents contents = text.getContents();
		ComponentContents newContents = contents instanceof TranslatableContents translated ? this.changeParts(reader, translated, own) : contents;
		Style style = text.getStyle();
		Style newStyle = style;

		if (style.getHoverEvent() instanceof HoverEvent.ShowText hover) {
			Component value = this.change(reader, hover.value(), own, killer);
			newStyle = value == hover.value() ? style : style.withHoverEvent(new HoverEvent.ShowText(value));
		}

		List<Component> siblings = new ArrayList<>();
		boolean sameSiblings = true;

		for (Component sibling : text.getSiblings()) {
			Component changed = this.change(reader, sibling, own, killer);
			sameSiblings &= changed == sibling;
			siblings.add(changed);
		}

		if (newContents == contents && newStyle == style && sameSiblings) {
			return text;
		}

		MutableComponent result = MutableComponent.create(newContents).setStyle(newStyle);
		siblings.forEach(result::append);
		return result;
	}

	private TranslatableContents changeParts(ServerPlayer reader, TranslatableContents text, boolean own) {
		Object[] parts = text.getArgs();
		Object[] changed = new Object[parts.length];
		boolean same = true;
		// The first name in a death message is who died, and everyone after that had something to do with it.
		boolean death = text.getKey().startsWith(DEATH);

		for (int i = 0; i < parts.length; i++) {
			changed[i] = parts[i] instanceof Component part ? this.change(reader, part, own || death, death && i > 0) : parts[i];
			same &= changed[i] == parts[i];
		}

		return same ? text : new TranslatableContents(text.getKey(), text.getFallback(), changed);
	}

	private Component name(ServerPlayer reader, Component text, UUID player, boolean own, boolean killer) {
		boolean self = player.equals(reader.getUUID());

		if (self && !own) {
			return this.tagged(coloured(text, this.identity.colour(player, null)), player, null);
		}

		Face face = self ? this.identity.plainFace(player) : this.identity.face(reader, player);

		if (face.hidden()) {
			return this.randomName(text);
		}

		if (face.mob() != null && killer) {
			return face.mob().displayName();
		}

		Persona persona = face.persona();
		// Only people who see through everything have a note about someone. They get both names, because others only talk about the made up one.
		String other = face.note() == null ? null : this.identity.otherName(player);

		if (other != null) {
			Component both = Component.empty().append(coloured(text, this.identity.colour(player, null))).append(Component.literal(" (" + other + ")").withStyle(ChatFormatting.GRAY));
			return this.tagged(both, player, null);
		}

		return this.tagged(coloured(persona == null ? text : this.ofPersona(player, persona), this.identity.colour(player, persona)), player, persona);
	}

	/** With their team in front of it. Every message only comes through here once, so there is never more than one. */
	private Component tagged(Component name, UUID player, @Nullable Persona persona) {
		Component tag = this.identity.teamTag(player, persona);
		return tag == null ? name : Component.empty().append(tag).append(name);
	}

	/** The name in the colour of the lives. Gives the same component when it has that colour already, or none is wanted. */
	private static Component coloured(Component name, @Nullable ChatFormatting colour) {
		if (colour == null) {
			return name;
		}

		Style wanted = name.getStyle().withColor(colour);
		return wanted.equals(name.getStyle()) ? name : name.copy().setStyle(wanted);
	}

	/** Every player name replaced by random letters, for messages that are disguised. */
	Component scrambled(Component message) {
		UUID player = playerIn(message);

		if (player != null) {
			return Component.literal(this.randomLetters());
		}

		ComponentContents contents = message.getContents();

		if (contents instanceof TranslatableContents translated) {
			Object[] parts = translated.getArgs();
			Object[] changed = new Object[parts.length];

			for (int i = 0; i < parts.length; i++) {
				changed[i] = parts[i] instanceof Component part ? this.scrambled(part) : parts[i];
			}

			contents = new TranslatableContents(translated.getKey(), translated.getFallback(), changed);
		}

		MutableComponent result = MutableComponent.create(contents).setStyle(message.getStyle());
		message.getSiblings().forEach(sibling -> result.append(this.scrambled(sibling)));
		return result;
	}

	/** The name someone is shown with, the way Minecraft shows the names of players. */
	Component ofPersona(UUID player, Persona persona) {
		ServerPlayer online = this.identity.online(player);
		PlayerTeam team = persona.borrowed() ? this.identity.omen().server.getScoreboard().getPlayersTeam(persona.name())
			: online == null ? null : online.getTeam();
		Component name = Component.literal(persona.name());
		return PlayerTeam.formatNameForTeam(team, name).withStyle(style -> style
			.withClickEvent(new ClickEvent.SuggestCommand("/tell " + persona.name() + " "))
			.withHoverEvent(new HoverEvent.ShowEntity(new HoverEvent.EntityTooltipInfo(EntityType.PLAYER, persona.id(), name)))
			.withInsertion(persona.name()));
	}

	private Component randomName(Component hidden) {
		if (hidden != this.lastHidden) {
			this.lastHidden = hidden;
			this.lastRandom = Component.literal(this.randomLetters());
		}

		return this.lastRandom;
	}

	private String randomLetters() {
		StringBuilder name = new StringBuilder();

		for (int i = 0; i < RANDOM_LENGTH; i++) {
			name.append(LETTERS.charAt(this.random.nextInt(LETTERS.length())));
		}

		return name.toString();
	}

	private static @Nullable UUID playerIn(Component name) {
		return name.getStyle().getHoverEvent() instanceof HoverEvent.ShowEntity hover && hover.entity().type == EntityType.PLAYER ? hover.entity().uuid : null;
	}
}
