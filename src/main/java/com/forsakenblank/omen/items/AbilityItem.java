package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.ItemPass;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingLayer;
import com.forsakenblank.omen.setting.TextType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** ITM-02: a vanilla item that uses an ability. The item takes the place of the permission. */
public final class AbilityItem extends SavedKind {
	private static final int LONGEST_OPTIONS = 200;
	private static final int MOST_DAYS = 30;

	public final Setting<Ability> ability;
	public final Setting<Integer> level;
	public final Setting<String> options;
	private final Setting<UsedWith> click;
	private final Setting<Boolean> ownCooldown;
	private final Setting<Long> cooldown;
	private final Setting<Boolean> extras;

	AbilityItem() {
		super("ability", "Ability item", Items.STICK);
		this.ability = this.what.add(Setting.<Ability>of("ability", AbilityType.INSTANCE, Features.BLINK)
			.name("Ability")
			.describe("What the item does."));
		this.level = this.what.add(Setting.of("level", new WholeType(1, Levels.MAX), 1)
			.name("Level")
			.describe("Which level of the ability it uses."));
		this.options = this.what.add(Setting.of("options", new TextType(LONGEST_OPTIONS), "")
			.name("Options")
			.describe("What the ability is told, such as the mob for Disguise. The same as after the level in a command."));

		SettingGroup use = this.page.group("use", "Use");
		this.click = use.add(Setting.of("click", new ChoiceType<>(UsedWith.class), UsedWith.RIGHT)
			.name("Used with")
			.describe("Which click uses it. Blocks such as chests still open with a right click."));
		this.ownCooldown = use.add(Setting.of("own_cooldown", BooleanType.INSTANCE, false)
			.name("Own cooldown")
			.describe("Off: the cooldown and charges of the ability count, together with every other way of using it. On: only the time below counts."));
		this.cooldown = use.add(Setting.of("cooldown", DurationType.upToDays(MOST_DAYS), TimeUnit.SECONDS.toMillis(10))
			.name("Cooldown")
			.describe("How long someone has to wait before they can use one of these again. Only counts with an own cooldown."));
		this.extras = use.add(Setting.of("extras", BooleanType.INSTANCE, true)
			.name("Costs and debuffs")
			.describe("If the costs and debuffs of the ability count when it is used through the item."));
	}

	@Override
	public ItemStore store(OmenServer omen) {
		return omen.items.saved;
	}

	/** The first values of an item for this ability. */
	public void fill(SettingLayer values, Ability ability) {
		values.put(this.ability, ability);
		values.put(this.level, ability.defaultLevel());
		values.put(this.common.item, ability.icon());
	}

	/** If there is an item that uses this. */
	public boolean isUsed(OmenServer omen, Feature feature) {
		return this.entries(omen).anyMatch(item -> item.get(this.ability) == feature);
	}

	@Override
	protected void check(SavedItem item, Setting<?> changed) throws RefusedException {
		Ability ability = item.get(this.ability);

		if (changed == this.ability) {
			// The old ones belong to another ability.
			item.values.put(this.level, ability.defaultLevel());
			item.values.remove(this.options);
			return;
		}

		if (item.get(this.level) > ability.levels()) {
			throw new RefusedException(Text.tr("feature.level_range", "%s has levels 1 to %s.", ability.name(), ability.levels()));
		}

		if (changed == this.options && !item.get(this.options).isBlank()) {
			ability.checkOptions(item.get(this.options));
		}
	}

	@Override
	protected long cooldown(SavedItem item) {
		return item.get(this.ownCooldown) ? item.get(this.cooldown) : 0;
	}

	@Override
	public Component summary(SavedItem item) {
		return Text.tr("items.does", "%s: %s", item.get(this.click).describe(), this.describeAbility(item));
	}

	private Component describeAbility(SavedItem item) {
		Component name = item.get(this.ability).nameWithLevel(item.get(this.level));
		String options = item.get(this.options).trim();
		return options.isEmpty() ? name : Text.tr("items.with_options", "%s (%s)", name, options);
	}

	@Override
	public List<Component> describe(SavedItem item) {
		return List.of(Component.empty().append(this.summary(item)).withStyle(ChatFormatting.BLUE));
	}

	@Override
	public boolean takes(ItemEntry entry, ItemClick click) {
		return ((SavedItem) entry).get(this.click).has(click);
	}

	@Override
	public boolean ends(ItemUse use) {
		Activation running = use.omen().features.active(use.player().getUUID(), ((SavedItem) use.entry()).get(this.ability));
		return running != null && running.pass() != null && running.pass().entry().equals(use.entry().key());
	}

	@Override
	public ItemUse.Outcome use(ItemUse use) throws RefusedException {
		SavedItem item = (SavedItem) use.entry();
		Ability ability = item.get(this.ability);
		ItemPass pass = new ItemPass(use.tag().id(), item.key(), item.get(this.common.needsPermission), item.get(this.ownCooldown), item.get(this.extras));
		return switch (use.omen().features.useItem(use.player(), ability, item.get(this.level), item.get(this.options), pass)) {
			case DONE -> ability.sustained() ? ItemUse.Outcome.STARTED : ItemUse.Outcome.USED;
			case FREE, TURNED_OFF -> ItemUse.Outcome.FREE;
		};
	}
}
