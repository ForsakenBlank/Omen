# Features

Every feature that will be in Omen 1.0.0. The number in brackets is the phase that builds it.

**(Client)** means the player using it needs Omen on their own game.

**Shared extras.** Every ability and trait gets all of these from the framework, so they are not repeated below: levels, settings, optional debuffs (CORE-08), cooldown, duration, charges and costs (CORE-09), per level permissions, pinning, a custom name and icon, a command, and reset to defaults.

**Numbers.** Every number below is a default that can be edited, unless it says "fixed".

---

## CORE: Foundation

- **CORE-01 One jar and client mode (1).** The same jar runs on a server, a client and in singleplayer. When a player joins, the server and client tell each other their Omen version. Server setting `client mode`: *Everyone needs Omen* kicks players without it and explains why. *Optional* lets them join, lets them use commands they are permitted to, and refuses client only features with a clear message.
- **CORE-02 Owner (1).** The owner is one UUID in the code. The owner always has every permission and level, and cannot be locked down, frozen, banned or edited by anyone else. The singleplayer host and the server console count as owner.
- **CORE-03 Roles and permissions (1, UI in 3).** Create, rename, colour and delete roles, and add people to them. Every feature, settings page and admin tool has its own permission. The owner can give others the right to manage roles. Nobody can grant something they do not have themselves.
- **CORE-04 Access by level (1, UI in 3).** Levels are picked separately, so a role can have level 2 only, levels 1 and 3, or all of them.
- **CORE-05 Use or edit (1, UI in 3).** For each feature, choose whether the person can only use it, or can also change its settings for themselves.
- **CORE-06 Lockdown (1, UI in 3).** Instantly stops a chosen player from using anything in Omen and turns off everything they have active. Stays on through relogging until removed.
- **CORE-07 Reset to defaults (1, UI in 3).** Every setting has a reset button. So does every group, page, feature, and the whole settings page. Group resets and larger ask for confirmation.
- **CORE-08 Debuffs (1, UI in 3).** Any ability or trait can have one or more debuffs, off by default. Types: hunger points, health, XP, items, or any potion effect including positive ones, with strength and duration. Each one can happen on use, every second while active, or when it ends.
- **CORE-09 Cooldowns, charges and costs per role (1, UI in 13).** Each ability can have a cooldown, a time limit, a number of charges that refill, and a cost in XP levels, items or hunger. Every one of them can be different per role or per player.
- **CORE-10 Panic button (1).** One command turns off every ability for everyone and makes everyone visible again. Optional hold, which keeps abilities disabled until it is released. Needs confirmation in the UI but not as a command.
- **CORE-11 Audit log (1, UI in 3).** Records every admin command, permission change and settings change, including the owner's: who, when, what it was before and after. Cannot be edited or cleared in game.
- **CORE-12 Admins get everything (1).** A built in Admin role starts with every feature at every level.
- **CORE-13 Vanilla sounds (all).** Every sound used is a vanilla one.
- **CORE-14 Singleplayer (all).** Everything works in singleplayer and on a LAN world wherever it makes sense with one player.

## UI: Interface (Client)

- **UI-01 Omen screen (2).** Opened with a key (default `O`) or `/omen`. Tabs: Home, Console, Abilities, Traits, Server settings, Admin. Tabs a player has no access to are not shown.
- **UI-02 Home and pins (2).** Pin any tool, ability, trait, command or settings page. Drag to move. Includes an auto organise button.
- **UI-03 Pin settings (2).** Right click a pin, then Settings, to set its default (for example Cloak 2) or choose "ask me each time", which shows a popup to pick the level or option.
- **UI-04 Create a command pin (2).** Right click an empty space, then Create new, then Command. Right click it, then Settings, to change the command it runs.
- **UI-05 Name and icon (2).** Every pin can be renamed and can use any Minecraft item as its icon, chosen from a searchable list. The item is never given to the player.
- **UI-06 Console (2).** Type a command to run any tool without using the tabs. Shows output history. Includes autocomplete, up arrow history and clear error messages.
- **UI-07 Mini command line (2).** A small console that can be pinned to any side or corner of Home, and shown on the game HUD.
- **UI-08 Search bar (15).** Finds any tool, setting, player or page from anywhere in the UI.
- **UI-09 Custom keybinds (15).** Bind any ability, level, command or macro to a key, including with Ctrl, Shift or Alt.
- **UI-10 HUD editor (15).** Drag cooldown icons, active ability indicators and the mini command line anywhere on screen, and scale them.
- **UI-11 Home layouts (15).** Save several pinned layouts such as Admin, Event and Building, and switch between them.
- **UI-12 Folders (15).** Group pins in a folder with its own name and icon.
- **UI-13 Macros (15).** A pin that runs several commands in order with delays between them. Stops if the player leaves or presses stop.
- **UI-14 Themes (15).** Accent colour, transparency and UI scale.
- **UI-15 Recent and favourites (15).** A strip on Home with the last tools used, plus starred ones.
- **UI-16 Debug overlay (15).** Shows active abilities, cooldowns, charges, roles, permission levels and current debuffs.

## ABL: Abilities

- **ABL-01 Cloak (4).** `/cloak` toggles. With no level given it uses level 3.
  - Level 1: the invisibility effect with no particles. Armour still shows, like vanilla.
  - Level 2: also hides armour, held items and all particles, including footstep particles when not crouching. Chests, tripwires and pressure plates still react normally.
  - Level 3: fully invisible. Other players' games are not told the player exists. Containers open for the user with no sound and no lid movement. Tripwires, pressure plates and sculk do not react. Their name in chat, and in the death message when they kill someone, is replaced by 20 random characters from `A-Z`, `a-z` and `_`, new each time.
  - Leaving cloak: level 2 breaks when attacked. Level 3 cannot be hit by players at all, but other damage such as lava, dripstone or falling breaks it. Hitting another player breaks levels 2 and 3. Hitting a mob does not.
  - Admins are not affected by any of the leaving rules. Every rule can be switched per role.
  - Time limits come from CORE-09 and are off by default.
- **ABL-02 X-Sense (8) (Client).** Outlines nearby players through walls, only for the user. Level 1: 16 blocks, sprinting players only. Level 2: 32 blocks, everyone except crouching players. Level 3: 64 blocks, everyone, coloured by health. Cloak 3 users stay hidden unless a setting says otherwise.
- **ABL-03 Disguise (4).** Look like a mob or another player. Level 1: passive mobs. Level 2: also hostile mobs. Level 3: also another player's skin and name. Getting hit by a player breaks it at levels 1 and 2. Setting for which mobs are allowed.
- **ABL-04 Decoy (8).** A fake copy of the user wearing their armour. Level 1 stands still. Level 2 wanders. Level 3 is a Carpet bot that fights badly: it swings, crouches, sometimes crits for a little extra damage, and misses often. Bursts into smoke after a few hits. Settings for duration, how many at once, and health. Its copied items never drop.
- **ABL-05 Silent Step (4).** No footstep sounds, sprint particles or landing sounds, while staying visible. Level 1: footsteps. Level 2: also sprint particles and landing. Level 3: also sculk sensors and the Warden cannot hear the user.
- **ABL-06 Tracker (8).** Pick a player and get an arrow pointing at them. Level 1 updates every 60 seconds, level 2 every 10, level 3 is live and shows distance and height. Option for the target to hear a heartbeat. Arrow on the HUD with Omen, action bar text without it. Says so when the target is in another dimension.
- **ABL-07 Footprints (8).** Particle trails where players walked, only seen by the user. Level 1: last 30 seconds. Level 2: 2 minutes. Level 3: 5 minutes with a colour per player.
- **ABL-08 Eavesdrop (8).** Place an invisible listener on a block and get the sounds and nearby chat from it. Level 1: 8 blocks, 1 listener. Level 2: 16 blocks, 2 listeners. Level 3: 32 blocks, 4 listeners.
- **ABL-09 Blink (5).** Teleport the way the user is looking. Level 1: 5 blocks. Level 2: 10. Level 3: 20 and passes through walls up to 2 blocks thick. Enderman sound and portal particles. Never lands inside a block.
- **ABL-10 Swap (5).** Switch places with the player being looked at. Levels: 10, 25 and 50 blocks. Optional short warning sound for the target.
- **ABL-11 Freeze Touch (6).** The next hit slows the target and gives the powder snow frost effect. Levels: 2, 4 and 6 seconds.

## TRT: Traits

Traits are built into a person. They are given and edited on that person's access page, or through a role.

- **TRT-01 Double jump (5) (Client).** Settings for number of extra jumps (1 to 100) and jump power. A sound and smoke particles.
- **TRT-02 Dash (5) (Client).** The same as double jump but forward: number of dashes before landing, dash power, sound and smoke particles. Uses its own key.
- **TRT-03 Health (6).** Extra or fewer hearts, always on. No debuff option because it is never activated. Never goes above RUL-02.
- **TRT-04 Wall Climb (5) (Client).** Climb any wall by walking into it. Level 1: 2 seconds. Level 2: 5 seconds. Level 3: no limit, and crouching hangs still. Time refills on the ground.
- **TRT-05 Water Walker (5) (Client).** Walk on water. Level 3 also walks on lava. Level 1 only works while sprinting, level 2 always. Crouch to sink.
- **TRT-06 Lifesteal (6).** Heal part of the damage dealt to players: 10%, 20% or 30%. Never above RUL-02.
- **TRT-07 Second Wind (6).** A hit that would kill leaves half a heart, with a totem style sound. Long cooldown: 10, 7 or 5 minutes. Level 3 adds 4 seconds of speed. Void damage and `/kill` ignore it.
- **TRT-08 Berserk (6).** More damage at lower health. Settings for the health threshold and the damage multiplier. Defaults: up to 1.2x, 1.35x and 1.5x below half health.
- **TRT-09 Elemental Affinity (6).** Pick Fire (immune to fire), Water (breathe and swim faster) or Earth (less knockback, mines faster). Admins choose whether players can change it after picking.
- **TRT-10 Scavenger (6).** Chance of extra drops from mobs and ores: 10%, 20% or 35%. Settings for which drops count. Never doubles container contents, player drops or blocks placed by players.
- **TRT-11 Item Magnet (6).** Pulls nearby drops and XP. Levels: 4, 8 and 16 blocks. Has a list of items to ignore. Will not take something another player just threw for someone else (2 second wait).

## UTL: Utility

- **UTL-01 Void chest (7).** `/voidchest [page]`, page 1 if none given. 54 slots a page, 20 pages by default, 30 at most (fixed). Saved per player and loaded only when opened.
- **UTL-02 Void chest extras (7).** Rename pages, give each an item icon, search every page for an item, and quick deposit everything that matches what is already stored.
- **UTL-03 Portable stations (7).** Open a crafting table, anvil, grindstone, stonecutter, smithing table or enchanting table anywhere. Each has its own permission. Settings for whether the player must carry the block, and how many bookshelves the enchanting table counts (0 to 15).
- **UTL-04 Inventory view (7).** See and edit another player's inventory, armour, offhand and Ender Chest, live. Admins only by default. Works on offline players too. Changes go in the audit log.
- **UTL-05 Homes (7).** Save named locations and teleport back. Settings for max homes per role, warm up time, and cancel on damage or movement. Blocked for 60 seconds after fighting another player.

## SPC: Spectating

- **SPC-01 Spectate (10).** `/spectate <player>` watches through their eyes. Next and previous to go through players, and a list to pick from. For now this is a command and a UI button. The big watch party screen is a later update.
- **SPC-02 Spectator overlay (10) (Client).** Shows the watched player's hearts, hunger, armour, hotbar, lives, active abilities and cooldowns, built from server data.
- **SPC-03 Spectator restrictions (10).** Stops dead players giving things away. Options to block their chat to living players and limit who they can watch, such as teammates only.
- **SPC-04 Death replay (10).** Shows the last 10 seconds before a death using a ghost figure. Players see their own, admins see anyone's.

## LIF: Lives, death and health

- **LIF-01 Lives (9).** Each player has a set number of lives (default 3). Commands and UI to give, take and set them. Can be switched off entirely.
- **LIF-02 Life colours (9).** Name colour by lives left: 3 or more green, 2 yellow, 1 red, 0 grey. Editable, in chat, name tag and tab list.
- **LIF-03 Gift a life (9).** Give a life to another player, with a confirm popup and an announcement. Can be switched off. Cannot give your last life unless a setting allows it.
- **LIF-04 Out of lives (9).** At zero: spectator, kick, temporary ban with a timer, or ghost mode, where the player can move around and make sounds but not interact.
- **LIF-05 Life and health log (9).** Every life or max heart gained or lost, who caused it and when, with an undo button for admins. Shows if someone was cloaked or disguised, with a "reveal person" button that is a separate permission.

## RUL: Server settings (change the game for everyone)

- **RUL-01 Lives per player (9).** The starting amount for LIF-01.
- **RUL-02 Max hearts (3).** Nobody can go above this, whatever they get from anywhere.
- **RUL-03 Ender Chest size (7).** 3 to 6 rows. Making it smaller never deletes items. Hidden rows come back when it is made bigger again.
- **RUL-04 Vanilla mechanics (11).** Turn off totems, ender pearls, elytra, shields, crystals, anchors, maces or chosen potions.
- **RUL-05 Mace limit and tracker (11).** Limit how many maces can exist. Crafting one, by hand or in a crafter, is blocked when the limit is reached. Shows how many there are and where each one is: container and coordinates, player inventory, Ender Chest, Void chest, item frame or on the ground.
- **RUL-06 Item limits (11).** Cap how many of an item one player can carry, such as 8 golden apples. Counts shulker boxes and bundles. Extra items stay on the ground or in the container.
- **RUL-07 Enchantment caps (11).** Max level per enchantment, lower or higher than vanilla, or ban it. Choose whether existing items are lowered or only new ones.
- **RUL-08 Recipe control (11).** Turn off any recipe from a searchable list. Crafters obey it too.
- **RUL-09 Dimension locks (11).** Lock the Nether or End until an admin opens it or until a set date, with countdown announcements.
- **RUL-10 Grace period (11).** No damage between players for a set time, with a boss bar timer. The text popup at start and end can be turned off.
- **RUL-11 World border (11).** Set the size, shrink over time, and schedule several stages.
- **RUL-12 Death and join messages (9).** Hide, edit or disguise them. Hide advancement announcements.
- **RUL-13 Name tags and tab list (4).** Hide name tags, hide coordinates on the debug screen, make the player list anonymous. Give a person a different name or skin, or leave them off the list. All of it also as commands.
- **RUL-14 Sleep, time and weather (11).** Percentage needed to skip the night, locked time, locked weather.
- **RUL-15 Settings presets (3).** Save the whole settings page as a preset such as Event or Normal SMP and switch in one click. Export to and import from a file.
- **RUL-16 Commands and cheats (11).** Turn cheats on or off, and turn single commands on or off. Mainly for singleplayer, where it can switch cheats without opening to LAN.
- **RUL-17 Message distance (9).** Chat and death messages only reach players within a range, set in chunks. A second, larger range gets a different editable message, such as "someone was killed nearby", without saying who. Off by default. Chosen roles can hear everything.

## MOD: Moderation

- **MOD-01 Freeze player (12).** They cannot move, break, place, use, attack or run commands, and see a message. They also cannot be hurt.
- **MOD-02 Block and chest logs (12).** Records who placed, broke or took what. Turn on inspect mode, look at a block and use it to open a popup with its history. Filter by player and time.
- **MOD-03 Rollback (12).** Undo one player's changes in an area over a chosen time. Shows a count to confirm first, and can itself be undone once.
- **MOD-04 Cheat flags (12).** Flags impossible reach, speed, flight and attack rate. Only tells admins, never punishes. Ignores movement caused by Omen, and pauses when the server is lagging.
- **MOD-05 Warn, mute, kick, ban (12).** With reasons, durations and a history page per player. Also logged in the admin console.
- **MOD-06 Admin chat (12).** A private channel for admins and chosen roles.

## ROL: Role extras

- **ROL-01 Temporary permissions (13).** Give a role or ability for a set time, such as Cloak 2 for 10 minutes. The timer keeps running while they are offline unless a setting pauses it.
- **ROL-02 Priority and inheritance (1, UI in 13).** Roles stack and higher ones win. A role can copy everything from another. Loops are refused.
- **ROL-03 Preview as player (13).** See the UI as a chosen player or role would see it. View only, with a banner and an exit button.
- **ROL-04 Loadouts (13).** Save a set of abilities and traits, then apply it to yourself, a player or a whole role at once. Can be undone.

## EVT: Event tools

- **EVT-01 Teams (14).** Colours, team chat, friendly fire toggle and a shared team chest.
- **EVT-02 Arena regions (14).** Select an area and set its rules: building, PvP, which abilities work, entering and leaving. Optional line box around it.
- **EVT-03 Arena reset (14).** Save an arena and restore it later, including chest contents. Clears dropped items and leftover mobs. Works a bit at a time so the server does not freeze.
- **EVT-04 Countdowns and titles (14).** Big titles, boss bars, countdowns and sounds for everyone or a chosen group.
- **EVT-05 Scoreboard and timer (14).** A sidebar with points, lives and time left. Players who are out turn grey but keep their place, such as 1st, 2nd, 3rd.
- **EVT-06 Random role draw (14).** Secretly give roles such as hunter or traitor, with a private title. The host can see who got what.
- **EVT-07 Inventory save and restore (14).** Snapshot everyone's inventory, health, hunger, XP, effects and position, and give it back after. Works for players who left in the middle.
- **EVT-08 Polls (14).** Clickable answers in chat and the UI, with live results.

## TST: Test tools

- **TST-01 Test dummy (8).** A Carpet bot that can be hit, or that hits back, for testing alone. Has its own UI: spawn, remove, health, armour, held item, attack rate, follow, and copy a player's gear.
