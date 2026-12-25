# Prompts

One per chat, in order. Pick the model and effort level shown at the top of the prompt before you send it.

Each chat ends by pasting the next prompt with `PREVIOUS_BRANCH` filled in. If you copy one from this file yourself, replace `PREVIOUS_BRANCH` with the branch the last chat pushed. It is written in `7 Progress.md`.

## Phase 1: Foundation

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: claude/funny-ritchie-cy456y

My Minecraft UUID: (paste it here, or leave this as it is)

Code Phase 1 of the Omen mod: Foundation.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- CORE-01 One jar and client mode
- CORE-02 Owner
- CORE-03 Roles and permissions
- CORE-04 Access by level
- CORE-05 Use or edit
- CORE-06 Lockdown
- CORE-07 Reset to defaults
- CORE-08 Debuffs
- CORE-09 Cooldowns, charges and costs per role
- CORE-10 Panic button
- CORE-11 Audit log
- CORE-12 Admins get everything
- ROL-02 Priority and inheritance

Focus:
- Remove the template example mixins and texts. Fill in fabric.mod.json with real name, description and author ForsakenBlank.
- Build data, setting, permission, feature, command, net and log packages as described in the architecture.
- Owner UUID goes in core/OwnerIds. If none was given, leave it empty with a clear log warning, and rely on the singleplayer host and console being owner.
- Role priority and inheritance (ROL-02) is part of the permission engine now. Its UI comes later.
- Everything must be usable by command, because there is no UI yet.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 2 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 2: Interface, Home and Console

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 2 of the Omen mod: Interface, Home and Console.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- UI-01 Omen screen
- UI-02 Home and pins
- UI-03 Pin settings
- UI-04 Create a command pin
- UI-05 Name and icon
- UI-06 Console
- UI-07 Mini command line

Focus:
- Make the Omen widget set and theme class first. Every later screen uses them.
- Home: pins, drag, auto organise, both right click menus, pin settings, ask each time popup, name and icon picker.
- Console tab, mini command line on Home and on the HUD.
- A simple HUD strip in a fixed spot for active abilities and cooldowns. The HUD editor in phase 15 makes it movable.
- Abilities and Traits tabs list whatever is registered, so they are nearly empty until phase 4. Pins for commands must work now.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 3 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 3: Settings and Admin pages

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 3 of the Omen mod: Settings and Admin pages.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- CORE-03 Roles and permissions (UI part)
- CORE-04 Access by level (UI part)
- CORE-05 Use or edit (UI part)
- CORE-06 Lockdown (UI part)
- CORE-07 Reset to defaults (UI part)
- CORE-08 Debuffs (UI part)
- CORE-11 Audit log (UI part)
- RUL-02 Max hearts
- RUL-15 Settings presets

Focus:
- Settings pages are made from the setting definitions, with reset per setting, group, page and everything.
- Admin pages: Players, Roles, Access (per level tick boxes and use or edit), Lockdown, Audit log, Admin console.
- Debuff editor widget that every feature reuses.
- Presets with file export and import, and the Max hearts rule.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 4 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 4: Cloak, Disguise and identity

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Code Phase 4 of the Omen mod: Cloak, Disguise and identity.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ABL-01 Cloak
- ABL-03 Disguise
- ABL-05 Silent Step
- RUL-13 Name tags and tab list

Focus:
- Build IdentityService first, then Cloak, Disguise, Silent Step and the name tag and tab list controls on top of it.
- Cloak 3 has the most ways to leak: tab list, chat sender, death messages, sounds, particles, containers, tripwires, plates, sculk, mob targeting, command suggestions, projectiles, item pickup and join or leave messages. Go through all of them.
- Every way of leaving a cloak or disguise must leave the player fully normal, including relogging and crashing.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 5 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 5: Movement

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 5 of the Omen mod: Movement.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ABL-09 Blink
- ABL-10 Swap
- TRT-01 Double jump
- TRT-02 Dash
- TRT-04 Wall Climb
- TRT-05 Water Walker

Focus:
- Movement runs on both sides: the client moves, the server checks and allows it. Keep it smooth with high ping.
- Stop vanilla from kicking or rubber banding players for allowed Omen movement, only while it is active.
- Leave a clean way for the phase 12 cheat flags to know when movement came from Omen.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 6 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 6: Combat and survival

```text
Model: Claude Sonnet 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 6 of the Omen mod: Combat and survival.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ABL-11 Freeze Touch
- TRT-03 Health
- TRT-06 Lifesteal
- TRT-07 Second Wind
- TRT-08 Berserk
- TRT-09 Elemental Affinity
- TRT-10 Scavenger
- TRT-11 Item Magnet

Focus:
- All effects run on the server.
- Damage changes must work with each other in a fixed order: Berserk, then damage, then Lifesteal, then Second Wind.
- Health and Lifesteal must respect Max hearts.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 7 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 7: Storage and utility

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 7 of the Omen mod: Storage and utility.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- UTL-01 Void chest
- UTL-02 Void chest extras
- UTL-03 Portable stations
- UTL-04 Inventory view
- UTL-05 Homes
- RUL-03 Ender Chest size

Focus:
- Losing or duplicating items is the worst thing that can go wrong here. Think through two viewers, disconnects, death with a screen open, crashes and full inventories.
- Void chest and its extras, Ender Chest size, portable stations, inventory view with offline players, homes.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 8 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 8: Bots and information abilities

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 8 of the Omen mod: Bots and information abilities.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- ABL-02 X-Sense
- ABL-04 Decoy
- ABL-06 Tracker
- ABL-07 Footprints
- ABL-08 Eavesdrop
- TST-01 Test dummy

Focus:
- Bundle Carpet inside the jar behind BotService and include its licence. Pin the exact version that supports 1.21.11.
- Decoy, test dummy with its own admin UI page, X-Sense, Tracker, Footprints, Eavesdrop.
- The server decides what these abilities reveal. Cloak 3 users must stay hidden.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 9 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 9: Lives, death and messages

```text
Model: Claude Sonnet 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 9 of the Omen mod: Lives, death and messages.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- LIF-01 Lives
- LIF-02 Life colours
- LIF-03 Gift a life
- LIF-04 Out of lives
- LIF-05 Life and health log
- RUL-01 Lives per player
- RUL-12 Death and join messages
- RUL-17 Message distance

Focus:
- Lives, colours, gifting, out of lives rules, the log with undo and reveal, death and join messages, message distance.
- Names and colours go through IdentityService. Chat from hidden players must stay hidden at every distance.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 10 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 10: Spectating and replay

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 10 of the Omen mod: Spectating and replay.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- SPC-01 Spectate
- SPC-02 Spectator overlay
- SPC-03 Spectator restrictions
- SPC-04 Death replay

Focus:
- Spectate command, player list, next and previous, overlay, restrictions, death replay.
- Teams come in phase 14, so SPC-03 gets everything except the teammates only option now. Keep the check easy to extend.
- Handle the watched player changing dimension, dying, leaving or cloaking. Put the viewer back exactly as they were.
- The replay ghost is only visible to the person watching it.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 11 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 11: World rules

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 11 of the Omen mod: World rules.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- RUL-04 Vanilla mechanics
- RUL-05 Mace limit and tracker
- RUL-06 Item limits
- RUL-07 Enchantment caps
- RUL-08 Recipe control
- RUL-09 Dimension locks
- RUL-10 Grace period
- RUL-11 World border
- RUL-14 Sleep, time and weather
- RUL-16 Commands and cheats

Focus:
- Vanilla mechanics, mace limit and tracker, item limits, enchantment caps, recipe control, dimension locks, grace period, world border, sleep and time, command toggles.
- The mace tracker gives each mace a hidden ID and remembers where it was last seen, because unloaded chunks cannot be searched. Maces from before the mod count once they are seen. Say this in the UI.
- Item limits and recipe rules must also cover crafters, shift click, hoppers into players, bundles and shulker boxes.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 12 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 12: Moderation

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 12 of the Omen mod: Moderation.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- MOD-01 Freeze player
- MOD-02 Block and chest logs
- MOD-03 Rollback
- MOD-04 Cheat flags
- MOD-05 Warn, mute, kick, ban
- MOD-06 Admin chat

Focus:
- Freeze, block and chest logs, inspect popup, rollback, cheat flags, punishments with history, admin chat.
- Logging and searching never run on the server thread. Rollback works in small batches.
- Cheat flags ignore Omen movement and server lag, and only ever alert.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 13 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 13: Role extras

```text
Model: Claude Sonnet 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 13 of the Omen mod: Role extras.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- CORE-09 Cooldowns, charges and costs per role (UI part)
- ROL-01 Temporary permissions
- ROL-02 Priority and inheritance (UI part)
- ROL-03 Preview as player
- ROL-04 Loadouts

Focus:
- Temporary permissions, UI for priority and inheritance, preview as player, loadouts, and the UI for cooldowns, charges and costs per role.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 14 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 14: Event tools

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 14 of the Omen mod: Event tools.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- EVT-01 Teams
- EVT-02 Arena regions
- EVT-03 Arena reset
- EVT-04 Countdowns and titles
- EVT-05 Scoreboard and timer
- EVT-06 Random role draw
- EVT-07 Inventory save and restore
- EVT-08 Polls

Focus:
- Teams, arenas and their rules, arena reset, countdowns and titles, sidebar, role draw, inventory snapshots, polls.
- Add the arena rule check to the ability activation path.
- Add the teammates only option to the spectator restrictions from phase 10 (SPC-03), now that teams exist.
- Snapshots must survive a crash in the middle of an event, and must not be restorable twice.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 15 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 15: Interface extras

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Code Phase 15 of the Omen mod: Interface extras.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Build all of these fully, as described in "1 Features.md":
- UI-08 Search bar
- UI-09 Custom keybinds
- UI-10 HUD editor
- UI-11 Home layouts
- UI-12 Folders
- UI-13 Macros
- UI-14 Themes
- UI-15 Recent and favourites
- UI-16 Debug overlay

Focus:
- Search bar, keybinds, HUD editor, Home layouts, folders, macros, themes, recent and favourites, debug overlay.
- Old client files from earlier phases must still load.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the Phase 16 prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Phase 16: Final pass and 1.0.0

```text
Model: Claude Opus 5.6
Effort: xhigh
Previous branch: PREVIOUS_BRANCH

Code Phase 16 of the Omen mod: Final pass and 1.0.0.

First fetch the previous branch above and merge it into your own branch, because main may not have the latest work. Then read everything in the Planning folder, starting with "4 Rules for every chat.md", and follow those rules.

Focus:
- No new features. Go through every ID in 1 Features.md and compare its full text with the code. Fix anything missing or different.
- Check that every setting resets, every ability ends cleanly, every payload is checked on the server, and everything behaves without Omen on the client.
- Look for lost or duplicated items, leaks of hidden players, slow tick code and leftover files.
- Write a proper README.md for the repo with install steps, commands and default keys. Set the version to 1.0.0.

Do not test the mod or write tests, I will test it myself. Only make sure it compiles so I get a jar. Only build this phase.

When you are done: update "7 Progress.md" and "6 API notes.md", commit and push to your branch. Then tell me shortly what you built, where to get the jar and what to try in game. At the very end, paste the "Plan the next update" prompt from "5 Prompts.md" here in the chat in one code block so I can copy it into the next chat. Keep its model and effort lines at the top, and replace PREVIOUS_BRANCH with the branch you pushed. Keep this same instruction at the bottom of it, so that chat pastes the one after it too.
```

## Plan the next update

Tick what you want in `8 Next update checklist.md` first.

```text
Model: Claude Opus 5.6
Effort: high
Previous branch: PREVIOUS_BRANCH

Plan the next update of the Omen mod. Version 1.0.0 is finished. Do not write any mod code in this chat.

First fetch the previous branch above and merge it into your own branch. Then read everything in the Planning folder and look through the code.

I have ticked what I want in "8 Next update checklist.md". If nothing is ticked, stop and ask me to tick some first.

- Follow any notes I wrote next to the ideas.
- Move 1.0.0's roadmap, prompts and progress into "Planning/Archive/1.0.0/".
- Add every ticked idea to "1 Features.md" with an ID, full behaviour and a phase. Drop the ones I did not tick.
- Update the architecture where the new features need it.
- Write a new roadmap, progress file and prompts file in the same style, one prompt per phase, each with a model and effort level.
- Replace the checklist with a new one full of fresh ideas for the update after this one. Do not repeat anything I left unticked.

No testing please, I will test the mod.

When you are done: commit and push to your branch. Then paste the first new phase prompt here in the chat in one code block so I can copy it into the next chat, with its model and effort lines at the top and PREVIOUS_BRANCH replaced with the branch you pushed. Each prompt must end by telling its chat to paste the next one the same way, and the last one must paste this planning prompt again for the update after.
```
