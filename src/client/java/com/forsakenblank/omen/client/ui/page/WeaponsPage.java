package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.pick.PickPopup;
import com.forsakenblank.omen.client.ui.pick.TextPopup;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.weapon.Arsenal;
import com.forsakenblank.omen.weapon.WeaponSettings;

import java.util.ArrayList;
import java.util.List;

/** SWP-01: every super weapon, and the button that stops all of them. */
public final class WeaponsPage extends ItemsPage {
	private final UiButton ceasefire = new UiButton(Text.tr("ui.weapon.ceasefire", "Ceasefire"), () -> ItemShelf.WEAPONS.run("ceasefire")).look(UiButton.Look.DANGER)
		.hint(Text.tr("ui.weapon.ceasefire.hint", "Stops every super weapon now, and removes everything that is still in the air"));
	private final UiButton log = new UiButton(Text.tr("ui.weapon.log", "Log"), () -> Actions.open(new WeaponLogPage()))
		.hint(Text.tr("ui.weapon.log.hint", "Who used which super weapon, and where"));
	private final UiButton tracker = new UiButton(Text.tr("ui.weapon.tracker", "Tracker"), () -> Actions.open(new WeaponTrackerPage()))
		.hint(Text.tr("ui.weapon.tracker.hint", "How many there are of each super weapon, and where they were last seen"));
	private final UiButton settings = new UiButton(Text.tr("ui.settings", "Settings"), () -> Actions.openPage(WeaponSettings.PAGE));

	public WeaponsPage() {
		super(ItemShelf.WEAPONS, Text.tr("ui.weapon.none", "There are no super weapons. New makes one from a ready made one."));
	}

	@Override
	public List<UiButton> buttons() {
		List<UiButton> buttons = new ArrayList<>(List.of(this.settings, this.log, this.tracker));
		buttons.addAll(super.buttons());
		buttons.add(this.ceasefire);
		return buttons;
	}

	@Override
	public void refresh() {
		this.settings.visible = ClientState.has(Nodes.settings(WeaponSettings.PAGE));
	}

	@Override
	protected void askNew() {
		UiScreen.show(new PickPopup<>(Text.tr("ui.weapon.pick", "Which kind of weapon?"), false, Arsenal.READY.stream()
			.map(ready -> PickPopup.Choice.of(ready, Text.plain(ready.name()), ready.id(), Picture.of(ready.kind().common.item.defaultValue()))).toList(), ready ->
				UiScreen.show(TextPopup.name(Text.tr("ui.weapon.new_title", "New super weapon"), ready.name(), name -> ItemShelf.WEAPONS.run("create " + ready.id() + " " + name)))));
	}
}
