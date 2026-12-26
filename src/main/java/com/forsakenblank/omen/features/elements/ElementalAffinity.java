package com.forsakenblank.omen.features.elements;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;

/**
 * One of three elements. Fire does not burn, Water breathes and swims well, and Earth stands firm and mines faster. The
 * element is a setting of the player, so admins can give one too. Picking one is a use, so a cooldown or cost counts for that.
 */
public final class ElementalAffinity extends Trait {
	private static final FeatureOption<Element> PICK = new FeatureOption<>("element", "Element", new ChoiceType<>(Element.class), false);
	private static final Identifier MODIFIER = Omen.id("elemental_affinity");
	private static final double PERCENT = 100;
	/** Right after joining, the hint would be lost between other messages. */
	private static final int HINT_DELAY = 40;

	private final Setting<Element> element = this.setting(Setting.of("element", new ChoiceType<>(Element.class), Element.NONE)
		.name("Element")
		.describe("The element of a player who did not pick one. A player who picks one gets it as their own value here."));
	private final Setting<Boolean> canChange = this.setting(Setting.of("can_change", BooleanType.INSTANCE, false)
		.name("Can change it later")
		.describe("Players can pick another element after the first one. Admins always can, unless it is switched off for their role or for them.")
		.forAdmins(true));
	private final Setting<Integer> swimming = this.setting(Setting.of("swim_speed", new WholeType(0, 100), 100)
		.name("Water: swim speed")
		.describe("How much faster Water moves in water, as a percentage. 100 is the same as Depth Strider 3, and the two do not add up above that."));
	private final Setting<Integer> firmness = this.setting(Setting.of("knockback", new WholeType(0, 100), 50)
		.name("Earth: less knockback")
		.describe("How much of the knockback Earth does not get, as a percentage."));
	private final Setting<Integer> mining = this.setting(Setting.of("mining_speed", new WholeType(0, 1000), 30)
		.name("Earth: mining speed")
		.describe("How much faster Earth mines, as a percentage."));

	/** The element that works for each player right now. */
	private final Map<UUID, Element> active = new HashMap<>();
	private final Set<UUID> hinted = new HashSet<>();
	/** The element that comes with a trait that was copied from someone else. */
	private final Map<UUID, Element> lent = new HashMap<>();

	public ElementalAffinity() {
		super(FeatureInfo.of("elemental_affinity", "Elemental Affinity", Items.BLAZE_POWDER)
			.describe("Pick an element. Fire: nothing burns you. Water: breathe under water and swim faster. Earth: less knockback and faster mining.")
			.command("element")
			.option(PICK));
	}

	/** The element that a player has of their own, picked or given by an admin. */
	public Element elementOf(OmenServer omen, ServerPlayer player) {
		return omen.settings.get(this.element, player.getUUID());
	}

	/** Takes the place of their own element until {@link #endLending}. */
	public void lend(UUID player, Element element) {
		this.lent.put(player, element);
	}

	public void endLending(UUID player) {
		this.lent.remove(player);
	}

	/** If this is a player whose element works right now. Called for everything in the world, so it has to be quick. */
	public boolean has(Entity entity, Element wanted) {
		return entity instanceof ServerPlayer && this.active.get(entity.getUUID()) == wanted;
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		Element now = activation.setting(this.element);
		Element wanted = activation.options().get(PICK);

		if (wanted == null || wanted == now) {
			throw new RefusedException(Text.tr("element.same", "Your element is already %s.", now.displayName()));
		}

		if (now != Element.NONE && !activation.setting(this.canChange)) {
			throw new RefusedException(Text.tr("element.fixed", "Your element is %s, and you cannot change it.", now.displayName()));
		}
	}

	@Override
	protected void triggered(Activation activation) {
		Element wanted = activation.options().get(PICK);

		if (wanted != null) {
			activation.omen().settings.choose(activation.player(), this.element, wanted);
			activation.player().displayClientMessage(Text.tr("element.picked", "Your element is now %s.", wanted.displayName()), true);
		}
	}

	/** Without an element there is nothing that could count for debuffs. */
	@Override
	protected boolean busy(ServerPlayer player) {
		return this.active.getOrDefault(player.getUUID(), Element.NONE) != Element.NONE;
	}

	@Override
	protected void apply(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			return;
		}

		UUID id = player.getUUID();
		Element borrowed = this.lent.get(id);
		Element now = borrowed != null ? borrowed : omen.settings.get(this.element, id);
		this.active.put(id, now);
		boolean earth = now == Element.EARTH;
		double firm = earth ? omen.settings.get(this.firmness, id) / PERCENT : 0;
		change(player, Attributes.WATER_MOVEMENT_EFFICIENCY, now == Element.WATER ? omen.settings.get(this.swimming, id) / PERCENT : 0, AttributeModifier.Operation.ADD_VALUE);
		change(player, Attributes.KNOCKBACK_RESISTANCE, firm, AttributeModifier.Operation.ADD_VALUE);
		change(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, firm, AttributeModifier.Operation.ADD_VALUE);
		change(player, Attributes.BLOCK_BREAK_SPEED, earth ? omen.settings.get(this.mining, id) / PERCENT : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

		if (now == Element.NONE && this.hinted.add(id)) {
			omen.scheduler.after(HINT_DELAY, () -> this.hint(omen, id));
		}
	}

	@Override
	protected void remove(ServerPlayer player) {
		this.active.remove(player.getUUID());
		change(player, Attributes.WATER_MOVEMENT_EFFICIENCY, 0, AttributeModifier.Operation.ADD_VALUE);
		change(player, Attributes.KNOCKBACK_RESISTANCE, 0, AttributeModifier.Operation.ADD_VALUE);
		change(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0, AttributeModifier.Operation.ADD_VALUE);
		change(player, Attributes.BLOCK_BREAK_SPEED, 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	}

	/** Not saved with the player, so nothing is left behind. An amount of 0 takes the change away. */
	private static void change(ServerPlayer player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
		AttributeInstance instance = player.getAttribute(attribute);

		if (instance == null) {
			return;
		}

		AttributeModifier now = instance.getModifier(MODIFIER);

		if (amount == 0) {
			instance.removeModifier(MODIFIER);
		} else if (now == null || now.amount() != amount) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, amount, operation));
		}
	}

	/** Tells someone who has this trait that they still have to pick. */
	private void hint(OmenServer omen, UUID id) {
		ServerPlayer player = omen.server.getPlayerList().getPlayer(id);

		if (player == null || this.active.get(id) != Element.NONE) {
			return;
		}

		MutableComponent message = Text.tr("element.hint", "You have Elemental Affinity. Pick your element:");

		for (Element choice : Element.values()) {
			if (choice != Element.NONE) {
				String command = "/omen use " + this.id() + " " + choice.id();
				message.append(" ").append(Text.clickable(Text.plain("[").append(choice.displayName()).append("]"), command, Text.plain(command)));
			}
		}

		player.sendSystemMessage(message);
	}

	@Override
	protected void forget(UUID player) {
		this.active.remove(player);
		this.hinted.remove(player);
	}
}
