# Progress

Tick a phase when it is finished and pushed.

- [x] Phase 1: Foundation
- [x] Phase 2: Interface, Home and Console
- [x] Phase 3: Settings and Admin pages
- [x] Phase 4: Cloak, Disguise and identity
- [x] Phase 5: Movement
- [x] Phase 6: Combat and survival
- [x] Phase 7: Storage and utility
- [x] Phase 8: Bots and information abilities
- [x] Phase 9: Lives, death and messages
- [x] Phase 10: Spectating and replay
- [x] Phase 11: World rules
- [x] Phase 12: Moderation
- [x] Phase 13: Role extras
- [x] Phase 14: Event tools
- [x] Phase 15: Interface extras
- [x] Phase 16: Final pass and 1.0.0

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

Cannot be tried before phase 4, because there are no abilities yet: pins for abilities and traits, "Ask me each time", and the icons for active abilities and cooldowns on the game screen.

### Phase 3: Settings and Admin pages

Branch: `claude/gracious-curie-1e19ip`. It builds on GitHub Actions and locally. Nothing was tried in game yet.

What to know:

- Server and players need this same build, because the network protocol number went up to 3.
- Pages open on top of a tab. The `<` button or Escape goes back.
- Open pages follow along. When another admin or a command changes something, it shows right away. Only the audit log stays as it is while reading, because new entries would move everything. The admin console does follow along.
- Fields for settings and names send with Enter, or by clicking somewhere else. Escape puts the old value back. The `+` and `-` buttons go up by ten with Shift.
- Every change in the UI still runs as a command, so the console and the audit log show it. Only exporting and importing presets is not a command, because the file is on the player's own computer. Both are in the audit log.
- Max hearts is under Server settings, Lives and health. It starts at 0, which is no limit, because the plan did not name a default.
- Red and golden hearts count together for Max hearts. At full health a golden apple gives no golden hearts when the limit is reached, and healing takes golden hearts away again when both together go above it.
- A preset has every setting of the server, with those of abilities and traits. Values that were set for one role or player are not in it and do not change. Switching needs access to every settings page that changes.
- Exported presets go to `config/omen/presets` in the game folder. Importing always makes a new preset and never replaces one.
- New permissions: `admin.players`, `admin.presets` and `admin.console`.

Different from the plan, or decided here:

- The Admin console shows what admins do while it happens, with a console under it. The plan only named it, and says that phase 12 also writes warnings there.
- Priority and inheritance of roles can be seen but not changed in the UI, and settings pages have no choice for one role or player. Both are planned for phase 13. The commands for them work.
- Settings pages of abilities and traits can switch between "For everyone" and "Only for me". Who can only use something sees its settings without being able to change them.
- `/omen reset` can end with `me`, for the player's own values. This was needed for the reset buttons of players who can edit a feature.
- A setting that is set to its default value on the server counts as not changed.

Cannot be tried before phase 4, because there are no abilities yet: level ticks, use or edit, the debuff editor, and "Only for me".

### Phase 4: Cloak, Disguise and identity

Branch: `claude/jolly-cerf-524amq`. It builds on GitHub Actions and locally. Nothing was tried in game yet. Every mixin target was compared with the bytecode of 1.21.11, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 4.
- **Owners and admins see through everything by default.** They see cloaked players normally, with a note such as "(Cloak 3)" in the player list. To see what everyone else sees, switch off Admin, "See hidden players", or use `/omen seehidden off`. It has its own permission, `admin.see_hidden`, and is remembered per player.
- Commands: `/cloak [level]`, `/disguise [level] <mob or player>`, `/silentstep [level]`, `/omen seehidden`, and `/omen identity <player>` with `name`, `skin`, `offlist`, `hidetag` or `reset`. The settings are on the page "Names and tab list", and `/omen settings names ...` works too.
- One player's name, skin and place in the list are changed in Admin, Players, the player, "Names and tab list".
- Everything works for players without Omen, because the server changes what it sends to each player.
- Cloak uses no potion effect. So milk does not end it, it does not touch real potions, and nothing is saved with the player. After a crash everyone is normal.
- "Turn on again at login" is off by default. With it on, someone who left with Cloak 3 comes back without a join message.
- Your own messages in chat show the name that others see, so you can check it alone.
- A disguise is only seen by others. Your own game shows you as yourself, also from behind.

What Cloak 3 covers for everyone who cannot see through it: the body, tab list, `/list`, the server list before joining, command suggestions, names and selectors in commands, chat, `/msg`, `/me` and `/say`, death messages and the death screen, join, leave and advancement messages, sounds, particles, block cracks, containers, tripwires, plates, sculk, Wardens, mob targeting, projectiles while they fly, item and XP pickup, the locator bar, maps, leashes, vehicles, scores, sleeping, pushing, and placing a block where they stand. Redstone ore, dripleaves and pets do not react either.

What still shows, on purpose: blocks that change (a door that opens, a block that is placed or broken), items that are dropped, and the horse or boat that is ridden. Spawners, trial spawners and vaults still notice a hidden player.

Different from the plan, or decided here:

- A deadly hit from Cloak 3 has the random name in the death message, and ends the cloak after it. When an earlier hit already ended the cloak, the real name is shown.
- Join, leave and advancement messages of hidden players are not shown at all. Everything else that names them has the 20 random characters.
- "Admins are not affected" means the owner, and everyone in the Admin role or a role that copies it. A value that is set for their role or for them still counts, so an admin can switch the rules on to test them.
- Level 2 ends when a player or mob hits. Lava and falling only end level 3.
- Someone disguised as a mob keeps their own name in chat and in the player list. Only a death message about someone they killed names the mob.
- Someone disguised as a player who is online is left out of the player list, because that name would be in it twice.
- "Allowed mobs" is empty by default, which means every mob. The Ender Dragon and armour stands are not possible.
- People with another name, another skin or a disguise are not on the locator bar, because its colours would give them away.
- Hide name tags, anonymous list, leave off the list, and hide coordinates can differ per role and player.
- `/omen reset` can now end with `player <name>`. The settings page of one player needed it.

Known limits:

- A skin of someone who is not online is looked up at Mojang. That takes a moment, and does not work without internet.
- Your own footsteps only go quiet with Omen on your own game. Others never hear them either way.

### Phase 5: Movement

Branch: `claude/amazing-keller-s8r0bs`. It builds locally, and every push builds on GitHub Actions. Nothing was tried in game yet. Every mixin target was compared with the bytecode of 1.21.11, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 5.
- **The owner and admins have all four traits right away, at the highest level.** Walking into a wall climbs it, and water holds you up until you crouch. Switch them off in the Traits tab, or pick a lower level there.
- Commands: `/blink [level]` and `/swap [level]`. The dash key is `R`, in Minecraft's controls under Omen.
- Double jump, dash, climbing and walking on water happen on the player's own game right away. The server checks each one, and puts the player back when it was not allowed.
- Dash is always level, also when looking up or down. It works on the ground too.
- One use of Wall Climb is from the first hold until landing, and one use of Water Walker is from the first step until land or sinking. Cooldown, charges, cost and debuffs count per use. For Double Jump and Dash, the debuff "when it ends" comes on landing.
- Jumps, dashes and climbing time also come back in water, on ladders, while riding and while flying in creative.

Different from the plan, or decided here:

- In creative, pressing jump twice quickly still starts flying. Press it a bit slower for a double jump, or test in survival.
- With an elytra on, jumping in the air opens the elytra as usual and not a double jump. Otherwise 100 jumps would make the elytra useless.
- Falling on water does no damage with Water Walker, the same as normal water.
- Water Walker also works on flowing water, and on seagrass and other plants in water.
- Swap has a warning sound setting, off by default, and a warning time of half a second before the swap happens. The cost is not given back when the other player is gone by then.
- Swap does not work on players who are hidden or disguised as a mob, unless you see through that. It would tell who they are.
- Blink lets you fall on at the same speed, but the fall starts counting again from the new place. It goes through as many thin walls as there are on the way.
- Debuffs of traits that are used, such as these four, only count during a use. Before this they would have counted all the time.

Known limits:

- Minecraft allows a player to claim more than these checks can see, as it does without Omen. Finding cheaters is part of phase 12, which can ask Omen what it allowed.

### Phase 6: Combat and survival

Branch: `claude/zealous-noether-zstdvl`. It builds locally, and every push builds on GitHub Actions. Nothing was tried in game yet. Every mixin target was compared with the code of 1.21.11, but that does not replace trying it.

What to know:

- **The owner and admins have all seven traits right away, at the highest level.** That includes 5 extra hearts, and a hint after joining to pick an element. Switch them off in the Traits tab.
- Everything here also works for players without Omen, because the server does all of it.
- Commands: `/freezetouch [level]`, and `/element fire`, `/element water` or `/element earth`. `/element` alone switches the trait off or on.
- A hit goes through a fixed order: Berserk makes it stronger, Minecraft takes the damage off, Lifesteal heals the attacker with what was really taken, and then Second Wind can save the victim. A hit that kills still heals.
- Traits can be changed for one person on their access page now. Admin, Access, the player, then Settings next to the ability or trait.
- Extra hearts are empty when someone gets them, like with a health boost. They are full after dying.
- One use, for the cooldown, cost and debuffs: a hit that heals for Lifesteal, a save for Second Wind, a doubled drop for Scavenger, and picking an element for Elemental Affinity. For Berserk it is from the first stronger hit until the health is back above the threshold, and for Item Magnet for as long as there is something to pull.

Different from the plan, or decided here:

- Health has no cooldown, charges or cost either, because it is never activated. It starts at 5 extra hearts, because the plan did not name a default.
- A totem is used before Second Wind. With a totem in the hand, the hit would not kill.
- Second Wind has one cooldown setting per level, instead of the usual single one.
- Berserk grows from nothing at half health to the full multiplier with no health left. It counts for arrows too.
- Freeze Touch only counts for hits by hand. A hit that is completely blocked, or that kills, does not use it up. The frost does no damage. Leather armour keeps the frost off, like in powder snow, but not the slowness.
- Lifesteal has an extra setting, "Also from mobs", off by default. It makes trying it alone possible.
- "Can change it later" of Elemental Affinity is off by default, but on for admins. To see what a player gets, switch it off for yourself.
- Scavenger drops everything from that mob or ore a second time. What a mob wears, holds or picked up never counts.
- Ores that were pushed by a piston or made by a command count as placed too. This is saved in the chunks and not in the `omen` folder, so that it always fits the blocks.
- Item Magnet leaves things alone that do not fit in the inventory. It pauses during Cloak 3, because flying items would show where the player is.
- Something the player throws away comes back after 2 seconds, unless it is on the ignore list.

Known limits:

- Ores that were placed before this version cannot be told apart from natural ones.
- Item Magnet does not pull through walls.

### Phase 7: Storage and utility

Branch: `claude/dreamy-allen-i7xcl9`. It builds locally, and every push builds on GitHub Actions. Nothing was tried in game yet. Every mixin target was compared with the code of 1.21.11, but that does not replace trying it. **Make a backup of the world before trying this phase, because it changes how items are saved.**

What to know:

- Server and players need this same build, because the network protocol number went up to 6.
- Everything here also works for players without Omen. The screens are the normal ones of Minecraft. Only the pages in the Omen UI need Omen.
- Void chest: `/voidchest [page]`, `/voidchest deposit`, `/voidchest search <item>`, `/voidchest rename <page> [name]`, `/voidchest icon <page> [item]` and `/voidchest list`. In the UI: Abilities, Void chest, Open.
- Homes: `/home [name]`, `/home set [name]`, `/home delete <name>` and `/home list`. In the UI: Abilities, Homes, Open.
- Stations: `/craft`, `/anvil`, `/grindstone`, `/stonecutter`, `/smithing` and `/enchanting`.
- Inventory view: `/invsee <player>` and `/invsee <player> ender`. In the UI: Admin, Players, the player. The last row is helmet, chestplate, leggings, boots, offhand.
- Ender Chest size: Server settings, Storage.

How items are kept safe:

- A player and everything they trade items with are saved in the same moment. That happens every time Minecraft saves the player, and when a screen closes after something changed. The two files are still written after each other, so a crash in the few milliseconds between them can leave the last change in only one of them.
- Everyone who looks at the same page or player uses the same items, so nothing exists twice.
- When a player dies, leaves, changes world, loses access or is locked down, or the server stops, the screen closes. What is on the cursor or still lies in a station goes back to the player, and on the ground when there is no room.
- The view of an offline player closes when they join, and the changes are saved right before their file is read. The view of an online player closes when they die or leave.
- A page that cannot be written, for example because the disk is full, stays in memory and is tried again. The owner is told when they join.
- A page whose file is broken opens empty, and the old file is kept as `.broken`. A single item that cannot be read, for example because its mod is missing, stays in the file and comes back with the mod.

Different from the plan, or decided here:

- Homes have a default of 3 per player and a warm up of 3 seconds. Moving and damage both cancel it. The 60 seconds after a fight can be changed too, and also count for admins. Dying ends it.
- Going home is refused when blocks are in the way or the place is outside of the world border.
- When max homes or the number of Void chest pages gets lower, nothing is deleted. Old homes keep working, and pages above the limit come back when it goes up again.
- Quick deposit takes from the hotbar too, because it should take everything that matches. A setting turns that off. Armour and offhand are never taken. Items only go to pages that already have the same item.
- Searching also looks inside of shulker boxes and bundles.
- Portable stations do not need the block by default. The enchanting table counts 15 bookshelves by default. The portable anvil never wears out.
- Nobody can change the inventory of the owner, except for the owner. Others who may use Inventory view can only look.
- Every click that changes something in another inventory is one entry in the audit log, with the slot, the item and its enchantments.
- Your own inventory cannot be viewed, because the same slots twice in one screen would double items. Your own Ender Chest works.

Known limits:

- The items in Ender Chest rows 4 to 6 are in Minecraft's own player file. Without Omen, Minecraft deletes them the next time it saves the player. Empty those rows before removing Omen.
- The crafting grid and the cursor of the other player are not shown in Inventory view.
- Suggestions in the UI for `/home` do not list the names of homes. In chat and the console they do.

### Phase 8: Bots and information abilities

Branch: `claude/festive-feynman-u2drr4`. It builds locally, and every push builds on GitHub Actions. Nothing was tried in game yet. Every mixin target was compared with the code of 1.21.11 and with the mixins of Carpet, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 7.
- Carpet 1.4.194 is inside the Omen jar, so it does not have to be installed. Its own commands, such as `/carpet` and `/player`, come with it. Only operators can use `/player`. Bots made with that command are not bots of Omen, and count as normal players.
- Commands: `/decoy [level]`, `/xsense [level]`, `/tracker [level] <player>`, `/footprints [level]`, `/eavesdrop [level] [place, remove or clear]`.
- Test dummies: Admin, Test dummies in the UI, or `/omen dummy` with `list`, `spawn [name]`, `remove <name or all>`, `health`, `armour`, `hold`, `offhand`, `rate`, `follow` and `copy`. The permission is `admin.bots`.
- A test dummy counts as a player for hits, cloaks, traits and abilities. When it runs out of health, it shows a death message and comes back with all of it. It does not hit back until its rate is higher than 0.
- Minecraft commands find a dummy by its name, such as `/effect give Dummy`. Bots are never part of `@a`, and `@e` does find them.
- Bots are never in the player list and never saved. They do not count for sleeping or the number of players, never drop or pick up anything, and do not go through portals.
- **The owner and admins see through cloaks by default**, so X-Sense, Tracker and Footprints find hidden players for them. Use `/omen seehidden off` to test what others get.

Different from the plan, or decided here:

- Decoys last 30 seconds, one at a time, with 16 half hearts. When there are too many, the oldest one bursts. The copied armour and items only look real: no protection, no enchantments and nothing inside.
- A level 3 decoy fights whoever hit it last, and otherwise the nearest player. That includes test dummies. It never fights its owner, and nobody who is cloaked. Its damage is a setting, 2 half hearts by default, whatever it holds.
- A decoy looks like the name and skin that others see. For someone disguised as a mob, it is their normal look.
- Decoys and listeners go away when their owner dies, leaves, is locked down or loses access, and with the panic button.
- Healing from a decoy does not work with Lifesteal, because someone could hit their own.
- Players who are disguised as a mob are not found by X-Sense, Tracker and Footprints either, because that would tell who they are.
- With "Finds Cloak 3" on, X-Sense shows a box and not an outline for them, because the player's game does not know that they exist.
- When someone who is tracked gets hidden, disguised or leaves, the tracker always says the same: "You lost track of".
- At levels 1 and 2 the tracker shows no distance, and the game only gets the direction.
- Footprints that were made during Cloak 3 or a disguise as a mob stay hidden, also after it ends. Older ones stay visible.
- Eavesdrop plays sounds around the player, from the direction and distance they have from the listener. What the player hears by themselves is not played twice. Chat near a listener is shown with its number. Until message distance (phase 9) everyone reads all chat anyway, so it mostly tells where someone is. It can be switched off.
- Removing a listener is free and starts no cooldown.

Known limits:

- Chunks around a bot stay loaded, like around a player.
- Eavesdrop does not hear music from jukeboxes, and nothing in places that are not loaded.
- In the UI, the suggestions of Tracker do not list test dummies. Typing the name works.
- Hitting a decoy of level 1 or 2 does not end a cloak, because it is not a player. Level 3 does.

### Phase 9: Lives, death and messages

Branch: `claude/charming-goodall-dm4u90`. It compiles locally (without Carpet, whose download is blocked there) and builds on GitHub Actions. Nothing was tried in game yet. Mixin targets were checked against the remapped jar, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 8.
- **Lives are on by default, with 3.** Dying while testing other things counts too. Switch off under Server settings, Lives and health, or use `/omen lives give <you> 10`.
- Commands: `/omen lives` (your own), `/omen lives get, give, take, set, reset <player>`, `/omen lives log [page]` and `log player <name>`, `/omen lives undo <id>`, `/omen lives reveal <id>`, and `/gift <player>`.
- In the UI: Admin, Lives is the log with Undo and Reveal. Admin, Players, the player has -1, +1 and Set.
- New permissions: `admin.lives` and `admin.reveal`.
- Message settings are under Server settings, Chat and messages.

Different from the plan, or decided here:

- Players who never lost or got a life follow "Lives per player", also when it is changed later. Giving, taking or a death fixes their number.
- The owner and the singleplayer host become spectator where the rule is Kick or Temporary ban.
- "Kick" kicks again at every join while they have no lives. "Temporary ban" uses Minecraft's ban list, lasts 1 hour by default, and they come back with 1 life. Both can be changed. A pardon of a vanilla operator is taken back at the next join while the time is not over, so give lives instead.
- Ghosts are in adventure mode and invisible (a setting). They cannot break, place, use, hit, pick up, drop or move items, take no damage (the void and `/kill` still work), and mobs leave them alone. Spectators and ghosts cannot use abilities or traits, except for the owner.
- Given back lives put spectators at their spawn point.
- Life colours use the 16 colours of Minecraft, because name tags only have those. Someone disguised as another player has that player's colour.
- A cloaked or disguised person in the log is shown as others saw them ("Someone", the mob, or the disguise). The player filter only finds those shown names.
- Max hearts changes are logged from the value players actually have, so effects such as Health Boost show up too. Who caused it is only known for commands and the UI.
- Undoing a heart change adds or takes half hearts that stay with the player. `/omen lives reset` removes them.
- Own death and join texts know `{player}` and `{killer}`. "Disguised" puts 20 random letters in place of every player name.
- "Roles that hear everything" is empty by default, also for admins, so that the range can be tested.
- Message distance covers chat and `/me`. `/say`, `/msg`, team messages, joins, leaves, advancements and the gift announcement reach everyone.

### Phase 10: Spectating and replay

Branch: `claude/determined-lamport-ik6olo`. It compiles locally (without Carpet, whose download is blocked there) and builds on GitHub Actions. Nothing was tried in game yet. Every mixin target was compared with the bytecode of 1.21.11, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 9.
- Commands: `/spectate <player>`, `next`, `previous`, `list` and `stop`. `/spectate` alone stops, or shows the list. `/replay`, `/replay <player>`, `/replay list` and `/replay stop`. `/spectate watch <player>` works for someone who is called "next" or "stop".
- Minecraft has its own `/spectate` for operators, which only works for spectators. That one is now `/minecraft:spectate`, with the same arguments. Data packs that use it need the new name.
- In the UI: Abilities, Spectate, Open has the list with Previous, Next and Stop. Abilities, Death replay, Open has the deaths. Admin, Players, the player has a Watch button.
- Sneaking stops both, and puts the viewer back.
- Put back are: dimension, place, direction, speed, fall distance, game mode, flying, gliding, air, fire, frost, and what they were riding. Health, hunger, effects and the parrots on their shoulders stand still meanwhile. It is also saved, so a crash or leaving in between puts them back at the next join.
- The overlay needs Omen on the viewer's game. Without it, spectating works with text above the hotbar.
- **Players without lives can always use Spectate**, unless a role or player is denied it. Everyone else needs the permission. Everyone can watch their own death, unless denied. Watching the deaths of others is a new permission, `admin.replay`.
- The rules for players without lives (SPC-03) are under Server settings, Lives and health, Players without lives: keep their chat apart, who they can watch, and if spectators can fly around. **All of them start open**, because the plan calls them options.
- Test dummies can be watched too, which makes trying the overlay alone possible. They never really die and use no portals, so those two need a second player.

Different from the plan, or decided here:

- While the watched player is dead, the viewer waits in that place and goes on when they are back. When the player leaves, gets hidden, changes who they look like, becomes a spectator or runs out of lives, it ends with the same message for all of those, and the viewer is put back.
- "Who they can watch" is Anyone, Players with chosen roles, or Nobody. Teammates only comes with the teams in phase 14. It is one more entry in `WatchRule` and one line in `DeadRules#allows`.
- Limiting who can be watched only helps when "Spectators can fly around" is off, because a spectator could fly to anyone. The description says so. Minecraft's own ways, clicking on a player and the menu on the number keys, follow the rules too.
- Players without lives who are kept apart can still read what living players write. Private, team and `/say` messages are covered as well, and "Roles that hear everything" get all of it.
- Watching someone needs a player who did not fight another player in the last 10 seconds, except for admins, so that it is no way out of a fight. The same goes for replays.
- Nobody gets advancements for places where they only watch, and nothing but `/kill` hurts them there.
- The overlay leaves out Cloak and Disguise of the watched player, and the lives of someone with another name, for viewers who do not see through those.
- The replay is seen from a camera behind the ghost, and not by flying around, because that would let living players look through walls. The ghost is see-through with an outline.
- The replay shows the figure of who died, not of others. Blocks are how they are now. After a change of dimension it only has the time since then.
- Only the last death of each player is kept, at most 200, until the server stops. Recording can be switched off, and the 10 seconds can be 3 to 60.
- A death while cloaked, disguised or under another name is only in the list of admins who see through that.

Known limits:

- The player list shows a viewer in italics, like every spectator in Minecraft.
- After going to another dimension, the picture needs a moment to load.
- Someone who watches another player and is killed with `/kill` respawns at their spawn point, with their items and old game mode.

### Phase 11: World rules

Branch: `claude/adoring-newton-layvz0`. It compiles locally (without Carpet, whose download is blocked there) and builds on GitHub Actions. Nothing was tried in game yet. Every mixin target was compared with the bytecode of 1.21.11, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 10.
- Five new pages under Server settings: Combat, Items and recipes, Enchantments, World and dimensions, and Commands. Three new admin tools with their own permissions: Mace tracker (`admin.maces`), Grace period (`admin.grace`) and World border (`admin.border`).
- Commands: `/omen maces`, `/omen maces forget <id>`, `/omen grace start [time]`, `/omen grace stop`, `/omen border size <blocks> [time]`, `/omen border centre <x> <z>`, `/omen border start` and `/omen border stop`. Everything else is a setting, also as `/omen settings combat`, `items`, `enchantments`, `world` and `commands`.
- Everything here works for players without Omen, because the server does all of it.
- **The owner and admins can enter a locked dimension.** To test a lock alone, use `/omen settings world enter_locked me set off`.
- **Item limits do not count in creative mode.** Test them in survival.
- The recipe list opens from Items and recipes, "Recipes that are off". The game of a player does not know the recipes, so the server searches.
- Dates for dimension locks are on the clock of the server. `in 2h` works too. When the date comes, the lock and the date are both reset.
- A grace period can be tried alone with a test dummy, which counts as a player.
- Turning cheats off also works for the owner in singleplayer. `/omen` and the UI still work, so it can be switched on again.

How the mace tracker works:

- Each mace gets a hidden ID in its custom data. It is noticed in containers that change or get loaded, in entities that appear, and once a second in what players have. Shulker boxes and bundles are searched too.
- A mace that is not where it was, although that place is loaded, is searched for in all loaded entities. After three seconds without a trace it does not count anymore. If it shows up later, it counts again.
- A mace that was copied, for example with the middle mouse button in creative mode, gets an ID of its own.
- Chests that nobody opened yet are left alone, because looking into them would fill them.

Different from the plan, or decided here:

- The plan says "hoppers into players". Minecraft has no hoppers that put items in a player. What they and droppers throw is picked up from the ground, and that follows the limit.
- Only crafting is blocked by the mace limit. `/give`, creative mode and loot can go above it, and those maces count. 0 is no limit.
- "Forget" for a mace is not in the feature list. It is for maces in a part of the world that was deleted, which would otherwise count forever.
- Items above an item limit are never taken from players, for example when the limit gets lower. They only cannot get more. What lies on the cursor, in a crafting grid or in an anvil counts as carried. Items that are made while they are taken, such as in a crafting table, are only given when all of them fit. Admins who put items in someone's inventory and `/item` can go above it.
- Item limits, commands that are off, and entering locked dimensions can differ per role and player.
- Enchantments above the normal highest level come from combining two of the same level in an anvil, or from `/enchant`. Tables, loot and villagers stay at the normal level, because otherwise everyone could just buy them. The anvil still says "Too expensive" at 40 levels.
- "Existing items" starts at Keep. Lower changes items for good, and only the ones that players carry, have in their Ender Chest, or look at in a container. Items given with `/give` are not new enchantments, so they only follow the caps with Lower.
- Switched off potions can still be brewed. They do nothing.
- Without end crystals, the dragon cannot be brought back. Crystals on the towers stay normal.
- Locked dimensions let nothing through the portals, items and mobs too. Players who are inside go to their spawn point, which can be switched off. Homes in there do not work either.
- A grace period and the border stages only count while the server runs. A restart goes on where it stopped.
- Grace covers hits, arrows, pets, TNT, crystals and bad potion effects of players. Lava, fire and respawn anchors have nobody behind them in Minecraft, so they still hurt.
- The border has the same size in every dimension by default. The Nether gets the matching middle, and the End keeps its island in the middle. Changing the size by hand stops stages that are running.
- Sleeping, locked time and locked weather do not change the game rules of Minecraft. They come back as they were.
- Commands that are off stay usable for the server console, command blocks and data packs. `/omen` cannot be switched off.

Known limits:

- Recipes that are off still show in Minecraft's own recipe book. Nothing comes out, and a message says why.
- A mace that is put somewhere by another mod, in a kind of storage that Minecraft does not know, is only found when it comes back.
- On the player's own game, a shield or pearl that is switched off shows for a moment before the server stops it.

### Phase 12: Moderation

Branch: `claude/sweet-curie-y4toea`. It compiles locally (without Carpet, whose download is blocked there) and builds on GitHub Actions. Nothing was tried in game yet. Every mixin target was compared with the bytecode of 1.21.11, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 11.
- Six new admin tools, each with its own permission: Freeze players (`admin.freeze`), Punishments (`admin.punish`, for warn, mute, kick, ban and the history), Block and chest logs (`admin.block_log`), Rollback (`admin.rollback`), Cheat flags (`admin.cheat_flags`) and Admin chat (`admin.admin_chat`). Give the last one to a role to let that role into the admin chat.
- One new settings page: Server settings, Moderation.
- Everything here works for players without Omen, because the server does all of it. Only the popup of inspect mode needs Omen on the admin's own game. Without it, the history is in chat.
- Commands: `/omen freeze <player> [off]`, `/omen warn`, `mute`, `unmute`, `kick`, `ban`, `unban`, `/omen history [player <player>]`, `/omen inspect`, `/omen blocklog near <radius>` or `at <x> <y> <z>`, both with `player:<name>`, `time:<time>` and `page:<number>`, `/omen rollback count <player> <radius> <time>`, then `confirm` or `cancel`, `/omen rollback undo [id]`, `/omen flags`, and `/omen adminchat [message]`, which is also `/ac`.
- **The logs only know what happened since this version was installed.** Nothing older can be looked up or rolled back.
- **The owner cannot be frozen or punished**, also not by themselves. To try freeze alone, use a test dummy.

How the parts work:

- Freeze: the player's own game is told that it has no speed, jump, gravity and reach, and the server ignores nearly everything it sends. They can look around, use chat and close screens. It stays after leaving and coming back. An admin can still teleport them with `/tp`, and then they stay in the new place. Freezing turns off their abilities, and takes them off what they ride.
- Inspect: `/omen inspect`, then click a block with either mouse button. Sneak and click for the free place in front of it, to see what was there before. Clicks change nothing while it is on. It switches off when the admin leaves.
- What someone moves in a chest is added up until they close it, or for 30 seconds. Taking something out and putting it back is not an entry.
- Rollback: counts first and changes nothing until someone says yes. The count waits for 5 minutes. Only one rollback runs at a time. The area is a square around the admin that includes every height, with a radius of at most 500.
- A rollback leaves places alone that someone else changed later, and says how many. The last 20 rollbacks can be undone, once each, also after a restart.
- Mutes stop chat, `/msg`, `/me`, `/say`, `/teammsg` and the admin chat. Bans are in Minecraft's own ban list, so `/pardon` lifts them too, but then it is not in the history.
- Someone who is offline gets a warning when they join.

Different from the plan, or decided here:

- "Shows who took what" covers blocks: chests, barrels, furnaces, hoppers, shelves, jukeboxes, pots and so on. Chests in minecarts and boats, item frames and armour stands are entities, and are not logged. Neither are books on lecterns and food on campfires.
- Explosions are logged too. When a player lit the TNT or crystal, it counts as theirs. Otherwise the log names the mob, such as Creeper.
- Blocks that change without a player, such as water that flows, fire that spreads and pistons, are not logged. Changes by commands such as `/fill` are not either.
- Doors that open and levers that move are not logged, because nothing was placed, broken or taken.
- A rollback does not touch what players carry. So someone who took a diamond from a chest still has it after the rollback put one back in the chest. The same goes for blocks that were broken and picked up.
- Items that a player put in a chest that they also placed go away with the chest. Undoing the rollback brings them back.
- Rolling back the owner's changes is only possible for the owner.
- The logs name players who were cloaked or disguised as others saw them, for example "Someone". Admins with the "Reveal person" permission see the real name. Everyone else also does not find those entries when they search for that player.
- Cheat flags are only messages and a list. They look at the server's side, so some cheats stay unseen. Reach is only told after three times in 10 seconds, unless it is far too much.
- Players in creative and spectator mode are not checked for speed and flying. Test those in survival.
- Kicking and banning with Minecraft's own commands still works and is not in the history.
- A ban for being out of lives and a ban by an admin are kept apart. The one of the admin counts first.

Known limits:

- Blocks that fell, such as sand, are put back where they were, but also stay where they landed.
- When the server stops while a rollback is running, only a part of it is done. That part can be undone. When it stops while one is being undone, the rest of it stays rolled back.
- A cheat flag can still be wrong, for example with other mods that move players.
- Searching a radius of several hundred blocks over many days can take a while. The game goes on meanwhile.

### Phase 13: Role extras

Branch: `claude/zen-clarke-93lqqa`. It compiles locally (without Carpet, whose download is blocked there) and builds on GitHub Actions. Nothing was tried in game yet.

What to know:

- Server and players need this same build, because the network protocol number went up to 12.
- Two new admin tools with their own permissions: Loadouts (`admin.loadouts`) and Preview as player (`admin.preview`). One new settings page: Server settings, Temporary access.
- Cooldowns, charges and costs per role or player: every settings page now has a button at the top that says whose values are shown (For everyone, Only for me, a role, a player). The Access page has a Settings button for roles too, and `/omen reset` can end with `role <role>`.
- Priority and inheritance: arrows in Admin, Manage roles. A role's page has its place, Top, Bottom, and the list of roles it copies.
- Temporary access: Admin, Players, the player, For a time, Give. A role's page has Add for a time. Commands: `/omen temp role <player> <role> <time>`, `/omen temp give <player> <feature> <time> [levels] [edit]`, `/omen temp remove <player> role or feature <id>`, `/omen temp list [player]`. Giving needs Manage roles for a role and Manage access for an ability.
- Preview: Admin, Preview as player, or the Preview row on a player or role page, or `/omen preview player <name>` and `/omen preview role <role>`. It needs Omen on the admin's game.
- Loadouts: Admin, Loadouts. Commands: `/omen loadout create, save, set, unset, rename, delete, apply <id> me, player <p> or role <r>, undo [number], list, info`.
- **The owner and admins already have everything.** Try temporary access and loadouts on a second player who has no access.

Different from the plan, or decided here:

- Something given for a time adds to what someone has and never takes anything away, so levels 1 and 3 from a role stay while level 2 is given. A "deny" set on the player still wins. A temporary role counts like any other role, at its priority.
- What someone only has for a time cannot be passed on. A temporary admin can use the tools, but can only give what they have for good. Without this, they could make their own access permanent.
- "Pause while offline" is off by default and can differ per role and player. It is looked at when the player leaves.
- Giving the same role or the same levels again starts the time over. The longest is 365 days.
- Temporary access is for roles, abilities, traits and tools, not for settings pages or admin tools.
- A loadout only holds abilities and traits, not tools or settings. Giving it sets those on the player or role and leaves everything else as it was. Traits in it are also switched on at the highest level in the loadout.
- "Save from" a player takes what they have right now. For the owner that is everything.
- The last 100 times a loadout was given can be undone, also after a restart. The page shows the newest 20. What someone changed since then is left alone.
- A preview shows the tabs, the lists and the settings values as that player or role has them. What is on admin pages, the Void chest, homes and spectating is not shown, because that would need their data. Home shows your own pins, with those they cannot use greyed out, because their pins are saved on their own computer. Server settings values are only shown for pages you may see yourself.

Known limits:

- The time left on a player's page only counts down on the screen, so it can be off by a second.
- `/omen temp list` without a name only knows players who were looked at since the server started.

### Phase 14: Event tools

Branch: `claude/bold-darwin-52z0z1`. It compiles locally (without Carpet, whose download is blocked there) and builds on GitHub Actions. Nothing was tried in game yet. **Make a backup of the world before trying snapshots, arena resets and the team chest, because they change items and blocks.**

What to know:

- Server and players need this same build, because the network protocol number went up to 13.
- Seven new admin tools, each with its own permission: Teams (`admin.teams`), Arenas (`admin.arenas`), Titles and countdowns (`admin.titles`), Scoreboard and timer (`admin.scoreboard`), Role draw (`admin.role_draw`), Snapshots (`admin.snapshots`) and Polls (`admin.polls`). One new settings page: Server settings, Events.
- Three new tools for players, which everyone has unless denied: Team chat (`/teamchat [message]`), Team chest (`/teamchest`) and Polls (`/polls`, with a page in the UI).
- Everything works for players without Omen. Only the lines around arenas are particles for them, and polls are voted for in chat.
- "For whom" is always one of: `all`, `team.<id>`, `role.<id>`, `arena.<id>` (whoever is inside), or a player.
- Commands: `/omen team`, `/omen arena`, `/omen show` (title, bar, countdown, sound), `/omen score`, `/omen timer`, `/omen draw`, `/omen snapshot`, `/omen poll`, and for everyone `/omen vote <poll> <answer>` and `/omen myrole`.
- **Arena rules count for the owner and admins too**, so that they can be tested alone. A host who has to build or walk through gets "Free from arena rules" on the page Events, for their role or for themselves: `/omen settings events arena_free me set on`.
- Friendly fire and no fighting in an arena: hits on a test dummy only follow the arena rule, because dummies are never in a team. Friendly fire needs a second player.

How the parts work:

- Teams have nothing to do with the teams of Minecraft, and leave those alone. The name of the team is before the names of its players, in its colour. The name itself keeps the colour for lives, unless "Team colour instead of life colour" is on.
- Arenas: select two corners with clicks (`/omen arena select`) or where you stand, then create it. Save keeps every block with what is in it, up to 10 million blocks. Reset puts back only what is different, takes a few milliseconds per tick, and looks up to three times, because water can flow meanwhile. A reset that was cut off by a stop or crash goes on when the server is back.
- Reset clears items, XP, arrows, lit TNT, falling blocks and mobs. Mobs that were there when it was saved, pets, and mobs with a name stay.
- Snapshots: which ones a player got back is in their own player file, together with their inventory, and both are written in the same moment. So after a crash either both are there or neither, and nobody gets the same things twice or loses them. Someone who is not online gets everything when they join, and someone who is dead after they respawn.
- Sidebar: it is only sent to players and is never in the scoreboard of the world. While it is on, it takes the place of a sidebar of Minecraft.

Different from the plan, or decided here:

- Admins choose who is in a team. Players cannot join one by themselves, because the plan does not say that they can.
- A team cannot be deleted while there are items in its chest, unless `confirm` is added.
- "Building" covers placing, breaking, buckets, flint and steel, bone meal, spawn eggs, item frames, paintings, armour stands and explosions. Doors, buttons and chests always work. Pistons and water from outside are not stopped.
- "Entering" and "Leaving" put someone back where they were. `/tp` may always move people in and out, and so do dying and giving back a snapshot. Blink, Swap and Homes are refused before they cost anything.
- What does not work in an arena can be any ability, trait or tool. Abilities that are on end when their player goes in. Traits stop inside and come back outside, so extra hearts from Health are empty after leaving.
- The sidebar sorts by points. With the same points, whoever is still in it comes first, and then whoever was out last. So with no points at all it shows 1st, 2nd and 3rd of who stayed in the longest. "Out" comes from having no lives, or from `/omen score out` when lives are off.
- Points for a team are its own points and those of its players together.
- Roles in the draw are only names with a title, and not the roles that decide what people may do. One of them can come with a loadout, which is taken back when the draw is cleared.
- The page of the role draw only shows who got what after pressing Show, so that nobody sees it over the shoulder of the host.
- A snapshot has no game mode and no lives in it, because the plan does not list them.
- Polls show the votes while they are open. That can be switched off until the end.

Known limits:

- A snapshot does not take anything away. Someone who puts their things in a chest after it and then gets the snapshot back has them twice. Empty their inventory after saving, such as with `/clear`, when that matters.
- A loadout from the role draw is in the audit log with the name of the player, like every loadout. Admins who play along and can read that log could look.
- Ores that an arena reset puts back count as placed by players, so Scavenger never doubles them.
- Boss bars and countdowns end when the server stops. Polls, points, the timer and drawn roles go on.

### Phase 15: Interface extras

Branch: `claude/sleepy-ramanujan-qf3vfr`. It compiles locally (without Carpet, whose download is blocked there) and builds on GitHub Actions. Nothing was tried in game yet. The two new mixin targets were compared with the code of 1.21.11, but that does not replace trying it.

What to know:

- Server and players need this same build, because the network protocol number went up to 14. Players are now told the names of their own roles, for the debug overlay.
- `config/omen/client.json` is at version 2 now. An older file is upgraded when the game starts: the pins become a layout called Main, and the mini command line and the history stay as they were. Going back to an older version of Omen does not work with the new file.
- Everything of this phase is on the player's own game and the same on every server.
- **Search:** the bar at the top right of the Omen screen, or `Ctrl + F` from anywhere in it. In small windows it is only the spyglass. A setting opens its page, scrolls to the setting and marks it for a moment. Admins can type the whole name of a player who is offline. Without access to Players or Access, a player that is picked puts `/msg` in the console.
- **Interface page:** the button at the bottom left. It has the theme, the keys, the HUD editor, the switches for what is on the game screen, and the strip on Home.
- **Keys:** Interface, Keys, or right click a pin and pick Key. The key works while no screen is open. `Ctrl`, `Shift` and `Alt` can be held with it, and middle and side mouse buttons work too. The popup says what else uses the same key.
- **HUD editor:** drag to move, scroll to scale, and arrow keys for one pixel at a time (ten with Shift). Parts stick to the sides and the middle.
- **Layouts:** the button on Home with the name of the layout, which is Main at first.
- **Folders:** right click Home, Create new, Folder. Drag a pin onto it, or right click the pin, Move to.
- **Macros:** right click Home, Create new, Macro. `K` stops every macro (Minecraft's controls, Omen). Clicking a running macro again stops only that one.
- **Stars and recent:** the strip at the top of Home. The star button is on every row of the Abilities, Traits, Server settings and Admin tabs, and in the right click menu of pins.
- **Debug overlay:** switch it on in Interface, or give it a key in Minecraft's controls. It has none at first.

Different from the plan, or decided here:

- What is on and what is on cooldown are two parts now, so that both can be moved. Cooldowns start at the bottom left and active abilities stay at the bottom right.
- Places on the game screen are kept as a part of the free room and not in pixels. So they stay in the same place with every window size and GUI scale.
- The screen for typing a command opens where the mini command line is on the game screen, but always in its normal size.
- "UI scale" gives the Omen screen a GUI scale of its own, in whole steps like Minecraft's, because text is only sharp that way. The hearts and hotbar behind the screen change with it while it is open. Minecraft lowers a scale that does not fit in the window.
- Popups and menus are never see-through, whatever the transparency is. A very dark accent colour is shown lighter, because it could not be read otherwise.
- A key with `Ctrl`, `Shift` or `Alt` is kept from Minecraft, so `Ctrl + E` does not open the inventory too. A key without them does both things. When `G` and `Ctrl + G` both have something, only the second one happens while `Ctrl` is held. A key without them also works while sneaking and sprinting.
- Keys can also open settings pages and admin tools.
- Macros leave at least 0.2 seconds between two commands, because the server refuses commands that come faster for long. A wrong command does not stop the rest. The time stands still while a singleplayer world is paused, and during a preview.
- A macro is kept as long as a pin, key or star uses it. When nothing does, it is gone after the next start of the game.
- Folders cannot hold other folders.
- Recent has the last 12 things, each ability once. What was used with options, such as `/home set base`, asks again instead of doing the same thing once more. Commands inside of a macro do not count, and neither do settings pages.
- The debug overlay is about the player's own abilities, also while watching someone. It lists the debuffs of what is on now.
- A macro that runs is shown next to the active abilities, with how far it is.

Known limits:

- The arrow of Tracker and what is shown while watching someone cannot be moved. The plan only names the other parts.
- Keys that Minecraft handles itself before everything else, such as F2, F11 and F3 with another key, cannot be used.
- The transparency has no effect on the vanilla screens of chests and stations.

### Phase 16: Final pass and 1.0.0

Branch: `claude/magical-dijkstra-grpbbu`. It compiles locally, with Carpet, and builds on GitHub Actions. Nothing was tried in game yet.

What was done:

- Every ID in `1 Features.md` was compared with the code. Nothing is missing. Where something differs from the plan, it is in the notes of its phase.
- `README.md` in the root has the install steps, commands and default keys. The version is 1.0.0. The network protocol number is still 14, because no payload changed.
- Checked by reading the code: resetting settings, how abilities end, what the server checks of every payload, playing without Omen, moving and saving items, hidden players, and what runs every tick.
- Checked with scripts on the finished jar: every text is in `en_us.json`, every mixin is listed, and every method that a mixin changes exists in 1.21.11. That does not replace trying them.

Fixed:

- Explosions of someone with Cloak 3, such as a wind charge, could be heard and seen by others. Now only players who are pushed by one notice it.
- Admins who cannot see hidden players could find out that one is online: from how many players got a title or sound, from the answer to a warning, from `/omen access`, from the role draw, and from the message when the inventory of an offline player closes. None of these tell it anymore.
- `/omen usefor` works on the owner only for the owner. Before, any admin with that tool could act for them.
- A trait that ends or kills someone while abilities and traits are worked on could stop the server with an error.
- A mistake in one part of Omen does not stop the server anymore. It goes in the log at most once a minute, and the other parts go on. **If something suddenly does nothing, look in the server log for "Omen could not take care of".**
- Clicks for selecting arenas were remembered for players who left.

Different from the plan, or decided here:

- Players who are hidden from the host do not take part in a role draw, because the host is told who got what.
- "Saved N players" of a snapshot still counts hidden players, so that nobody is left out of a backup without anyone knowing.

Known limits:

- **The UUID of the owner was never given**, so `core/OwnerIds.java` is still empty. On a real server, the console is the owner until it is filled in.
- Water splashes of someone with Cloak 2 are made by the games of the other players themselves, so they stay visible to players without Omen.
