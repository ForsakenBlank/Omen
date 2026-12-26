package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.team.EventTeam;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.possess.PossessService;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.mixin.identity.AbstractArrowInvoker;
import com.forsakenblank.omen.mixin.identity.ChunkMapAccessor;
import com.forsakenblank.omen.mixin.identity.EntityAccessor;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;

import org.jspecify.annotations.Nullable;

/**
 * Decides who every player appears to be, for everyone who looks at them. Cloak comes first, then Disguise, then the names
 * and skins given by admins.
 *
 * <p>What a player's game was told is remembered as a {@link Face}. Changes are collected and sent together at the end of
 * the tick, so switching from one look to another never shows the real player in between. Everything else that Minecraft
 * sends goes through {@link PacketFilter}, which makes it fit those faces.
 */
public final class IdentityService {
	/** From this cloak level on, nobody knows the player is there. */
	public static final int HIDDEN = 3;
	/** From this cloak level on, armour, held items and particles are gone. */
	public static final int VEILED = 2;
	private static final byte FULL_DEBUG_SCREEN = 23;
	private static final byte REDUCED_DEBUG_SCREEN = 22;
	private static final Face UNLISTED_BOT = new Face(false, null, null, Face.Listing.OFF, true, false, false, null);

	private final OmenServer omen;
	public final SkinService skins;
	final SpokenNames names = new SpokenNames(this);
	private final PacketFilter filter = new PacketFilter(this);
	final NameTeams teams;
	private final Map<UUID, State> states = new HashMap<>();
	/** What everyone's game was told, by viewer and by who it is about. Only what differs from {@link Face#REAL}. */
	private final Map<UUID, Map<UUID, Face>> faces = new HashMap<>();
	/** How players look to someone who cannot see through anything. */
	private volatile Map<UUID, Face> plain = Map.of();
	/** Made up IDs for players with another name or skin. */
	private final Map<UUID, UUID> aliases = new HashMap<>();
	private final Map<UUID, UUID> anonymous = new HashMap<>();
	private final Int2ObjectMap<UUID> entityIds = new Int2ObjectOpenHashMap<>();
	/** The entries of players who are near but not in the list, by viewer and entity ID. */
	private final Map<UUID, Int2ObjectMap<UUID>> near = new HashMap<>();
	/** Players whose debug screen has no coordinates because of us. */
	private final Set<UUID> withoutCoordinates = new HashSet<>();
	private boolean changed;
	private boolean nameTagsChanged;
	/** Something is being sent that must arrive as it is. */
	private boolean raw;

	public IdentityService(OmenServer omen) {
		this.omen = omen;
		this.skins = new SkinService(omen);
		this.teams = new NameTeams(omen, this);
	}

	/** What a player has on. */
	private static final class State {
		private static final State NOTHING = new State();
		private int cloak;
		private int silentStep;
		private @Nullable Disguise disguise;

		private boolean isEmpty() {
			return this.cloak == 0 && this.silentStep == 0 && this.disguise == null;
		}
	}

	/** The identities on the running server, or null when no world is open. */
	public static @Nullable IdentityService get() {
		OmenServer omen = OmenServer.get();
		return omen == null ? null : omen.identity;
	}

	/** The cloak level an entity has on. 0 for everything that is not a cloaked player. */
	public static int cloak(@Nullable Entity entity) {
		IdentityService identity = entity instanceof ServerPlayer ? get() : null;
		return identity == null ? 0 : identity.state(entity.getUUID()).cloak;
	}

	/** If anyone has something on. A quick way to skip work that is only needed then. */
	public static boolean anyoneCloaked() {
		IdentityService identity = get();
		return identity != null && !identity.states.isEmpty();
	}

	public static boolean isHidden(@Nullable Entity entity) {
		return cloak(entity) >= HIDDEN;
	}

	/** The level of Silent Step an entity has on, or 0. */
	public static int silentStep(@Nullable Entity entity) {
		IdentityService identity = entity instanceof ServerPlayer ? get() : null;
		return identity == null ? 0 : identity.state(entity.getUUID()).silentStep;
	}

	/** The disguise an entity has on, or null. */
	public static @Nullable Disguise disguise(@Nullable Entity entity) {
		IdentityService identity = entity instanceof ServerPlayer ? get() : null;
		return identity == null ? null : identity.state(entity.getUUID()).disguise;
	}

	// What players have on

	private State state(UUID player) {
		return this.states.getOrDefault(player, State.NOTHING);
	}

	private void change(UUID player, Consumer<State> change) {
		State state = this.states.computeIfAbsent(player, id -> new State());
		change.accept(state);

		if (state.isEmpty()) {
			this.states.remove(player);
		}

		this.changed();
	}

	/** @param level 0 for no cloak */
	public void setCloak(UUID player, int level) {
		this.change(player, state -> state.cloak = level);
	}

	/** @param level 0 for normal steps */
	public void setSilentStep(UUID player, int level) {
		this.change(player, state -> state.silentStep = level);
	}

	public void setDisguise(UUID player, @Nullable Disguise disguise) {
		this.change(player, state -> state.disguise = disguise);
	}

	/** Only name tags changed, and nothing else about how players look. */
	public void nameTagsChanged() {
		this.nameTagsChanged = true;
	}

	/** Something about how players look changed. Everyone sees it at the end of the tick. */
	public void changed() {
		this.changed = true;
	}

	// Who sees what

	/** The same message with random letters in place of every player name. */
	public Component scrambled(Component message) {
		return this.names.scrambled(message);
	}

	/** If this player sees everyone as they really are. They need the permission, and can switch it off for themselves. */
	public boolean seesThrough(ServerPlayer viewer) {
		return this.omen.permissions.allowed(Actor.of(viewer), AdminTool.SEE_HIDDEN.node()) && this.omen.players.get(viewer.getUUID()).seesHidden;
	}

	/** The console knows everything too. */
	public boolean seesThrough(Actor actor) {
		return actor.player() == null || this.seesThrough(actor.player());
	}

	/** How a player looks to another one, as their game knows it now. */
	public Face face(ServerPlayer viewer, ServerPlayer target) {
		return this.face(viewer, target.getUUID());
	}

	Face face(ServerPlayer viewer, UUID target) {
		Map<UUID, Face> known = this.faces.get(viewer.getUUID());
		return known == null ? Face.REAL : known.getOrDefault(target, Face.REAL);
	}

	/** How a player looks to someone who cannot see through anything. */
	Face plainFace(UUID target) {
		return this.plain.getOrDefault(target, Face.REAL);
	}

	/** If someone may know that this player is on the server. */
	public boolean mayKnow(@Nullable ServerPlayer viewer, ServerPlayer target) {
		return viewer == null || viewer == target || !this.face(viewer, target).hidden();
	}

	/** If someone can tell that this is a player. Not when they are hidden, or look like a mob. */
	public boolean looksLikePlayer(ServerPlayer viewer, ServerPlayer target) {
		Face face = this.face(viewer, target);
		return !face.hidden() && face.mob() == null;
	}

	/** Who someone looks like to another player. Changes when they become or stop being someone else, and tells nothing more. */
	public UUID look(ServerPlayer viewer, ServerPlayer target) {
		Persona persona = this.face(viewer, target).persona();
		return persona == null ? target.getUUID() : persona.id();
	}

	/** The name that a player knows someone by. */
	public String nameFor(ServerPlayer viewer, ServerPlayer target) {
		Persona persona = this.face(viewer, target).persona();
		return persona == null ? target.getGameProfile().name() : persona.name();
	}

	/** If someone is shown with this name right now, by a disguise, a nickname or an admin. */
	public boolean isShownName(String name) {
		return this.plain.values().stream().anyMatch(face -> face.persona() != null && face.persona().name().equalsIgnoreCase(name));
	}

	/** Someone who is online and has this name by a nickname or an admin, or null. Only for people who see through that anyway. */
	public @Nullable ServerPlayer byOwnShownName(String name) {
		return this.omen.server.getPlayerList().getPlayers().stream().filter(player -> this.ownShownName(player).equalsIgnoreCase(name)).findFirst().orElse(null);
	}

	/** If a player knows someone else by this made up name. */
	public boolean isMadeUp(ServerPlayer viewer, String name) {
		return this.omen.server.getPlayerList().getPlayers().stream().map(player -> this.face(viewer, player).persona())
			.anyMatch(persona -> persona != null && !persona.borrowed() && persona.name().equalsIgnoreCase(name));
	}

	/** What to call someone in front of a player, without telling who is behind a disguise as a mob. */
	public Component seenName(ServerPlayer viewer, LivingEntity entity) {
		MobShape mob = entity instanceof ServerPlayer player ? this.face(viewer, player).mob() : null;
		return mob == null ? entity.getDisplayName() : mob.displayName();
	}

	/** The name others know a player by, for people who see the real one. Null when it is the same, or belongs to a disguise. */
	@Nullable String otherName(UUID target) {
		ServerPlayer player = this.omen.server.getPlayerList().getPlayer(target);
		String shown = player == null || this.state(target).disguise != null ? null : this.ownShownName(player);
		return shown == null || shown.equals(player.getGameProfile().name()) ? null : shown;
	}

	/**
	 * The name that an admin gave this player or that they picked themselves, or their real one. A disguise as someone else does not count, because then
	 * both would have the same name in a list.
	 */
	public String ownShownName(ServerPlayer player) {
		Persona persona = this.givenPersona(player);
		return persona == null ? player.getGameProfile().name() : persona.name();
	}

	/** An ID for who a player looks like to everyone who cannot see through things. */
	public UUID plainLook(ServerPlayer player) {
		Persona persona = this.plainFace(player.getUUID()).persona();
		return persona == null ? player.getUUID() : persona.id();
	}

	/** If nobody can tell that this is a player, because they are hidden or look like a mob. */
	public boolean isUnseen(ServerPlayer player) {
		Face face = this.plainFace(player.getUUID());
		return face.hidden() || face.mob() != null;
	}

	/** Players who are here, as far as this person may know. */
	public List<ServerPlayer> known(Actor actor) {
		return this.omen.server.getPlayerList().getPlayers().stream().filter(player -> this.mayKnow(actor.player(), player)).toList();
	}

	/**
	 * Finds a player by the name that someone knows them by.
	 *
	 * @param real who really has that name
	 */
	public @Nullable ServerPlayer byShownName(@Nullable ServerPlayer viewer, String name, @Nullable ServerPlayer real) {
		if (viewer == null || real == viewer) {
			return real;
		}

		if (real != null) {
			Face face = this.face(viewer, real);

			if (!face.hidden() && face.persona() == null) {
				return real;
			}
		}

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			Persona persona = player == viewer ? null : this.face(viewer, player).persona();

			if (persona != null && persona.name().equalsIgnoreCase(name)) {
				return player;
			}
		}

		return null;
	}

	/** Players for the list that everyone can see before joining. */
	public List<ServerPlayer> publicPlayers() {
		return this.omen.server.getPlayerList().getPlayers().stream().filter(player -> this.plainFace(player.getUUID()).listing() != Face.Listing.OFF).toList();
	}

	/** Who a player is in that list, or null when it does not tell. */
	public @Nullable NameAndId publicName(ServerPlayer player) {
		Face face = this.plainFace(player.getUUID());

		if (face.hidden() || face.listing() != Face.Listing.SHOWN) {
			return null;
		}

		return face.persona() == null ? player.nameAndId() : new NameAndId(face.persona().id(), face.persona().name());
	}

	/** The names that programs and suggestions get. Can be asked for from any thread. */
	public String[] publicNames() {
		return this.publicPlayers().stream().map(this::publicName).filter(Objects::nonNull).map(NameAndId::name).toArray(String[]::new);
	}

	/** Who a player is in a list for someone, or null when they are not in it. */
	public @Nullable Component listName(@Nullable ServerPlayer viewer, ServerPlayer target, Component real) {
		Face face = viewer == null || viewer == target ? Face.REAL : this.face(viewer, target);

		if (face.hidden() || face.listing() == Face.Listing.OFF) {
			return null;
		}

		if (face.listing() == Face.Listing.ANONYMOUS) {
			return Text.tr("identity.anonymous", NameSettings.ANONYMOUS_NAME);
		}

		return face.persona() == null ? real : this.names.ofPersona(target.getUUID(), face.persona());
	}

	/** If the locator bar of a player leaves someone out. Its colours tell players apart, so nobody with another name is on it. */
	public boolean hidesLocation(ServerPlayer viewer, ServerPlayer target) {
		Face face = this.face(viewer, target);
		return face.hidden() || face.mob() != null || face.persona() != null || this.state(target.getUUID()).cloak > 0 && !this.seesThrough(viewer)
			|| this.omen.smoke.conceals(viewer, target) || this.omen.possess.conceals(viewer, target);
	}

	/**
	 * Someone clicked a player. When that looked like a mob, their game may have done something by itself, such as filling a
	 * bucket with milk. This puts their items right again.
	 */
	public void touched(ServerPlayer player, ServerPlayer target) {
		if (this.face(player, target).mob() != null) {
			this.omen.scheduler.after(1, player.inventoryMenu::sendAllDataToRemote);
		}
	}

	/** If a game may show this entity. Projectiles of hidden players are hidden while they fly, and everyone inside of smoke from further away. */
	public boolean mayTrack(ServerPlayer viewer, Entity entity) {
		if (this.omen.smoke.hidesBody(viewer, entity)) {
			return false;
		}

		// Spectators see each other, but whoever is inside of a mob plays like everyone else.
		if (entity instanceof ServerPlayer other && other != viewer && other.isSpectator() && PossessService.isInside(viewer)) {
			return false;
		}

		if (this.faces.isEmpty()) {
			return true;
		}

		if (entity instanceof ServerPlayer target) {
			return !this.face(viewer, target).hidden();
		}

		ServerPlayer shooter = flyingFrom(entity);
		return shooter == null || !this.face(viewer, shooter).hidden();
	}

	/** Who shot something that is still flying. */
	private static @Nullable ServerPlayer flyingFrom(Entity entity) {
		if (!(entity instanceof Projectile projectile) || entity instanceof AbstractArrow arrow && ((AbstractArrowInvoker) arrow).omen$isInGround()) {
			return null;
		}

		return projectile.getOwner() instanceof ServerPlayer shooter ? shooter : null;
	}

	/** If a chat message cannot be sent with its signature, because that would tell who really wrote it. */
	public boolean mustHideSender(ServerPlayer viewer, UUID sender) {
		return !viewer.getUUID().equals(sender) && !this.face(viewer, sender).hasRealEntry();
	}

	// Working out faces

	private Map<UUID, Face> plainFaces(List<ServerPlayer> players) {
		Map<UUID, Face> result = new HashMap<>();
		// Names of real players that everyone can see. Someone who pretends to be one of them would be in the list twice.
		Set<String> taken = new HashSet<>();

		for (ServerPlayer player : players) {
			State state = this.state(player.getUUID());

			if (state.cloak < HIDDEN && !(state.disguise instanceof Disguise.AsPlayer) && this.givenPersona(player) == null) {
				taken.add(player.getGameProfile().name().toLowerCase(Locale.ROOT));
			}
		}

		for (ServerPlayer bot : this.omen.bots.bodies()) {
			result.put(bot.getUUID(), this.botFace(bot));
		}

		for (ServerPlayer player : players) {
			Face face = this.plainFace(player, taken);

			if (!face.equals(Face.REAL)) {
				result.put(player.getUUID(), face);
			}
		}

		return result;
	}

	/** Bots look the same to everyone. Most of them are never in the list. */
	private Face botFace(ServerPlayer bot) {
		return this.omen.bots.isListed(bot) ? Face.REAL : UNLISTED_BOT;
	}

	/** The name and skin that others know a player by. Tells nothing about a cloak or about being disguised as a mob. */
	public GameProfile shownProfile(ServerPlayer player) {
		Persona persona = this.state(player.getUUID()).disguise instanceof Disguise.AsPlayer as ? as.persona() : this.givenPersona(player);
		return persona == null ? player.getGameProfile() : persona.profile();
	}

	/** If a name is above the head of this player, for everyone who can see them. */
	public boolean showsNameTag(ServerPlayer player) {
		return !this.omen.settings.get(NameSettings.HIDE_NAME_TAGS, player.getUUID());
	}

	private Face plainFace(ServerPlayer player, Set<String> taken) {
		UUID id = player.getUUID();
		State state = this.state(id);

		if (state.cloak >= HIDDEN) {
			return Face.HIDDEN;
		}

		Persona persona = state.disguise instanceof Disguise.AsPlayer as ? as.persona() : this.givenPersona(player);
		MobShape mob = state.disguise instanceof Disguise.AsMob as ? as.shape() : null;
		Face.Listing listing = this.omen.settings.get(NameSettings.OFF_LIST, id) ? Face.Listing.OFF
			: this.omen.settings.get(NameSettings.ANONYMOUS_LIST, id) ? Face.Listing.ANONYMOUS
			: Face.Listing.SHOWN;

		if (listing == Face.Listing.SHOWN && persona != null && persona.borrowed() && !taken.add(persona.name().toLowerCase(Locale.ROOT))) {
			listing = Face.Listing.OFF;
		}

		return new Face(false, persona, mob, listing, !this.omen.settings.get(NameSettings.HIDE_NAME_TAGS, id), state.cloak >= VEILED, false, null);
	}

	/** The name and skin an admin gave someone, or that they picked themselves. What an admin says counts more. Null when they have their own. */
	private @Nullable Persona givenPersona(ServerPlayer player) {
		UUID id = player.getUUID();
		String real = player.getGameProfile().name();
		String name = this.omen.settings.get(NameSettings.SHOWN_NAME, id);
		String skin = this.omen.settings.get(NameSettings.SHOWN_SKIN, id);
		boolean picked = skin.isEmpty();

		if (name.isEmpty()) {
			name = Features.NICKNAME.of(this.omen, player);
		}

		if (picked) {
			skin = Features.SKIN.of(this.omen, player);
		}

		if ((name.isEmpty() || name.equals(real)) && skin.isEmpty()) {
			return null;
		}

		Property textures;

		if (skin.isEmpty()) {
			textures = SkinService.textures(player.getGameProfile());
		} else {
			SkinService.Skin found = this.skins.find(skin);
			// While it is looked up, players who picked it themselves keep their own.
			textures = found != null ? found.textures() : picked ? SkinService.textures(player.getGameProfile()) : null;
		}

		return new Persona(this.aliases.computeIfAbsent(id, key -> UUID.randomUUID()), name.isEmpty() ? real : name, textures, false);
	}

	/** The real face, with a note about what everyone else sees. */
	private Face revealedFace(ServerPlayer player) {
		Component text = this.describe(player);

		if (text == null) {
			return Face.REAL;
		}

		MutableComponent note = Component.literal(" (").append(text).append(")").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
		return new Face(false, null, null, Face.Listing.SHOWN, true, false, this.state(player.getUUID()).cloak > 0, note);
	}

	/** How a player looks right now to someone who cannot see through anything, for the life log. */
	public LifeEntry.Person person(ServerPlayer player) {
		Face face = this.plainFace(player.getUUID());
		String real = player.getGameProfile().name();
		Component mob = this.omen.possess.mobOf(player);
		String shown = mob != null ? mob.getString()
			: face.hidden() ? Text.tr("identity.someone", "Someone").getString()
			: face.mob() != null ? face.mob().displayName().getString()
			: face.persona() != null ? face.persona().name()
			: real;
		Component look = this.describe(player);
		return new LifeEntry.Person(player.getUUID().toString(), real, shown, look == null ? "" : look.getString());
	}

	/** The colour that the name of someone has by their lives or team, as they are shown. Null when it has none. */
	@Nullable ChatFormatting colour(UUID target, @Nullable Persona persona) {
		ChatFormatting life = persona != null && persona.borrowed() ? this.omen.lives.colourByName(persona.name()) : this.omen.lives.colour(target);
		return this.omen.teams.colour(this.team(target, persona), life);
	}

	/** The team that someone is in, as they are shown. */
	@Nullable EventTeam team(UUID target, @Nullable Persona persona) {
		return this.omen.teams.shown(target, persona != null && persona.borrowed() ? persona.name() : null);
	}

	/** What goes before a name for the team of someone, as they are shown. Null for nothing. */
	@Nullable Component teamTag(UUID target, @Nullable Persona persona) {
		return this.omen.teams.tag(this.team(target, persona));
	}

	/** If names in messages and above heads look different from how Minecraft shows them. */
	boolean changesNames() {
		return this.omen.lives.coloursOn() || this.omen.teams.changeNames();
	}

	/** The note behind a name in the list keeps its own copy of the colour, so it is sent again when lives change. */
	void refreshNotes(List<ServerPlayer> players) {
		for (ServerPlayer viewer : players) {
			Map<UUID, Face> known = this.faces.get(viewer.getUUID());

			if (known == null) {
				continue;
			}

			known.forEach((id, face) -> {
				ServerPlayer target = face.note() != null && face.hasRealEntry() ? this.online(id) : null;

				if (target != null) {
					this.send(viewer, TabEntries.note(target, face.note(), this.colour(id, null), this.teamTag(id, null)));
				}
			});
		}
	}

	/** What is different about a player, in words. Null when nothing is. */
	public @Nullable Component describe(ServerPlayer player) {
		State state = this.state(player.getUUID());
		Persona persona = this.givenPersona(player);
		List<Component> parts = new ArrayList<>();

		if (state.cloak > 0) {
			parts.add(Text.tr("identity.cloaked", "Cloak %s", state.cloak));
		}

		if (state.disguise != null) {
			parts.add(Text.tr("identity.disguised", "disguised as %s", state.disguise.name()));
		} else if (persona != null) {
			parts.add(persona.name().equals(player.getGameProfile().name()) ? Text.tr("identity.other_skin", "with another skin") : Text.tr("identity.persona", "shown as %s", persona.name()));
		}

		Component mob = this.omen.possess.mobOf(player);

		if (mob != null) {
			parts.add(Text.tr("identity.inside", "inside of a mob: %s", mob));
		}

		if (parts.isEmpty()) {
			return null;
		}

		MutableComponent text = Component.empty();

		for (int i = 0; i < parts.size(); i++) {
			text.append(i == 0 ? "" : ", ").append(parts.get(i));
		}

		return text;
	}

	private Face wantedFace(ServerPlayer viewer, boolean seesThrough, ServerPlayer target) {
		if (viewer == target) {
			return Face.REAL;
		}

		return seesThrough ? this.revealedFace(target) : this.plainFace(target.getUUID());
	}

	private void setFace(ServerPlayer viewer, UUID target, Face face) {
		if (!face.equals(Face.REAL)) {
			this.faces.computeIfAbsent(viewer.getUUID(), id -> new HashMap<>()).put(target, face);
			return;
		}

		Map<UUID, Face> known = this.faces.get(viewer.getUUID());

		if (known != null && known.remove(target) != null && known.isEmpty()) {
			this.faces.remove(viewer.getUUID());
		}
	}

	// Sending changes

	/** Before anyone is told about a player who joins. What they should not find out must never be sent. */
	public void joining(ServerPlayer player) {
		// A new connection knows nothing yet, whatever is still remembered about the last one.
		this.faces.remove(player.getUUID());
		this.near.remove(player.getUUID());
		this.withoutCoordinates.remove(player.getUUID());
		this.teams.forget(player.getUUID());

		List<ServerPlayer> others = this.omen.server.getPlayerList().getPlayers();
		List<ServerPlayer> all = new ArrayList<>(others);
		all.add(player);
		this.plain = this.plainFaces(all);
		this.entityIds.put(player.getId(), player.getUUID());
		boolean seesThrough = this.seesThrough(player);

		for (ServerPlayer other : others) {
			// Notes are sent at the end of the tick, after the entries they belong to.
			this.setFace(other, player.getUUID(), this.wantedFace(other, this.seesThrough(other), player).withoutNote());
			this.setFace(player, other.getUUID(), this.wantedFace(player, seesThrough, other).withoutNote());
		}

		// Bots that are in the list are put there at the end of the tick.
		this.omen.bots.bodies().forEach(bot -> this.setFace(player, bot.getUUID(), UNLISTED_BOT));

		this.changed();
	}

	/** Before a bot enters the world. Bots do not look at anything themselves, so only the others have to know. */
	public void botJoins(ServerPlayer bot) {
		UUID id = bot.getUUID();
		Face face = this.botFace(bot);
		Map<UUID, Face> all = new HashMap<>(this.plain);
		all.put(id, face);
		this.plain = all;
		this.entityIds.put(bot.getId(), id);

		for (ServerPlayer viewer : this.omen.server.getPlayerList().getPlayers()) {
			this.setFace(viewer, id, face);
			TabEntries.listed(bot, face, id).forEach(packet -> this.send(viewer, packet));
		}
	}

	/** Before a bot leaves the world. Takes it out of the list of everyone who has it there. */
	public void botLeaves(ServerPlayer bot) {
		for (ServerPlayer viewer : this.omen.server.getPlayerList().getPlayers()) {
			List<UUID> listed = TabEntries.listedIds(bot.getUUID(), this.face(viewer, bot), bot.getUUID());

			if (!listed.isEmpty()) {
				this.send(viewer, new ClientboundPlayerInfoRemovePacket(listed));
			}
		}
	}

	/** Tells everyone's game what changed. Called at the end of every tick. */
	public void flush() {
		if (!this.changed) {
			if (this.nameTagsChanged) {
				this.nameTagsChanged = false;
				this.teams.update(List.copyOf(this.omen.server.getPlayerList().getPlayers()));
			}

			return;
		}

		this.changed = false;
		this.nameTagsChanged = false;
		List<ServerPlayer> players = List.copyOf(this.omen.server.getPlayerList().getPlayers());
		this.plain = this.plainFaces(players);
		this.forgetMissing(players);
		Set<ServerPlayer> appeared = new HashSet<>();

		for (ServerPlayer player : players) {
			this.entityIds.put(player.getId(), player.getUUID());
		}

		for (ServerPlayer viewer : players) {
			boolean seesThrough = this.seesThrough(viewer);

			for (ServerPlayer target : players) {
				if (this.show(viewer, target, this.wantedFace(viewer, seesThrough, target))) {
					appeared.add(target);
				}
			}

			for (ServerPlayer bot : this.omen.bots.bodies()) {
				this.show(viewer, bot, this.botFace(bot));
			}
		}

		// Things that depend on someone being hidden.
		for (ServerPlayer target : appeared) {
			target.level().getEntities(EntityTypeTest.forClass(Projectile.class), projectile -> projectile.getOwner() == target).forEach(this::refreshTracking);
		}

		for (ServerPlayer target : players) {
			target.level().getWaypointManager().remakeConnections(target);
			this.updateDebugScreen(target);
		}

		this.omen.server.getAllLevels().forEach(ServerLevel::updateSleepingPlayerList);
		this.omen.server.invalidateStatus();
		this.teams.update(players);
		this.refreshNotes(players);
		this.omen.views.changed();
	}

	/** Makes a player look different in one game. Tells if they disappeared or came back. */
	private boolean show(ServerPlayer viewer, ServerPlayer target, Face next) {
		Face now = this.face(viewer, target);

		if (now.equals(next)) {
			return false;
		}

		UUID id = target.getUUID();
		boolean newLook = !now.sameLook(next);
		boolean newEntry = !now.sameEntry(next);
		// The chunks a player sees say nothing about which world they are in, so that has to be checked here.
		TrackedEntry body = newLook && viewer.level() == target.level() && !viewer.isRemoved() ? tracked(target) : null;

		if (body != null) {
			body.omen$remove(viewer);
		}

		if (newEntry) {
			List<UUID> old = TabEntries.listedIds(id, now, this.anonymousId(id));

			if (!old.isEmpty()) {
				this.send(viewer, new ClientboundPlayerInfoRemovePacket(old));
			}
		}

		this.setFace(viewer, id, next);

		if (newEntry && !now.hidden() && !next.hidden()) {
			this.moveScores(viewer, target, now.nameOf(target), next.nameOf(target));
		}

		if (newEntry) {
			TabEntries.listed(target, next, this.anonymousId(id)).forEach(packet -> this.send(viewer, packet));
		}

		if (next.hasRealEntry() && (newEntry ? next.note() != null : !Objects.equals(now.note(), next.note()))) {
			this.send(viewer, TabEntries.note(target, next.note(), this.colour(id, null), this.teamTag(id, null)));
		}

		if (body != null) {
			body.omen$update(viewer);
		}

		if (now.hidden() == next.hidden()) {
			return false;
		}

		if (next.hidden()) {
			// Otherwise their view would keep following someone who is not there.
			if (viewer.getCamera() == target) {
				viewer.setCamera(viewer);
			}
		} else {
			this.sendMissed(viewer, target);
		}

		return true;
	}

	/** Sends what was kept from a player while someone was hidden. */
	private void sendMissed(ServerPlayer viewer, ServerPlayer target) {
		for (Leashable leashed : Leashable.leashableLeashedTo(target)) {
			this.send(viewer, new ClientboundSetEntityLinkPacket((Entity) leashed, target));
		}

		this.sendScores(viewer, target, this.face(viewer, target).nameOf(target));
	}

	/** Minecraft writes scores next to the real name, also on screens that everyone sees. So they go with the name that is shown. */
	private void moveScores(ServerPlayer viewer, ServerPlayer target, String before, String after) {
		if (before.equals(after)) {
			return;
		}

		for (Objective objective : this.shownObjectives()) {
			if (this.omen.server.getScoreboard().listPlayerScores(objective).stream().anyMatch(score -> score.owner().equals(target.getScoreboardName()))) {
				this.send(viewer, new ClientboundResetScorePacket(before, objective.getName()));
			}
		}

		this.sendScores(viewer, target, after);
	}

	private Set<Objective> shownObjectives() {
		Set<Objective> shown = new HashSet<>();

		for (DisplaySlot slot : DisplaySlot.values()) {
			Objective objective = this.omen.server.getScoreboard().getDisplayObjective(slot);

			if (objective != null) {
				shown.add(objective);
			}
		}

		return shown;
	}

	private void sendScores(ServerPlayer viewer, ServerPlayer target, String name) {
		ServerScoreboard scoreboard = this.omen.server.getScoreboard();

		for (Objective objective : this.shownObjectives()) {
			for (PlayerScoreEntry score : scoreboard.listPlayerScores(objective)) {
				if (score.owner().equals(target.getScoreboardName())) {
					this.send(viewer, new ClientboundSetScorePacket(name, objective.getName(), score.value(),
						Optional.ofNullable(score.display()), Optional.ofNullable(score.numberFormatOverride())));
				}
			}
		}
	}

	/** Players who left. Their entries went away with Minecraft's own message about it. */
	private void forgetMissing(List<ServerPlayer> players) {
		Set<UUID> online = new HashSet<>();
		players.forEach(player -> online.add(player.getUUID()));
		this.omen.bots.bodies().forEach(bot -> online.add(bot.getUUID()));
		this.faces.keySet().retainAll(online);
		this.faces.values().forEach(known -> known.keySet().retainAll(online));
		this.faces.values().removeIf(Map::isEmpty);
		this.near.keySet().retainAll(online);
		this.withoutCoordinates.retainAll(online);
		this.anonymous.keySet().retainAll(online);
		this.entityIds.values().removeIf(id -> !online.contains(id));
		this.states.keySet().retainAll(online);
	}

	private void updateDebugScreen(ServerPlayer player) {
		boolean hide = this.hidesCoordinates(player);

		if (hide ? this.withoutCoordinates.add(player.getUUID()) : this.withoutCoordinates.remove(player.getUUID())) {
			boolean reduced = hide || player.level().getGameRules().get(GameRules.REDUCED_DEBUG_INFO);
			this.send(player, new ClientboundEntityEventPacket(player, reduced ? REDUCED_DEBUG_SCREEN : FULL_DEBUG_SCREEN));
		}
	}

	boolean hidesCoordinates(ServerPlayer player) {
		return this.omen.settings.get(NameSettings.HIDE_COORDINATES, player.getUUID());
	}

	/** Looks again at who may see an entity, such as an arrow that stopped flying. */
	public void refreshTracking(Entity entity) {
		TrackedEntry tracked = tracked(entity);

		if (tracked != null) {
			((ServerLevel) entity.level()).players().forEach(tracked::omen$update);
		}
	}

	/** Looks again if one player may see an entity. */
	public void refreshTracking(ServerPlayer viewer, Entity entity) {
		// The chunks a player sees say nothing about which world they are in, so that has to be checked here.
		TrackedEntry tracked = viewer.level() == entity.level() && !viewer.isRemoved() ? tracked(entity) : null;

		if (tracked != null) {
			tracked.omen$update(viewer);
		}
	}

	/** If a player's game has this entity right now. */
	public boolean isShown(ServerPlayer viewer, Entity entity) {
		TrackedEntry tracked = tracked(entity);
		return tracked != null && tracked.omen$isShownTo(viewer);
	}

	private static @Nullable TrackedEntry tracked(Entity entity) {
		return entity.level() instanceof ServerLevel level
			? (TrackedEntry) ((ChunkMapAccessor) level.getChunkSource().chunkMap).omen$getEntityMap().get(entity.getId())
			: null;
	}

	/** Sends what an entity looks like again, because the filter changes something about it now that it did not before. */
	public static void resendFlags(Entity entity) {
		entity.getEntityData().set(EntityAccessor.omen$sharedFlags(), entity.getEntityData().get(EntityAccessor.omen$sharedFlags()), true);
	}

	// The filter

	/** Sends a packet exactly as it is. */
	void send(ServerPlayer viewer, Packet<?> packet) {
		boolean before = this.raw;
		this.raw = true;

		try {
			viewer.connection.send(packet);
		} finally {
			this.raw = before;
		}
	}

	/** What a player gets instead of a packet. Null when nothing has to change. */
	public @Nullable List<Packet<?>> filter(ServerPlayer viewer, Packet<?> packet) {
		return this.raw || !this.omen.server.isSameThread() ? null : this.filter.change(viewer, packet);
	}

	/** Sends the packets that came out of the filter. */
	public void sendFiltered(ServerPlayer viewer, Collection<Packet<?>> packets) {
		packets.forEach(packet -> this.send(viewer, packet));
	}

	/** If nothing at all is different for this player. Most packets stop here. */
	boolean isPlain(ServerPlayer viewer) {
		return this.states.isEmpty() && !this.faces.containsKey(viewer.getUUID()) && this.plain.isEmpty() && !this.omen.smoke.isAny() && !this.omen.possess.isAny();
	}

	/** The player an entity ID belongs to, or null when it is something else or the viewer themselves. */
	@Nullable UUID player(ServerPlayer viewer, int entityId) {
		UUID id = this.entityIds.get(entityId);
		return id == null || id.equals(viewer.getUUID()) ? null : id;
	}

	/** Bots count too, because their bodies are shown in the same way. */
	@Nullable ServerPlayer online(UUID player) {
		ServerPlayer online = this.omen.server.getPlayerList().getPlayer(player);
		return online == null ? this.omen.bots.body(player) : online;
	}

	@Nullable ServerPlayer online(String name) {
		return this.omen.server.getPlayerList().getPlayerByName(name);
	}

	OmenServer omen() {
		return this.omen;
	}

	UUID anonymousId(UUID player) {
		return this.anonymous.computeIfAbsent(player, id -> TabEntries.anonymousId());
	}

	Int2ObjectMap<UUID> near(ServerPlayer viewer) {
		return this.near.computeIfAbsent(viewer.getUUID(), id -> new Int2ObjectOpenHashMap<>());
	}

	/** Remembers that a game starts without coordinates, so that it is only told about changes. */
	void startWithoutCoordinates(ServerPlayer viewer) {
		this.withoutCoordinates.add(viewer.getUUID());
	}

	/** Switches seeing through things on or off for someone who has the permission. */
	public void setSeesHidden(ServerPlayer player, boolean sees) {
		PlayerData data = this.omen.players.get(player.getUUID());

		if (data.seesHidden != sees) {
			data.seesHidden = sees;
			this.omen.players.changed(data);
			this.omen.sync.accessChanged(player);
			this.changed();
		}
	}
}
