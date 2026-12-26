package com.forsakenblank.omen.features;

import com.forsakenblank.omen.event.PollsTool;
import com.forsakenblank.omen.event.team.TeamChatTool;
import com.forsakenblank.omen.event.team.TeamChestTool;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.features.berserk.Berserk;
import com.forsakenblank.omen.features.blink.Blink;
import com.forsakenblank.omen.features.bubble.BubbleRules;
import com.forsakenblank.omen.features.bubble.BubbleShield;
import com.forsakenblank.omen.features.cloak.Cloak;
import com.forsakenblank.omen.features.dash.Dash;
import com.forsakenblank.omen.features.decoy.DecoyAbility;
import com.forsakenblank.omen.features.disguise.DisguiseAbility;
import com.forsakenblank.omen.features.doublejump.DoubleJump;
import com.forsakenblank.omen.features.eavesdrop.Eavesdrop;
import com.forsakenblank.omen.features.elements.ElementalAffinity;
import com.forsakenblank.omen.features.footprints.Footprints;
import com.forsakenblank.omen.features.freezetouch.FreezeTouch;
import com.forsakenblank.omen.features.hearts.Health;
import com.forsakenblank.omen.features.homes.Homes;
import com.forsakenblank.omen.features.inventoryview.InventoryView;
import com.forsakenblank.omen.features.ironstomach.IronStomach;
import com.forsakenblank.omen.features.lifesteal.Lifesteal;
import com.forsakenblank.omen.features.longreach.LongReach;
import com.forsakenblank.omen.features.lucky.Lucky;
import com.forsakenblank.omen.features.magnet.ItemMagnet;
import com.forsakenblank.omen.features.mimic.Mimic;
import com.forsakenblank.omen.features.mobcommand.MobCommand;
import com.forsakenblank.omen.features.nickname.Nickname;
import com.forsakenblank.omen.features.nickname.OwnSkin;
import com.forsakenblank.omen.features.nightcreature.NightCreature;
import com.forsakenblank.omen.features.nulldisguise.NullDisguise;
import com.forsakenblank.omen.features.possess.Possess;
import com.forsakenblank.omen.features.recall.RecallMark;
import com.forsakenblank.omen.features.replay.DeathReplay;
import com.forsakenblank.omen.features.scavenger.Scavenger;
import com.forsakenblank.omen.features.secondwind.SecondWind;
import com.forsakenblank.omen.features.silence.Silence;
import com.forsakenblank.omen.features.silentstep.SilentStep;
import com.forsakenblank.omen.features.sizeshift.SizeShift;
import com.forsakenblank.omen.features.smokebomb.SmokeBomb;
import com.forsakenblank.omen.features.spectate.Spectate;
import com.forsakenblank.omen.features.stations.EnchantingStation;
import com.forsakenblank.omen.features.stations.Station;
import com.forsakenblank.omen.features.swap.Swap;
import com.forsakenblank.omen.features.tracker.Tracker;
import com.forsakenblank.omen.features.traprune.TrapRune;
import com.forsakenblank.omen.features.voidchest.VoidChest;
import com.forsakenblank.omen.features.wallclimb.WallClimb;
import com.forsakenblank.omen.features.waterwalker.WaterWalker;
import com.forsakenblank.omen.features.xsense.XSense;
import com.forsakenblank.omen.null_army.NullOrdersTool;

import java.util.List;

/** Every ability, trait and tool of Omen, in the order they are shown. */
public final class Features {
	public static final Cloak CLOAK = FeatureRegistry.register(new Cloak());
	public static final DisguiseAbility DISGUISE = FeatureRegistry.register(new DisguiseAbility());
	public static final NullDisguise NULL_DISGUISE = FeatureRegistry.register(new NullDisguise());
	public static final SilentStep SILENT_STEP = FeatureRegistry.register(new SilentStep());
	public static final Blink BLINK = FeatureRegistry.register(new Blink());
	public static final Swap SWAP = FeatureRegistry.register(new Swap());
	public static final FreezeTouch FREEZE_TOUCH = FeatureRegistry.register(new FreezeTouch());
	public static final DecoyAbility DECOY = FeatureRegistry.register(new DecoyAbility());
	public static final XSense X_SENSE = FeatureRegistry.register(new XSense());
	public static final Tracker TRACKER = FeatureRegistry.register(new Tracker());
	public static final Footprints FOOTPRINTS = FeatureRegistry.register(new Footprints());
	public static final Eavesdrop EAVESDROP = FeatureRegistry.register(new Eavesdrop());
	public static final SizeShift SIZE_SHIFT = FeatureRegistry.register(new SizeShift());
	public static final Silence SILENCE = FeatureRegistry.register(new Silence());
	public static final Mimic MIMIC = FeatureRegistry.register(new Mimic());
	public static final RecallMark RECALL_MARK = FeatureRegistry.register(new RecallMark());
	public static final SmokeBomb SMOKE_BOMB = FeatureRegistry.register(new SmokeBomb());
	public static final BubbleShield BUBBLE_SHIELD = FeatureRegistry.register(new BubbleShield());
	public static final MobCommand MOB_COMMAND = FeatureRegistry.register(new MobCommand());
	public static final TrapRune TRAP_RUNE = FeatureRegistry.register(new TrapRune());
	public static final Possess POSSESS = FeatureRegistry.register(new Possess());

	public static final DoubleJump DOUBLE_JUMP = FeatureRegistry.register(new DoubleJump());
	public static final Dash DASH = FeatureRegistry.register(new Dash());
	public static final WallClimb WALL_CLIMB = FeatureRegistry.register(new WallClimb());
	public static final WaterWalker WATER_WALKER = FeatureRegistry.register(new WaterWalker());
	public static final Health HEALTH = FeatureRegistry.register(new Health());
	public static final Lifesteal LIFESTEAL = FeatureRegistry.register(new Lifesteal());
	public static final SecondWind SECOND_WIND = FeatureRegistry.register(new SecondWind());
	public static final Berserk BERSERK = FeatureRegistry.register(new Berserk());
	public static final ElementalAffinity ELEMENTAL_AFFINITY = FeatureRegistry.register(new ElementalAffinity());
	public static final Scavenger SCAVENGER = FeatureRegistry.register(new Scavenger());
	public static final ItemMagnet ITEM_MAGNET = FeatureRegistry.register(new ItemMagnet());
	public static final LongReach LONG_REACH = FeatureRegistry.register(new LongReach());
	public static final IronStomach IRON_STOMACH = FeatureRegistry.register(new IronStomach());
	public static final NightCreature NIGHT_CREATURE = FeatureRegistry.register(new NightCreature());
	public static final Lucky LUCKY = FeatureRegistry.register(new Lucky());

	public static final VoidChest VOID_CHEST = FeatureRegistry.register(new VoidChest());
	public static final Homes HOMES = FeatureRegistry.register(new Homes());
	public static final Station CRAFTING_TABLE = FeatureRegistry.register(Station.crafting());
	public static final Station ANVIL = FeatureRegistry.register(Station.anvil());
	public static final Station GRINDSTONE = FeatureRegistry.register(Station.grindstone());
	public static final Station STONECUTTER = FeatureRegistry.register(Station.stonecutter());
	public static final Station SMITHING_TABLE = FeatureRegistry.register(Station.smithing());
	public static final EnchantingStation ENCHANTING_TABLE = FeatureRegistry.register(new EnchantingStation());
	public static final InventoryView INVENTORY_VIEW = FeatureRegistry.register(new InventoryView());
	public static final Spectate SPECTATE = FeatureRegistry.register(new Spectate());
	public static final DeathReplay DEATH_REPLAY = FeatureRegistry.register(new DeathReplay());
	public static final Nickname NICKNAME = FeatureRegistry.register(new Nickname());
	public static final OwnSkin SKIN = FeatureRegistry.register(new OwnSkin());
	public static final NullOrdersTool NULL_ORDERS = FeatureRegistry.register(new NullOrdersTool());
	public static final TeamChatTool TEAM_CHAT = FeatureRegistry.register(new TeamChatTool());
	public static final TeamChestTool TEAM_CHEST = FeatureRegistry.register(new TeamChestTool());
	public static final PollsTool POLLS = FeatureRegistry.register(new PollsTool());

	/** The traits that move a player. */
	public static final List<Trait> MOVEMENT = List.of(DOUBLE_JUMP, DASH, WALL_CLIMB, WATER_WALKER);

	private Features() {
	}

	/** Call this while the game starts. */
	public static void register() {
		CLOAK.registerRules();
		DISGUISE.registerRules();
		NULL_DISGUISE.registerRules();
		FREEZE_TOUCH.registerRules();
		SCAVENGER.registerRules();
		DECOY.registerRules();
		EAVESDROP.registerRules();
		SILENCE.registerRules();
		SIZE_SHIFT.registerRules();
		BubbleRules.register();
	}
}
