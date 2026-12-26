package com.forsakenblank.omen.features.nickname;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.TextType;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/**
 * NUL-11: a name that players pick for themselves. How it is shown everywhere is decided in {@code IdentityService}, together with
 * the names that admins give. It only counts while they may use this, so taking the permission away brings the real name back.
 */
public final class Nickname extends Tool {
	private static final int MOST_WORDS = 500;
	private static final FeatureOption<String> NAME = new FeatureOption<>("nickname", "New name, or reset", OwnName.NICKNAME, true);

	private final Setting<Boolean> knownNames = this.setting(Setting.of("known_names", BooleanType.INSTANCE, false)
		.name("Names of other players")
		.describe("If someone can take the name of a player who has played here, or a nickname that someone has already."));
	private final Setting<List<String>> badWords = this.setting(Setting.of("bad_words", new ListType<>("word_list", new TextType(32), MOST_WORDS, word -> word.toLowerCase(Locale.ROOT)), List.<String>of())
		.name("Words that are not allowed")
		.describe("A nickname with one of these in it is refused, also when there is a _ in between. Big and small letters are the same."));

	public Nickname() {
		super(FeatureInfo.of("nickname", "Nickname", Items.NAME_TAG)
			.describe("Pick another name for yourself. It stays until you reset it.")
			.command("nick")
			.option(NAME));
	}

	/** The nickname of a player that counts right now, or an empty text. */
	public String of(OmenServer omen, ServerPlayer player) {
		String name = omen.players.get(player.getUUID()).nickname;
		return name.isEmpty() || omen.permissions.levels(player.getUUID(), this) == Levels.NONE ? "" : name;
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();
		String name = Objects.requireNonNull(activation.options().get(NAME));

		// Their own name is no nickname.
		if (name.isEmpty() || name.equals(player.getGameProfile().name())) {
			this.set(omen, player, "");
			player.sendSystemMessage(Text.tr("nickname.reset", "You have your own name again."));
			return;
		}

		this.requireAllowed(activation, name);
		this.set(omen, player, name);
		player.sendSystemMessage(Text.tr("nickname.set", "Others see you as %s now.", Text.value(name)));

		if (!omen.identity.ownShownName(player).equals(name)) {
			player.sendSystemMessage(Text.muted(Text.tr("nickname.given", "An admin gave you another name, and that one counts more. So nobody sees this one yet.")));
		}
	}

	private void requireAllowed(Activation activation, String name) throws RefusedException {
		String plain = name.toLowerCase(Locale.ROOT);
		String joined = plain.replace("_", "");

		for (String word : activation.setting(this.badWords)) {
			String bad = word.trim().toLowerCase(Locale.ROOT);

			if (!bad.isEmpty() && (plain.contains(bad) || joined.contains(bad))) {
				throw new RefusedException(Text.tr("nickname.bad", "This name is not allowed."));
			}
		}

		boolean known = !name.equalsIgnoreCase(activation.player().getGameProfile().name()) && activation.omen().players.isKnownName(name);

		if (!activation.setting(this.knownNames) && (known || this.isTaken(activation.omen(), activation.player(), name))) {
			// The same for everyone, so that it does not tell who has which name.
			throw new RefusedException(Text.tr("nickname.taken", "This name belongs to someone else here."));
		}
	}

	private boolean isTaken(OmenServer omen, ServerPlayer player, String name) {
		return !name.equalsIgnoreCase(player.getGameProfile().name()) && omen.players.hasPlayed(name)
			|| omen.players.loaded().stream().anyMatch(data -> !data.id.equals(player.getUUID()) && data.nickname.equalsIgnoreCase(name))
			|| omen.server.getPlayerList().getPlayers().stream().anyMatch(other -> other != player && omen.identity.ownShownName(other).equalsIgnoreCase(name));
	}

	/** Logged with the real name, because that is the name of the actor. */
	private void set(OmenServer omen, ServerPlayer player, String name) {
		PlayerData data = omen.players.get(player.getUUID());

		if (data.nickname.equals(name)) {
			return;
		}

		omen.audit.record(Actor.of(player), "nickname", player.getGameProfile().name(), data.nickname, name);
		data.nickname = name;
		omen.players.changed(data);
		omen.identity.changed();
		omen.board.changed();
	}

	/** Someone joins who really has a name that somebody took before, or somebody comes back whose nickname is taken now. */
	public void joined(OmenServer omen, ServerPlayer player) {
		PlayerData own = omen.players.get(player.getUUID());

		for (ServerPlayer other : omen.server.getPlayerList().getPlayers()) {
			if (other != player && omen.players.get(other.getUUID()).nickname.equalsIgnoreCase(player.getGameProfile().name())) {
				this.takeBack(omen, other);
			}
		}

		if (!own.nickname.isEmpty() && this.isTaken(omen, player, own.nickname)) {
			this.takeBack(omen, player);
		}
	}

	private void takeBack(OmenServer omen, ServerPlayer player) {
		if (!omen.settings.get(this.knownNames, player.getUUID())) {
			this.set(omen, player, "");
			player.sendSystemMessage(Text.tr("nickname.lost", "Your nickname belongs to someone else now, so you have your own name again."));
		}
	}
}
