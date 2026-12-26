# Features

Every feature of Omen. The text in brackets says where it comes from:

- **(1.0.0)** is finished and in the mod already.
- **(1.1.0, phase 3)** is new in the next update, and phase 3 of `3 Roadmap.md` builds it.

The new ones are at the bottom, under "New in 1.1.0".

**(Client)** means the player using it needs Omen on their own game.

**Shared extras.** Every ability and trait gets all of these from the framework, so they are not repeated below: levels, settings, optional debuffs (CORE-08), cooldown, duration, charges and costs (CORE-09), per level permissions, pinning, a custom name and icon, a command, and reset to defaults.

**Numbers.** Every number below is a default that can be edited, unless it says "fixed".

---

## CORE: Foundation

- **CORE-01 One jar and client mode (1.0.0).** The same jar runs on a server, a client and in singleplayer. When a player joins, the server and client tell each other their Omen version. Server setting `client mode`: *Everyone needs Omen* kicks players without it and explains why. *Optional* lets them join, lets them use commands they are permitted to, and refuses client only features with a clear message.
- **CORE-02 Owner (1.0.0).** The owner is one UUID in the code. The owner always has every permission and level, and cannot be locked down, frozen, banned or edited by anyone else. The singleplayer host and the server console count as owner.
- **CORE-03 Roles and permissions (1.0.0).** Create, rename, colour and delete roles, and add people to them. Every feature, settings page and admin tool has its own permission. The owner can give others the right to manage roles. Nobody can grant something they do not have themselves.
- **CORE-04 Access by level (1.0.0).** Levels are picked separately, so a role can have level 2 only, levels 1 and 3, or all of them.
- **CORE-05 Use or edit (1.0.0).** For each feature, choose whether the person can only use it, or can also change its settings for themselves.
- **CORE-06 Lockdown (1.0.0).** Instantly stops a chosen player from using anything in Omen and turns off everything they have active. Stays on through relogging until removed.
- **CORE-07 Reset to defaults (1.0.0).** Every setting has a reset button. So does every group, page, feature, and the whole settings page. Group resets and larger ask for confirmation.
- **CORE-08 Debuffs (1.0.0).** Any ability or trait can have one or more debuffs, off by default. Types: hunger points, health, XP, items, or any potion effect including positive ones, with strength and duration. Each one can happen on use, every second while active, or when it ends.
- **CORE-09 Cooldowns, charges and costs per role (1.0.0).** Each ability can have a cooldown, a time limit, a number of charges that refill, and a cost in XP levels, items or hunger. Every one of them can be different per role or per player.
- **CORE-10 Panic button (1.0.0).** One command turns off every ability for everyone and makes everyone visible again. Optional hold, which keeps abilities disabled until it is released. Needs confirmation in the UI but not as a command.
- **CORE-11 Audit log (1.0.0).** Records every admin command, permission change and settings change, including the owner's: who, when, what it was before and after. Cannot be edited or cleared in game.
- **CORE-12 Admins get everything (1.0.0).** A built in Admin role starts with every feature at every level.
- **CORE-13 Vanilla sounds (1.0.0).** Every sound used is a vanilla one.
- **CORE-14 Singleplayer (1.0.0).** Everything works in singleplayer and on a LAN world wherever it makes sense with one player.

## UI: Interface (Client)

- **UI-01 Omen screen (1.0.0).** Opened with a key (default `O`) or `/omen`. Tabs: Home, Console, Abilities, Traits, Server settings, Admin. Tabs a player has no access to are not shown.
- **UI-02 Home and pins (1.0.0).** Pin any tool, ability, trait, command or settings page. Drag to move. Includes an auto organise button.
- **UI-03 Pin settings (1.0.0).** Right click a pin, then Settings, to set its default (for example Cloak 2) or choose "ask me each time", which shows a popup to pick the level or option.
- **UI-04 Create a command pin (1.0.0).** Right click an empty space, then Create new, then Command. Right click it, then Settings, to change the command it runs.
- **UI-05 Name and icon (1.0.0).** Every pin can be renamed and can use any Minecraft item as its icon, chosen from a searchable list. The item is never given to the player.
- **UI-06 Console (1.0.0).** Type a command to run any tool without using the tabs. Shows output history. Includes autocomplete, up arrow history and clear error messages.
- **UI-07 Mini command line (1.0.0).** A small console that can be pinned to any side or corner of Home, and shown on the game HUD.
- **UI-08 Search bar (1.0.0).** Finds any tool, setting, player or page from anywhere in the UI.
- **UI-09 Custom keybinds (1.0.0).** Bind any ability, level, command or macro to a key, including with Ctrl, Shift or Alt.
- **UI-10 HUD editor (1.0.0).** Drag cooldown icons, active ability indicators and the mini command line anywhere on screen, and scale them.
- **UI-11 Home layouts (1.0.0).** Save several pinned layouts such as Admin, Event and Building, and switch between them.
- **UI-12 Folders (1.0.0).** Group pins in a folder with its own name and icon.
- **UI-13 Macros (1.0.0).** A pin that runs several commands in order with delays between them. Stops if the player leaves or presses stop.
- **UI-14 Themes (1.0.0).** Accent colour, transparency and UI scale.
- **UI-15 Recent and favourites (1.0.0).** A strip on Home with the last tools used, plus starred ones.
- **UI-16 Debug overlay (1.0.0).** Shows active abilities, cooldowns, charges, roles, permission levels and current debuffs.

## ABL: Abilities

- **ABL-01 Cloak (1.0.0).** `/cloak` toggles. With no level given it uses level 3.
  - Level 1: the invisibility effect with no particles. Armour still shows, like vanilla.
  - Level 2: also hides armour, held items and all particles, including footstep particles when not crouching. Chests, tripwires and pressure plates still react normally.
  - Level 3: fully invisible. Other players' games are not told the player exists. Containers open for the user with no sound and no lid movement. Tripwires, pressure plates and sculk do not react. Their name in chat, and in the death message when they kill someone, is replaced by 20 random characters from `A-Z`, `a-z` and `_`, new each time.
  - Leaving cloak: level 2 breaks when attacked. Level 3 cannot be hit by players at all, but other damage such as lava, dripstone or falling breaks it. Hitting another player breaks levels 2 and 3. Hitting a mob does not.
  - Admins are not affected by any of the leaving rules. Every rule can be switched per role.
  - Time limits come from CORE-09 and are off by default.
- **ABL-02 X-Sense (1.0.0) (Client).** Outlines nearby players through walls, only for the user. Level 1: 16 blocks, sprinting players only. Level 2: 32 blocks, everyone except crouching players. Level 3: 64 blocks, everyone, coloured by health. Cloak 3 users stay hidden unless a setting says otherwise.
- **ABL-03 Disguise (1.0.0).** Look like a mob or another player. Level 1: passive mobs. Level 2: also hostile mobs. Level 3: also another player's skin and name. Getting hit by a player breaks it at levels 1 and 2. Setting for which mobs are allowed.
- **ABL-04 Decoy (1.0.0).** A fake copy of the user wearing their armour. Level 1 stands still. Level 2 wanders. Level 3 is a Carpet bot that fights badly: it swings, crouches, sometimes crits for a little extra damage, and misses often. Bursts into smoke after a few hits. Settings for duration, how many at once, and health. Its copied items never drop.
- **ABL-05 Silent Step (1.0.0).** No footstep sounds, sprint particles or landing sounds, while staying visible. Level 1: footsteps. Level 2: also sprint particles and landing. Level 3: also sculk sensors and the Warden cannot hear the user.
- **ABL-06 Tracker (1.0.0).** Pick a player and get an arrow pointing at them. Level 1 updates every 60 seconds, level 2 every 10, level 3 is live and shows distance and height. Option for the target to hear a heartbeat. Arrow on the HUD with Omen, action bar text without it. Says so when the target is in another dimension.
- **ABL-07 Footprints (1.0.0).** Particle trails where players walked, only seen by the user. Level 1: last 30 seconds. Level 2: 2 minutes. Level 3: 5 minutes with a colour per player.
- **ABL-08 Eavesdrop (1.0.0).** Place an invisible listener on a block and get the sounds and nearby chat from it. Level 1: 8 blocks, 1 listener. Level 2: 16 blocks, 2 listeners. Level 3: 32 blocks, 4 listeners.
- **ABL-09 Blink (1.0.0).** Teleport the way the user is looking. Level 1: 5 blocks. Level 2: 10. Level 3: 20 and passes through walls up to 2 blocks thick. Enderman sound and portal particles. Never lands inside a block.
- **ABL-10 Swap (1.0.0).** Switch places with the player being looked at. Levels: 10, 25 and 50 blocks. Optional short warning sound for the target.
- **ABL-11 Freeze Touch (1.0.0).** The next hit slows the target and gives the powder snow frost effect. Levels: 2, 4 and 6 seconds.

## TRT: Traits

Traits are built into a person. They are given and edited on that person's access page, or through a role.

- **TRT-01 Double jump (1.0.0) (Client).** Settings for number of extra jumps (1 to 100) and jump power. A sound and smoke particles.
- **TRT-02 Dash (1.0.0) (Client).** The same as double jump but forward: number of dashes before landing, dash power, sound and smoke particles. Uses its own key.
- **TRT-03 Health (1.0.0).** Extra or fewer hearts, always on. No debuff option because it is never activated. Never goes above RUL-02.
- **TRT-04 Wall Climb (1.0.0) (Client).** Climb any wall by walking into it. Level 1: 2 seconds. Level 2: 5 seconds. Level 3: no limit, and crouching hangs still. Time refills on the ground.
- **TRT-05 Water Walker (1.0.0) (Client).** Walk on water. Level 3 also walks on lava. Level 1 only works while sprinting, level 2 always. Crouch to sink.
- **TRT-06 Lifesteal (1.0.0).** Heal part of the damage dealt to players: 10%, 20% or 30%. Never above RUL-02.
- **TRT-07 Second Wind (1.0.0).** A hit that would kill leaves half a heart, with a totem style sound. Long cooldown: 10, 7 or 5 minutes. Level 3 adds 4 seconds of speed. Void damage and `/kill` ignore it.
- **TRT-08 Berserk (1.0.0).** More damage at lower health. Settings for the health threshold and the damage multiplier. Defaults: up to 1.2x, 1.35x and 1.5x below half health.
- **TRT-09 Elemental Affinity (1.0.0).** Pick Fire (immune to fire), Water (breathe and swim faster) or Earth (less knockback, mines faster). Admins choose whether players can change it after picking.
- **TRT-10 Scavenger (1.0.0).** Chance of extra drops from mobs and ores: 10%, 20% or 35%. Settings for which drops count. Never doubles container contents, player drops or blocks placed by players.
- **TRT-11 Item Magnet (1.0.0).** Pulls nearby drops and XP. Levels: 4, 8 and 16 blocks. Has a list of items to ignore. Will not take something another player just threw for someone else (2 second wait).

## UTL: Utility

- **UTL-01 Void chest (1.0.0).** `/voidchest [page]`, page 1 if none given. 54 slots a page, 20 pages by default, 30 at most (fixed). Saved per player and loaded only when opened.
- **UTL-02 Void chest extras (1.0.0).** Rename pages, give each an item icon, search every page for an item, and quick deposit everything that matches what is already stored.
- **UTL-03 Portable stations (1.0.0).** Open a crafting table, anvil, grindstone, stonecutter, smithing table or enchanting table anywhere. Each has its own permission. Settings for whether the player must carry the block, and how many bookshelves the enchanting table counts (0 to 15).
- **UTL-04 Inventory view (1.0.0).** See and edit another player's inventory, armour, offhand and Ender Chest, live. Admins only by default. Works on offline players too. Changes go in the audit log.
- **UTL-05 Homes (1.0.0).** Save named locations and teleport back. Settings for max homes per role, warm up time, and cancel on damage or movement. Blocked for 60 seconds after fighting another player.

## SPC: Spectating

- **SPC-01 Spectate (1.0.0).** `/spectate <player>` watches through their eyes. Next and previous to go through players, and a list to pick from. For now this is a command and a UI button. The big watch party screen is a later update.
- **SPC-02 Spectator overlay (1.0.0) (Client).** Shows the watched player's hearts, hunger, armour, hotbar, lives, active abilities and cooldowns, built from server data.
- **SPC-03 Spectator restrictions (1.0.0).** Stops dead players giving things away. Options to block their chat to living players and limit who they can watch, such as teammates only.
- **SPC-04 Death replay (1.0.0).** Shows the last 10 seconds before a death using a ghost figure. Players see their own, admins see anyone's.

## LIF: Lives, death and health

- **LIF-01 Lives (1.0.0).** Each player has a set number of lives (default 3). Commands and UI to give, take and set them. Can be switched off entirely.
- **LIF-02 Life colours (1.0.0).** Name colour by lives left: 3 or more green, 2 yellow, 1 red, 0 grey. Editable, in chat, name tag and tab list.
- **LIF-03 Gift a life (1.0.0).** Give a life to another player, with a confirm popup and an announcement. Can be switched off. Cannot give your last life unless a setting allows it.
- **LIF-04 Out of lives (1.0.0).** At zero: spectator, kick, temporary ban with a timer, or ghost mode, where the player can move around and make sounds but not interact.
- **LIF-05 Life and health log (1.0.0).** Every life or max heart gained or lost, who caused it and when, with an undo button for admins. Shows if someone was cloaked or disguised, with a "reveal person" button that is a separate permission.

## RUL: Server settings (change the game for everyone)

- **RUL-01 Lives per player (1.0.0).** The starting amount for LIF-01.
- **RUL-02 Max hearts (1.0.0).** Nobody can go above this, whatever they get from anywhere.
- **RUL-03 Ender Chest size (1.0.0).** 3 to 6 rows. Making it smaller never deletes items. Hidden rows come back when it is made bigger again.
- **RUL-04 Vanilla mechanics (1.0.0).** Turn off totems, ender pearls, elytra, shields, crystals, anchors, maces or chosen potions.
- **RUL-05 Mace limit and tracker (1.0.0).** Limit how many maces can exist. Crafting one, by hand or in a crafter, is blocked when the limit is reached. Shows how many there are and where each one is: container and coordinates, player inventory, Ender Chest, Void chest, item frame or on the ground.
- **RUL-06 Item limits (1.0.0).** Cap how many of an item one player can carry, such as 8 golden apples. Counts shulker boxes and bundles. Extra items stay on the ground or in the container.
- **RUL-07 Enchantment caps (1.0.0).** Max level per enchantment, lower or higher than vanilla, or ban it. Choose whether existing items are lowered or only new ones.
- **RUL-08 Recipe control (1.0.0).** Turn off any recipe from a searchable list. Crafters obey it too.
- **RUL-09 Dimension locks (1.0.0).** Lock the Nether or End until an admin opens it or until a set date, with countdown announcements.
- **RUL-10 Grace period (1.0.0).** No damage between players for a set time, with a boss bar timer. The text popup at start and end can be turned off.
- **RUL-11 World border (1.0.0).** Set the size, shrink over time, and schedule several stages.
- **RUL-12 Death and join messages (1.0.0).** Hide, edit or disguise them. Hide advancement announcements.
- **RUL-13 Name tags and tab list (1.0.0).** Hide name tags, hide coordinates on the debug screen, make the player list anonymous. Give a person a different name or skin, or leave them off the list. All of it also as commands.
- **RUL-14 Sleep, time and weather (1.0.0).** Percentage needed to skip the night, locked time, locked weather.
- **RUL-15 Settings presets (1.0.0).** Save the whole settings page as a preset such as Event or Normal SMP and switch in one click. Export to and import from a file.
- **RUL-16 Commands and cheats (1.0.0).** Turn cheats on or off, and turn single commands on or off. Mainly for singleplayer, where it can switch cheats without opening to LAN.
- **RUL-17 Message distance (1.0.0).** Chat and death messages only reach players within a range, set in chunks. A second, larger range gets a different editable message, such as "someone was killed nearby", without saying who. Off by default. Chosen roles can hear everything.

## MOD: Moderation

- **MOD-01 Freeze player (1.0.0).** They cannot move, break, place, use, attack or run commands, and see a message. They also cannot be hurt.
- **MOD-02 Block and chest logs (1.0.0).** Records who placed, broke or took what. Turn on inspect mode, look at a block and use it to open a popup with its history. Filter by player and time.
- **MOD-03 Rollback (1.0.0).** Undo one player's changes in an area over a chosen time. Shows a count to confirm first, and can itself be undone once.
- **MOD-04 Cheat flags (1.0.0).** Flags impossible reach, speed, flight and attack rate. Only tells admins, never punishes. Ignores movement caused by Omen, and pauses when the server is lagging.
- **MOD-05 Warn, mute, kick, ban (1.0.0).** With reasons, durations and a history page per player. Also logged in the admin console.
- **MOD-06 Admin chat (1.0.0).** A private channel for admins and chosen roles.

## ROL: Role extras

- **ROL-01 Temporary permissions (1.0.0).** Give a role or ability for a set time, such as Cloak 2 for 10 minutes. The timer keeps running while they are offline unless a setting pauses it.
- **ROL-02 Priority and inheritance (1.0.0).** Roles stack and higher ones win. A role can copy everything from another. Loops are refused.
- **ROL-03 Preview as player (1.0.0).** See the UI as a chosen player or role would see it. View only, with a banner and an exit button.
- **ROL-04 Loadouts (1.0.0).** Save a set of abilities and traits, then apply it to yourself, a player or a whole role at once. Can be undone.

## EVT: Event tools

- **EVT-01 Teams (1.0.0).** Colours, team chat, friendly fire toggle and a shared team chest.
- **EVT-02 Arena regions (1.0.0).** Select an area and set its rules: building, PvP, which abilities work, entering and leaving. Optional line box around it.
- **EVT-03 Arena reset (1.0.0).** Save an arena and restore it later, including chest contents. Clears dropped items and leftover mobs. Works a bit at a time so the server does not freeze.
- **EVT-04 Countdowns and titles (1.0.0).** Big titles, boss bars, countdowns and sounds for everyone or a chosen group.
- **EVT-05 Scoreboard and timer (1.0.0).** A sidebar with points, lives and time left. Players who are out turn grey but keep their place, such as 1st, 2nd, 3rd.
- **EVT-06 Random role draw (1.0.0).** Secretly give roles such as hunter or traitor, with a private title. The host can see who got what.
- **EVT-07 Inventory save and restore (1.0.0).** Snapshot everyone's inventory, health, hunger, XP, effects and position, and give it back after. Works for players who left in the middle.
- **EVT-08 Polls (1.0.0).** Clickable answers in chat and the UI, with live results.

## TST: Test tools

- **TST-01 Test dummy (1.0.0).** A Carpet bot that can be hit, or that hits back, for testing alone. Has its own UI: spawn, remove, health, armour, held item, attack rate, follow, and copy a player's gear.

---

# New in 1.1.0

## ITM: Items

- **ITM-01 Omen items (1.1.0, phase 1).** Omen can mark any vanilla item with hidden data that says what it does. Ability items, super weapons, the Totem of Null, the task book and shop items are all made this way, so there are still no new items and players without Omen can use them.
  - Each one has a name, lore, an optional enchantment glint, how many uses are left (or no limit), and who can use it: anyone who holds it (default), or only people with the permission for what is inside.
  - It cannot be changed, repaired, renamed, combined or used up in an anvil, grindstone, crafting table, smithing table, furnace, crafter, brewing stand or composter, and cannot be placed, eaten or traded to a villager. Its normal vanilla use does not happen.
  - Uses are kept on the item. When the last one is gone, the item breaks with the vanilla sound.
  - Admin page and `/omen item`: a list of saved Omen items, make a new one, change it, copy it, and give it to a player or a group. Changing a saved item also changes the ones that already exist, the next time they are used or looked at.
  - An item whose saved entry was deleted does nothing and says so.
- **ITM-02 Ability items (1.1.0, phase 1).** Turn any vanilla item into one that activates an ability.
  - Settings per item: the ability, its level and options (such as the mob for Disguise), whether it is used with right click, left click or both, limited uses (default 1) or infinite, and its own cooldown or the normal one of the ability.
  - By default the holder does not need the permission for the ability. The item is the permission. A lockdown, freeze, silence, panic hold or arena rule still stops it.
  - Costs and debuffs of the ability count, with a switch to leave them out.
  - A refused use never takes a use away. For an ability that stays on, using the item again turns it off and costs nothing.
- **ITM-03 Custom recipes (1.1.0, phase 1).** Make new recipes with vanilla items.
  - Kinds: shaped and shapeless crafting, furnace, blast furnace, smoker, campfire and stonecutter.
  - The result can be any item and amount, with a name, lore and enchantments, or any saved Omen item. An ingredient can be an item, one of several items, or a certain Omen item.
  - An editor in the UI with a 3x3 grid, item pickers, the cooking time and XP. Also `/omen recipe` with `list`, `create`, `delete`, `on` and `off`, plus `from-hand` for the result.
  - Optional limit on how often a recipe can be made in total on the server. Off by default. Shows how often it was made, with a reset button.
  - Works for players without Omen and in crafters. They show in the vanilla recipe book, in RUL-08, and follow RUL-05, RUL-06 and RUL-07.
  - A new recipe that is the same as an existing one is refused, with the name of the other one.

## SWP: Super weapons

Super weapons are Omen items. A fishing rod is the default for most of them, and any vanilla item can be picked instead. Everything about them is for the server owner to tune, so every number is a setting of the saved weapon and not a global one.

- **SWP-01 Super weapons (1.1.0, phase 2).** The page and rules that all of them share.
  - Admin page and `/omen weapon`: ready made weapons, plus copy, change, rename, delete and give. A changed copy is a new variation, so there can be many kinds of the same cannon.
  - Shared settings for each weapon: item, name, lore, uses (default 1, or infinite), cooldown (default 10 seconds), range (default 200 blocks, 500 at most), delay before it hits (default 2 seconds), breaks blocks on or off (on), broken blocks drop items (off), hurts whoever used it (on), hurts their team (off), and whether it needs a permission (off).
  - It is aimed by looking. The aim goes through air and plants up to the range. Looking at nothing, or at a place that is not loaded, refuses without taking a use.
  - Warning: a sound and a line of particles over the target during the delay, so people can run. Can be switched off for each weapon. With Omen, whoever aims also sees a circle around the area that will be hit.
  - Deaths and broken blocks count as done by whoever used it. So kills, bounties, block logs (MOD-02) and rollback (MOD-03) work.
  - It obeys arenas where building or PvP is off, a grace period, and the world border. A setting has a list of arenas where super weapons never work.
  - One server setting for the most explosives that may exist at once (default 1000). The rest wait their turn, so the server does not freeze.
  - **Ceasefire** button and `/omen weapon ceasefire`: stops every weapon and removes everything that is still in the air. The panic button does this too. Everything in the air is also removed when the server stops.
  - Uses are logged: who, which weapon and where.
- **SWP-02 Orbital strike cannons (1.1.0, phase 2).** TNT that falls from the sky on the spot that is looked at. Four ready made ones:
  - **Nuke shot:** rings of TNT that open up while they fall and go off from the middle outwards. Default 10 rings, 40 blocks radius, about 400 TNT.
  - **Stab shot:** a narrow column that digs straight down to bedrock. Default 1 block wide, 120 TNT.
  - **Line shot:** a row of TNT that goes off from the shooter towards the target. Default 60 blocks long, 5 wide.
  - **Scatter shot:** TNT spread at random over an area. Default 25 blocks radius, 80 TNT.
  - Settings: shape, amount of TNT, number of rings, radius or length, how high it starts, fuse, explosion power (vanilla 4), damage multiplier, fire on or off, and how many ticks lie between two layers.
- **SWP-03 Wither skull cannon (1.1.0, phase 2).** Fires blue wither skulls.
  - Settings: rounds in one shot (default 100, at most 1000), rounds per tick, the explosion power of each skull (default 1, up to 10), damage of a direct hit, speed, spread, and the strength and time of the wither effect (default Wither II for 10 seconds).
  - Two ways to fire: from the sky onto the target (default), or straight from the shooter in the direction they look.
  - Blue skulls break hard blocks such as obsidian like in vanilla. A switch turns that off.
- **SWP-04 Null horn (1.1.0, phase 4).** A goat horn that calls null members. See NUL-05.
- **SWP-05 Null rod (1.1.0, phase 4).** A fishing rod that calls null members with ender pearls from the sky. See NUL-06.
- **SWP-06 More super weapons (1.1.0, phase 8).** Whatever is ticked in `9 Super weapon checklist.md` and `10 Homebase checklist.md`. Phase 8 has five parts. The chat of a part gives each idea its own ID in this file with its full behaviour before it codes it. Part 1 made SWP-07 to SWP-12 and RUL-19. Part 2 made SWP-13, SWP-14 and NUL-12. Part 3 made NUL-13 to NUL-15. Part 4 made NUL-16 and NUL-17.
- **SWP-07 Ammo (1.1.0, phase 8 part 1).** A weapon can need something for every shot, such as 64 TNT or 3 wither skulls. It is taken from the inventory of whoever uses it.
  - One switch for the whole server under Settings, Super weapons: "Weapons need ammo", off by default.
  - Each weapon has its own choice next to it: like the server (default), always, or never. And its own list of what one shot costs, with items and amounts. Empty means that it costs nothing.
  - Defaults: 64 TNT for an orbital cannon, 3 wither skeleton skulls for the skull cannon, 64 arrows for the arrow storm, 8 lightning rods for the lightning storm, 8 echo shards for the Null horn, and 16 ender pearls for the Null rod.
  - Everything in the inventory and the other hand counts, but not what is in shulker boxes and bundles. Omen items are never ammo. Players in creative mode need none.
  - Without enough of it the use is refused, says what is missing, and takes nothing. A refusal for another reason takes nothing either.
  - What one shot costs is in the lore of the weapon while it counts. Giving orders with a horn or rod costs nothing.
- **SWP-08 Weapon limit and tracker (1.1.0, phase 8 part 1).** Works like the mace tracker (RUL-05).
  - Each weapon has a setting for how many of it can exist. 0 is no limit, and the default.
  - When there are that many, it cannot be given or crafted, by hand or in a crafter, until one is used up or destroyed. The answer says why.
  - A page opened from the super weapons page, and `/omen weapon tracker`: how many there are of each one, and where each one was last seen, which are the same places as for maces. `/omen weapon forget <id>` stops counting one that cannot exist anymore.
  - A copy from creative mode or a snapshot counts as one more. Nothing is ever taken away from anyone, also when the limit is made lower.
- **SWP-09 Arrow storm (1.1.0, phase 8 part 1).** Hundreds of arrows rain on the spot that is looked at.
  - Settings: arrows (default 300, at most 2000), arrows per tick (default 15), radius (default 12), height (default 40), speed, damage of one arrow (default 3 hearts), burning arrows (off), and tipped arrows: a list of potions, of which every arrow has one at random (default none).
  - Arrows are gone 2 seconds after they landed, and nobody can pick them up. They break no blocks. Burning arrows light TNT and campfires like normal ones.
- **SWP-10 Lightning storm (1.1.0, phase 8 part 1).** A fishing rod that calls lightning where its user looks, and many more bolts around that spot.
  - Settings: strikes (default 40, at most 500), strikes per second (default 10), radius (default 12), damage of one strike (default 2.5 hearts, like in Minecraft), sets fire (on), and how many of 100 strikes go for a player or mob in the area instead of a random spot (default 25).
  - The first bolt always hits the spot itself. In a cave the bolts come from the ceiling. Mobs do not turn into others, such as villagers into witches.

- **SWP-11 Nuke formations (1.1.0, phase 8 part 1).** How the TNT of a nuke lies on the ground, picked from pictures.
  - Original: clean rings (default). Rings: rings that are broken into short pieces. Double rings: the same, but twice as wide, up to 100 blocks. Flower: 16 lines from the middle outwards, a bit bent.
  - Opening a nuke in the UI shows a picture of each formation from above, made from its own numbers and all in the same scale. The picked one is marked. Under them are "Other settings", "Take one", and "Take one for one use".
  - Also a normal setting of the weapon, so it works with `/omen weapon set`.
- **SWP-12 For one use (1.1.0, phase 8 part 1).** Every super weapon can also be given as one that breaks after one use, whatever its own number of uses is.
  - It has 1 durability left and breaks like a fishing rod when it is used. In the UI it is a switch when giving a weapon, and in commands `/omen weapon give <weapon> <who> <count> once`.
  - A Null rod or horn like this breaks right away too. The army then gets its orders from `/null` and the page in the UI.
  - Every other weapon with limited uses shows how many are left as its durability as well.
- **SWP-13 Wolf shot (1.1.0, phase 8 part 2).** A fishing rod that calls a pack of angry wolves in armour that hunt whoever its user looks at.
  - Aimed at a player or mob, up to 200 blocks away: after the delay the wolves come out of smoke around that one and hunt them. Aimed at a place: they come there and hunt the closest player or hostile mob within 24 blocks.
  - When nobody is left to hunt, they go for whoever the user looks at for half a second, up to 64 blocks away. They lose track of someone who hides with Cloak 3 or in smoke, like null members do.
  - They run after their target, and come out of smoke close to it when it is more than 32 blocks away.
  - Settings: wolves (default 8, at most 50), how long they stay (default 1 minute, at most 10), health (default 10 hearts), damage of one bite (default 2 hearts), armour (on), and how much damage the armour takes until it breaks (default 64, like in Minecraft).
  - Effects: a list of any potion effects, each with a strength and a time. Default Speed II, Strength I and Fire Resistance I for 1 minute. A time of 0 lasts as long as the wolf is there.
  - They never hurt their user, or the user's team unless "hurts their team" is on. What they do counts as done by the user, so kills, grace period, arenas and friendly fire work.
  - They are never saved, drop nothing, and cannot be tamed, fed, led or possessed. A ceasefire, a panic, a server stop and the end of their time make them vanish in smoke.
  - Ammo: 16 bones.
- **SWP-14 Portal barrage (1.1.0, phase 8 part 2).** Nether portals open all around the spot that is looked at, and all of them shoot TNT minecarts at it. Meant to be very destructive.
  - The portals are scattered: on the ground and in the air, at random distances and heights, and never in rows. They never overlap, not with each other and not with those of another use. Each one faces the spot, and the ones in the air are tilted down to it.
  - They open one after the other with a sound, shoot, and break apart when all carts are out. A cart goes off when it hits a block, a player or a mob.
  - Settings: portals (default 20, at most 60), radius (default 24), height of the highest ones (default 14), carts from each portal (default 12, at most 100), ticks between two carts of the same portal (default 8), speed (default 30 blocks a second), spread of the carts around the spot (default 8), explosion power (default 6, TNT has 4), damage multiplier (default 1), and fire (off).
  - The portals are only pictures of portals, see "Portals" in `2 Architecture.md`. Nobody can go through one to the Nether, no block is changed by them, they are never saved, and nothing of them is left after a ceasefire, a panic, a server stop or a crash.
  - Where there is little room, such as in a cave, the portals are smaller and fewer. With no room at all, the use is refused.
  - Ammo: 64 TNT and 10 obsidian.

## NUL: Null

Null is an army of fake players with black skins and scrambled names that obeys whoever leads it. The idea comes from the Unstable SMP. They are bots, so everything in "Bots" in `2 Architecture.md` counts for them: they are never saved, never drop their gear, and do not count for lives, teams, polls or sleeping.

- **NUL-01 Null members (1.1.0, phase 3).** Fake players that walk, run, jump, swim, climb ladders and find their way around walls and holes.
  - Names: random and new each time, 8 to 16 characters from `a-z`, `A-Z` and `_`. Never the name of someone who has played here.
  - Skin: completely black, with every layer. Players with Omen always see it. For players without Omen, Minecraft only accepts a skin from a real account, so there is a setting for the name of an account with a black skin. Without it, they see a default skin.
  - Two ranks: soldiers and commanders. Settings for how many commanders come along (default 1 for every 10 soldiers) and the most null members on the server at once (default 50, 200 at most). The page says that many of them cost server speed.
  - Join and leave messages like real players, on by default. More than 5 at once become one message. Shown in the player list: off by default.
  - Admin page "Null" and `/omen null`: see who is here and who leads them, spawn, remove one or all, give orders, and every setting on this page.
- **NUL-02 Gear (1.1.0, phase 3).** What soldiers and commanders wear and carry, edited separately in the UI.
  - Soldiers by default: full netherite with every useful enchantment at its highest level, and netherite flow trims on all four pieces. A netherite sword, an axe, a shield, golden apples and ender pearls.
  - Commanders by default: the same, but with a white (quartz) flow trim on the chestplate. They also have a totem and enchanted golden apples.
  - Every slot can be changed: item, enchantments, trim pattern and trim colour. A button copies what the admin wears and carries.
  - Settings for how many golden apples, pearls and totems each rank has. Used up means gone until the next call. Their gear never breaks and never drops.
- **NUL-03 Soldiers (1.1.0, phase 3).** They fight like an average player.
  - Attack at full charge, go for critical hits by jumping, strafe, sprint towards the target, block with the shield sometimes, eat a golden apple below 40% health, and use the axe against a shield.
  - They spread out around a target and do not all stand in one line. They do not hurt each other or their leader.
  - They stay near their leader, come running from further away, and teleport when they are too far or stuck for 5 seconds.
  - Setting for how good they are: Weak, Normal (default), Strong and Extreme. It decides reaction time, aim, hits per second, how often a critical hit works, and how well they use items.
- **NUL-04 Commanders (1.1.0, phase 3).** Named `____`, or `____X____` with one random letter in the middle. Extreme by default, and clearly better than soldiers:
  - Reset sprint for more knockback, keep the best distance, time hits against shields, and switch between sword and axe in the middle of a fight.
  - Throw ender pearls to catch someone who runs, to get out of holes, and to save themselves from a fall.
  - Pull back to heal and come back, and use totems.
  - Lead the soldiers near them: pick one target together, surround it, and cover whoever is healing.
  - **Stasis:** when their totem pops they vanish with an ender pearl sound, and come back healed after 10 seconds, once for each call. On by default, with settings for the time and how often.
  - Every rank with a target that is hidden by Cloak 3 loses track of it. They never tell where a hidden player is.
- **NUL-05 Null horn (1.1.0, phase 4).** Blow the horn, and after 3 seconds null members appear around the user, with dark smoke.
  - Settings: how many (default 10), how many commanders (default 1), the delay, the distance around the user, how long they stay (default 5 minutes, or until they are sent away), which horn sound, cooldown and uses.
  - They attack whoever their leader attacks, and whoever attacked their leader last. The newest one of the two counts. Switches for players, mobs, and people on the leader's team (off).
  - Only as many appear as there is room for under the server limit. With no room at all, the use is refused.
- **NUL-06 Null rod (1.1.0, phase 4).** The same with a fishing rod: ender pearls fall from the sky on the spot that is looked at, up to 200 blocks away, and a null member comes out of each one where it lands. Same settings, plus the height and how spread out the pearls are. With a player as the target, they attack that player right away.
- **NUL-07 Orders (1.1.0, phase 4).** How a leader controls or stops them.
  - Orders: Follow (default), Attack (whoever is looked at), Attack everyone near (32 blocks, off for whoever may not use it), Hold here, Formation (circle, line or triangle, that turns with the leader), Stop fighting, and Send away.
  - Sneak and use the horn or rod goes to the next order and shows it above the hotbar. Holding sneak and hitting the air with it sends all of them away.
  - Also `/null <order>`, a page in the UI, pins and keys. This works without holding the item.
  - Admins can give orders to every null member, and send all of them away with one button. The panic button sends all of them away.
- **NUL-08 Totem of Null (1.1.0, phase 4).** An enchanted Totem of Undying with Curse of Vanishing. Whoever carries it anywhere in their inventory leads every null member on the server, whoever called them.
  - Stealing it, or picking it up, takes over the whole army. In a chest or on the ground nobody has it, and each null member obeys whoever called it.
  - When it pops, or its carrier dies with it, every null member stops where they are. After 3 seconds all of them die at once. It pops like a normal totem, so it saves its carrier once.
  - Only the newest one works. Making another turns the older ones into dead ones with other lore, so there is never more than one leader.
  - Settings: the delay, whether the leader changes with the totem (on), whether calling needs the totem (off), and whether it saves the carrier (on). It is in the item list, `/omen null totem <player>`, and can be the result of a custom recipe.
- **NUL-09 When a null member dies (1.1.0, phase 4).** Setting "Kicked when they die", on by default: they leave the game with a leave message and do not come back. Off: they respawn next to their leader after 10 seconds until their time is over or they are sent away. A death message is shown either way, with a switch. They also leave when their leader leaves, after 30 seconds, unless someone else has the Totem of Null.
- **NUL-10 Null raid (1.1.0, phase 4).** Admins send null members to attack a player, a team, or a place.
  - Settings: number of waves (default 3), how many in each wave, commanders per wave, time between waves, and arriving by smoke or by pearls.
  - A boss bar shows the wave and how many are left. It ends when all are dead, when every target is out or dead, or when an admin stops it. A message says who won.
  - In a raid they have no player as leader, so nobody can take it over with the Totem of Null, unless a setting allows it.
- **NUL-11 Null disguise, nickname and skin (1.1.0, phase 4).** Three things, each with its own permission. All go through IdentityService like Disguise and RUL-13.
  - **Null disguise** (`/nulldisguise`): look like a null member, with a new random name and the black skin, in chat, the tab list, the name tag and death messages. With the commander option, the name is like the one of a commander. Null members do not attack someone disguised like this until they hit first (setting, on). Hits by players do not end it by default, unlike ABL-03.
  - **Nickname** (`/nick <name>`, `/nick reset`): 3 to 16 characters, letters, numbers and `_`. The name of someone who has played here is refused, unless a setting allows it. A list of words that are not allowed.
  - **Skin** (`/skin <username>`, `/skin reset`): the skin of any account.
  - Nickname and skin stay after relogging until they are reset. Admins who see hidden players see the real name next to it. Every change is logged with the real name. A name or skin that an admin set with RUL-13 counts more than the player's own.
- **NUL-12 Leave through portals (1.1.0, phase 8 part 2).** One more order: all null members open portals, walk into them, and are gone.
  - `/null leave` for whoever leads them, `/omen null order leave` for admins and every null member there is, and in both places in the UI, as a pin and as a key. It is not part of going through the orders with sneak, because it cannot be taken back.
  - They stop fighting at once. Portals like those of SWP-14 open near them, scattered and never overlapping. Everyone runs to one, vanishes in it with a sound and particles, and leaves with the normal leave message. A portal closes when nobody needs it anymore.
  - Setting for how many null members share a portal (default 1, so everyone makes their own). There are never more than 30 at once, and then they share.
  - Whoever did not reach a portal after 15 seconds (setting) leaves anyway, in smoke. The same goes for those who find no room for a portal. Those who are in stasis or on the way here are gone right away.
  - They can still be attacked on the way, and do not hit back. A new order, a new leader or the Totem of Null does not bring them back.
  - For admins it also ends a raid.
- **NUL-13 Fighting styles (1.1.0, phase 8 part 3).** Null members with a role. A style is a set of gear, items and a way to fight, on top of the two ranks.
  - **Basic:** what soldiers always were. Netherite trims, a shield, 4 golden apples and 4 pearls, and no totem.
  - **Diver** (light blue diamond trims): takes off with an elytra and rockets, gets above its target, dives, puts its chestplate back on right before the hit, and hits with a mace. When Wind Burst throws it back up, it dives again. On the ground and under a roof it fights like the basic one. Strong by default. 32 rockets, 3 enchanted golden apples, 4 pearls and a totem. The mace has Wind Burst III and no Density, because with that one hit kills through full netherite.
  - **Archer** (green emerald trims): keeps 16 blocks away, moves to the sides, aims at where its target will be, and never shoots when someone of its own side is in the way. Takes the sword when someone gets close or the arrows are gone. A crossbow works too. 192 arrows, 4 golden apples and 4 pearls. Setting for potions on the arrows, none by default.
  - **Healer** (red redstone trims): runs to whoever of its side is below 70% of their health and throws splash potions at them, also at the leader, at their team and at itself. Otherwise it stays behind the others, and only fights when someone gets close. 16 potions with Instant Health II and Regeneration II for 5 seconds, a totem, 4 golden apples and 4 pearls. Its potions do nothing to those it does not help, so they never heal an enemy or hurt its own side.
  - **Cart user** (orange resin trims): puts a burning TNT minecart at the feet of its target, steps back, and fights with the sword until the next one. 8 carts, one every 5 seconds, which go off after 0.8 seconds. A totem, 4 golden apples and 4 pearls. Settings for power (4), damage multiplier (1), fire (off) and if they break blocks (on). A cart goes through the same rules as a super weapon: arenas, grace period, bubbles, border, the limit of explosives, block log and ceasefire. It never hurts the side of its user.
  - **How many of each:** in the settings of every horn and rod (0 at first, so horns and rods from before stay the same), when an admin spawns them, and in raids. They come on top of the basic soldiers. A ready made "Null war horn" calls 6 basic soldiers, one of each style and a commander.
  - **Commanders** can have a style too, with a setting (default Basic). They keep their own gear and everything that commanders know. They have 4 enchanted golden apples instead of normal ones, 16 pearls and a totem.
  - Everything can be changed in the UI for each style, for commanders and for the boss: every piece of gear with its enchantments and trims, now also elytra, mace and bow, how good they are, and how many of each item they carry. Gear that was saved before looks the same as before.
- **NUL-14 Black shields (1.1.0, phase 8 part 3).** Every shield of a null member is black with a white dot in the middle. It is made with banner patterns, so everyone sees it, also without Omen. A switch (on) gives them back the look that is saved in their gear.
- **NUL-15 Commander boss fight (1.1.0, phase 8 part 3).** One named commander with a boss bar, several phases, and a reward for whoever beats it.
  - Admin page and `/omen null boss start` and `stop`. It comes out of smoke where the admin is, alone or with an army that follows it. Only one at a time. A raid can have it in its last wave, with a switch at the start and in the settings (off).
  - It attacks every player who comes within 32 blocks, also those who stand still. It goes back to its place when nobody is left, and leaves when nobody was near for 5 minutes. Nobody leads it, and the Totem of Null does nothing to it or its army.
  - **Phases:** a list with how it fights in each one. Default 3: basic, diver, cart user. At most 5. Each phase has its own health, 50 hearts by default. When a phase is beaten it vanishes like in stasis, and comes back after 5 seconds with full health, all of its items, and the next way to fight. In the last phase it has effects, by default Speed I and Strength I.
  - The boss bar shows its name, the phase and its health to everyone within 96 blocks, and says when it comes back.
  - Name `____NULL____`, purple amethyst trims, 6 enchanted golden apples, 16 pearls, extreme. All of it can be changed. RUL-02 (max hearts) does not count for it.
  - **Reward:** items (default a nether star, 4 netherite ingots and 4 enchanted golden apples), experience levels (30), and a saved Omen item such as a super weapon (none). Setting for who gets it: whoever did the most damage (default), whoever hit last, or everyone who helped. What the null members, pets and wolves of a player do counts for that player.
  - It is given exactly once, and only when the last phase is beaten. Someone who is dead or offline at that moment gets it as soon as they are back, also after a restart. There is none when the boss is stopped, sent away, or leaves.
- **NUL-16 Better bot fighting (1.1.0, phase 8 part 4).** Null members of every rank and style fight smarter. How often they think of the things in this list depends on how good they are: Weak never, so they stay as weak as they were, Normal 40% of the time, Strong 75%, and Extreme always.
  - **Danger:** they run from burning TNT, burning TNT minecarts and creepers that are about to explode, when those are closer than 6 blocks, and step out of fire and lava also in the middle of a fight. What cannot hurt them, such as a cart of their own side, does not scare them.
  - **Arrows:** when someone more than 6 blocks away aims at them with a bow, a crossbow or a trident, they hold up their shield until the shot is over, for 2 seconds at most. Without a shield, and after those 2 seconds, they run in zigzag.
  - **From above:** when their target comes down on them, such as with a mace, they step aside at the last moment.
  - **First hit:** they jump while they run up to someone, so that the first hit of a fight is a critical one.
  - **Edges:** they do not fight with their back to a drop of 3 blocks or more or to lava, and walk around their target instead. When their target stands in front of one, they push them down.
  - **Wasted hits:** someone who was just hit is safe for half a second in Minecraft. They wait for the end of that, so that a group does much more damage together.
  - **Healing:** they get away from whoever hits them for up to 1.5 seconds before they eat, and do not wait for low health when nobody is close: then they eat below 65%.
  - **Being hit:** they change the side that they move to, and jump at the right moment to be pushed back less.
- **NUL-17 Moves that bots learn (1.1.0, phase 8 part 4).** Show a move once, and null members do the same in a fight, such as taking off with an elytra, diving and hitting with a mace.
  - **Recording:** `/omen moves record` starts it, and the same command or `/omen moves stop [name]` ends and saves it. `/omen moves cancel` throws it away. Can be on a key or a pin. The target is whoever the admin looks at, and otherwise the closest test dummy, bot, or anything else that is alive, up to 48 blocks away. Works without Omen.
  - It starts with the first thing that the admin does. Time without doing anything at the end is left out, and so is walking away after the last hit. The bar above the hotbar shows the time and the hits. Longest time 20 seconds (setting, up to 1 minute). It ends by itself when the target dies or is gone, and is thrown away when the admin dies.
  - What is saved: where the admin is, seen from the target, where they look, jumping, sneaking, sprinting, what they hold, every hit with its charge and how deep they fell, putting on elytra and chestplate, gliding, rockets, ender pearls with where they land, throwing, eating, blocking and shooting, all with their time. Never places in the world. What bots cannot do is left out: blocks, buckets, Omen items, and flying in creative mode.
  - **Playing:** a bot moves by the normal rules of the game and never gets teleported. It follows the recorded way around its target of now, also when that one moves, aims at them for every hit, throw and shot, and waits a moment when it is not close enough yet. A good bot hits more often than a weak one, like always.
  - It stops when the target is gone, when it is too far from the recorded way, when a hit is not possible, when an item is missing, or when something is in the way. Then the normal way to fight goes on. With an elytra it glides down first.
  - **When:** only when it has all items for it, when the start is like in the recording (3 blocks closer or further away, 2 blocks higher or lower, and also on the ground or in the air), when it has at least 30% of its health, and when there is room for the whole way. If not, it tries the same move mirrored. All of these numbers are settings of the move.
  - **How often:** settings for each move. 40% of the times that it would fit, at most once every 2 seconds, and at least 15 seconds between two uses by the same bot.
  - **Who:** which ranks (soldiers, commanders, the boss), which styles, and single bots by name who can use it whatever their rank is. Everyone at first. The page shows what a move needs, and who of them has all of it.
  - **Items for it:** a setting gives everyone who may use a move the items for a number of uses when they arrive, the same ones that were used in the recording (0 at first, so that nobody gets something by itself).
  - **Page and commands:** admin page "Learned moves" and `/omen moves`: record, try, rename, copy, change, delete, and switch on and off. The start and the end can be cut off with two settings, without losing them.
  - **Try:** a bot appears next to the closest test dummy, or a new one, plays the move once, and leaves. It has everything that the move needs. A message says how many hits it had, how much damage they did, and why it stopped if it did.
  - Moves are saved with the world, one file for each, and can be exported to and imported from `config/omen/moves`, like presets. At most 100. One switch for the whole server turns all of them off.

## New abilities

They get all the shared extras from the top of this file.

- **ABL-12 Size Shift (1.1.0, phase 5).** Shrink or grow until it is switched off. Level 1: 75% size. Level 2: half size. Level 3: any size from a quarter to 3 times, given as an option. The size changes smoothly within half a second.
  - Health changes a bit with it. Default: 1 heart less at 75%, 2 less at half, 3 less at a quarter, 1 more at 1.5 times, 2 more at 2 times and 4 more at 3 times, with a setting for how strong it is. The same share of health stays, so growing never heals. RUL-02 still counts.
  - Growing where there is no room is refused, or stops at the largest size that fits.
- **ABL-13 Possess (1.1.0, phase 7) (Client).** Go inside the mob that is looked at, up to 10 blocks away, and control it.
  - Level 1: passive mobs, 20 seconds. Level 2: also hostile mobs, 40 seconds. Level 3: also large ones such as ravagers and iron golems, 60 seconds. The times are defaults of the time limit.
  - Mobs with a name tag can never be possessed. Neither can the Ender Dragon, the Wither, pets of someone else, mobs that someone rides, or NPCs. Setting for a list of mobs that are not allowed. The Warden is on it by default.
  - The user sees through its eyes and moves it with the normal keys: walk, sprint, jump, swim, and fly for mobs that fly. It moves at its own speed.
  - Left click is its attack. Right click is what it is known for: a creeper explodes, a skeleton shoots, a blaze and a ghast throw fire, an enderman teleports, a spider climbs, a ravager roars, an iron golem throws things up, a sheep eats grass. Mobs without one do nothing with it. A creeper that explodes puts the user back alive.
  - The user's body is gone while they are inside, and only the mob can be hurt. When it dies, the user appears there and loses 3 hearts (setting), but does not die from it. Sneaking for one second gets out.
  - The mob keeps its health, and goes back to being itself afterwards. Its health and the time left show on the HUD. A mob with the user inside does not disappear by itself.
- **ABL-14 Smoke Bomb (1.1.0, phase 6).** Throw a cloud up to 16 blocks far, or drop it at the feet while sneaking. Level 1: 3 blocks radius for 6 seconds. Level 2: 5 blocks for 10. Level 3: 7 blocks for 15.
  - Nobody can see the name tags of players inside, and X-Sense, Tracker and mobs cannot find them.
  - Whoever is inside only sees 2 blocks far. With Omen it is thick fog, without Omen it is the blindness effect. A setting lets the user and their team see through it. Off by default.
- **ABL-15 Bubble Shield (1.1.0, phase 6).** A dome around the place where it is used. It stays there. Level 1: 3 blocks radius, 5 seconds, takes 20 damage. Level 2: 4 blocks, 8 seconds, 40 damage. Level 3: 5 blocks, 12 seconds, 80 damage.
  - Hits, projectiles, potions and explosions from outside do not go in. What it stops is taken off its strength, and at zero it bursts with a sound. Blocks inside are safe from explosions too.
  - Everyone can walk in and out. Attacks between two people inside work. Attacks from inside to outside work too, with a switch.
  - Heals the user and people on their team who are inside, half a heart every 2 seconds (setting, never above RUL-02).
  - Super weapons are stopped the same way, and usually break it fast.
- **ABL-16 Silence (1.1.0, phase 5).** The next player the user hits cannot use any ability for 5, 10 or 15 seconds. They see a message with the time left. Ability items count as abilities, traits do not. A setting also ends the abilities that are on, off by default. Waiting for the hit works like Freeze Touch. A second silence starts the time over and does not add up. It cannot be used on the owner.
- **ABL-17 Mimic (1.1.0, phase 5).** Copy one trait from the last player the user hit in the last 60 seconds, for 30, 60 or 120 seconds.
  - Setting: random (default), or the user picks from a list. The list shows which traits that player has.
  - The copy has the level that the other player has, but not above the level of Mimic. The other player keeps their trait. A trait the user already has at the same level or higher is not offered.
  - Refused without cost when that player has nothing to copy. Traits that need Omen are not offered to a user without it.
- **ABL-18 Mob Command (1.1.0, phase 6).** Hostile mobs near the user ignore them, and then attack whoever the user attacks.
  - Level 1: 8 blocks, 5 mobs, 20 seconds. Level 2: 16 blocks, 10 mobs, 40 seconds. Level 3: 32 blocks, 20 mobs, 60 seconds. New mobs that come near join until the number is full.
  - They leave the user's team alone too. Hitting one of them makes that one angry again. Not the Ender Dragon, the Wither, null members or a possessed mob. The Warden only at level 3.
  - Afterwards they forget who they were told to attack.
- **ABL-19 Trap Rune (1.1.0, phase 6).** Place a hidden rune on the block that is looked at. It sets off once when someone steps on it, and is gone after that.
  - Effects, chosen when it is placed. From level 1: slow, glow and alarm (a loud bell, and the owner is told where). From level 2: also poison and launch (thrown up in the air). From level 3: also a small explosion that breaks no blocks.
  - At most 1, 3 or 5 runes at once. The oldest one goes when there are too many. They stay for 10 minutes. Settings for the strength and time of each effect.
  - Setting for who sees it: only who placed it (default), or their team too. It is a small ring of particles for them, and nobody else's game is told that it is there.
  - The one who placed it and their team do not set it off. Mobs do not either, unless a setting allows it. It goes away when its block is broken.
- **ABL-20 Recall Mark (1.1.0, phase 5).** `/recall set` places one mark, and `/recall` teleports back to it. Placing it is free, going back costs the cooldown (default 60 seconds).
  - Level 1: up to 100 blocks away. Level 2: any distance in the same dimension. Level 3: any dimension, and `/recall with <player>` brings one teammate within 5 blocks, who has to accept.
  - The mark stays until a new one is placed, 30 minutes are over (setting) or the user dies. The user sees it as a few particles. A warm up of 1 second, ended by damage. The rules of Homes for blocked places, arenas and dimension locks count too.

## New traits

- **TRT-12 Long Reach (1.1.0, phase 5).** Reach further for blocks: 1, 2 or 3 blocks more. Hits on players and mobs do not reach further. The cheat flags know about it.
- **TRT-13 Iron Stomach (1.1.0, phase 5).** Level 1: any food is safe, so rotten flesh, raw chicken, spider eyes, pufferfish, poisonous potatoes and suspicious stew never give a bad effect. Level 2: food also fills 50% more. Level 3: food also gives a small effect, Regeneration I for 5 seconds by default (setting). At every level, an enchanted golden apple fills hunger and saturation completely.
- **TRT-14 Night Creature (1.1.0, phase 5).** At night 10%, 20% or 30% more damage and 5%, 10% or 15% more speed. In direct sunlight 10% less damage and 5% less speed at every level. In the shade, in rain, and in the Nether and End nothing changes. Follows RUL-14 when the time is locked.
- **TRT-15 Lucky (1.1.0, phase 5).** Better fishing and loot chests, with 1, 2 or 3 points of vanilla luck and a 10%, 20% or 35% chance of one more roll in a loot chest that is opened for the first time. When enchanting at a table, a 15%, 30% or 50% chance that the best offer gets one more enchantment or one level more, never above vanilla or RUL-07.

## WLD: World and creatures

- **WLD-01 Loot editor (1.1.0, phase 9).** Change what mobs, blocks and structure chests drop.
  - A searchable list with the tabs Mobs, Blocks and Chests. Each entry can be: normal (default), normal plus extra, or replaced.
  - Every extra or replacing drop has an item (vanilla or a saved Omen item), an amount from and to, and a chance in percent. Optional: only when killed by a player, and more with Looting or Fortune.
  - A "Try" button rolls it 100 times and shows what would drop, without giving anything. Reset for one entry and for everything.
  - Chests that were already opened do not change. Scavenger and Lucky work with the changed drops. Also as `/omen loot`.
- **WLD-02 Mob tuning (1.1.0, phase 9).** For each kind of mob: health, damage, speed, size and how often it spawns, each as a percentage of vanilla (default 100).
  - Health 10 to 2000, damage 0 to 1000, speed 10 to 300, size 25 to 400, spawning 0 to 500. 0 for spawning means that it never spawns naturally.
  - Mobs that are already there change too, with the same share of health. Going back to 100 makes them completely normal again.
  - Spawning is only about natural spawning. Spawn eggs, spawners and commands always work, with a switch for spawners. More than 100 still follows the vanilla mob limit, and the page says so.
  - Damage covers hits, arrows and explosions of that mob. Bots, null members and NPCs are not in the list. A mob that is possessed or changed by Size Shift is not affected twice.
- **WLD-03 NPCs (1.1.0, phase 11).** Player shaped figures that stand somewhere and do something when they are clicked.
  - Set with the UI or `/omen npc`: name, skin of any account, or the null skin, pose, what they wear and hold, size, looks at players who are near (on), and a second line under the name.
  - When clicked, one or more of: say lines in chat (only to whoever clicked), open a shop, open the secret task book, open a page of Omen, or run commands. Left and right click can do different things. A cooldown per player, 1 second by default.
  - Commands run as the player who clicks, or as the server. "As the server" can only be set by someone who could run that command themselves, and is in the audit log. `{player}` becomes the name.
  - They cannot be hurt, pushed or moved, make no sounds, and are back after a restart. They work for players without Omen.

## SOC: Players and social

- **SOC-01 Player profile page (1.1.0, phase 10).** `/profile [player]`, or click a player in the UI: skin, lives, kills, deaths, kills per death, playtime, first and last time here, roles, team, points, event wins, and how often they were boogeyman once that session is over.
  - Playtime, deaths and player kills start with what vanilla already counted. The rest counts from this version on.
  - A setting for each line says who can see it: everyone, only the player and admins, or only admins. Default everyone, except roles and last time here, which are only for admins.
  - It never tells that a hidden player is online, and someone with a disguise or nickname does not lead to their real page. Without Omen it is a chat message.
- **SOC-02 Leaderboards (1.1.0, phase 10).** Choose which stats have a leaderboard: kills, deaths, playtime, lives, points, event wins, longest life, mobs killed, blocks mined and bounties claimed.
  - `/leaderboard [stat]` and a page in the UI with 10 on each page and the player's own place.
  - As floating text: an admin places one with a stat, how many places (default 10), title, colours, size, and whether it turns to whoever looks. It updates every 10 seconds, and works without Omen. Moving, changing and deleting it is in the UI.
  - Settings to leave out players, roles, and people who were not here for a number of days.
- **SOC-03 Ping marker (1.1.0, phase 10) (Client).** Point at a spot and press a key (default `V`), and teammates see a marker with the distance and who made it, through walls, for 8 seconds, with a sound.
  - On a block it stays there. On a mob or item it follows it. On a player it follows them as well, but never when they are hidden, and it ends when they get hidden. Pressing twice makes it a red danger marker.
  - Range 100 blocks. At most 1 each second and 3 at once for each player. Teammates without Omen get particles and a chat line. Without a team, a setting decides who sees it: nobody else (default), or everyone within 32 blocks.
- **SOC-04 Safe trade screen (1.1.0, phase 10).** `/trade <player>`, then the other one accepts within 30 seconds. One chest menu (UI-18) for both, with each player's side, and the other side can only be looked at.
  - Both press accept. Any change takes back both accepts, and there is a wait of 3 seconds before accepting again, so nobody can swap something at the last moment.
  - Leaving, dying, getting hurt, closing, or moving more than 10 blocks apart (setting) gives everything back. With a full inventory, what does not fit is dropped at their own feet. Item limits (RUL-06) count, and a trade that would break them is refused.
  - Saved like the Void chest, so a crash loses and doubles nothing. Every trade is in a log for admins. Works without Omen.

## New event tools

- **EVT-09 Event builder (1.1.0, phase 13).** Build an event from steps, save it, and run it again with one click.
  - Steps can be added, moved, copied, changed and switched off in the UI. Each one has a "for whom" like the other event tools, and starts after the one before it is done, at the same time, or after a number of seconds.
  - Steps: save everyone's things (EVT-07), teleport players, countdown, title or sound, use a settings preset or change single settings, give a loadout, give items or Omen items, clear inventories, set teams (picked, or split evenly at random), role draw, sidebar on, start timer, grace period, border, reset an arena, change arena rules, start a null raid, start a boogeyman, give secret tasks, give points, run a command, wait for a time, wait for the host, wait for a winner, and give everything back.
  - Teleporting has one or many places. Places are added by standing there. With many: everyone to a random one, one player on each, or one place for each team. Moving can be locked until the next countdown is over.
  - A winner is found by: the last player left, the last team left, first to a number of points, first to reach a place, most points when the timer ends, or the host picks. Whoever wins gets a title, points and rewards that are set, and an event win on their profile.
  - Before it runs, it shows who takes part and what is wrong, such as an arena without a saved copy. Someone who joins later is a spectator or stays out of it (setting).
  - The host page has Start, Pause, Next step, Skip and Stop. Stop always runs "give everything back" and puts changed settings and arena rules back.
  - After a crash or restart the event does not go on. Everything is given back, and the host is told. Nobody gets anything twice.
  - Export to and import from a file, like the presets.
- **EVT-10 Session manager (1.1.0, phase 12).** Sessions like the episodes of a Life series.
  - Start, pause, continue and end it. Settings: how long (default 2 hours), a break (default 10 minutes, after 1 hour, or off), warnings before the end (default 30, 10, 5 and 1 minute), and the number and name of the session, which goes up by itself.
  - The time left can be shown in a boss bar or the sidebar. Warnings and the start and end have a title and a sound, all editable.
  - During a break and a pause, nobody can move or be hurt (setting), and time of day and the timers of Omen that belong to the session stand still.
  - Outside of a session: play as normal (default), nobody can move, or only chosen roles can join. At the end, players can be kicked with a message (off by default).
  - Goes on where it was after a restart, paused. History page: when each session was, how long, and who was there.
- **EVT-11 Boogeyman (1.1.0, phase 12).** A secretly chosen player must kill someone before the session ends.
  - Settings: how many (default 1, or a random number from and to), when they are chosen (default 5 minutes after the start, with a countdown for everyone), who can be chosen (roles, and not whoever only has 1 life left by default), and not the same person twice in a row (on).
  - Everyone gets a title "You are..." with "the Boogeyman" or "NOT the Boogeyman". Only the player sees their own.
  - Cure: a kill on another player by any means that counts as theirs. Settings: kills on teammates count (off), and kills on other boogeymen count (on). They are told that they are cured, and it can be announced without a name (off).
  - Not cured at the end: loses 1 life (default), a number of lives, drops to 1 life, loses max hearts, or nothing. With an announcement that can be switched off. Someone who is not online at the end is punished when they join, unless a setting lets them off.
  - The host picks by hand or at random, can cure and take back, and only sees who it is after pressing Show. Works without a session too, with a time of its own.
- **EVT-12 Secret tasks (1.1.0, phase 12).** Give each player a private task from a list that is completely editable.
  - A task has: a text, how it is checked, how hard it is, how likely it is to come up, rewards, and what happens when it fails. A set of ready made ones comes along, and all of them can be changed or deleted.
  - Checked by an admin: the player presses "I did it" in the book, and admins get a message with Pass and Fail.
  - Checked by Omen, without an admin: hand in items (such as 50 of something), kill a number of a mob, kill a player or a certain player, mine or craft a number of something, reach a place, walk a distance, eat something, get an advancement, or stay alive for a time.
  - Handing in items: the book has a Yes button. It counts the items, takes exactly that many, and gives the reward at the same moment. With too few it says how many are missing and takes nothing. Named and Omen items are never taken unless the task asks for them.
  - The task is in a written book that Omen gives, which only its owner can read. `/task` opens it again when it is lost. It works without Omen.
  - Rewards and punishments: hearts, lives, points, items, Omen items, XP, an ability or trait for a time, or a command.
  - Give them from the UI, an event, an NPC, or at any time from the console with `/omen task give <who> [task or random]`. Also `pass`, `fail`, `take`, `reroll`, `list` and `show`. At most one task for each player at a time by default (setting up to 5). Never the same one twice for a player until all were used.
  - A time limit for each task, or until the session ends. Settings for telling everyone the result, and for one reroll for each player.
- **EVT-13 Points shop (1.1.0, phase 11).** Spend event points (EVT-05).
  - Any number of shops, each with a name, an icon and what is in it. What can be sold: items with name and enchantments, Omen items and super weapons, hearts, lives, and an ability or trait at a level, for a time or for good.
  - Each thing has a price, a stock for everyone, a limit for each player, and a time after which the stock is full again (off). Also for whom it is: everyone, roles or a team.
  - How players get there is a setting, and more than one can be on: the command `/shop [name]` (on), an NPC, an Omen item that opens it, and a tab in the UI. Shops can be closed, or only open during a session or event.
  - Every player has points to spend next to their score, and both go up together. Buying only takes from the points to spend, so nobody loses their place in the sidebar. A setting makes it one number.
  - Hearts and lives follow RUL-02 and LIF rules, and are in the life log. Nothing is taken when the player has no room or already has what is sold. A chest menu (UI-18), so it works without Omen, and what is shown in it can only be clicked and never taken. Every sale is logged, and an admin can undo it.
- **EVT-14 Bounties (1.1.0, phase 11).** Put items on a player's head.
  - `/bounty <player>` opens a chest to put the reward in. `/bounty list` and a page show who has one, what is in it, and who placed it.
  - Whoever kills them gets everything, also when more than one player added something. What does not fit waits for `/bounty claim`. Kills by teammates and by the one who placed it do not count (setting).
  - Settings: stay anonymous (allowed), announce new and claimed bounties (on), the shortest and longest time (default 7 days, then the items go back), a wait of 10 minutes between two on the same player, and taking it back early (off).
  - A bounty never tells where someone is or if a hidden player is online. If the kill was done with Cloak 3, the announcement uses the random name. Saved like the Void chest, so a crash loses and doubles nothing. Null members and other bots cannot claim or have one.

## SKL: Skill tree

Players unlock abilities and traits and make them stronger in a tree that admins design. Nothing about it is fixed: which skills there are, how they look, how they are connected and what they cost.

- **SKL-01 Skill tree screen (1.1.0, phase 14) (Client).** A large map of skills that can be moved and zoomed, opened from the Abilities and Traits tabs, with `/skills`, a pin or a key. Abilities and traits are in it together.
  - A skill is an ability, a trait or a tool with one step for each level that can be reached, an amount of extra hearts, or only a point that connects others. Lines show what has to be unlocked first.
  - Each one shows its icon, name, level, and if it is unlocked, can be bought, or is locked, and why. Clicking it shows what it does at every level, the price, and the goals with how far the player is. Unlocking asks first.
  - The skill tree is off until an admin switches it on, because new players have no abilities by default. While it is off, nothing that was unlocked works, and nothing is lost.
  - The top shows the unlock tokens the player has. Unlocking has a vanilla sound and a short animation along the line.
  - What someone has unlocked is a permission of its own kind, next to roles. It never takes anything away that a role gives, and a "deny" set on the player still wins. Lockdown stops it like everything else.
  - Without Omen, `/skills list`, `/skills info <skill>` and `/skills unlock <skill>` do the same in chat.
- **SKL-02 Unlock tokens (1.1.0, phase 14).** What skills are paid with. Each player has a number of them, and there is an Omen item for it: an emerald with an enchantment glint by default, and any other item can be picked.
  - Using the item adds one token. A setting lets players take tokens out as items again to trade them. Off by default.
  - Players start with some (default 2), and pick their first skills with them. Changing this later does not give more to players who were here already, with a button that does.
  - More tokens come from goals (SKL-04), secret tasks, the points shop, the event builder, loot, custom recipes, and `/omen skills tokens` with `give`, `take`, `set` and `get` for a player or a group.
- **SKL-03 Prices (1.1.0, phase 14).** Every step of every skill has its own price. Default 1 token to unlock level 1, 2 for level 2 and 3 for level 3.
  - Optional: XP levels, points or items on top of the tokens.
  - A price can change with how many skills the player has already: the same (default), a fixed amount more for each one, a percentage more for each one, or a list of prices that is typed in. Can also count only skills in the same branch. There is a highest price, and tokens are always whole numbers, rounded up.
  - The screen shows the price for that player right now. The server works it out again at the moment of buying, takes the price and gives the skill in one step, and refuses when the price has changed since the screen showed it.
- **SKL-04 Goals (1.1.0, phase 14).** Goals can be needed before a step can be bought, can unlock it by themselves without a price, or can give tokens.
  - Kinds: player kills, mob kills, time alive without dying, playtime, event wins, sessions survived, points, secret tasks passed, bounties claimed, blocks mined, and times that an ability was used.
  - A goal counts from the beginning, or only from when the step before it was unlocked. Several goals can be needed together, or one of them can be enough.
  - A goal that gives tokens can count once, or again and again, such as 1 token for every 3 kills. A setting stops kills on the same player from counting more than once in 10 minutes. Kills on teammates and bots never count.
- **SKL-05 Losing levels (1.1.0, phase 14).** Off by default. On death, a player can lose one level of a random skill, of the skill they bought last, of the most expensive one, or some tokens.
  - Settings: chance, only when killed by a player, whether the killer gets a token, and skills that can never be lost. A level that others in the tree need takes no other skill away, it only has to be bought again before going on.
  - Nobody loses anything from a death during an event that gives everything back, unless a setting says so.
  - Respec: players can give back all of their skills for a part of the tokens (default 50%), if it is switched on. Admins can always reset one player or everyone, with or without giving the tokens back. Every reset can be undone.
- **SKL-06 Skill tree creator (1.1.0, phase 15) (Client).** Admins build the tree on the same map that players see.
  - Add a skill by right clicking a free place, drag it, and connect it by pulling a line from one to another. Snap to a grid, select several at once, copy, delete, and undo and redo with `Ctrl + Z` and `Ctrl + Y`.
  - For each skill: what it gives and up to which level, name, text, icon, size, shape and colour, prices, goals, which skills are needed first (all of them, or one of them), skills that lock each other out, and for which roles or teams it is.
  - Skills marked as a start need nothing before them. A setting has how many of those a player can pick in total.
  - For the whole tree: name, background (any block texture), colours of the lines, and branches with a name of their own. More than one tree is possible, such as one for each event, with who can use which.
  - Work goes on in a draft that only admins see. A **Try** button shows it as a new player with as many tokens as wanted, without changing anything. **Publish** checks it first and shows problems, such as a skill that nobody can reach or a circle, and makes it the real one.
  - When a published change removes a skill or makes it cost something else, players keep what they have (default), or get their tokens back. The last 10 published versions are kept and can be brought back.
  - Comes with a ready made tree of all abilities and traits, sorted into Stealth, Movement, Combat, Senses and Survival. New ones can be added to it with one button. Export and import as a file, like presets.
  - Two admins can not change the same draft at the same time. The second one is told who is working on it, and can look.
- **SKL-07 Icons (1.1.0, phase 15) (Client).** The icon of a skill is chosen from a searchable list with tabs: any item or block, a player head by typing a username, a potion effect, or another texture that is in the game, such as mobs, paintings and particles.
  - Textures come from the game of each player, so resource packs change them too. One that somebody does not have shows the normal icon of the skill.
  - Heads are looked up once by the server and kept with the tree, so they also work when the lookup is down later.

## New server setting

- **RUL-18 Maintenance mode (1.1.0, phase 16).** Only chosen roles can join. Admin page and `/omen maintenance`.
- **RUL-19 Anvil dupe (1.1.0, phase 8 part 1).** An old bug as a feature, for anarchy servers and fun. Off by default, under Settings, Items and recipes.
  - When an anvil breaks while someone takes something out of it, renamed, repaired or combined, and their inventory is full at that moment, there is a chance of 10% (setting) that the item exists twice. The copy falls out of the broken anvil.
  - The copy is exactly the same, also with what is in a shulker box. Players in creative mode never break anvils, so it does not work for them.
  - It never makes more maces or super weapons than their limits allow. Omen items cannot go into an anvil by themselves. A second Totem of Null from a shulker box is a dead one, like every copy of it.
  - Settings: which roles (default Admin), the message for everyone who is refused, the text in the server list, and a time after which it ends by itself (off). The owner can always join.
  - Switching it on does not kick anyone. A **Kick** button kicks every player who is online and has none of the chosen roles, with the message. It asks first and shows who and how many. Another switch does this by itself 30 seconds after a warning (off).
  - Stays on after a restart, and admins see a reminder when they join. A temporary role counts while it lasts.
  - The list only names hidden players for admins who see them. The others get the number without names.

## New in the interface

- **UI-17 First time guide (1.1.0, phase 16) (Client).** A short tour that starts the first time someone opens Omen, and small tutorials for each part.
  - Each step darkens the screen, lights up one part, and explains it in a small box with Back, Next and Skip, and "3 of 8". Arrow keys and Escape work too. It opens the right tab or page by itself and scrolls to the part.
  - Contextual tutorials: the first time a page is opened, such as Roles, Settings, Arenas, Super weapons, the Event builder or the skill tree, a short one offers itself in the corner. It never starts by itself in the middle of something.
  - A `?` button on every page plays its tutorial again. The Interface page has: hints on or off, start the tour again, and forget what was seen.
  - It only shows what that player has access to, so a normal player gets a short one and the owner the whole one. During a tour nothing is really changed on the server.
  - Hints also show once in the game for things that are easy to miss, such as the dash key after getting Dash. Saved in `client.json`.
- **UI-18 Chest menus (1.1.0, phase 10).** Some screens of Omen are a chest or double chest with items in it, so that they work without Omen, such as the points shop. The items in them are buttons, and nobody can ever take one out.
  - A left or right click on a button only does what the button is for: open another page, buy, change something, or nothing. Left and right can do different things, and the lore says which.
  - Every other way to move an item does nothing: shift click, number keys, the key for the other hand, double click, dragging, dropping with Q or by clicking outside, and the middle click in creative mode. Nothing can be put in either, and the player's own inventory below stands still while the menu is open.
  - The server decides. After every click the game gets the whole screen again, also what is on the cursor and in the other hand, so that no item seems to be there that is not.
  - Every button is marked with hidden data. If one gets out anyway, such as through another mod, it is deleted as soon as it is in an inventory, on the ground or in a container.
  - Slots for real items, such as the own side of a trade or the reward of a bounty, are a different kind of slot in the same screen. Only those can be used normally, and a screen says which ones they are.
  - Used by the trade screen (SOC-04), the points shop (EVT-13), bounties (EVT-14), and every later screen that is a chest with buttons.
