package com.forsakenblank.omen.features.homes;

import com.forsakenblank.omen.core.Names;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Places that players save and go back to. The way there is in {@link HomeService}. */
public final class Homes extends Tool {
	private static final FeatureOption<HomeAction> ACTION = new FeatureOption<>("home_action", "Home, or what to do", HomeActionType.INSTANCE, false);

	private final Setting<Integer> most = this.setting(Setting.of("max_homes", new WholeType(0, 100), 3)
		.name("Max homes")
		.describe("How many homes someone can save. Homes they already have stay when this gets lower."));
	final Setting<Long> warmUp = this.setting(Setting.of("warm_up", new DurationType(0, TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(3))
		.name("Warm up")
		.describe("How long it takes before the teleport happens. 0 is right away."));
	final Setting<Boolean> stopsOnDamage = this.setting(Setting.of("cancel_on_damage", BooleanType.INSTANCE, true)
		.name("Damage cancels it")
		.describe("Getting hurt during the warm up cancels the teleport."));
	final Setting<Boolean> stopsOnMoving = this.setting(Setting.of("cancel_on_move", BooleanType.INSTANCE, true)
		.name("Moving cancels it")
		.describe("Moving away during the warm up cancels the teleport. Looking around is fine."));
	final Setting<Long> afterFight = this.setting(Setting.of("after_fight", new DurationType(0, TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(60))
		.name("Blocked after a fight")
		.describe("How long homes do not work after hitting another player or getting hit by one. 0 turns this off."));

	public Homes() {
		super(FeatureInfo.of("homes", "Homes", Items.RED_BED)
			.describe("Save places under a name, and teleport back to them.")
			.command("home")
			.option(ACTION));
	}

	public int most(OmenServer omen, UUID player) {
		return omen.settings.get(this.most, player);
	}

	@Override
	protected CompletableFuture<Suggestions> suggest(OmenServer omen, ServerPlayer player, SuggestionsBuilder builder) {
		return HomeActionType.suggest(builder, omen.players.get(player.getUUID()).homes.keySet());
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		Map<String, Home> homes = data(activation).homes;

		switch (activation.options().get(ACTION)) {
			case HomeAction.Go go -> activation.omen().homes.go(activation, find(homes, go.name()));
			case HomeAction.Save save -> this.save(activation, save.name());
			case HomeAction.Delete delete -> delete(activation, delete.name());
			case HomeAction.ShowAll all -> this.showAll(activation);
			case null -> {
				Home normal = homes.size() == 1 ? homes.values().iterator().next() : homes.get(HomeActionType.NORMAL);

				if (normal == null) {
					this.showAll(activation);
				} else {
					activation.omen().homes.go(activation, normal);
				}
			}
		}
	}

	private static PlayerData data(Activation activation) {
		return activation.omen().players.get(activation.player().getUUID());
	}

	private static void tell(Activation activation, Component message) {
		activation.player().sendSystemMessage(message);
	}

	private static Home find(Map<String, Home> homes, String name) throws RefusedException {
		Home home = homes.get(Names.id(name));

		if (home == null) {
			throw new RefusedException(Text.tr("home.unknown", "You have no home called %s.", name));
		}

		return home;
	}

	private void save(Activation activation, String name) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		String id = Names.id(name);

		if (HomeActionType.isTaken(name)) {
			throw new RefusedException(Text.tr("home.taken_name", "The name of a home cannot start with set, delete or list."));
		}

		PlayerData data = data(activation);
		int most = activation.setting(this.most);
		boolean isNew = !data.homes.containsKey(id);

		if (isNew && data.homes.size() >= most) {
			throw new RefusedException(Text.tr("home.too_many", "You can have %s homes, and you have %s. Delete one first, or save this place under the name of an old one.", most, data.homes.size()));
		}

		data.homes.put(id, Home.here(name, player));
		changed(activation, data);
		tell(activation, isNew
			? Text.tr("home.saved", "Saved this place as %s.", Text.value(name))
			: Text.tr("home.moved", "%s is now here.", Text.value(name)));
	}

	private static void delete(Activation activation, String name) throws RefusedException {
		PlayerData data = data(activation);
		Home home = find(data.homes, name);
		data.homes.remove(Names.id(name));
		changed(activation, data);
		tell(activation, Text.tr("home.deleted", "Deleted the home %s.", Text.value(home.name())));
	}

	private static void changed(Activation activation, PlayerData data) {
		activation.omen().players.changed(data);
		activation.omen().views.changed();
	}

	private void showAll(Activation activation) {
		Map<String, Home> homes = data(activation).homes;
		int most = activation.setting(this.most);

		if (homes.isEmpty()) {
			tell(activation, Text.tr("home.none", "You have no homes yet. Save the place where you are with %s.", Text.value("/home set <name>")));
			return;
		}

		tell(activation, Text.title(Text.tr("home.list", "Your homes, %s of %s", homes.size(), most)));

		for (Home home : homes.values()) {
			BlockPos place = BlockPos.containing(home.place());
			tell(activation, Component.literal("- ")
				.append(Text.clickable(Text.value(home.name()), "/omen use homes " + home.name(), Text.tr("click.type", "Click to type this command")))
				.append(Text.muted(Text.plain(" (" + place.getX() + " " + place.getY() + " " + place.getZ() + ", " + home.worldName() + ")"))));
		}
	}
}
