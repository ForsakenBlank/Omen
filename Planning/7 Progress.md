# Progress

Update 1.1.0. Tick a phase when it is finished and pushed. The notes of 1.0.0 are in `Archive/1.0.0/7 Progress.md`.

- [ ] Phase 1: Items, ability items and recipes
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
