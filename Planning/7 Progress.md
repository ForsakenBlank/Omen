# Progress

Update 1.1.0. Tick a phase when it is finished and pushed. The notes of 1.0.0 are in `Archive/1.0.0/7 Progress.md`.

- [x] Phase 1: Items, ability items and recipes
- [x] Phase 2: Super weapons
- [x] Phase 3: Null members and how they fight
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
- No UUID was given in the prompt, so `core/OwnerIds.java` stayed empty. It was filled in during phase 2.

### Phase 2: Super weapons

Branch: `claude/brave-mayer-86cjkm`. Build: confirmed by GitHub Actions.

The UUID of the owner is in `core/OwnerIds.java` now.

**What differs from the plan, or was decided:**

- "Not loaded" is about the server. With a view distance of 10 chunks, nothing further away than about 160 blocks is loaded, so the range of 200 is only reached with a higher view distance.
- Aiming stops at water and lava, unless the shooter is under water. Players and mobs do not stop it.
- The fuse only starts when the TNT landed. Otherwise the order from the middle outwards would depend on the ground.
- A line shot ends at the target when there is enough room, and goes on behind it when the target is close. It never starts closer than 6 blocks to the shooter.
- A stab shot always digs its shaft down to bedrock, also with little TNT, because normal TNT only breaks one block of stone. Obsidian and everything harder stops it.
- When the target is under a roof or in a cave, everything starts under the ceiling. Leaves do not count as a roof.
- "Broken blocks drop items" off means that what was in chests is gone too. A rollback brings it back. On: everything is added up and lies at the target when the shot is over, in at most 100 stacks. More than that is lost.
- TNT blocks that are hit just break. They do not go off, because that would be normal TNT that a ceasefire does not find.
- Explosions take at most 20 ms in each tick, and at most 80 explosives are made in each tick. The rest waits.
- Only 12 explosions in each tick have a sound and particles, but they can be seen from 256 blocks away and not only from 64.
- "Hurts their team" also needs friendly fire of that team, because the rule of the team counts more.
- Straight from the shooter: the skulls follow where the shooter looks while it fires. It stops when they die, leave, are frozen or go to another dimension. Aiming at the sky is refused like for every weapon.
- The permission that a weapon can need is "Use super weapons", one for all of them, in the list of admin tools on the access page. It has no page of its own.
- Locking down a player also stops what they fired.
- Changing the shape of a cannon puts its numbers to what fits to that shape.
- Ready made weapons that were deleted do not come back. New makes one again.

**Known limits:**

- Minecraft only shows TNT from about 60 blocks away and skulls from 64. From further away, only the warning and the explosions can be seen.
- What falls down by itself afterwards, such as sand, and water that flows into the crater, is not in the block log. So a rollback does not know about it.
- The list of arenas without super weapons is typed, because the UI does not know the IDs there.

### Phase 3: Null members and how they fight

Branch: `claude/epic-thompson-c6z6hd`. Build: confirmed by GitHub Actions.

No account for the black skin was in the prompt, so that setting is empty. Players without Omen see a normal skin until you put a name in it, under Null, Settings.

**What differs from the plan, or was decided:**

- `/omen null spawn <soldiers> [commanders or auto] [me, nobody or a player]`. With `nobody` they stay where they are and fight whoever attacks them. That is the way to fight against them alone, because a leader cannot hurt their own null members. Otherwise a sword would hit the army that stands around you. Nobody fights a player in creative mode.
- Null members count as members of their leader's team. So without friendly fire, that team and the army cannot hurt each other. Pets and decoys of the leader are safe too.
- Null members also fight whoever attacks them or someone of their side close by. Whoever attacks their leader comes in phase 4 with the horn, as written in NUL-05.
- They go away when their leader has been offline for 30 seconds, or could not be reached for 2 minutes. The first is a part of NUL-09, but without it they would stay forever.
- When one dies, there is a death message, it falls over and leaves. The switches for that come in phase 4 (NUL-09).
- While their leader is hidden by Cloak 3, dead or only watches, they stay where they are.
- Soldiers use their ender pearls only to catch up with someone far away, and not often. Everything else with pearls is only for commanders.
- "Every useful enchantment" leaves out Thorns, because hitting ten soldiers with it would mostly hurt yourself. It also leaves out Knockback, which would push everyone out of reach. Both can be added on the gear page.
- Commanders have 8 golden apples, 2 enchanted ones, 16 pearls and 1 totem. Soldiers have 4 golden apples and 4 pearls.
- The totem of a commander is in its hand below about half of its health. Before that it holds the shield.
- Changes of gear and of how good they are count at once, also for those who are here. How many apples, pearls and totems they have counts for new ones.
- Copy takes the armour, the other hand, and the first sword and axe of the admin. What is held goes first when it is a sword, mace, trident or spear.
- Omen items cannot be gear.
- Bots do not use a horn, a boat or elytra, and do not break or place blocks. A target behind closed walls is only waited for.
- They open wooden doors, and leave them open.
- Not all of them come in the same tick, so 50 of them take about a second.

**Known limits:**

- Two commanders can have the same name when there are more than about 50. In the UI, Send away still takes the right one.
- The skin for players without Omen is looked up at Mojang once. Null members that came before it was found keep the normal skin.
- XP orbs do not fly to bots anymore, also not to test dummies, because bots cannot pick them up.

## Still open from 1.0.0

- Nothing of 1.0.0 was tried in game while it was made. If something turns out to be broken, fix it before building on top of it, and write it here.

## Decided while planning

- Super weapons, ability items and the Totem of Null are vanilla items with hidden data, because new items would keep out players without Omen.
- Minecraft only shows skins that are signed by Mojang to players without Omen. So the black skin of null members needs the name of a real account for them. Omen brings its own black skin for everyone else.
- Possess needs Omen on the player's game. Without it, Minecraft does not send where someone looks while they see through a mob.
- "Ability progression" (the skill tree) had a long note but no tick in the checklist. You asked for it afterwards, so it is in phases 14 and 15.
- The first idea of it was that abilities go up a level through goals. Both ways are in: goals can unlock a level, be needed for it, or give tokens.
- Floating text was not ticked. Only leaderboards have it, because that idea asks for it.
- A sum up at the end of a session was not ticked, so sessions only have a list of when they were and who was there.
