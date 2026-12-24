package com.forsakenblank.omen.features;

import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.features.berserk.Berserk;
import com.forsakenblank.omen.features.blink.Blink;
import com.forsakenblank.omen.features.cloak.Cloak;
import com.forsakenblank.omen.features.dash.Dash;
import com.forsakenblank.omen.features.disguise.DisguiseAbility;
import com.forsakenblank.omen.features.doublejump.DoubleJump;
import com.forsakenblank.omen.features.elements.ElementalAffinity;
import com.forsakenblank.omen.features.freezetouch.FreezeTouch;
import com.forsakenblank.omen.features.hearts.Health;
import com.forsakenblank.omen.features.lifesteal.Lifesteal;
import com.forsakenblank.omen.features.magnet.ItemMagnet;
import com.forsakenblank.omen.features.scavenger.Scavenger;
import com.forsakenblank.omen.features.secondwind.SecondWind;
import com.forsakenblank.omen.features.silentstep.SilentStep;
import com.forsakenblank.omen.features.swap.Swap;
import com.forsakenblank.omen.features.wallclimb.WallClimb;
import com.forsakenblank.omen.features.waterwalker.WaterWalker;

import java.util.List;

/** Every ability, trait and tool of Omen, in the order they are shown. */
public final class Features {
	public static final Cloak CLOAK = FeatureRegistry.register(new Cloak());
	public static final DisguiseAbility DISGUISE = FeatureRegistry.register(new DisguiseAbility());
	public static final SilentStep SILENT_STEP = FeatureRegistry.register(new SilentStep());
	public static final Blink BLINK = FeatureRegistry.register(new Blink());
	public static final Swap SWAP = FeatureRegistry.register(new Swap());
	public static final FreezeTouch FREEZE_TOUCH = FeatureRegistry.register(new FreezeTouch());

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

	/** The traits that move a player. */
	public static final List<Trait> MOVEMENT = List.of(DOUBLE_JUMP, DASH, WALL_CLIMB, WATER_WALKER);

	private Features() {
	}

	/** Call this while the game starts. */
	public static void register() {
		CLOAK.registerRules();
		DISGUISE.registerRules();
		FREEZE_TOUCH.registerRules();
		SCAVENGER.registerRules();
	}
}
