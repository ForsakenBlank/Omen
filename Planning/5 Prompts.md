# Prompts

Update 1.1.0. One per chat, in order. Phase 8 has four parts with a prompt each. Pick the model and effort level shown at the top of the prompt before you send it.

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

Four parts, one chat each, in this order. Tick what you want in `9 Super weapon checklist.md` before part 1, and commit it to the branch that is in the prompt. A part without ticks is skipped.

## Phase 8 part 1: Defence and rules

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

I have ticked the extra super weapons that I want in "9 Super weapon checklist.md" on the previous branch.

Code Phase 8 part 1 of 4 of update 1.1.0 of the Omen mod: More super weapons, Defence and rules.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build everything that is ticked in section "3. Defence and rules" of "9 Super weapon checklist.md" fully (SWP-06).

Focus:
- Only build what is ticked in section "3. Defence and rules" of the checklist, and follow the notes next to it. The other sections have their own parts.
- If nothing at all is ticked in the whole checklist, and no part of phase 8 is finished yet, I forgot it. Stop, build nothing, and give me the link to edit the file on GitHub.
- Do this first, also when this section has no ticks: move every idea that I ticked in section 5 of the checklist (my own ideas) to the section where it fits best, with my notes, so that the right part builds it.
- If nothing in this section is ticked, write in 7 Progress.md that this part was skipped, and build part 2 in this same chat, following its prompt in 5 Prompts.md. Do the same again if that one is empty too.
- Before coding, add every ticked idea of this section to 1 Features.md with an ID (SWP-07 and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- This part comes first because every other weapon has to follow it. Ammo, launch codes, the weapon limit and the launch announcement belong in the shared part (SWP-01) that every weapon goes through, never in one weapon.
- Sky shield and strike radar ask every weapon through the same shared way, also the horn and the rod. A weapon that is added later must work with both without extra code.
- Everything new is off, or changes nothing, for weapons that exist already, so that saved weapons keep working the way they do.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 2 prompt, or this same prompt again if something ticked in this section is not built yet. If you also did a later part, paste the prompt after that one. Take it from "5 Prompts.md" and paste it here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8 part 2: From the sky

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

I have ticked the extra super weapons that I want in "9 Super weapon checklist.md" on the previous branch.

Code Phase 8 part 2 of 4 of update 1.1.0 of the Omen mod: More super weapons, From the sky.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build everything that is ticked in section "1. From the sky" of "9 Super weapon checklist.md" fully (SWP-06).

Focus:
- Only build what is ticked in section "1. From the sky" of the checklist, and follow the notes next to it. The other sections have their own parts.
- If nothing in this section is ticked, write in 7 Progress.md that this part was skipped, and build part 3 in this same chat, following its prompt in 5 Prompts.md. Do the same again if that one is empty too.
- Before coding, add every ticked idea of this section to 1 Features.md with an ID (the next free SWP number and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Each weapon is one small class that extends WeaponKind, with its settings and a Salvo. Use the parts that exist, such as aiming, warning, limits, block log and ceasefire. See Phase 2 in 6 API notes.md.
- Arrows, anvils, potions, creepers, crystals and lightning all count for the limit of explosives on the server, and all of them are gone after a ceasefire, a panic, a server stop and a crash.
- Nothing may stay behind that can be picked up, such as arrows or anvils, unless a setting allows it.
- Bubble Shield, arenas, the grace period and what part 1 added must stop these too.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 3 prompt, or this same prompt again if something ticked in this section is not built yet. If you also did a later part, paste the prompt after that one. Take it from "5 Prompts.md" and paste it here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8 part 3: Guns and traps

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

I have ticked the extra super weapons that I want in "9 Super weapon checklist.md" on the previous branch.

Code Phase 8 part 3 of 4 of update 1.1.0 of the Omen mod: More super weapons, Guns and traps.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build everything that is ticked in section "2. Guns and traps" of "9 Super weapon checklist.md" fully (SWP-06).

Focus:
- Only build what is ticked in section "2. Guns and traps" of the checklist, and follow the notes next to it. The other sections have their own parts.
- If nothing in this section is ticked, write in 7 Progress.md that this part was skipped, and build part 4 in this same chat, following its prompt in 5 Prompts.md. Do the same again if that one is empty too.
- Before coding, add every ticked idea of this section to 1 Features.md with an ID (the next free SWP number and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Each weapon is one small class that extends WeaponKind, like in part 2. If one is held down, steered or ridden, extend the shared part for it and not only that weapon.
- Whatever changes blocks for a time, such as Sculk prison and Ice age, has to put back exactly what was there, also what was in chests. Save it first, so that it also comes back after a crash or a server stop.
- Whatever moves or holds players must let go of them in every case: they die, leave, change dimension, are panicked, locked down or frozen, or the weapon is stopped.
- Mobs that a weapon calls are never saved, drop nothing, and go away with a ceasefire.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 part 4 prompt, or this same prompt again if something ticked in this section is not built yet. If you also did a later part, paste the prompt after that one. Take it from "5 Prompts.md" and paste it here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8 part 4: More Null

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

I have ticked the extra super weapons that I want in "9 Super weapon checklist.md" on the previous branch.

Code Phase 8 part 4 of 4 of update 1.1.0 of the Omen mod: More super weapons, More Null.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build everything that is ticked in section "4. More Null" of "9 Super weapon checklist.md" fully (SWP-06).

Focus:
- Only build what is ticked in section "4. More Null" of the checklist, and follow the notes next to it. The other sections have their own parts.
- If nothing in this section is ticked, do not build anything. Write in 7 Progress.md that this part was skipped, push, and paste the next prompt.
- Before coding, add every ticked idea of this section to 1 Features.md with an ID (NUL-12 and up), full behaviour and default numbers, in the same style. Then delete it from the checklist.
- Use the bots, the fight brain and the army that are there. Who leads whom is still only asked in NullArmy#leaderOf.
- Everything new counts for the limit of null members on the server, goes away with Send away and the panic button, and works in a raid or is left out of it on purpose.
- Null members that look like a real player, or that replace one, go through IdentityService, and must never tell anything about a hidden player.
- What comes by itself, such as watchers and chat, is off by default.
- If there is more than fits in one chat, build a good part of it completely and leave the rest ticked.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this part.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 9 prompt, or this same prompt again if something ticked in this section is not built yet. Take it from "5 Prompts.md" and paste it here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 9: Loot and mobs

```text
Model: Claude Sonnet 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 9 of update 1.1.0 of the Omen mod: Loot and mobs.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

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

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- SOC-01 Player profile page
- SOC-02 Leaderboards
- SOC-03 Ping marker
- SOC-04 Safe trade screen

Focus:
- Build one stats package that counts everything. Leaderboards, profiles and later the event builder all read it.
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

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- WLD-03 NPCs
- EVT-13 Points shop
- EVT-14 Bounties

Focus:
- Items and points must never be lost or doubled. Take the price and give what was bought in the same moment, and save both together.
- The items of a bounty belong to nobody until it is over. Keep them like the pages of the Void chest.
- NPCs are mannequins that Omen makes again at every start and that are never saved in the world.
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

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- EVT-10 Session manager
- EVT-11 Boogeyman
- EVT-12 Secret tasks

Focus:
- The three work together but also alone. The boogeyman and tasks ask the session when it ends, and have their own end without one.
- Everything that is secret is only ever sent to the player it is for, and to a host who pressed Show.
- All of it goes on after a restart: the time left, who is boogeyman, and every task with how far it is.
- Every check of a task that Omen does itself is one small class, so that more can be added later.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 13 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 13: Event builder

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Code Phase 13 of update 1.1.0 of the Omen mod: Event builder.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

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

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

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

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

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

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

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

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder except the Archive folder, starting with "4 Rules for every chat.md", and follow those rules.

Focus:
- No new features. Go through every ID in 1 Features.md that is marked with 1.1.0 and compare its full text with the code. Fix anything missing or different. Check that the features of 1.0.0 were not broken by it.
- Check that every setting resets, every ability ends cleanly, every payload is checked on the server, and everything behaves without Omen on the client.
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
- Move 1.1.0's roadmap, prompts, progress, ticked checklist and "9 Super weapon checklist.md" into "Planning/Archive/1.1.0/".
- Add every ticked idea to "1 Features.md" with an ID, full behaviour and a phase. Drop the ones I did not tick. Mark what is finished as 1.1.0 without a phase.
- Update the architecture where the new features need it.
- Write a new roadmap, progress file and prompts file in the same style, one prompt per phase, each with a model and effort level.
- Replace the checklist with a new one full of fresh ideas for the update after this one. Do not repeat anything I left unticked, also not from the checklists in the Archive folder.

No testing please, I will test the mod.

When you are done: commit and push to your branch. Then paste the first new phase prompt here in the chat in one code block so I can copy it into the next chat, with its model and effort lines at the top and PREVIOUS_BRANCH replaced with the branch you pushed. Each prompt must end by telling its chat to paste the next one the same way, and the last one must paste this planning prompt again for the update after.
```
