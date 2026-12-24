# Roadmap

Sixteen phases, one chat each, in this order. Later phases use the systems from earlier ones. CORE-13 (vanilla sounds) and CORE-14 (singleplayer) apply to every phase.

| Phase | Name | Model | Effort |
| --- | --- | --- | --- |
| 1 | Foundation | Claude Opus 5.6 | high |
| 2 | Interface, Home and Console | Claude Opus 5.6 | high |
| 3 | Settings and Admin pages | Claude Opus 5.6 | high |
| 4 | Cloak, Disguise and identity | Claude Opus 5.6 | xhigh |
| 5 | Movement | Claude Opus 5.6 | high |
| 6 | Combat and survival | Claude Sonnet 5.6 | high |
| 7 | Storage and utility | Claude Opus 5.6 | high |
| 8 | Bots and information abilities | Claude Opus 5.6 | high |
| 9 | Lives, death and messages | Claude Sonnet 5.6 | high |
| 10 | Spectating and replay | Claude Opus 5.6 | high |
| 11 | World rules | Claude Opus 5.6 | high |
| 12 | Moderation | Claude Opus 5.6 | high |
| 13 | Role extras | Claude Sonnet 5.6 | high |
| 14 | Event tools | Claude Opus 5.6 | high |
| 15 | Interface extras | Claude Opus 5.6 | high |
| 16 | Final pass and 1.0.0 | Claude Opus 5.6 | xhigh |

The model and effort levels are suggestions. Use the higher one if a phase goes badly.

## Phase 1: Foundation

**Features:** CORE-01 One jar and client mode, CORE-02 Owner, CORE-03 Roles and permissions, CORE-04 Access by level, CORE-05 Use or edit, CORE-06 Lockdown, CORE-07 Reset to defaults, CORE-08 Debuffs, CORE-09 Cooldowns, charges and costs per role, CORE-10 Panic button, CORE-11 Audit log, CORE-12 Admins get everything, ROL-02 Priority and inheritance.

**What to do:**

- Remove the template example mixins and texts. Fill in fabric.mod.json with real name, description and author ForsakenBlank.
- Build data, setting, permission, feature, command, net and log packages as described in the architecture.
- Owner UUID goes in core/OwnerIds. If none was given, leave it empty with a clear log warning, and rely on the singleplayer host and console being owner.
- Role priority and inheritance (ROL-02) is part of the permission engine now. Its UI comes later.
- Everything must be usable by command, because there is no UI yet.

**Try in game:**

- `/omen` prints help in singleplayer and you count as owner.
- Create a role, add someone, give it a permission, then check `/omen audit`.
- Change a setting, reset it, relog and check it stayed.
- Lockdown and panic run without errors.

## Phase 2: Interface, Home and Console

**Features:** UI-01 Omen screen, UI-02 Home and pins, UI-03 Pin settings, UI-04 Create a command pin, UI-05 Name and icon, UI-06 Console, UI-07 Mini command line.

**What to do:**

- Make the Omen widget set and theme class first. Every later screen uses them.
- Home: pins, drag, auto organise, both right click menus, pin settings, ask each time popup, name and icon picker.
- Console tab, mini command line on Home and on the HUD.
- A simple HUD strip in a fixed spot for active abilities and cooldowns. The HUD editor in phase 15 makes it movable.
- Abilities and Traits tabs list whatever is registered, so they are nearly empty until phase 4. Pins for commands must work now.

**Try in game:**

- Press `O`. Try GUI scales 1 to 4.
- Create a command pin, change its icon, name and command.
- Move pins, auto organise, relog and check they stayed.
- Pin the mini command line to different sides.
- Use autocomplete and the up arrow in the console.

## Phase 3: Settings and Admin pages

**Features:** CORE-03 Roles and permissions (UI part), CORE-04 Access by level (UI part), CORE-05 Use or edit (UI part), CORE-06 Lockdown (UI part), CORE-07 Reset to defaults (UI part), CORE-08 Debuffs (UI part), CORE-11 Audit log (UI part), RUL-02 Max hearts, RUL-15 Settings presets.

**What to do:**

- Settings pages are made from the setting definitions, with reset per setting, group, page and everything.
- Admin pages: Players, Roles, Access (per level tick boxes and use or edit), Lockdown, Audit log, Admin console.
- Debuff editor widget that every feature reuses.
- Presets with file export and import, and the Max hearts rule.

**Try in game:**

- Set max hearts to 5 and try to go above it with golden apples or a health boost.
- Give a role access to only one settings page, and check it saves. Level ticks can be tried from phase 4, when the first abilities exist.
- Save a preset, change settings, switch back, export and import it.
- Reset one setting, then a whole page.

## Phase 4: Cloak, Disguise and identity

**Features:** ABL-01 Cloak, ABL-03 Disguise, ABL-05 Silent Step, RUL-13 Name tags and tab list.

**What to do:**

- Build IdentityService first, then Cloak, Disguise, Silent Step and the name tag and tab list controls on top of it.
- Cloak 3 has the most ways to leak: tab list, chat sender, death messages, sounds, particles, containers, tripwires, plates, sculk, mob targeting, command suggestions, projectiles, item pickup and join or leave messages. Go through all of them.
- Every way of leaving a cloak or disguise must leave the player fully normal, including relogging and crashing.

**Try in game:**

- With a second account or friend, check all three cloak levels, with armour on.
- Cloak 3: open chests, step on plates, chat, get a kill.
- Get hit, hit someone, hit a mob, and touch lava, as a normal player and as admin.
- Disguise as a cow, a zombie and a player.
- Relog while cloaked.
- Give a role only cloak 1 and 3 on the Access page, and check level 2 is refused.

## Phase 5: Movement

**Features:** ABL-09 Blink, ABL-10 Swap, TRT-01 Double jump, TRT-02 Dash, TRT-04 Wall Climb, TRT-05 Water Walker.

**What to do:**

- Movement runs on both sides: the client moves, the server checks and allows it. Keep it smooth with high ping.
- Stop vanilla from kicking or rubber banding players for allowed Omen movement, only while it is active.
- Leave a clean way for the phase 12 cheat flags to know when movement came from Omen.

**Try in game:**

- Double jump with 1 and 100 jumps and different power.
- Dash, including the debuff for hunger.
- Blink at a wall, into a corner, and straight down.
- Climb, hang still, and walk on water and lava.
- Swap with a friend.

## Phase 6: Combat and survival

**Features:** ABL-11 Freeze Touch, TRT-03 Health, TRT-06 Lifesteal, TRT-07 Second Wind, TRT-08 Berserk, TRT-09 Elemental Affinity, TRT-10 Scavenger, TRT-11 Item Magnet.

**What to do:**

- All effects run on the server.
- Damage changes must work with each other in a fixed order: Berserk, then damage, then Lifesteal, then Second Wind.
- Health and Lifesteal must respect Max hearts.

**Try in game:**

- Set extra hearts, then lower the max hearts rule.
- Take a killing hit with Second Wind and with a totem.
- Freeze Touch, Berserk and Lifesteal on a mob or friend.
- Each element, then try changing it.
- Magnet with an ignored item. Scavenger on ores you placed yourself.

## Phase 7: Storage and utility

**Features:** UTL-01 Void chest, UTL-02 Void chest extras, UTL-03 Portable stations, UTL-04 Inventory view, UTL-05 Homes, RUL-03 Ender Chest size.

**What to do:**

- Losing or duplicating items is the worst thing that can go wrong here. Think through two viewers, disconnects, death with a screen open, crashes and full inventories.
- Void chest and its extras, Ender Chest size, portable stations, inventory view with offline players, homes.

**Try in game:**

- Fill Void chest pages, search, quick deposit, rename, relog.
- Make the Ender Chest 6 rows, fill it, go back to 3, then 6 again.
- Every portable station, with and without needing the block.
- View and edit an inventory, online and offline.
- Homes: move during warm up, and try after fighting.

## Phase 8: Bots and information abilities

**Features:** ABL-02 X-Sense, ABL-04 Decoy, ABL-06 Tracker, ABL-07 Footprints, ABL-08 Eavesdrop, TST-01 Test dummy.

**What to do:**

- Bundle Carpet inside the jar behind BotService and include its licence. Pin the exact version that supports 1.21.11.
- Decoy, test dummy with its own admin UI page, X-Sense, Tracker, Footprints, Eavesdrop.
- The server decides what these abilities reveal. Cloak 3 users must stay hidden.

**Try in game:**

- Spawn a test dummy, change its gear, and make it hit back. Use it to retest cloak and combat traits.
- Decoy at all three levels, then hit it until it bursts.
- X-Sense, Tracker and Footprints on a dummy or friend.
- Place a listener and make noise there.

## Phase 9: Lives, death and messages

**Features:** LIF-01 Lives, LIF-02 Life colours, LIF-03 Gift a life, LIF-04 Out of lives, LIF-05 Life and health log, RUL-01 Lives per player, RUL-12 Death and join messages, RUL-17 Message distance.

**What to do:**

- Lives, colours, gifting, out of lives rules, the log with undo and reveal, death and join messages, message distance.
- Names and colours go through IdentityService. Chat from hidden players must stay hidden at every distance.

**Try in game:**

- Die down to zero lives with each out of lives rule.
- Gift a life and undo it from the log.
- Get a kill while disguised, then use reveal person.
- Set message distance to 2 chunks and test both ranges.

## Phase 10: Spectating and replay

**Features:** SPC-01 Spectate, SPC-02 Spectator overlay, SPC-03 Spectator restrictions, SPC-04 Death replay.

**What to do:**

- Spectate command, player list, next and previous, overlay, restrictions, death replay.
- Teams come in phase 14, so SPC-03 gets everything except the teammates only option now. Keep the check easy to extend.
- Handle the watched player changing dimension, dying, leaving or cloaking. Put the viewer back exactly as they were.
- The replay ghost is only visible to the person watching it.

**Try in game:**

- Spectate someone through a Nether portal and a death.
- Check hearts, hunger and hotbar match.
- Stop spectating and check your position and game mode.
- Die and watch the replay.

## Phase 11: World rules

**Features:** RUL-04 Vanilla mechanics, RUL-05 Mace limit and tracker, RUL-06 Item limits, RUL-07 Enchantment caps, RUL-08 Recipe control, RUL-09 Dimension locks, RUL-10 Grace period, RUL-11 World border, RUL-14 Sleep, time and weather, RUL-16 Commands and cheats.

**What to do:**

- Vanilla mechanics, mace limit and tracker, item limits, enchantment caps, recipe control, dimension locks, grace period, world border, sleep and time, command toggles.
- The mace tracker gives each mace a hidden ID and remembers where it was last seen, because unloaded chunks cannot be searched. Maces from before the mod count once they are seen. Say this in the UI.
- Item limits and recipe rules must also cover crafters, shift click, hoppers into players, bundles and shulker boxes.

**Try in game:**

- Turn off elytra, totems and shields.
- Limit maces to 1, craft one by hand, then try a crafter. Move it around and check the list.
- Golden apple limit with shulker boxes.
- Lock the Nether with a date. Start a grace period.
- Turn cheats on in a singleplayer world and turn off one command.

## Phase 12: Moderation

**Features:** MOD-01 Freeze player, MOD-02 Block and chest logs, MOD-03 Rollback, MOD-04 Cheat flags, MOD-05 Warn, mute, kick, ban, MOD-06 Admin chat.

**What to do:**

- Freeze, block and chest logs, inspect popup, rollback, cheat flags, punishments with history, admin chat.
- Logging and searching never run on the server thread. Rollback works in small batches.
- Cheat flags ignore Omen movement and server lag, and only ever alert.

**Try in game:**

- Freeze a friend or dummy.
- Place, break and take from a chest, then inspect the block.
- Roll back an area, then undo the rollback.
- Warn, mute and ban for 1 minute, and check the history.
- Use Blink and Dash and check nothing is flagged.

## Phase 13: Role extras

**Features:** CORE-09 Cooldowns, charges and costs per role (UI part), ROL-01 Temporary permissions, ROL-02 Priority and inheritance (UI part), ROL-03 Preview as player, ROL-04 Loadouts.

**What to do:**

- Temporary permissions, UI for priority and inheritance, preview as player, loadouts, and the UI for cooldowns, charges and costs per role.

**Try in game:**

- Give Cloak 2 for 1 minute and let it run out while in use.
- Two roles that disagree, then change their order.
- Preview as a normal player.
- Apply a loadout to a role and undo it.
- Give one role a longer cooldown and an XP cost.

## Phase 14: Event tools

**Features:** EVT-01 Teams, EVT-02 Arena regions, EVT-03 Arena reset, EVT-04 Countdowns and titles, EVT-05 Scoreboard and timer, EVT-06 Random role draw, EVT-07 Inventory save and restore, EVT-08 Polls.

**What to do:**

- Teams, arenas and their rules, arena reset, countdowns and titles, sidebar, role draw, inventory snapshots, polls.
- Add the arena rule check to the ability activation path.
- Add the teammates only option to the spectator restrictions from phase 10 (SPC-03), now that teams exist.
- Snapshots must survive a crash in the middle of an event, and must not be restorable twice.

**Try in game:**

- Make two teams and turn friendly fire off.
- Save an arena with chests, wreck it, reset it.
- Block one ability inside the arena.
- Snapshot, clear your inventory, relog, restore.
- Run a poll, a countdown and a role draw.

## Phase 15: Interface extras

**Features:** UI-08 Search bar, UI-09 Custom keybinds, UI-10 HUD editor, UI-11 Home layouts, UI-12 Folders, UI-13 Macros, UI-14 Themes, UI-15 Recent and favourites, UI-16 Debug overlay.

**What to do:**

- Search bar, keybinds, HUD editor, Home layouts, folders, macros, themes, recent and favourites, debug overlay.
- Old client files from earlier phases must still load.

**Try in game:**

- Search for a setting by part of its name.
- Bind Cloak 1 to a key.
- Move everything in the HUD editor, then change GUI scale.
- Make a folder, a second layout and a macro with a delay.
- Change the theme colour and transparency.

## Phase 16: Final pass and 1.0.0

**Features:** none new, checks all of them.

**What to do:**

- No new features. Go through every ID in 1 Features.md and compare its full text with the code. Fix anything missing or different.
- Check that every setting resets, every ability ends cleanly, every payload is checked on the server, and everything behaves without Omen on the client.
- Look for lost or duplicated items, leaks of hidden players, slow tick code and leftover files.
- Write a proper README.md for the repo with install steps, commands and default keys. Set the version to 1.0.0.

**Try in game:**

- Play normally with friends for a while with everything on.
- Join with a game that does not have Omen, in Optional mode.
- Copy the jar and world to your own server and start it.
