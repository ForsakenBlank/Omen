# Progress

Tick a phase when it is finished and pushed.

- [x] Phase 1: Foundation
- [x] Phase 2: Interface, Home and Console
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

### Phase 2: Interface, Home and Console

Branch: `claude/hopeful-pascal-erf6pu`. It builds on GitHub Actions and locally. Nothing was tried in game yet.

What to know:

- `O` or `/omen` opens the UI, and `O` closes it again. `I` opens a command line over the game. Both keys are in Minecraft's controls under Omen. `/omen help` still prints the help.
- Server and players need this same build, because the network protocol number went up to 2.
- Everything pressed in the UI runs as a command, so the console shows what happened. Outside the Console, the answer appears for a moment at the bottom of the screen.
- In the console a slash is not needed, and neither is `omen` for the commands under it. `role list` is the same as `/omen role list`.
- Answers to console commands go to the console and not to chat. For commands that send a signed chat message, such as `/msg` and `/say`, and on servers without Omen, Minecraft's own way of sending is used. Then the answer is in both.
- Pins, console history and the mini command line settings are in `config/omen/client.json`. They are the same on every server.
- The mini command line starts hidden. Right click Home, then Mini command line. Its Settings has the switch for the game screen and the number of lines.
- When the window gets too small for where a pin was put, the pin moves to the next free place, and goes back when there is room again.
- Owners see the Abilities and Traits tabs while they are empty. Others only see them once they have something in there. Tools are listed in the Abilities tab.

Until phase 3:

- Open on a settings page prints the settings in the Console, where they can be clicked to change them. Open on an admin tool types its command in the Console, or shows the audit log. The panic button works fully, with a question first.

Cannot be tried before phase 4, because there are no abilities yet: pins for abilities and traits, "Ask me each time", and the icons for active abilities and cooldowns on the game screen.
