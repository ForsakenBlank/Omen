# Roadmap

Update 1.1.0. Seventeen phases, in this order. Each is one chat, except phase 8, which has five parts with a chat each. Later phases use the systems from earlier ones. The phases of 1.0.0 are in `Archive/1.0.0/3 Roadmap.md`, and CORE-13 (vanilla sounds) and CORE-14 (singleplayer) still apply to everything.

| Phase | Name | Model | Effort |
| --- | --- | --- | --- |
| 1 | Items, ability items and recipes | Claude Opus 5.6 | high |
| 2 | Super weapons | Claude Opus 5.6 | high |
| 3 | Null members and how they fight | Claude Opus 5.6 | xhigh |
| 4 | The Null army | Claude Opus 5.6 | high |
| 5 | New abilities and traits | Claude Sonnet 5.6 | high |
| 6 | Smoke, shields and traps | Claude Opus 5.6 | high |
| 7 | Possess | Claude Opus 5.6 | xhigh |
| 8 part 1 | More super weapons: Ammo, limits and storms | Claude Opus 5.6 | high |
| 8 part 2 | More super weapons: Wolves and portals | Claude Opus 5.6 | xhigh |
| 8 part 3 | More super weapons: Null fighting styles and the boss | Claude Opus 5.6 | xhigh |
| 8 part 4 | More super weapons: Bots that learn | Claude Opus 5.6 | xhigh |
| 8 part 5 | More super weapons: Ideas from Homebase | Claude Opus 5.6 | xhigh |
| 9 | Loot and mobs | Claude Sonnet 5.6 | high |
| 10 | Profiles, leaderboards, pings and trades | Claude Opus 5.6 | high |
| 11 | Shops, bounties and NPCs | Claude Opus 5.6 | high |
| 12 | Sessions, boogeyman and secret tasks | Claude Opus 5.6 | high |
| 13 | Event builder | Claude Opus 5.6 | xhigh |
| 14 | Skill tree | Claude Opus 5.6 | high |
| 15 | Skill tree creator | Claude Opus 5.6 | xhigh |
| 16 | Maintenance and first time guide | Claude Opus 5.6 | high |
| 17 | Final pass and 1.1.0 | Claude Opus 5.6 | xhigh |

The model and effort levels are suggestions. Use the higher one if a phase goes badly.

Phase 8 is made from what was ticked in `9 Super weapon checklist.md` and `10 Homebase checklist.md`.

## Phase 1: Items, ability items and recipes

**Features:** ITM-01 Omen items, ITM-02 Ability items, ITM-03 Custom recipes.

**What to do:**

- Build one `items` package for everything that is a vanilla item with hidden data. Super weapons, the Totem of Null, task books and shop items all use it later, so make that easy.
- Custom recipes are put in next to the ones of Minecraft and are never written to a data pack. They have to stay after `/reload`, and go through the checks of RUL-05 to RUL-08.
- The Admin tab gets about 15 more tools in this update. Sort it into sections with headings, as described under UI in the architecture.
- If a UUID was given in the prompt, put it in `core/OwnerIds.java`. It was never filled in during 1.0.0.

**Try in game:**

- Make a stick that uses Blink 2 three times, and give it to someone without that permission.
- Try to put it in an anvil, a crafting table and a furnace.
- Make a recipe with a named and enchanted sword as the result, and craft it by hand and in a crafter.
- Change a saved item and look at one that already exists.

## Phase 2: Super weapons

**Features:** SWP-01 Super weapons, SWP-02 Orbital strike cannons, SWP-03 Wither skull cannon.

**What to do:**

- Build the shared part (SWP-01) first. Phase 4 and phase 8 only add new kinds to it, so a new weapon should be one small class with its settings.
- A target can be further away than where the world ticks. Keep its chunks active until everything has landed, and let go of them again.
- Speed matters most here. Make explosives in batches with the server limit, and never drop hundreds of items.
- Ceasefire, panic, a server stop and a crash must leave no TNT or skulls behind.
- SWP-04 and SWP-05 come in phase 4, and SWP-06 in phase 8. Do not show them before.

**Try in game:**

- **Make a backup of the world first, or use a test world.**
- Fire all four cannons at the ground far away. Watch how fast the server stays.
- Copy the nuke shot, make it small and with infinite uses, and give it to a friend.
- Fire a wither cannon with 100 rounds from the sky, and one straight ahead with a power of 5.
- Press Ceasefire while TNT is falling. Then roll back a crater from the block logs.
- Fire into an arena where building is off.

## Phase 3: Null members and how they fight

**Features:** NUL-01 Null members, NUL-02 Gear, NUL-03 Soldiers, NUL-04 Commanders.

**What to do:**

- Bots only walk straight ahead now. Give them real path finding and a shared fight brain in `bot`, as described in the architecture. Decoys and test dummies keep working the way they do.
- Build the brain in small parts: senses, target, moving, attacking, items and team play. The settings for how good someone is only change numbers in it.
- Commanders have to feel clearly better than soldiers, and not only have more health or damage.
- 50 of them at once must not make the server slow. Spread thinking over ticks and share paths.
- The horn, rod, orders and totem come in phase 4. For now they are spawned from the Null page and with `/omen null spawn`, and obey whoever spawned them: follow, and attack who their leader attacks.
- If the prompt has an account name for the black skin, make it the default of that setting.

**Try in game:**

- Spawn 1 soldier and fight it on Weak, Normal and Extreme.
- Spawn a commander. Hide behind walls, dig a hole, build up, run away, and use a shield.
- Pop its totem and wait for it to come back.
- Spawn 20 with commanders and hit a mob or a test dummy. Check how fast the server stays.
- Change the gear of soldiers and commanders.
- Join without Omen and look at their skin.

## Phase 4: The Null army

**Features:** SWP-04 Null horn, SWP-05 Null rod, NUL-05 Null horn, NUL-06 Null rod, NUL-07 Orders, NUL-08 Totem of Null, NUL-09 When a null member dies, NUL-10 Null raid, NUL-11 Null disguise, nickname and skin.

**What to do:**

- The horn and the rod are super weapons of phase 2 that call the bots of phase 3.
- Who leads whom is decided in one place: the carrier of the newest Totem of Null, otherwise whoever called them, and nobody during a raid.
- Think through every way to lose the totem: dropping it, dying, a chest, a trade, leaving the server, `/clear`, a snapshot, inventory view and the void.
- Null disguise, nickname and skin go through IdentityService and need a look at every way a name can leak, like in phase 4 of 1.0.0.

**Try in game:**

- Blow the horn, hit a cow, then let a friend or dummy hit you.
- Go through the orders with sneak and use, then send them away.
- Use the rod on a player far away.
- Take the Totem of Null from someone and see who the army follows. Then pop it.
- Switch off "Kicked when they die" and kill one.
- Start a raid with 3 waves on yourself.
- Use the null disguise, a nickname and a skin, chat, and relog.

## Phase 5: New abilities and traits

**Features:** ABL-12 Size Shift, ABL-16 Silence, ABL-17 Mimic, ABL-20 Recall Mark, TRT-12 Long Reach, TRT-13 Iron Stomach, TRT-14 Night Creature, TRT-15 Lucky.

**What to do:**

- Everything runs on the server. Only build what the framework does not do already.
- New damage changes go in the fixed order in the architecture, inside `combat/Combat`.
- Silence is asked in the activation path next to lockdown and freeze, so that ability items are covered too.
- Mimic gives a trait for a time without changing what the player saved or may use.

**Try in game:**

- Go to every size, also in a tunnel that is too low. Check your hearts.
- Silence a friend who has abilities.
- Mimic a trait from a friend or from a test dummy with your own traits.
- Set a recall mark, go to the Nether, and come back with level 2 and level 3.
- Eat rotten flesh and an enchanted golden apple.
- Hit a dummy at night and in the sun.

## Phase 6: Smoke, shields and traps

**Features:** ABL-14 Smoke Bomb, ABL-15 Bubble Shield, ABL-18 Mob Command, ABL-19 Trap Rune.

**What to do:**

- All four are about an area. Build one shared way to keep areas in a world with an owner, a level and an end, that is quick to ask.
- Bubble Shield has to stop everything that can do damage from outside: hits, arrows, potions, explosions, fire charges, breath, super weapons and null members.
- A trap rune and what is inside smoke are secrets. Never send them to a game that may not know them.

**Try in game:**

- Throw smoke, stand in it with a friend, and use X-Sense from outside.
- Put up a bubble, shoot at it, and drop a small TNT cannon on it.
- Place every kind of rune and let a friend step on them.
- Take over a few zombies and attack a dummy.

## Phase 7: Possess

**Features:** ABL-13 Possess.

**What to do:**

- Moving has to feel smooth with a high ping, and the server still decides everything. Look at how `movement` and `features/spectate` do it before choosing a way.
- Every way out must put the player back normally: the mob dies, explodes, unloads, changes dimension or gets a name tag, and the player leaves, is panicked, locked down, frozen or the server crashes.
- Nobody else may see that a mob is possessed, except admins who see hidden players.

**Try in game:**

- Possess a cow, a chicken, a spider, a creeper, an enderman, a ghast and an iron golem. Use right click with each.
- Let the mob die while you are inside, and relog while inside.
- Try one with a name tag.
- Let a friend fight you while you are a ravager.

## Phase 8: More super weapons

**Features:** SWP-06 More super weapons, and everything that comes from it: SWP-07 and up, NUL-12 and up, and RUL-19.

Five parts, made from what was ticked in `9 Super weapon checklist.md` and `10 Homebase checklist.md`. The rules for all weapons come first, so that every weapon after them follows them from the start.

### Part 1: Ammo, limits and storms

**Features:** SWP-07 Ammo, SWP-08 Weapon limit and tracker, SWP-09 Arrow storm, SWP-10 Lightning storm, SWP-11 Nuke formations, SWP-12 For one use, RUL-19 Anvil dupe.

**What to do:**

- Ammo and the limit belong in the shared part (SWP-01) that every weapon goes through, never in one weapon.
- The weapon tracker and the mace tracker are the same code, with only the question what counts being different.
- Everything new is off, or changes nothing, for weapons that exist already.
- Arrows and lightning count for the limit of explosives, and all of them are gone after a ceasefire, a panic, a server stop and a crash.

**Try in game:**

- Fire an arrow storm and a lightning storm, then press Ceasefire while each of them is running.
- Give the arrow storm poison and fire arrows.
- Open the nuke shot, pick every formation once, and fire it.
- Take a weapon for one use, look at its durability, and use it.
- Switch on "Weapons need ammo" and fire a cannon with too little TNT, then with enough.
- Set the limit of the nuke shot to 1. Give yourself one, then try to give a second one. Look at the weapon tracker, put it in a chest, and look again.
- Switch on the anvil dupe with a chance of 100, fill your inventory, and rename things until the anvil breaks.

### Part 2: Wolves and portals

**Features:** SWP-13 Wolf shot, SWP-14 Portal barrage, NUL-12 Leave through portals.

**What to do:**

- Build one shared way to make portals first: many of them scattered in an area, never overlapping, facing where they should, and gone again without a trace. The portal barrage and the Null leaving both use it.
- The portals must never take a player to the Nether, and must not stay in the world after a ceasefire, a panic, a server stop or a crash.
- TNT minecarts go through `Strike#explode`, so that arenas, bubbles, teams, the block log and the limit of explosives count. It is meant to be very destructive.
- Wolves that a weapon calls are never saved, drop nothing, never belong to anyone for good, and go away with a ceasefire. Their effects are settings with a strength and a time.
- Leaving through portals is an order like the others, for the leader and for admins. Whoever cannot reach a portal still goes away after a short time.
- New weapons get ammo, a limit and the tracker by themselves. Only give them a good default for the ammo.

**Try in game:**

- Call the wolves on a dummy and on a friend, with and without effects.
- Fire the portal barrage at the ground, at a wall and in a cave, on a test world.
- Ceasefire while the portals are open. Then stop the server while they are open, and look at the place again.
- Call an army with the horn, and send it away through portals.

### Part 3: Null fighting styles and the boss

**Section of the checklist:** 4. More Null

**What to do:**

- Before coding, add everything that is ticked in this section to `1 Features.md` with an ID (the next free NUL number and up), full behaviour and default numbers. Then delete it from the checklist.
- A style is a set of gear, items and a way to fight, on top of the two ranks. Everything in it can be changed in the UI: gear, trims, and what is in the inventory, such as totems, golden or enchanted golden apples, pearls, potions, rockets and carts.
- Each style has its own trim colour. The basic one keeps the netherite trims, and only has a shield and no totem. The ones with elytra and mace, and commanders, have enchanted golden apples.
- All null members have a black shield with a white dot in the middle, made with banner patterns, so that players without Omen see it too.
- Gear that was saved before this part must still load and look the same, apart from the new shield.
- Also build what is ticked in `10 Homebase checklist.md` and marked with (Part 3).
- Healers and cart users must not hurt their own side. Carts go through the same rules as super weapons.
- The boss uses the brain, stasis and boss bar that are there. It works alone, with an army and in a raid, and its reward is given exactly once.

**Try in game:**

- Call an army with one of each style and fight it with a friend.
- Let the ones with elytra and mace attack you in the open and under a roof.
- Change the trim, gear and items of a style, and look at the ones who are here.
- Start the boss fight, beat every phase, and take the reward.
- Join without Omen and look at the shields and trims.

### Part 4: Bots that learn

**Section of the checklist:** 5. Bots that learn

**What to do:**

- Before coding, add everything that is ticked in this section to `1 Features.md` with an ID (the next free NUL number and up), full behaviour and default numbers. Then delete it from the checklist.
- Better fighting comes first: list what the bots do badly now by reading `bot.brain`, and improve that for all of them. Weak ones must stay weak.
- A move is recorded from an admin: start, fight a dummy or a bot, stop. Save what they did relative to the target and not as places in the world: moving, looking, jumping, switching items, hits, gliding, rockets, pearls and using items, with the time of each.
- When a bot plays a move, the server moves it by the normal rules. It goes on by aiming at the target of now, stops when it cannot work anymore, and the normal brain takes over.
- A bot only plays a move when it has the items for it and the situation is like the one at the start, such as the distance and the height.
- A page for the moves: record, try on a dummy, rename, copy, change, delete, switch on and off, and choose which styles, ranks and single bots use it and how often.
- Moves are saved in a file of their own with a version, have a longest length, and can be exported and imported like presets.
- Also build what is ticked in `10 Homebase checklist.md` and marked with (Part 4).

**Try in game:**

- Record an elytra and mace hit on a dummy, save it, and let a null member use it.
- Try a move in a place that is too low or too small for it.
- Give a move only to commanders, then switch it off.
- Fight bots on Weak, Normal and Extreme, and compare them with before.
- Rename, copy and delete a move, and restart the server.

### Part 5: Ideas from Homebase

**Checklist:** everything that is ticked in `10 Homebase checklist.md`, and what is ticked in sections 1 to 3 of `9 Super weapon checklist.md`.

**What to do:**

- When nothing is ticked, stop and ask, or go on with phase 9.
- Look at the texts and pictures in the folder `Homebase Features` for the ideas that are ticked. Only take the idea, and never build anything with structures.
- Before coding, add everything that is ticked to `1 Features.md` with an ID (the next free number of its kind, such as SWP, NUL, UI or RUL), full behaviour and default numbers. Then delete it from the checklist.
- New weapons are a small `WeaponKind`, new portals come from `omen.portals`, new parts of the screen are a `HudPart`, and all colours come from the theme.
- An idea that needs something from a later phase, such as points to spend, secret tasks or the event builder, is only written down with the number of that phase, and added to the roadmap and the prompt of it.
- Chest menus follow UI-18. When one is ticked here, build the base class for them now, and take that out of phase 10.

**Try in game:** the chat writes this list, because it depends on what was ticked.

## Phase 9: Loot and mobs

**Features:** WLD-01 Loot editor, WLD-02 Mob tuning.

**What to do:**

- Drops are changed at the moment they are made, so nothing has to be reloaded. Tables inside other tables must not count twice.
- Mob tuning uses modifiers that are not saved, so that mobs are normal without Omen.
- Both pages work for every mob of the game from one list, without a list written by hand.

**Try in game:**

- Let zombies drop a diamond with a chance of 50, and use Try.
- Replace what oak leaves drop. Add an Omen item to a village chest that nobody opened.
- Make creepers big, fast and rare. Then reset them and look at old and new ones.

## Phase 10: Profiles, leaderboards, pings and trades

**Features:** UI-18 Chest menus, SOC-01 Player profile page, SOC-02 Leaderboards, SOC-03 Ping marker, SOC-04 Safe trade screen.

**What to do:**

- Build one `stats` package that counts everything. Leaderboards, profiles and later the event builder all read it.
- Build the base class for chest menus (UI-18) first, as described in the architecture. The trade screen is the first one, with real slots for the own side, and buttons for accepting and for the side of the other one. Phases 11 and 12 use it too.
- The trade screen is about items, so read how the Void chest and team chest are saved first. Think through both players leaving, dying and crashing at every moment.
- Pings, profiles and leaderboards must never tell anything about a hidden player.

**Try in game:**

- Open your profile and compare the numbers with Minecraft's statistics.
- Place a leaderboard as floating text, then change its stat.
- Ping a block, a mob and a friend from a team.
- Trade with a friend. Change something after they accepted, close it, and fill your inventory first.
- Try to get the accept button and the items of the other side out of the trade screen: left and right click, shift click, number keys, the key for the other hand, double click, drag, Q, and the middle click in creative mode.

## Phase 11: Shops, bounties and NPCs

**Features:** WLD-03 NPCs, EVT-13 Points shop, EVT-14 Bounties.

**What to do:**

- Items and points must never be lost or doubled. Take the price and give what was bought in the same moment, and save both together.
- The items of a bounty belong to nobody until it is over. Keep them like the pages of the Void chest.
- NPCs are mannequins that Omen makes again at every start and that are never saved in the world.
- The shop and the list of bounties are chest menus (UI-18) from phase 10. A click on something in the shop buys it or opens the next page, and the item in the menu itself can never be taken. Only the chest for the reward of a bounty has real slots.
- An NPC that runs commands as the server is dangerous, so check who sets it, and never put what a player typed in the command.

**Try in game:**

- Make a shop with a sword, a heart, a life and Cloak 1 for 10 minutes. Give yourself points and buy all of it.
- Let the stock run out.
- Try to take items out of the shop without paying: left and right click, shift click, number keys, the key for the other hand, double click, drag, Q, and the middle click in creative mode.
- Put a bounty on a friend, kill them with a full inventory, and use `/bounty claim`.
- Make an NPC that opens the shop, and one that runs a command. Restart the server.

## Phase 12: Sessions, boogeyman and secret tasks

**Features:** EVT-10 Session manager, EVT-11 Boogeyman, EVT-12 Secret tasks.

**What to do:**

- The three work together but also alone. The boogeyman and tasks ask the session when it ends, and have their own end without one.
- Everything that is secret is only ever sent to the player it is for, and to a host who pressed Show.
- All of it goes on after a restart: the time left, who is boogeyman, and every task with how far it is.
- Every check of a task that Omen does itself is one small class, so that more can be added later.
- If any screen here is a chest with items as buttons, it is a chest menu (UI-18).

**Try in game:**

- Start a session of 10 minutes with a break and warnings. Restart the server in the middle.
- Choose a boogeyman with 1 friend or alone, and let it end with and without a kill.
- Give yourself the task to hand in 50 of an item, press Yes with too few, then with enough.
- Give a task that an admin has to pass. Give one from the server console.

## Phase 13: Event builder

**Features:** EVT-09 Event builder.

**What to do:**

- A step only calls what is there already, such as snapshots, teams, arenas, titles, null raids and tasks. Nothing is built a second time.
- Remember everything that an event changed before changing it, and save that first. Stop, a crash and a finished event all go through the same way back.
- The editor has to stay easy: a list of steps, one popup for each step, and a clear message for whatever is missing.

**Try in game:**

- Build: save things, teleport to several places, countdown, wait for the last player left, give everything back. Run it twice.
- Press Stop in the middle. Kill the server in the middle and start it again.
- Try each way to find a winner with a friend or alone.
- Look at the event win on the profile.

## Phase 14: Skill tree

**Features:** SKL-01 Skill tree screen, SKL-02 Unlock tokens, SKL-03 Prices, SKL-04 Goals, SKL-05 Losing levels.

**What to do:**

- Build the server side first: trees, tokens, prices, goals, losing levels and commands. Then the map widget and the player screen. Phase 15 uses the same widget for the creator.
- There is no creator yet, so add the ready made tree of SKL-06 now, and publish it, to have something to try.
- Taking tokens and giving a skill happen in the same moment and are saved together. Two quick clicks must never buy something twice or for too little.
- What is unlocked is a permission source of its own. It must work with roles, temporary access, loadouts, arenas, the preview and Mimic.
- Add tokens as a reward to secret tasks, the points shop and the event builder.

**Try in game:**

- Switch the skill tree on. Test with a player who has no role, because the owner has everything already.
- Open the tree with 2 tokens, unlock two skills, and use them. Relog.
- Make the price go up with every skill, and watch it change.
- Set a goal of 1 mob kill for a level, and reach it.
- Switch on losing a level on death and die. Then reset the player and undo it.
- Unlock something with the commands, without Omen.

## Phase 15: Skill tree creator

**Features:** SKL-06 Skill tree creator, SKL-07 Icons.

**What to do:**

- The creator has to be easy for someone who has never seen it: right click, drag, pull a line, and a side panel for the skill that is picked.
- Everything happens in a draft on the server. Each change is checked there, and publishing replaces the whole tree at once.
- Think through what publishing does to players who own a skill that was removed, moved, changed or made more expensive.
- Icons are only names of textures. Check them on the server, and show the normal icon on every game that does not have one.

**Try in game:**

- Build a small tree from nothing, with lines, a start skill, and two skills that lock each other out.
- Use an item, a player head, a potion effect and a mob texture as icons.
- Use undo and redo, copy a part, then press Try.
- Publish it, remove a skill that someone owns, and publish again. Then go back to the older version.
- Export the tree and import it in another world.

## Phase 16: Maintenance and first time guide

**Features:** RUL-18 Maintenance mode, UI-17 First time guide.

**What to do:**

- The guide comes this late so that it can explain every page. Write the texts for all pages of 1.0.0 and 1.1.0, short and plain.
- A step points at a part of the screen by name and not by its place, so that it stays right with every window size and GUI scale.
- Maintenance is asked before anyone is told that a player joins.

**Try in game:**

- Delete `config/omen/client.json` (keep a copy) and open Omen for the first time.
- Go back and forward, skip, and play a tutorial again with `?`.
- Look at the guide as a normal player.
- Switch on maintenance, let a friend join, then use the Kick button.

## Phase 17: Final pass and 1.1.0

**Features:** none new, checks all of them.

**What to do:**

- No new features. Go through every ID in `1 Features.md` that is marked with 1.1.0 and compare its full text with the code. Fix anything missing or different. Check that the features of 1.0.0 were not broken by it.
- Check that every setting resets, every ability ends cleanly, every payload is checked on the server, and everything behaves without Omen on the client.
- Go through every screen that is a chest, and check that no button item can be taken out in any way (UI-18).
- Look for lost or duplicated items, leaks of hidden players, secrets that are sent to the wrong game, explosives and bots that stay behind, slow tick code and leftover files.
- A world and a `client.json` from 1.0.0 must load without losing anything.
- Bring `README.md` in the root up to date with the new features, commands and keys. Set the version to 1.1.0.

**Try in game:**

- Copy a world from 1.0.0, start it, and check roles, settings, Void chests and lives.
- Play normally with friends for a while with everything on.
- Join with a game that does not have Omen, in Optional mode.
- Copy the jar and world to your own server and start it.
