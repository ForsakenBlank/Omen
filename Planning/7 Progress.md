# Progress

Update 1.1.0. Tick a phase when it is finished and pushed. The notes of 1.0.0 are in `Archive/1.0.0/7 Progress.md`.

- [x] Phase 1: Items, ability items and recipes
- [ ] Phase 2: Super weapons
- [ ] Phase 3: Null members and how they fight
- [ ] Phase 4: The Null army
- [ ] Phase 5: New abilities and traits
- [ ] Phase 6: Smoke, shields and traps
- [ ] Phase 7: Possess
- [ ] Phase 8: More super weapons
- [ ] Phase 9: Loot and mobs
- [ ] Phase 10: Profiles, leaderboards, pings and trades
- [ ] Phase 11: Shops, bounties and NPCs
- [ ] Phase 12: Sessions, boogeyman and secret tasks
- [ ] Phase 13: Event builder
- [ ] Phase 14: Skill tree
- [ ] Phase 15: Skill tree creator
- [ ] Phase 16: Maintenance and first time guide
- [ ] Phase 17: Final pass and 1.1.0

## Notes per phase

Each chat adds a heading for its phase with: branch name, whether the build is confirmed, anything that differs from the plan, and known problems.

### Phase 1: Items, ability items and recipes

Branch: `claude/peaceful-heisenberg-d015q3`. Build: confirmed by GitHub Actions.

**What differs from the plan, or was decided:**

- An item with one use left whose ability stays on, such as Cloak, does not break at the click. It stays with 0 uses, so that using it again can turn the ability off, and breaks when the ability is over. Otherwise a normal player could never turn it off. When the ability comes back at the next login, the item waits too.
- Holding the button down is one press. Without that, a stick with three Blinks would be empty in half a second.
- Blocks that open, such as chests, doors and levers, go before the item with a right click. On an entity the item is used, and the entity does nothing.
- Uses also count down in creative mode.
- An own cooldown takes the place of the cooldown and the charges of the ability. Its time counts for the player and not for the single item, and shows on the item like in Minecraft.
- Players who are out of lives cannot use Omen items, because they cannot use any ability.
- Omen items never stack, and as the result of a recipe there is always one.
- Dispensers only drop them, mobs do not pick them up, bows do not shoot them, and they do not pay for abilities that cost items.
- A deleted item stays dead, also when a new one gets the same name.
- A custom recipe that is the same as another one is refused only while the other one is on. So a recipe of Minecraft can be switched off in RUL-08 and made again in another way. "The same" means that the same items could make both.
- `/omen recipe on` and `off` and the switch in RUL-08 are the same switch.
- Everyone has all custom recipes in the recipe book from the start. Nothing in the world unlocks them.
- Extra commands for what the UI can do: `/omen recipe info`, `time`, `xp`, `limit`, `reset`, and `write`, which the editor uses.
- The Null heading in the Admin tab shows up with its first tool in phase 3.
- X-Sense through an item also needs Omen on the player's game, like the ability itself.

**Known limits:**

- The recipe book cannot fill in a recipe that asks for an Omen item. It takes normal items, and then nothing comes out.
- The list of a stonecutter only knows types of items. An Omen item made of stone shows everything that stone can become, and all of it makes nothing.
- When a custom recipe is deleted while a player is offline, Minecraft writes a line about an unknown recipe in the log when they join. That is harmless.
- No UUID was given in the prompt, so `core/OwnerIds.java` is still empty.

## Still open from 1.0.0

- The UUID of the owner was never given, so `core/OwnerIds.java` is empty. The prompt of phase 1 has a line for it.
- Nothing of 1.0.0 was tried in game while it was made. If something turns out to be broken, fix it before building on top of it, and write it here.

## Decided while planning

- Super weapons, ability items and the Totem of Null are vanilla items with hidden data, because new items would keep out players without Omen.
- Minecraft only shows skins that are signed by Mojang to players without Omen. So the black skin of null members needs the name of a real account for them. Omen brings its own black skin for everyone else.
- Possess needs Omen on the player's game. Without it, Minecraft does not send where someone looks while they see through a mob.
- "Ability progression" (the skill tree) had a long note but no tick in the checklist. You asked for it afterwards, so it is in phases 14 and 15.
- The first idea of it was that abilities go up a level through goals. Both ways are in: goals can unlock a level, be needed for it, or give tokens.
- Floating text was not ticked. Only leaderboards have it, because that idea asks for it.
- A sum up at the end of a session was not ticked, so sessions only have a list of when they were and who was there.
