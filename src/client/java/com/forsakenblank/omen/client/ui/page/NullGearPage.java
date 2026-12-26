package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Menu;
import com.forsakenblank.omen.client.ui.layer.MenuItem;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.ItemPopup;
import com.forsakenblank.omen.client.ui.pick.PickPopup;
import com.forsakenblank.omen.client.ui.setting.ListPopup;
import com.forsakenblank.omen.client.ui.widget.EntryRow;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.RowList;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.null_army.NullGear;
import com.forsakenblank.omen.null_army.NullKit;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.setting.EnchantmentLevel;
import com.forsakenblank.omen.setting.EnchantmentLevelType;
import com.forsakenblank.omen.setting.RegistryType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ProvidesTrimMaterial;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/** NUL-02 and NUL-13: what one kind of null members wears and carries. */
final class NullGearPage extends ViewPage<View.NullGear> {
	private static final String TEMPLATE = "_armor_trim_smithing_template";

	private final NullKit kit;
	private final RowList rows = this.add(new RowList(Component.empty()));
	private final UiButton copy = new UiButton(Text.tr("ui.null.copy", "Copy mine"), () -> this.run("copy"))
		.look(UiButton.Look.PRIMARY)
		.hint(Text.tr("ui.null.copy.hint", "Takes over the armour you wear, what is in your other hand, and the first sword and axe you have"));
	private final UiButton items = new UiButton(Text.tr("ui.null.items", "Items"), this::openItems)
		.hint(Text.tr("ui.null.items.hint", "How good they are, and how many golden apples, pearls, totems and other things they have"));
	private final UiButton reset = new UiButton(Text.tr("ui.null.reset", "Reset"), this::askReset);

	NullGearPage(NullKit kit) {
		super(AdminTool.NULL.displayName(), AdminTool.NULL.icon(), View.NullGear.class);
		this.kit = kit;
	}

	private void run(String what) {
		Console.run("/omen null gear " + this.kit.id() + " " + what);
	}

	private void run(NullGear.Slot slot, String what) {
		this.run(slot.id() + " " + what);
	}

	private void openItems() {
		Actions.openSetting(NullSettings.of(this.kit).skill);
	}

	private void askReset() {
		Actions.confirm(this.name(), Text.tr("ui.null.reset_ask", "Put everything back to what they started with?"), Text.tr("ui.null.reset", "Reset"), () -> this.run("reset"));
	}

	@Override
	public Component name() {
		return Text.tr("null.gear_of", "Gear: %s", this.kit.displayName());
	}

	@Override
	public boolean visible() {
		return ClientState.has(AdminTool.NULL.node());
	}

	@Override
	public List<UiButton> buttons() {
		return List.of(this.reset, this.items, this.copy);
	}

	@Override
	public void refresh() {
		this.items.visible = ClientState.has(Nodes.settings(NullSettings.of(this.kit).skill.page()));
	}

	@Override
	protected void watch() {
		Watching.watch(WatchPayload.Kind.NULL_GEAR, this.kit.id(), 1);
	}

	@Override
	protected void show(View.NullGear view) {
		this.reset.active = !view.changed().isEmpty();
		List<AbstractWidget> all = new ArrayList<>();
		all.add(new Label(Text.tr("ui.null.gear.about", "It never breaks and never drops. Changes also count for those who are here now. How many golden apples, pearls and other things they have is under Items.")).colour(Theme.textMuted()));

		if (this.kit.anyStyle()) {
			all.add(new Label(Text.tr("ui.null.gear.any_style", "Elytra, mace and bow are only carried with the fighting style that uses them.")).colour(Theme.textMuted()));
		}

		List<NullGear.Slot> slots = this.kit.slots();

		for (int i = 0; i < slots.size() && i < view.items().size(); i++) {
			all.add(this.row(slots.get(i), view.items().get(i), view.changed().contains(slots.get(i).id())));
		}

		this.rows.setRows(all);
	}

	private EntryRow row(NullGear.Slot slot, ItemStack stack, boolean changed) {
		EntryRow row = new EntryRow(stack.isEmpty() ? Picture.of(Items.BARRIER) : Picture.of(stack), slot.displayName(), describe(stack))
			.on(() -> changed)
			.button(new UiButton(Text.tr("ui.null.item", "Item"), () -> UiScreen.show(new ItemPopup(slot.displayName(), item -> this.run(slot, "item " + RegistryType.ITEM.format(item))))));

		if (!stack.isEmpty()) {
			row.button(new UiButton(Text.tr("ui.null.enchant", "Enchant"), () ->
				UiScreen.show(new ListPopup<>(slot.displayName(), EnchantmentLevelType.LIST, enchantments(stack), levels -> this.run(slot, "enchant " + EnchantmentLevelType.LIST.format(levels))))));
		}

		if (stack.is(ItemTags.TRIMMABLE_ARMOR)) {
			row.button(new UiButton(Text.tr("ui.null.trim", "Trim"), () -> this.askPattern(slot)));
		}

		UiButton[] more = new UiButton[1];
		more[0] = new UiButton(Text.tr("ui.null.more", "More"), () -> Menu.openUnder(this.more(slot, stack, changed), new Area(more[0].getX(), more[0].getY(), more[0].getWidth(), more[0].getHeight())));
		return row.button(more[0]);
	}

	private List<MenuItem> more(NullGear.Slot slot, ItemStack stack, boolean changed) {
		List<MenuItem> items = new ArrayList<>();
		items.add(MenuItem.of(Text.tr("ui.null.from_hand", "What I hold"), () -> this.run(slot, "hand")));

		if (!stack.isEmpty()) {
			items.add(MenuItem.of(Text.tr("ui.null.nothing", "Nothing"), () -> this.run(slot, "nothing")));
		}

		if (changed) {
			items.add(MenuItem.of(Text.tr("ui.null.reset", "Reset"), () -> this.run(slot, "reset")));
		}

		return items;
	}

	private static List<EnchantmentLevel> enchantments(ItemStack stack) {
		List<EnchantmentLevel> levels = new ArrayList<>();
		EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet().forEach(entry ->
			entry.getKey().unwrapKey().ifPresent(key -> levels.add(new EnchantmentLevel(key.identifier(), entry.getIntValue()))));
		return levels;
	}

	/** Its name, trim and enchantments in one line. */
	private static Component describe(ItemStack stack) {
		if (stack.isEmpty()) {
			return Text.tr("dummy.nothing", "nothing");
		}

		MutableComponent text = Component.empty().append(stack.getHoverName());
		ArmorTrim trim = stack.get(DataComponents.TRIM);

		if (trim != null) {
			text.append(", ").append(trim.pattern().value().copyWithStyle(trim.material()));
		}

		EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet().forEach(entry -> text.append(", ").append(Enchantment.getFullname(entry.getKey(), entry.getIntValue())));
		return text;
	}

	// Trims

	private void askPattern(NullGear.Slot slot) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();

		if (connection == null) {
			return;
		}

		RegistryAccess registries = connection.registryAccess();
		List<PickPopup.Choice<Optional<Identifier>>> choices = new ArrayList<>(registries.lookupOrThrow(Registries.TRIM_PATTERN).listElements()
			.map(pattern -> PickPopup.Choice.of(Optional.of(pattern.key().identifier()), pattern.value().description(), pattern.key().identifier().toString(), Picture.of(template(pattern.key().identifier()))))
			.sorted(Comparator.comparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER))
			.toList());
		choices.addFirst(PickPopup.Choice.of(Optional.empty(), Text.tr("ui.null.no_trim", "No trim"), "none", Picture.of(Items.BARRIER)));

		UiScreen.show(new PickPopup<>(Text.tr("ui.null.pattern", "Which trim?"), false, choices, picked ->
			picked.ifPresentOrElse(pattern -> this.askColour(slot, pattern, registries), () -> this.run(slot, "trim none"))));
	}

	private void askColour(NullGear.Slot slot, Identifier pattern, RegistryAccess registries) {
		UiScreen.show(new PickPopup<>(Text.tr("ui.null.colour", "Which colour?"), false, registries.lookupOrThrow(Registries.TRIM_MATERIAL).listElements()
			.map(material -> PickPopup.Choice.of(material.key().identifier(), material.value().description(), material.key().identifier().toString(), Picture.of(ingredient(material, registries))))
			.sorted(Comparator.comparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER))
			.toList(), material -> this.run(slot, "trim " + pattern + " " + material)));
	}

	private static Item template(Identifier pattern) {
		return BuiltInRegistries.ITEM.getOptional(pattern.withSuffix(TEMPLATE)).orElse(Items.PAPER);
	}

	/** What this colour is made with in a smithing table. */
	private static Item ingredient(Holder<TrimMaterial> material, RegistryAccess registries) {
		return BuiltInRegistries.ITEM.stream().filter(item -> {
			ProvidesTrimMaterial provides = item.components().get(DataComponents.PROVIDES_TRIM_MATERIAL);
			return provides != null && provides.unwrap(registries).filter(material::equals).isPresent();
		}).findFirst().orElse(Items.PAPER);
	}

	@Override
	protected void arrangeBody(Area area) {
		put(this.rows, area);
	}
}
