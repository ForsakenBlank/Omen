# Architecture

## Base

- Minecraft 1.21.11, Fabric, Java 21, Mojang mappings, split `main` and `client` source sets. Versions live in `gradle.properties`.
- 1.21.11 is still an obfuscated version, so `build.gradle` must keep the `net.fabricmc.fabric-loom-remap` plugin.
- The server decides everything. The client only draws, reads keys and asks. Never trust a client payload.
- No new blocks, items, entities, or synced registry entries. They would stop players without Omen from joining.

## Packages

Under `com.forsakenblank.omen` in `src/main/java`:

| Package | Holds |
| --- | --- |
| `core` | Startup order, `OwnerIds`, `ClientMode`, scheduler, text helpers |
| `data` | Saving and loading, versioned files, IO thread |
| `setting` | `Setting<T>`, groups, layers, presets, reset |
| `permission` | Roles, grants, temporary grants, lockdown, `PermissionService` |
| `feature` | `Feature`, `Ability`, `Trait`, `Tool`, registry, debuffs, costs, cooldowns |
| `identity` | Who a player appears to be: cloak, disguise, anonymous names, life colours |
| `movement` | Moving with Omen: what the server allows, and the physics both sides share |
| `combat` | The fixed order of everything that changes a hit |
| `command` | Command tree and argument types |
| `net` | Payload records, handshake, rate limits |
| `rules` | World rules that belong to no feature: mechanics, maces, item limits, enchantment caps, recipes, dimension locks, grace period, border, time and weather, commands |
| `moderation` | Freeze, punishments, admin chat and cheat flags. `moderation.blocks` has the block and chest logs: noticing changes, inspect mode and rollback |
| `event` | Titles, sidebar and timer, role draw and polls. `event.team` has teams with their chat and chest, `event.arena` arenas and their reset, `event.snapshot` what players had before an event |
| `storage` | Container screens of Omen, and saving players together with what they trade items with |
| `items` | Omen items: vanilla items with hidden data, saved ones, ability items, and custom recipes in `items.recipe` (1.1.0) |
| `weapon` | Super weapons: aiming, warning, what is in the air, ceasefire, and one class for each kind (1.1.0) |
| `portal` | Pictures of nether portals, for super weapons and null members (1.1.0) |
| `null_army` | Null members, their fighting styles and gear, who leads them, orders, the Totem of Null, raids, and the boss with its reward. `null` is not allowed as a name in Java (1.1.0) |
| `area` | Areas with an owner and an end, such as smoke, bubbles and runes (1.1.0) |
| `stats` | Counting, profiles and leaderboards (1.1.0) |
| `trade` | The trade screen (1.1.0) |
| `shop` | Shops, points to spend and bounties (1.1.0) |
| `npc` | NPCs (1.1.0) |
| `world` | Loot editor and mob tuning (1.1.0) |
| `session` | Sessions and the boogeyman. `session.task` has the secret tasks (1.1.0) |
| `skill` | Skill trees, tokens, prices, goals, and what each player has unlocked. `skill.draft` has the work of the creator (1.1.0) |
| `event.builder` | Saved events, their steps, and the one that runs (1.1.0) |
| `log` | Audit, life, block, punishment and cheat flag logs. From 1.1.0 also weapons, trades and sales |
| `bot` | `BotService` and the Carpet part behind it. `bot.brain` has path finding and fighting, and `bot.motion` what a move is made of (1.1.0) |
| `moves` | Moves that null members learned: recording, saving, who uses which one, and trying them out (1.1.0) |
| `features.<name>` | One package per feature |
| `mixin` | Mixins, grouped by feature |

Under `com.forsakenblank.omen.client` in `src/client/java`: `ui` (screens and widgets), `hud`, `console` (running commands and macros), `net`, `state` (synced copies, and what is saved in `client.json`), `movement`, `mixin`. New in 1.1.0: `guide` (the tour and tutorials), and `world` (ping markers, fog of smoke and the circle of a weapon).

## Feature framework

A feature is one class registered in `FeatureRegistry` with an ID such as `cloak`, a name, an icon item, a kind (ability, trait or tool), its level count, its settings, and flags such as `needsClient`. Commands, permissions, settings pages, pins and audit entries are all made from that one registration. A new feature should not need edits to the UI or command code.

One activation always goes through the same path:

1. Panic hold, lockdown, freeze and silence (ABL-16) check.
2. Permission check for that feature and level. An ability item takes the place of this check, and of nothing else.
3. `needsClient` check.
4. Arena rule check.
5. Cooldown, charges and cost check.
6. Feature's own `canActivate`.
7. Take the cost, run it, apply "on use" debuffs, start duration and cooldown, sync to the client.

`deactivate(reason)` is the only way out, and it runs on toggle, time limit, death, logout, panic, lockdown, permission loss and server stop. It must always leave the player normal. Active abilities may be restored on login through a per feature setting, off by default.

## Settings

- `Setting<T>` has an ID, type, default, limits, group, description and a "changes the game for everyone" flag. Types: boolean, whole number, decimal, text, choice, colour, item, item list, entity list, effect, duration, debuff list.
- Values are looked up in layers: player, then role by priority, then server, then default. Only layers that differ are saved, so a reset just removes an entry.
- The UI builds every settings page from this. No settings screen is written by hand.
- Changes are checked against their limits on the server, written to the audit log, and applied at once.

## Permissions

A grant for a feature holds: `inherit`, `allow` or `deny`, the set of allowed levels, and `canEdit`. Order of checks:

1. Owner: always allowed.
2. Lockdown: always denied.
3. The player's own grants.
4. Temporary grants, and what was unlocked in the skill tree (1.1.0). Both only ever add.
5. Roles from highest to lowest priority, each including what it inherits. First one that says allow or deny wins.
6. The Default role.
7. Denied.

The tools for everyone, such as profiles, trades, shops, bounties and tasks, use `FeatureInfo.forEveryone()` like polls do.

Built in roles: Admin (everything) and Default (nothing). Results are cached per player and cleared on any change. Commands are only visible to players who can use them.

## Commands

- `/omen` opens the UI, or prints help without the client part.
- Every feature: `/omen use <feature> [level] [options]`, `/omen settings <feature> ...`, `/omen reset <feature>`. Using it as another player: `/omen usefor <player> <feature> ...`.
- Admin: `/omen role`, `/omen access`, `/omen lockdown`, `/omen panic`, `/omen audit`, `/omen preset`.
- Short names such as `/cloak`, `/voidchest`, `/spectate`, `/home`. If another mod already uses the name, skip it and log it. The `/omen` form always works.
- Every command works from the server console where a player is not needed. Admin forms take a target player.

## Saving

Everything is under `<world>/omen/`, so each singleplayer world has its own. The only exception is which ores were placed, which is saved in the chunks.

| File | Format |
| --- | --- |
| `settings.json`, `roles.json`, `presets/*.json`, `loadouts.json`, `teams.json`, `arenas/*.json` | JSON |
| `lockdown.json` | JSON. Who is locked down, and if the panic button is held |
| `maces.json`, `weapon-tracker.json` | JSON. Every known mace and super weapon (1.1.0) with its hidden ID and where it was last seen |
| `grace.json`, `border.json`, `clock.json` | JSON. How far a grace period and the border stages are, and the time of day that was stopped |
| `players/<uuid>.json` | Grants, own settings, lives, homes, cooldowns, mute, warnings that were not seen yet |
| `voidchest/<uuid>/<page>.nbt`, `teamchest/<uuid>.nbt`, `snapshots/<id>.nbt`, `arenas/<id>.nbt` | Compressed NBT with registry aware item codecs |
| `snapshots.json` | JSON. Who is in each snapshot and who got their things back. The player's own file knows that too, and counts |
| `scoreboard.json`, `draw.json`, `polls.json` | JSON. Points and the timer, the roles that can be drawn with who got what, and the last 20 polls |
| `frozen.json` | JSON. Who is frozen |
| `rollbacks.json`, `rollbacks/<id>.nbt` | The last 20 rollbacks, and what is needed to undo each one |
| `items.json`, `recipes.json`, `weapons.json` | JSON. Saved Omen items, custom recipes with how often they were made, and super weapons (1.1.0) |
| `null.json` | JSON. Gear of soldiers, every style, commanders and the boss, and the ID of the Totem of Null that works. The members themselves are never saved (1.1.0) |
| `moves/<id>.json` | JSON. One learned move with its settings, in the same form as an exported one (1.1.0) |
| `null-rewards.json` | JSON. Rewards for the boss that wait for someone who is dead or offline (1.1.0) |
| `loot.json`, `mobs.json`, `npcs.json` | JSON (1.1.0) |
| `stats/<uuid>.json`, `leaderboards.json` | JSON. Numbers of each player, and where floating leaderboards are (1.1.0) |
| `shops.json`, `bounties.json`, `bounties/<id>.nbt` | Shops with their stock, who has a bounty, and the items in it (1.1.0) |
| `session.json`, `boogeyman.json`, `tasks.json` | JSON. The session that runs with its time left and older ones, who was chosen, and the list of tasks. How far a player is goes in their own file (1.1.0) |
| `skills/<id>.json`, `skills/<id>.draft.json`, `skills/old/` | JSON. Published trees, the draft of each one, and the last 10 versions. What a player unlocked, their tokens and goals go in their own file (1.1.0) |
| `events/<id>.json`, `running-event.json` | JSON. Saved events, and everything that the running one has to give back (1.1.0) |
| `logs/audit/`, `logs/lives/`, `logs/punishments/`, `logs/flags/`, `logs/weapons/`, `logs/trades/`, `logs/sales/` | One JSON entry per line, one file per month |
| `logs/blocks/<dimension>/<region>/` | One JSON entry per line, split by 512x512 region with one file per day, kept 30 days by default |

- Home layouts with their pins and folders, macros, keys, stars, theme and HUD places belong to the client: `config/omen/client.json`. It is at version 2. Version 1 had one set of pins, which becomes the layout Main. The first time guide makes it version 3, with what was seen already.
- Exported presets go to `config/omen/presets/` and exported moves to `config/omen/moves/`, outside of the world, so they can be moved between worlds and servers. The UI uses the folder on the player's own game, and commands use the one on the server. `ShareFolder` has both.
- Every file has a `version` number and a place for upgrades between versions.
- Write to a temporary file, then rename. Copy data on the server thread, write on the IO thread, and flush on world save and server stop.
- A file that cannot be read is renamed to `.broken` and reported. Never overwrite it with defaults.
- Item storage (Void chest, team chest, snapshots) saves as soon as it closes, to prevent lost or duplicated items. Two people opening the same page share one live container. Trades and bounties work the same way.

## Networking

- Payload records with stream codecs, registered on both sides. IDs start with `omen:`.
- Handshake on join sends the version and protocol number. A protocol mismatch counts as not having Omen.
- The server sends the client only what it may see: allowed features and levels, their settings, active states, cooldown end times. Hidden information, such as a cloaked player, is never sent and then hidden on the client.
- Every payload from a client is checked for permission, limits and rate.
- What a page in the UI shows about the server is a `View`. The page asks for it with `WatchPayload`, and the server sends it again whenever it changes, until the page closes. Changes always go through commands.
- Commands from the console go in their own payload. The server puts a marker before and after the answer, so the client shows it in the console.
- Large lists such as logs, recipes and loot tables are paged.
- Secrets, such as the boogeyman, tasks, trap runes and who is inside a possessed mob, are only sent to whoever may know them. The same goes for hosts: only after they press Show.
- Movement traits happen on the player's own game first. It sends a `MovePayload` for each one, in order with Minecraft's movement packets, and the server allows it or puts the player back.

## Identity

Cloak, Disguise, anonymous names, custom names, life colours and hidden tab entries all change how a player appears. They go through one `IdentityService` that answers, for a viewer and a target: visible or not, name, colour, skin, entity type, listed or not. Order: hidden by Cloak 3, then Disguise (also the null disguise), then RUL-13, then the player's own nickname and skin (NUL-11), then life colour.

- Cloak 3 stops the entity being tracked for other viewers, removes the tab entry, and blocks sounds, particles and vibrations caused by the player at the server.
- Vanilla player chat packets include the sender's UUID. When someone is hidden or disguised, send their message as a system message instead.
- Commands and suggestions that list players must not reveal hidden ones to people who cannot see them.
- Admins with the `admin.see_hidden` permission see real identities, and can switch that off for themselves.
- What each player sees is a `Face`. Every packet to a player goes through one filter that makes it fit the faces they know, so nothing is sent first and hidden later.

## Bots

`BotService` is the only code that touches Carpet. Carpet is bundled in the jar with `include`, and its MIT licence text goes in the jar too. If Carpet cannot load, Decoy level 3 and the test dummy are refused with a message and everything else still works. Decoy levels 1 and 2 and the death replay ghost use the vanilla Mannequin entity. Bots never count towards lives, teams, polls, sleeping or player lists, never save data, and never drop copied items.

New in 1.1.0, for null members:

- `bot.brain` belongs to any bot and knows nothing about Null. Parts: senses (what it can see, and never someone hidden), target, moving, attacking, items and team play. A `Skill` holds the numbers for how good it is. Decoys and test dummies keep their own simple way.
- Path finding uses the one of Minecraft, with a helper mob that is never added to the world, because Minecraft only finds paths for mobs. A few paths each tick for all bots together, and bots with the same target share one. Between paths they steer straight.
- Bots think every few ticks and not all in the same one. They only look for targets near themselves and their leader.
- Bots load no chunks of their own beyond what they need to move, and go away when their leader is too far and cannot be reached.
- Null members attack through `Player#attack` like players, so that enchantments, shields, armour and `combat/Attacks` count.
- The leader of a null member is asked in one place, `NullArmy#leaderOf`, every time and never remembered.
- A null member has a rank and a style. Both together give a `NullKit`, which is what gear and numbers are saved for. What only one style can do is a `Trick` with a `Craft` in `bot.brain`, and not in `null_army`.
- A `Craft` takes over from walking and hitting for as long as it needs, such as a dive. Everything else of the brain waits until it is done.
- The boss is a normal null member with a `NullBoss`. Its phases are times in stasis.
- What clever players look out for, such as explosives, arrows and edges, is in `Caution`. How often a bot thinks of it is `wits` in its `Skill`, which is 0 for weak ones. It decides once for every time that something happens, and never again every tick.

## Learned moves

- A `Motion` has one `Frame` for each tick and a list of `Act`s, such as a hit or a rocket. Everything in it is seen from the target and from the direction to it (`Axis`), and never a place in the world.
- `Performer` in `bot.brain` is the first `Craft` of every bot. In each tick it finds the frame that fits best to where the bot is, steers to the next ones with the keys of a player, and does the acts on the way. It never moves a body by itself. While an act has to wait, such as a hit without reach, the motion stands still.
- While it glides, it works out many ways to look in advance and takes the best one, like a dive does. So other rockets and a target that moves are fine.
- The brain only knows a `Routine`: a motion and when it fits. `Cause#routines` says which ones a bot has. Who uses what is in `moves` and never in the brain.
- A saved `Move` keeps the whole recording. What is cut off is only left out when its `Routine` is made.

## Omen items

- An Omen item is a vanilla item with a `CustomData` tag that has the kind, the ID of the saved entry, its own ID and the uses left. Everything else is looked up on the server by that ID, so a player can never change what an item does.
- The server handles the use before Minecraft does. For players without Omen, their game may show the normal animation for a moment. Put the hand and the item right again after it.
- One `ItemKind` for each kind: ability item, super weapon, Totem of Null, task book, shop opener. It says what happens on use and what the item looks like.
- `ItemRules` has the one check for everything an Omen item must not be used for, such as anvils and crafting.

## Super weapons

- A `Weapon` is a saved set of settings with a `WeaponKind`. A shot is a `Strike` with an owner, a target, a warning time and what it puts in the world. Every tick each strike may make a part of its explosives, within the server limit.
- Everything that a strike makes is marked and never saved with the world, so that nothing is left after a crash. Ceasefire goes through all marked entities.
- The chunks around the target get a ticket while a strike runs, because they can be further away than where the world ticks.
- What every weapon has, such as ammo and the limit of how many exist, is in `WeaponKind` and never in one weapon.
- `rules/tracking` has one `ItemTracker` for maces and super weapons. It hears of everything in the world once, and the subclasses only say what counts.
- Explosions go through one place that asks arenas, border, grace period, teams and bubbles before blocks and players are hurt.

## Portals

- `omen.portals` is the only way to make a nether portal. `find` looks for a place in a `PortalField` and `open` puts one there. Whoever opened it closes it.
- A portal is 20 block displays that are never saved, and not real blocks. So nothing in the world changes, nobody can go through it to the Nether, there is nothing for the block log or a rollback, and a crash leaves nothing behind. Players without Omen see them too.
- Two portals never overlap, because each one keeps a round space around its middle that is as wide as its corners. That counts for all portals in a world, whoever opened them.
- Every portal has a longest time, for when whoever opened it forgets it. Ceasefire and panic take all of them away.

## Order of a hit

1. `combat/Attacks` says if it may happen at all: grace period, arenas, friendly fire, orders of null members.
2. Bubble Shield stops what comes from outside.
3. Mob tuning, when a mob did it.
4. Night Creature, then Berserk.
5. Minecraft works out the damage and takes it off.
6. Lifesteal, stats and the last hitter for bounties, Mimic and the boogeyman.
7. The Totem of Null or a normal totem, then Second Wind.

## UI

- Built from a small set of Omen widgets drawn with `GuiGraphics`: panel, button, toggle, slider, text field, dropdown, list, item icon, popup, context menu, tooltip. Every screen uses these.
- Look: dark translucent panels, one accent colour, vanilla font, Minecraft items as icons. Tabs on the left, content in the middle, search at the top. All colours come from one theme class so UI-14 only has to change that.
- Must work at GUI scales 1 to 4 and at 854x480. Long lists scroll. Escape goes back one step.
- Server settings groups: Lives and health, Combat, Items and recipes, Enchantments, World and dimensions, Chat and messages, Names and tab list, Storage, Events, Commands, Client mode.
- Admin pages are in sections with headings: Players and access, Moderation and logs, World and mobs, Items and weapons, Null, Events, and Server. `AdminTool` says in which section each tool is.
- UI text goes in `assets/omen/lang/en_us.json`. Messages from the server to players without Omen must include plain fallback text.

- The skill tree has one map widget for the player screen, the creator and Try, with moving and zooming. It only draws what is on screen. The server sends each player their own state of each skill with the price and the reason why it is locked, and never the draft or skills they may not see.

## Chest menus

Some screens are a chest with items as buttons, so that they work without Omen (UI-18). Phase 10 builds one base class for them in `storage`, and every later one extends it. Nothing else may show button items.

- The base class overrides `clicked` and never hands a click on a button to Minecraft. It runs what the button is for, with left or right as the only difference. Every other `ClickType` does nothing: `QUICK_MOVE`, `SWAP`, `CLONE`, `THROW`, `QUICK_CRAFT` and `PICKUP_ALL`.
- Button slots also say no by themselves: `mayPickup`, `mayPlace`, `allowModification` and `canTakeItemForPickAll` give false, and `quickMoveStack` gives nothing. So another mod that goes around `clicked` gets nothing either.
- The player's own inventory below is locked while the menu has no real slots. With real slots, such as in a trade, only those and the own inventory can be used, and a shift click never goes to a button.
- After every click, the server sends the whole screen, the cursor and the other hand again. The game of the player has already moved the item in its own picture.
- A button item is a copy with a mark in `CustomData`. An item with that mark is deleted when it is found in an inventory, on the ground or in a container. The packet for the creative inventory is refused for it.
- The buttons are made on the server from what the player may see. A click carries only the number of the slot, and everything is checked again when it comes in, such as the price and the permission.
- It implements `OmenMenu`, so that it is closed when the player dies or the server stops.

## Skill tree

- A skill has an ID that never changes, so moving, renaming and publishing never touch what players own. Levels are saved by that ID and not by its place.
- `skill` gives permissions through one source in `PermissionService` next to temporary grants. It cannot be passed on, like temporary access.
- Buying is one method on the server thread: check needs, goals and price, take the price, add the level, save the player.
- Goals read numbers from `stats`. A goal that counts from a later moment remembers the number at that moment.

## Speed

- No full world or entity scans every tick. Use nearby lookups, and spread repeating work across ticks.
- Areas such as smoke and bubbles are kept by chunk, so that asking for a place is quick, and there is no cost while there are none.
- Footprints and the replay buffer use fixed size ring buffers, and only record while someone can use them.
- Block logs, saves and exports never run on the server thread.
- An ability nobody is using costs nothing.
- Explosives and null members have limits for the whole server, and work is spread over ticks. When the server falls behind, bots think less often first.
