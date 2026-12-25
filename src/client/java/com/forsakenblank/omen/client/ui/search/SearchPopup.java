package com.forsakenblank.omen.client.ui.search;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Layout;
import com.forsakenblank.omen.client.state.OnlinePlayers;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.OmenScreen;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.home.AskPopup;
import com.forsakenblank.omen.client.ui.hud.HudEditorScreen;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.client.ui.page.AccessPage;
import com.forsakenblank.omen.client.ui.page.FeaturePages;
import com.forsakenblank.omen.client.ui.page.InterfacePage;
import com.forsakenblank.omen.client.ui.page.KeysPage;
import com.forsakenblank.omen.client.ui.page.PlayerPage;
import com.forsakenblank.omen.client.ui.page.RecipesPage;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.ListView;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

import com.mojang.authlib.GameProfile;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Finds any tool, setting, player or page that the player has access to. Opens from everywhere in the Omen screen. */
public final class SearchPopup extends Popup {
	private static final int WIDTH = 330;
	private static final int HEIGHT = 200;
	private static final int ROW_HEIGHT = 20;
	private static final int GAP = 4;
	private static final int MAX_LENGTH = 60;

	private final OmenScreen screen;
	private final TextField field = this.add(new TextField(Text.tr("ui.search", "Search"), MAX_LENGTH)
		.placeholder(Text.tr("ui.search.placeholder", "Tool, setting, player or page")));
	private final ResultList list = this.add(new ResultList());
	private final List<Found> all;
	private List<Found> found = List.of();
	private String typed = "";

	/** @param tabs the tabs that the player can open */
	public SearchPopup(OmenScreen screen, List<Tab> tabs) {
		super(Text.tr("ui.search", "Search"), WIDTH);
		this.screen = screen;
		this.all = this.everything(tabs);
		this.field.onEdit(this::edited);
		this.find();
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
	}

	// What there is

	private List<Found> everything(List<Tab> tabs) {
		List<Found> results = new ArrayList<>();
		Component page = Text.tr("ui.search.page", "Page");

		for (Tab tab : tabs) {
			results.add(Found.of(Picture.of(tab.icon()), tab.name(), page, "", () -> this.screen.show(tab)));
		}

		if (!ClientState.previewing()) {
			this.addOwnPages(results, page);
		}

		for (Feature feature : FeatureRegistry.all()) {
			if (ClientState.access(feature.id()) != null) {
				results.add(Found.of(Picture.of(feature.icon()), feature.name(), PinTarget.OfFeature.of(feature).kind(), feature.id() + " " + feature.description().getString(), () -> openFeature(feature)));
			}
		}

		for (AdminTool tool : AdminTool.values()) {
			if (tool.hasPage() && ClientState.has(tool.node())) {
				results.add(Found.of(Picture.of(tool.icon()), tool.displayName(), Text.tr("ui.kind.admin", "Admin tool"), tool.id() + " " + tool.description().getString(), () -> Actions.openTool(tool)));
			}
		}

		for (SettingPage settings : SettingRegistry.pages()) {
			if (PinTarget.OfPage.canOpen(settings) && !settings.settings().isEmpty()) {
				results.add(Found.of(Picture.of(PinTarget.OfPage.iconOf(settings)), settings.name(), Text.tr("ui.kind.page", "Settings"), settings.id(), () -> Actions.openPage(settings)));
			}
		}

		if (ClientState.has(Nodes.settings(RuleSettings.ITEMS))) {
			results.add(Found.of(Picture.of(Items.CRAFTING_TABLE), RuleSettings.RECIPES_OFF.name(), page, "", () -> Actions.open(new RecipesPage())));
		}

		addPlayers(results);
		addSettings(results);
		return results;
	}

	/** The pages about the player's own game. */
	private void addOwnPages(List<Found> results, Component page) {
		results.add(Found.of(Picture.of(Items.PAINTING), InterfacePage.title(), page, "theme accent colour transparency gui scale size", () -> Actions.open(new InterfacePage())));
		results.add(Found.of(Picture.of(Items.TRIPWIRE_HOOK), Text.tr("ui.keys.title", "Keys"), page, "keybinds keyboard controls bind", () -> Actions.open(new KeysPage())));
		results.add(Found.of(Picture.of(Items.ITEM_FRAME), Text.tr("ui.hud.editor", "HUD editor"), page, "move scale cooldown icons debug overlay", () -> Minecraft.getInstance().setScreen(new HudEditorScreen())));

		for (Layout layout : ClientData.layouts()) {
			results.add(Found.of(Picture.of(Items.LODESTONE), Text.tr("ui.layout.place", "Layout: %s", layout.name), page, "home", () -> {
				ClientData.show(layout);
				this.screen.showHome();
				this.screen.refresh();
			}));
		}
	}

	private static void addSettings(List<Found> results) {
		for (SettingPage page : SettingRegistry.pages()) {
			if (!PinTarget.OfPage.canOpen(page)) {
				continue;
			}

			boolean admin = ClientState.has(Nodes.settings(page));

			for (Setting<?> setting : page.settings()) {
				// What is the same for everyone is only on the page for those who can change it.
				if (admin || !setting.gameWide()) {
					results.add(Found.of(Picture.of(PinTarget.OfPage.iconOf(page)), setting.name(), Text.tr("ui.search.setting", "Setting: %s", page.name()),
						setting.id() + " " + setting.description().getString(), () -> Actions.openSetting(setting)));
				}
			}
		}
	}

	private static void addPlayers(List<Found> results) {
		// Someone else's screen does not say who is online.
		if (ClientState.previewing()) {
			return;
		}

		for (GameProfile profile : OnlinePlayers.all()) {
			results.add(Found.of(Picture.ofPlayer(profile.id()), Text.plain(profile.name()), Text.tr("ui.search.player", "Player"), "", () -> openPlayer(profile.name(), profile.id())));
		}
	}

	/** Opens the page of a feature, or asks how to use it. */
	private static void openFeature(Feature feature) {
		Supplier<Tab> page = FeaturePages.of(feature);

		if (page != null) {
			Actions.open(page.get());
		} else if (ClientState.previewing()) {
			Actions.openPage(feature.page());
		} else {
			UiScreen.show(new AskPopup(feature));
		}
	}

	/** Their page for admins, and a message to them for everyone else. */
	private static void openPlayer(String name, @Nullable UUID id) {
		if (ClientState.has(AdminTool.PLAYERS.node())) {
			Actions.open(new PlayerPage(name));
		} else if (id != null && ClientState.has(AdminTool.ACCESS.node())) {
			Actions.open(AccessPage.ofPlayer(id));
		} else if (UiScreen.current() instanceof OmenScreen screen) {
			screen.fillConsole("/msg " + name + " ");
		}
	}

	// Searching

	private void edited() {
		String text = this.field.getValue().trim().toLowerCase(Locale.ROOT);

		// Moving the cursor also counts as an edit.
		if (!text.equals(this.typed)) {
			this.typed = text;
			this.find();
		}
	}

	private void find() {
		if (this.typed.isEmpty()) {
			this.found = this.all;
		} else {
			record Match(Found found, int fit) {
			}

			List<String> words = List.of(this.typed.split("\\s+"));
			// Sorting keeps the order of those that fit as well as each other.
			this.found = new ArrayList<>(this.all.stream()
				.map(entry -> new Match(entry, entry.fit(this.typed, words)))
				.filter(match -> match.fit != Found.NOT)
				.sorted(Comparator.comparingInt(Match::fit))
				.map(Match::found)
				.toList());
			this.addTypedPlayer();
		}

		this.list.setEntries(this.found);
	}

	/** Admins can also look at players who are offline, by typing the whole name. */
	private void addTypedPlayer() {
		String name = this.field.getValue().trim();
		boolean known = this.found.stream().anyMatch(entry -> entry.name().getString().equalsIgnoreCase(name));

		if (!known && !ClientState.previewing() && ClientState.has(AdminTool.PLAYERS.node()) && name.length() > 2 && !name.contains(" ") && StringUtil.isValidPlayerName(name)) {
			this.found.add(Found.of(Picture.of(Items.PLAYER_HEAD), Text.plain(name), Text.tr("ui.search.offline", "Look up this player"), "", () -> openPlayer(name, null)));
		}
	}

	private void open(Found result) {
		this.screen.leavePopups();
		result.open().run();
	}

	/** Enter takes the first one that was found. */
	@Override
	protected void confirm() {
		if (!this.typed.isEmpty() && !this.found.isEmpty()) {
			this.open(this.found.getFirst());
		}
	}

	/** The arrow down goes from the field to the list. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isDown() && this.getFocused() == this.field && !this.found.isEmpty()) {
			this.field.setFocused(false);
			this.setFocused(this.list);
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	protected void opened() {
		this.setFocused(this.field);
	}

	@Override
	protected int contentHeight(int width) {
		return HEIGHT;
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.field, area.x(), area.y(), area.width(), UiButton.HEIGHT);
		Group.put(this.list, area.cutTop(UiButton.HEIGHT + GAP));
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		super.drawBack(graphics, mouseX, mouseY);

		if (this.found.isEmpty()) {
			Draw.text(graphics, Text.tr("ui.search.nothing", "Nothing found."), this.list.getX() + 2, this.list.getY() + 6, this.list.getWidth(), Theme.textMuted());
		}
	}

	private final class ResultList extends ListView<Found> {
		private ResultList() {
			super(ROW_HEIGHT, Found::name, SearchPopup.this::open);
		}

		@Override
		protected Component hint(Found result) {
			return Component.empty().append(result.name()).append("\n").append(Text.muted(result.kind()));
		}

		@Override
		protected void drawEntry(GuiGraphics graphics, Found result, Area area, boolean pointed) {
			drawRow(graphics, area, pointed);
			result.picture().draw(graphics, area.x() + 2, area.y() + 2);
			int textX = area.x() + Draw.ICON_SIZE + 7;
			int kindWidth = Math.min(Draw.font().width(result.kind()), area.width() * 2 / 5);
			Draw.text(graphics, result.name(), textX, area.y() + 6, area.right() - textX - kindWidth - 10, Theme.text());
			Draw.rightText(graphics, result.kind(), area.right() - 4, area.y() + 6, kindWidth, Theme.textMuted());
		}
	}
}
