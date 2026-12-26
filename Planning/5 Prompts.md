# Prompts

Update 1.1.0. One per chat, in order. Phase 8 has five parts with a prompt each. Pick the model and effort level shown at the top of the prompt before you send it.

Each chat ends by pasting the next prompt with `PREVIOUS_BRANCH` filled in. If you copy one from this file yourself, replace `PREVIOUS_BRANCH` with the branch the last chat pushed. It is written in `7 Progress.md`.

## Phase 1: Items, ability items and recipes

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

My Minecraft UUID, to make me the owner on a real server: (paste it here, or leave this as it is)

Code Phase 1 of update 1.1.0 of the Omen mod: Items, ability items and recipes.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ITM-01 Omen items
- ITM-02 Ability items
- ITM-03 Custom recipes

Focus:
- Build one items package for everything that is a vanilla item with hidden data. Super weapons, the Totem of Null, task books and shop items all use it later, so make that easy.
- Custom recipes are put in next to the ones of Minecraft and are never written to a data pack. They have to stay after /reload, and go through the checks of RUL-05 to RUL-08.
- The Admin tab gets about 15 more tools in this update. Sort it into sections with headings, as described under UI in the architecture.
- If a UUID was given in the prompt, put it in core/OwnerIds.java. It was never filled in during 1.0.0.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 2 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 2: Super weapons

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 2 of update 1.1.0 of the Omen mod: Super weapons.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- SWP-01 Super weapons
- SWP-02 Orbital strike cannons
- SWP-03 Wither skull cannon

Focus:
- Build the shared part (SWP-01) first. Phase 4 and phase 8 only add new kinds to it, so a new weapon should be one small class with its settings.
- A target can be further away than where the world ticks. Keep its chunks active until everything has landed, and let go of them again.
- Speed matters most here. Make explosives in batches with the server limit, and never drop hundreds of items.
- Ceasefire, panic, a server stop and a crash must leave no TNT or skulls behind.
- SWP-04 and SWP-05 come in phase 4, and SWP-06 in phase 8. Do not show them before.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 3 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 3: Null members and how they fight

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Name of a Minecraft account with a completely black skin: (paste it here, or leave this as it is)

Code Phase 3 of update 1.1.0 of the Omen mod: Null members and how they fight.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- NUL-01 Null members
- NUL-02 Gear
- NUL-03 Soldiers
- NUL-04 Commanders

Focus:
- Bots only walk straight ahead now. Give them real path finding and a shared fight brain in bot, as described in the architecture. Decoys and test dummies keep working the way they do.
- Build the brain in small parts: senses, target, moving, attacking, items and team play. The settings for how good someone is only change numbers in it.
- Commanders have to feel clearly better than soldiers, and not only have more health or damage.
- 50 of them at once must not make the server slow. Spread thinking over ticks and share paths.
- The horn, rod, orders and totem come in phase 4. For now they are spawned from the Null page and with /omen null spawn, and obey whoever spawned them: follow, and attack who their leader attacks.
- If the prompt has an account name for the black skin, make it the default of that setting.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 4 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 4: The Null army

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 4 of update 1.1.0 of the Omen mod: The Null army.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- SWP-04 Null horn
- SWP-05 Null rod
- NUL-05 Null horn
- NUL-06 Null rod
- NUL-07 Orders
- NUL-08 Totem of Null
- NUL-09 When a null member dies
- NUL-10 Null raid
- NUL-11 Null disguise, nickname and skin

Focus:
- The horn and the rod are super weapons of phase 2 that call the bots of phase 3.
- Who leads whom is decided in one place: the carrier of the newest Totem of Null, otherwise whoever called them, and nobody during a raid.
- Think through every way to lose the totem: dropping it, dying, a chest, a trade, leaving the server, /clear, a snapshot, inventory view and the void.
- Null disguise, nickname and skin go through IdentityService and need a look at every way a name can leak, like in phase 4 of 1.0.0.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 5 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 5: New abilities and traits

```text
Model: Claude Sonnet 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 5 of update 1.1.0 of the Omen mod: New abilities and traits.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ABL-12 Size Shift
- ABL-16 Silence
- ABL-17 Mimic
- ABL-20 Recall Mark
- TRT-12 Long Reach
- TRT-13 Iron Stomach
- TRT-14 Night Creature
- TRT-15 Lucky

Focus:
- Everything runs on the server. Only build what the framework does not do already.
- New damage changes go in the fixed order in the architecture, inside combat/Combat.
- Silence is asked in the activation path next to lockdown and freeze, so that ability items are covered too.
- Mimic gives a trait for a time without changing what the player saved or may use.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 6 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 6: Smoke, shields and traps

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 6 of update 1.1.0 of the Omen mod: Smoke, shields and traps.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ABL-14 Smoke Bomb
- ABL-15 Bubble Shield
- ABL-18 Mob Command
- ABL-19 Trap Rune

Focus:
- All four are about an area. Build one shared way to keep areas in a world with an owner, a level and an end, that is quick to ask.
- Bubble Shield has to stop everything that can do damage from outside: hits, arrows, potions, explosions, fire charges, breath, super weapons and null members.
- A trap rune and what is inside smoke are secrets. Never send them to a game that may not know them.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 7 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 7: Possess

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Code Phase 7 of update 1.1.0 of the Omen mod: Possess.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ABL-13 Possess

Focus:
- Moving has to feel smooth with a high ping, and the server still decides everything. Look at how movement and features/spectate do it before choosing a way.
- Every way out must put the player back normally: the mob dies, explodes, unloads, changes dimension or gets a name tag, and the player leaves, is panicked, locked down, frozen or the server crashes.
- Nobody else may see that a mob is possessed, except admins who see hidden players.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 1 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8: More super weapons

Five parts, one chat each, in this order. They are made from what was ticked in `9 Super weapon checklist.md` and `10 Homebase checklist.md`. More can still be ticked there, on the branch that is in the prompt.

## Phase 8 part 1: Ammo, limits and storms

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 8 part 1 of 5 of update 1.1.0 of the Omen mod: Ammo, limits and storms.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- SWP-07 Ammo
- SWP-08 Weapon limit and tracker
- SWP-09 Arrow storm
- SWP-10 Lightning storm
- SWP-11 Nuke formations
- SWP-12 For one use
- RUL-19 Anvil dupe

Focus:
- Ammo and the limit belong in the shared part (SWP-01) that every weapon goes through, never in one weapon.
- The weapon tracker and the mace tracker are the same code, with only the question what counts being different.
- Everything new is off, or changes nothing, for weapons that exist already.
- Arrows and lightning count for the limit of explosives, and all of them are gone after a ceasefire, a panic, a server stop and a crash.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 2 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8 part 2: Wolves and portals

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

I have ticked what I want in "9 Super weapon checklist.md" on the previous branch.

Code Phase 8 part 2 of 5 of update 1.1.0 of the Omen mod: Wolves and portals.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build everything that is ticked in section "2. Guns and traps" of "9 Super weapon checklist.md" fully (SWP-06).

Focus:
- Only build what is ticked in that section, and follow the notes under it. Also build what is ticked in section 1 or 3, if there is anything.
- Before coding, add every one of them to 1 Features.md with an ID (SWP-13 and up, and NUL-12 for leaving through portals), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Build one shared way to make portals first: many of them scattered in an area, never overlapping, facing where they should, and gone again without a trace. The portal barrage and the Null leaving both use it.
- The portals must never take a player to the Nether, and must not stay in the world after a ceasefire, a panic, a server stop or a crash.
- TNT minecarts go through Strike#explode, so that arenas, bubbles, teams, the block log and the limit of explosives count. It is meant to be very destructive.
- Wolves that a weapon calls are never saved, drop nothing, never belong to anyone for good, and go away with a ceasefire. Their effects are settings with a strength and a time.
- Leaving through portals is an order like the others, for the leader and for admins. Whoever cannot reach a portal still goes away after a short time.
- New weapons get ammo, a limit and the tracker by themselves. Only give them a good default for the ammo.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 3 prompt, or this same prompt again if something ticked in this section is not built yet from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8 part 3: Null fighting styles and the boss

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

I have ticked what I want in "9 Super weapon checklist.md" and "10 Homebase checklist.md" on the previous branch.

Code Phase 8 part 3 of 5 of update 1.1.0 of the Omen mod: Null fighting styles and the boss.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build everything that is ticked in section "4. More Null" of "9 Super weapon checklist.md" fully (SWP-06).

Focus:
- Only build what is ticked in that section, and follow the notes under it. Also build what is ticked in "10 Homebase checklist.md" and marked with (Part 3), if there is anything.
- Before coding, add every one of them to 1 Features.md with an ID (the next free NUL number and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- A style is a set of gear, items and a way to fight, on top of the two ranks. Everything in it can be changed in the UI: gear, trims, and what is in the inventory, such as totems, golden or enchanted golden apples, pearls, potions, rockets and carts.
- Each style has its own trim colour. The basic one keeps the netherite trims, and only has a shield and no totem. The ones with elytra and mace, and commanders, have enchanted golden apples.
- All null members have a black shield with a white dot in the middle, made with banner patterns, so that players without Omen see it too.
- Gear that was saved before this part must still load and look the same, apart from the new shield.
- Healers and cart users must not hurt their own side. Carts go through the same rules as super weapons.
- The boss uses the brain, stasis and boss bar that are there. It works alone, with an army and in a raid, and its reward is given exactly once.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 4 prompt, or this same prompt again if something ticked in this section is not built yet from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8 part 4: Bots that learn

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

I have ticked what I want in "9 Super weapon checklist.md" and "10 Homebase checklist.md" on the previous branch.

Code Phase 8 part 4 of 5 of update 1.1.0 of the Omen mod: Bots that learn.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build everything that is ticked in section "5. Bots that learn" of "9 Super weapon checklist.md" fully (SWP-06).

Focus:
- Only build what is ticked in that section, and follow the notes under it. Also build what is ticked in "10 Homebase checklist.md" and marked with (Part 4), if there is anything.
- Before coding, add every one of them to 1 Features.md with an ID (the next free NUL number and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Better fighting comes first: list what the bots do badly now by reading bot.brain, and improve that for all of them. Weak ones must stay weak.
- A move is recorded from an admin: start, fight a dummy or a bot, stop. Save what they did relative to the target and not as places in the world: moving, looking, jumping, switching items, hits, gliding, rockets, pearls and using items, with the time of each.
- When a bot plays a move, the server moves it by the normal rules. It goes on by aiming at the target of now, stops when it cannot work anymore, and the normal brain takes over.
- A bot only plays a move when it has the items for it and the situation is like the one at the start, such as the distance and the height.
- A page for the moves: record, try on a dummy, rename, copy, change, delete, switch on and off, and choose which styles, ranks and single bots use it and how often.
- Moves are saved in a file of their own with a version, have a longest length, and can be exported and imported like presets.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 5 prompt, or this same prompt again if something ticked in this section is not built yet from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8 part 5: Ideas from Homebase

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

I have ticked what I want in "10 Homebase checklist.md" and "9 Super weapon checklist.md" on the previous branch.

Code Phase 8 part 5 of 5 of update 1.1.0 of the Omen mod: Ideas from Homebase.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules. This time also look at the texts and pictures in "Homebase Features", because the ideas come from there.

Build everything that is ticked in "10 Homebase checklist.md", and everything that is still ticked in sections 1, 2, 3 and 4 of "9 Super weapon checklist.md" (SWP-06). If nothing is ticked, stop and ask me.

Focus:
- Only build what is ticked, and follow my notes next to it. Only take ideas from Homebase, never code. Do not build anything with structures.
- Before coding, add every one of them to 1 Features.md with an ID (the next free number of its kind, such as SWP, NUL, UI or RUL), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- An idea that needs something from a later phase is only written down with the number of that phase, and added to the roadmap and the prompt of that phase. Tell me which ones those are.
- Use what is there: WeaponKind for weapons, omen.portals for portals, bot.brain for bots, HudPart for the screen, and the theme for all colours.
- Any screen that is a chest or double chest with items as buttons follows UI-18: a left or right click only opens or changes something, and nobody can ever take the item out, in any way. If one is ticked here, build the base class for it now.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 9 prompt, or this same prompt again if something ticked is not built yet from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 9: Loot and mobs

```text
Model: Claude Sonnet 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 9 of update 1.1.0 of the Omen mod: Loot and mobs.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- WLD-01 Loot editor
- WLD-02 Mob tuning

Focus:
- Drops are changed at the moment they are made, so nothing has to be reloaded. Tables inside other tables must not count twice.
- Mob tuning uses modifiers that are not saved, so that mobs are normal without Omen.
- Both pages work for every mob of the game from one list, without a list written by hand.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 10 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 10: Profiles, leaderboards, pings and trades

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 10 of update 1.1.0 of the Omen mod: Profiles, leaderboards, pings and trades.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- UI-18 Chest menus
- SOC-01 Player profile page
- SOC-02 Leaderboards
- SOC-03 Ping marker
- SOC-04 Safe trade screen

Focus:
- Build one stats package that counts everything. Leaderboards, profiles and later the event builder all read it.
- Build the base class for chest menus (UI-18) first, as described under "Chest menus" in the architecture. Items in it are buttons: a left or right click only opens, changes or does something, and nobody can ever take the item out, not with shift click, number keys, the other hand, double click, dragging, dropping or creative mode. The trade screen is the first one that uses it, with real slots only for the own side.
- The trade screen is about items, so read how the Void chest and team chest are saved first. Think through both players leaving, dying and crashing at every moment.
- Pings, profiles and leaderboards must never tell anything about a hidden player.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 11 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 11: Shops, bounties and NPCs

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 11 of update 1.1.0 of the Omen mod: Shops, bounties and NPCs.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- WLD-03 NPCs
- EVT-13 Points shop
- EVT-14 Bounties

Focus:
- Items and points must never be lost or doubled. Take the price and give what was bought in the same moment, and save both together.
- The items of a bounty belong to nobody until it is over. Keep them like the pages of the Void chest.
- NPCs are mannequins that Omen makes again at every start and that are never saved in the world.
- The shop and the list of bounties are chest menus (UI-18). A click on something in the shop buys it or opens the next page, and the item in the menu itself can never be taken out, in any way. Only the chest for the reward of a bounty has real slots.
- An NPC that runs commands as the server is dangerous, so check who sets it, and never put what a player typed in the command.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 12 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 12: Sessions, boogeyman and secret tasks

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 12 of update 1.1.0 of the Omen mod: Sessions, boogeyman and secret tasks.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- EVT-10 Session manager
- EVT-11 Boogeyman
- EVT-12 Secret tasks

Focus:
- The three work together but also alone. The boogeyman and tasks ask the session when it ends, and have their own end without one.
- Everything that is secret is only ever sent to the player it is for, and to a host who pressed Show.
- All of it goes on after a restart: the time left, who is boogeyman, and every task with how far it is.
- Every check of a task that Omen does itself is one small class, so that more can be added later.
- If any screen here is a chest with items as buttons, it is a chest menu (UI-18), so that nobody can take the items out.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 13 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 13: Event builder

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Code Phase 13 of update 1.1.0 of the Omen mod: Event builder.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- EVT-09 Event builder

Focus:
- A step only calls what is there already, such as snapshots, teams, arenas, titles, null raids and tasks. Nothing is built a second time.
- Remember everything that an event changed before changing it, and save that first. Stop, a crash and a finished event all go through the same way back.
- The editor has to stay easy: a list of steps, one popup for each step, and a clear message for whatever is missing.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 14 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 14: Skill tree

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 14 of update 1.1.0 of the Omen mod: Skill tree.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- SKL-01 Skill tree screen
- SKL-02 Unlock tokens
- SKL-03 Prices
- SKL-04 Goals
- SKL-05 Losing levels

Focus:
- Build the server side first: trees, tokens, prices, goals, losing levels and commands. Then the map widget and the player screen. Phase 15 uses the same widget for the creator.
- There is no creator yet, so add the ready made tree of SKL-06 now, and publish it, to have something to try.
- Taking tokens and giving a skill happen in the same moment and are saved together. Two quick clicks must never buy something twice or for too little.
- What is unlocked is a permission source of its own. It must work with roles, temporary access, loadouts, arenas, the preview and Mimic.
- Add tokens as a reward to secret tasks, the points shop and the event builder.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 15 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 15: Skill tree creator

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Code Phase 15 of update 1.1.0 of the Omen mod: Skill tree creator.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- SKL-06 Skill tree creator
- SKL-07 Icons

Focus:
- The creator has to be easy for someone who has never seen it: right click, drag, pull a line, and a side panel for the skill that is picked.
- Everything happens in a draft on the server. Each change is checked there, and publishing replaces the whole tree at once.
- Think through what publishing does to players who own a skill that was removed, moved, changed or made more expensive.
- Icons are only names of textures. Check them on the server, and show the normal icon on every game that does not have one.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 16 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 16: Maintenance and first time guide

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 16 of update 1.1.0 of the Omen mod: Maintenance and first time guide.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- RUL-18 Maintenance mode
- UI-17 First time guide

Focus:
- The guide comes this late so that it can explain every page. Write the texts for all pages of 1.0.0 and 1.1.0, short and plain.
- A step points at a part of the screen by name and not by its place, so that it stays right with every window size and GUI scale.
- Maintenance is asked before anyone is told that a player joins.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 17 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 17: Final pass and 1.1.0

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Code Phase 17 of update 1.1.0 of the Omen mod: Final pass and 1.1.0.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the folders Archive and "Homebase Features", starting with "4 Rules for every chat.md", and follow those rules.

Focus:
- No new features. Go through every ID in 1 Features.md that is marked with 1.1.0 and compare its full text with the code. Fix anything missing or different. Check that the features of 1.0.0 were not broken by it.
- Check that every setting resets, every ability ends cleanly, every payload is checked on the server, and everything behaves without Omen on the client.
- Go through every screen that is a chest, and check that no button item can be taken out in any way (UI-18).
- Look for lost or duplicated items, leaks of hidden players, secrets that are sent to the wrong game, explosives and bots that stay behind, slow tick code and leftover files.
- A world and a client.json from 1.0.0 must load without losing anything.
- Bring README.md in the root up to date with the new features, commands and keys. Set the version to 1.1.0.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the "Plan the next update" prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Plan the next update

Tick what you want in `8 Next update checklist.md` first, and commit it to the branch that is in the prompt.

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Plan the next update of the Omen mod. Version 1.1.0 is finished. Do not write any mod code in this chat.

First fetch the previous branch above and merge it into your own branch. Then read everything in the Planning folder and look through the code. In the Archive folder, only read what you need.

I have ticked what I want in "8 Next update checklist.md". If nothing is ticked, stop and ask me to tick some first.

- Follow any notes I wrote next to the ideas.
- Move 1.1.0's roadmap, prompts, progress, ticked checklist, "9 Super weapon checklist.md", "10 Homebase checklist.md" and the folder "Homebase Features" into "Planning/Archive/1.1.0/".
- Add every ticked idea to "1 Features.md" with an ID, full behaviour and a phase. Drop the ones I did not tick. Mark what is finished as 1.1.0 without a phase.
- Update the architecture where the new features need it.
- Write a new roadmap, progress file and prompts file in the same style, one prompt per phase, each with a model and effort level.
- Replace the checklist with a new one full of fresh ideas for the update after this one. Do not repeat anything I left unticked, also not from the checklists in the Archive folder.

No testing please, I will test the mod.

When you are done: commit and push to your branch. Then paste the first new phase prompt here in the chat in one code block so I can copy it into the next chat, with its model and effort lines at the top and PREVIOUS_BRANCH replaced with the branch you pushed. Each prompt must end by telling its chat to paste the next one the same way, and the last one must paste this planning prompt again for the update after.
```
