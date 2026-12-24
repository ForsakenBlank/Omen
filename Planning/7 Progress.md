# Progress

Tick a phase when it is finished and pushed.

- [x] Phase 1: Foundation
- [ ] Phase 2: Interface, Home and Console
- [ ] Phase 3: Settings and Admin pages
- [ ] Phase 4: Cloak, Disguise and identity
- [ ] Phase 5: Movement
- [ ] Phase 6: Combat and survival
- [ ] Phase 7: Storage and utility
- [ ] Phase 8: Bots and information abilities
- [ ] Phase 9: Lives, death and messages
- [ ] Phase 10: Spectating and replay
- [ ] Phase 11: World rules
- [ ] Phase 12: Moderation
- [ ] Phase 13: Role extras
- [ ] Phase 14: Event tools
- [ ] Phase 15: Interface extras
- [ ] Phase 16: Final pass and 1.0.0

## Notes per phase

Each chat adds a heading for its phase with: branch name, whether the build is confirmed, anything that differs from the plan, and known problems.

### Phase 1: Foundation

Branch: `claude/stoic-brahmagupta-zykwvv`. It builds on GitHub Actions and locally. Nothing was tried in game yet.

What to know:

- No owner UUID was given, so `core/OwnerIds.java` is empty and the log warns about it. The singleplayer host and the server console are owner. On a real server, put the UUID in that file, or give yourself the Admin role from the console.
- There are no abilities or traits until phase 4. Until then `/omen use` is hidden, and levels, use or edit, cooldowns, charges, costs, time limits and debuffs cannot be tried. The code for them is finished and every new feature gets them by itself.
- The only setting so far is `client_mode.mode`. It starts as Optional, because the plan did not name a default.
- `/omen` always prints help. Phase 2 makes it open the UI.

Different from the plan, or decided here:

- `/omen preset` is in the command list of the architecture, but presets are RUL-15, so they come in phase 3.
- Added `/omen usefor <player> <feature>` as the admin form of `use`. The target still needs the permission and pays the cost. It has its own permission, `admin.use_for`.
- Lockdowns and the panic hold are saved in `lockdown.json`.
- Permissions are called `feature.<id>`, `settings.<page>` and `admin.<tool>`. `feature.all`, `settings.all`, `admin.all` and `all` cover everything in them, also what is added later.
- What the architecture calls settings groups are pages in the code. A page has its own permission and holds smaller groups. Reset works for a setting, group, page, feature or everything.
- Someone with "edit" on a feature can change all of its settings for themselves, including the cooldown, cost and debuffs.
- Costs are free in creative mode. Debuffs are not. A health debuff stops at half a heart and never kills.
- Panic turns off abilities. While it is held, traits cannot be triggered either, but passive traits such as extra hearts stay. Lockdown takes traits away too.
- An operator cannot act as the owner with `/execute as`. Command blocks, signs and functions cannot run Omen commands.
- Clicking a command in chat only fills it in. Minecraft asks for confirmation on every click that runs a restricted command.
- Reading the audit log is not logged, because that would move the entries while paging. Every other admin command is.
