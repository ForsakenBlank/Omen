# Roadmap

Update 1.1.0. Seventeen phases, in this order. Each is one chat, except phase 8, which has four parts with a chat each. Later phases use the systems from earlier ones. The phases of 1.0.0 are in `Archive/1.0.0/3 Roadmap.md`, and CORE-13 (vanilla sounds) and CORE-14 (singleplayer) still apply to everything.

| Phase | Name | Model | Effort |
| --- | --- | --- | --- |
| 1 | Items, ability items and recipes | Claude Opus 5.6 | high |
| 2 | Super weapons | Claude Opus 5.6 | high |
| 3 | Null members and how they fight | Claude Opus 5.6 | xhigh |
| 4 | The Null army | Claude Opus 5.6 | high |
| 5 | New abilities and traits | Claude Sonnet 5.6 | high |
| 6 | Smoke, shields and traps | Claude Opus 5.6 | high |
| 7 | Possess | Claude Opus 5.6 | xhigh |
| 8 part 1 | More super weapons: Defence and rules | Claude Opus 5.6 | high |
| 8 part 2 | More super weapons: From the sky | Claude Opus 5.6 | high |
| 8 part 3 | More super weapons: Guns and traps | Claude Opus 5.6 | xhigh |
| 8 part 4 | More super weapons: More Null | Claude Opus 5.6 | xhigh |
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

Tick what you want in `9 Super weapon checklist.md` before phase 8 part 1 starts.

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

**Features:** SWP-06 More super weapons.

Four parts, because the checklist has more in it than fits in one chat. Each part builds what is ticked in one section of `9 Super weapon checklist.md`. A part without ticks is skipped, and the same chat goes on with the next one. The rules come first, so that every weapon after them follows them from the start.

### Part 1: Defence and rules

**Section of the checklist:** 3. Defence and rules

**What to do:**

- Do this first, also when this section has no ticks: move every idea that I ticked in section 5 of the checklist (my own ideas) to the section where it fits best, with my notes, so that the right part builds it.
- Only build what is ticked in this section of `9 Super weapon checklist.md`, and follow the notes next to it.
- Before coding, add every ticked idea of this section to `1 Features.md` with an ID (SWP-07 and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- This part comes first because every other weapon has to follow it. Ammo, launch codes, the weapon limit and the launch announcement belong in the shared part (SWP-01) that every weapon goes through, never in one weapon.
- Sky shield and strike radar ask every weapon through the same shared way, also the horn and the rod. A weapon that is added later must work with both without extra code.
- Everything new is off, or changes nothing, for weapons that exist already, so that saved weapons keep working the way they do.

**Try in game:**

- Everything that was built, with one of the old cannons and with the Null horn.
- A weapon that was made before this part. It should still work the same.
- Ceasefire and the panic button while something is running.

### Part 2: From the sky

**Section of the checklist:** 1. From the sky

**What to do:**

- Only build what is ticked in this section of `9 Super weapon checklist.md`, and follow the notes next to it.
- Before coding, add every ticked idea of this section to `1 Features.md` with an ID (the next free SWP number and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Each weapon is one small class that extends `WeaponKind`, with its settings and a `Salvo`. Use the parts that exist, such as aiming, warning, limits, block log and ceasefire. See Phase 2 in `6 API notes.md`.
- Arrows, anvils, potions, creepers, crystals and lightning all count for the limit of explosives on the server, and all of them are gone after a ceasefire, a panic, a server stop and a crash.
- Nothing may stay behind that can be picked up, such as arrows or anvils, unless a setting allows it.
- Bubble Shield, arenas, the grace period and what part 1 added must stop these too.

**Try in game:**

- Every new weapon once, on a test world.
- Ceasefire while each of them is running.
- Each of them on a Bubble Shield, and in an arena where building is off.

### Part 3: Guns and traps

**Section of the checklist:** 2. Guns and traps

**What to do:**

- Only build what is ticked in this section of `9 Super weapon checklist.md`, and follow the notes next to it.
- Before coding, add every ticked idea of this section to `1 Features.md` with an ID (the next free SWP number and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Each weapon is one small class that extends `WeaponKind`, like in part 2. If one is held down, steered or ridden, extend the shared part for it and not only that weapon.
- Whatever changes blocks for a time, such as Sculk prison and Ice age, has to put back exactly what was there, also what was in chests. Save it first, so that it also comes back after a crash or a server stop.
- Whatever moves or holds players must let go of them in every case: they die, leave, change dimension, are panicked, locked down or frozen, or the weapon is stopped.
- Mobs that a weapon calls are never saved, drop nothing, and go away with a ceasefire.

**Try in game:**

- Every new weapon once, on a test world.
- Ceasefire while each of them is running.
- Stop the server in the middle of one that changes blocks, start it again, and look at the place.

### Part 4: More Null

**Section of the checklist:** 4. More Null

**What to do:**

- Only build what is ticked in this section of `9 Super weapon checklist.md`, and follow the notes next to it.
- Before coding, add every ticked idea of this section to `1 Features.md` with an ID (NUL-12 and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Use the bots, the fight brain and the army that are there. Who leads whom is still only asked in `NullArmy#leaderOf`.
- Everything new counts for the limit of null members on the server, goes away with Send away and the panic button, and works in a raid or is left out of it on purpose.
- Null members that look like a real player, or that replace one, go through IdentityService, and must never tell anything about a hidden player.
- What comes by itself, such as watchers and chat, is off by default.

**Try in game:**

- Everything new with and without the Totem of Null.
- Send away and the panic button while it is running.
- A raid with the new null members in it.
- Join without Omen and look at them.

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

**Features:** SOC-01 Player profile page, SOC-02 Leaderboards, SOC-03 Ping marker, SOC-04 Safe trade screen.

**What to do:**

- Build one `stats` package that counts everything. Leaderboards, profiles and later the event builder all read it.
- The trade screen is about items, so read how the Void chest and team chest are saved first. Think through both players leaving, dying and crashing at every moment.
- Pings, profiles and leaderboards must never tell anything about a hidden player.

**Try in game:**

- Open your profile and compare the numbers with Minecraft's statistics.
- Place a leaderboard as floating text, then change its stat.
- Ping a block, a mob and a friend from a team.
- Trade with a friend. Change something after they accepted, close it, and fill your inventory first.

## Phase 11: Shops, bounties and NPCs

**Features:** WLD-03 NPCs, EVT-13 Points shop, EVT-14 Bounties.

**What to do:**

- Items and points must never be lost or doubled. Take the price and give what was bought in the same moment, and save both together.
- The items of a bounty belong to nobody until it is over. Keep them like the pages of the Void chest.
- NPCs are mannequins that Omen makes again at every start and that are never saved in the world.
- An NPC that runs commands as the server is dangerous, so check who sets it, and never put what a player typed in the command.

**Try in game:**

- Make a shop with a sword, a heart, a life and Cloak 1 for 10 minutes. Give yourself points and buy all of it.
- Let the stock run out.
- Put a bounty on a friend, kill them with a full inventory, and use `/bounty claim`.
- Make an NPC that opens the shop, and one that runs a command. Restart the server.

## Phase 12: Sessions, boogeyman and secret tasks

**Features:** EVT-10 Session manager, EVT-11 Boogeyman, EVT-12 Secret tasks.

**What to do:**

- The three work together but also alone. The boogeyman and tasks ask the session when it ends, and have their own end without one.
- Everything that is secret is only ever sent to the player it is for, and to a host who pressed Show.
- All of it goes on after a restart: the time left, who is boogeyman, and every task with how far it is.
- Every check of a task that Omen does itself is one small class, so that more can be added later.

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
- Look for lost or duplicated items, leaks of hidden players, secrets that are sent to the wrong game, explosives and bots that stay behind, slow tick code and leftover files.
- A world and a `client.json` from 1.0.0 must load without losing anything.
- Bring `README.md` in the root up to date with the new features, commands and keys. Set the version to 1.1.0.

**Try in game:**

- Copy a world from 1.0.0, start it, and check roles, settings, Void chests and lives.
- Play normally with friends for a while with everything on.
- Join with a game that does not have Omen, in Optional mode.
- Copy the jar and world to your own server and start it.
