# Feature ideas checklist

Tick what you want: change `[ ]` to `[x]`. These are all new ideas on top of your notes.

**(Client)** means the feature needs the mod installed on the player's game, not only the server.

Every ability or trait is assumed to get the same extras as your notes: settings, optional debuff, role permissions per level, pinnable, and reset to default.

---

## 1. Stealth and information abilities

- [x] **X-Sense**: Outlines nearby players through walls, visible only to the user. Level 1 is 16 blocks and only shows sprinting players. Level 2 is 32 blocks and shows everyone except crouching players. Level 3 is 64 blocks, shows everyone, and colours the outline by their health. Cloak 3 users stay hidden unless a setting says otherwise.
- [x] **Disguise**: Makes you look like a mob or another player. Level 1 is passive mobs, level 2 adds hostile mobs, level 3 copies another player's skin and name. Getting hit by a player breaks it at levels 1 and 2. Settings for which mobs are allowed.
- [x] **Decoy**: Spawns a fake copy of you wearing your armour. Level 1 stands still, level 2 wanders, level 3 attacks by using the carpet bot but is very bad and sometimes crits, just an extra bit of damage, crouches and swings like a real player. It bursts into smoke when hit a few times. Settings for duration and how many can exist at once and its health too.
- [x] **Silent Step**: No footstep sounds, no sprint particles and no landing sounds, without being invisible. Level 3 also stops sculk sensors and the Warden from hearing you.
- [x] **Tracker**: Pick a player and get a compass style arrow pointing at them. Level 1 updates every 60 seconds, level 2 every 10 seconds, level 3 is live and shows distance and height. The target can optionally get a heartbeat sound so they know they're being hunted.
- [x] **Footprints**: Shows particle trails where players have walked, visible only to you. Level 1 shows the last 30 seconds, level 2 the last 2 minutes, level 3 the last 5 minutes with a colour per player.
- [x] **Eavesdrop**: Place an invisible listener on a block and receive the sounds and nearby chat from that spot. Level controls the radius and how many listeners you can place. (If used in events, say so in your server rules.)

## 2. Movement traits and abilities

- [x] **Blink**: Teleport a short distance in the direction you're looking. Level 1 is 5 blocks, level 2 is 10, level 3 is 20 and can pass through thin walls. Enderman teleport sound and portal particles.
- [x] **Wall Climb**: Climb any wall by walking into it, like a spider. Level 1 lasts 2 seconds, level 2 lasts 5, level 3 is unlimited and lets you hang still while crouching.
- [ ] **Glide**: Slow your fall and steer without an elytra. Level controls fall speed and forward speed. Level 3 negates fall damage completely.
- [ ] **Grapple**: Fire a hook at a block and get pulled to it. Settings for range, pull speed and whether it can hook onto players (level 3 only).
- [ ] **Ground Slam**: Crouch while falling to slam down, knocking back and damaging players nearby. Damage scales with fall height, with a configurable cap. You take no fall damage from the slam.
- [x] **Water Walker**: Walk on water, and on lava at level 3. Crouch to sink.
- [x] **Swap**: Switch places with a player you're looking at. Level controls range. Optional short warning sound for the target so it isn't totally unfair.

## 3. Combat and survival traits

- [x] **Lifesteal**: Heal a portion of the damage you deal to players. Levels are 10%, 20% and 30% by default, all editable. Never goes above the server's max heart cap.
- [x] **Second Wind**: A hit that would kill you leaves you on half a heart instead, with a totem style sound. Long cooldown. Level 3 adds a few seconds of speed to escape.
- [x] **Berserk**: The lower your health, the more damage you deal. Settings for the health threshold and damage multiplier.
- [ ] **Thorns Body**: Attackers take some damage back without you needing enchanted armour. Level controls the percentage.
- [ ] **Shockwave**: Push everything around you away. Level controls radius and force, and level 3 also reflects arrows and tridents.
- [x] **Freeze Touch**: Your next hit slows the target and gives them the powder snow frost effect. Level controls how long.
- [x] **Elemental Affinity**: Choose Fire (fire immunity), Water (breathing and faster swimming) or Earth (less knockback, faster mining). Admins set whether players can change it after picking.
- [x] **Scavenger**: Better chance of extra drops from mobs and ores. Level controls the chance and which drops count.

## 4. Utility commands

- [x] **Portable stations**: Open a crafting table, anvil, grindstone, stonecutter, smithing table or enchanting table anywhere. Each one can be permitted separately. Settings for if you need 
- [x] **Inventory view**: Open another player's inventory, armour and Ender Chest. This feature should be like limited to just admins 
- [x] **Homes**: Save named locations and teleport back. Settings for the max homes per role, teleport warm up, and cancel on damage. If you are in combat within 60 seconds with another player then you cannot tp
- [ ] **Warps**: Server wide teleport points made by admins, shown as a list with custom icons in the UI.
- [ ] **Back**: Return to your last death point or last teleport. Level 1 only shows the coordinates, level 2 teleports with a delay, level 3 is instant.
- [x] **Item Magnet**: Pulls nearby dropped items and XP to you. Level controls radius. Includes a filter list of items to ignore.
- [ ] **Vein Miner and Tree Feller**: Break a whole ore vein or tree at once. Settings for the block limit, tool durability cost and hunger cost.
- [ ] **Sort**: One command sorts your inventory, a chest or a Void chest page by name, type or amount.
- [x] **Void chest extras**: Rename pages, give each page an item icon, search every page for an item, and quick deposit everything that matches what's already stored.
- [ ] **Night Vision and Fullbright toggle**: Permanent night vision with no particles or effect icon.

## 5. Spectating and cameras

- [ ] **Auto director**: Spectate mode that jumps to whoever is in the most action, such as fighting, low health or close to another player. Good for your watch party screen later.
- [x] **Spectator overlay (Client)**: Shows the watched player's hearts, hunger, armour, hotbar, lives, active abilities and cooldowns. It is rebuilt from server data, not a real video of their screen.
- [x] **Spectator restrictions**: Stops dead players giving away information, with options to block their chat to living players, limit which players they can watch (teammates only)
- [x] **Death replay**: Shows the last 10 seconds of movement before your death using a ghost figure. Admins can view anyone's.

## 6. Lives, death and health

- [x] **Life colours**: Name colour changes by lives left, for example green for 3, yellow for 2, red for 1. Colours are editable.
- [x] **Gift a life**: Give one of your lives to another player, with a confirm popup and server announcement. Toggle in server settings.
- [x] **Out of lives rules**: Choose what happens at zero lives: spectator, kick, temporary ban with a timer, or a ghost mode where you can watch and make sounds but not interact.
- [ ] **Death effects**: Per player choice of death effect such as lightning with no damage or a particle burst, using vanilla sounds.
- [ ] **Graves**: Your items go into a grave at your death spot. Settings for who can open it, how long it lasts and whether it shows coordinates.
- [ ] **Revive**: A ritual or command that brings back an eliminated player. Settings for the item cost and where they respawn.
- [x] **Life and health log**: History of every life gained or lost, who caused it and when, with an undo button for admins. A reveal person button to if the person was disguised when they died

## 7. Server settings (affect everyone)

- [x] **Toggle vanilla mechanics**: Turn off totems, ender pearls, elytra, shields, crystals, anchors, maces or specific potions. For maces it should be that you can also limit how many maces can be in the server at once, so it stops allowing crafting if the max maces are on the server and shows how many maces are currently in the server and where they are (container cords or player inventory / enderchest ect) but also make sure the crafter also has this too!
- [x] **Item limits**: Cap how many of an item one player can carry, such as 8 golden apples.
- [x] **Enchantment caps**: Set the max level per enchantment, or ban it completely. You should also be able to increase the enchantment cap too
- [x] **Recipe control**: Disable any crafting recipe from a searchable list.
- [x] **Dimension locks**: Lock the Nether or End until an admin opens it or until a set date, with a countdown announcement.
- [x] **Grace period**: No player damage for a set time at the start of a season, shown with a boss bar timer. Turn on or off a text popup too
- [x] **World border control**: Set size and shrink over time, with scheduled stages.
- [x] **Death and join messages**: Hide, edit or disguise them. Also hide advancement announcements.
- [x] **Name tag and tab list control**: Hide name tags, hide coordinates from the debug screen, or anonymise the player list. Also can customise people too so that they have a different name / skin icon or just dont show up and that should also be a command too
- [x] **Sleep and time rules**: Percentage of players needed to skip the night, locked time or locked weather.
- [x] **Settings presets**: Save the whole settings page as a preset such as "Event" or "Normal SMP" and switch in one click. Export and import as a file.
- [x] Also the ability to toggle on and off commands/cheats because this feature is mainly for singleplayer since it can be very useful
- [x] Chat messages and death messages only appearing if in distance which is changeable. distance in chunks. Then a second range where it shows a different custom message like someone was killed nearby but doesnt show who.

## 8. Moderation and anti cheat

- [x] **Freeze player**: The target can't move, break, place or attack, and sees a message. For checking suspected cheaters.
- [x] **Block and chest logs**: Records who placed, broke or took what. Inspect a block to see its history, and roll back a player's changes in an area. This may be a bit difficult but i see it as looking at the block and activating it to bring up like a popup UI to see who placed it ect.
- [ ] **Ore alerts**: Notifies admins when someone mines an unusual amount of diamonds or ancient debris, with a teleport button.
- [x] **Basic cheat flags**: Flags impossible reach, speed, flight and attack rate. It only alerts admins and never auto punishes, because lag can cause false flags.
- [x] **Warn, mute, kick, ban**: With reasons, durations and a history page per player. Logs this as well in the admin console
- [ ] **Reports**: Players send a report which saves their location and the time, and shows up in the admin page.
- [x] **Admin chat**: A private chat channel for admins and chosen roles.
- [x] **Audit log**: Every admin command and permission change is recorded, including your own.

## 9. Roles and permissions extras

- [x] **Temporary permissions**: Give a role or ability for a set time, such as Cloak 2 for 10 minutes.
- [x] **Role priority and inheritance**: Roles stack, and higher roles win conflicts. A role can copy everything from another.
- [x] **Preview as player**: See the UI exactly as a chosen player or role would see it, to check permissions are right.
- [x] **Cooldowns, charges and costs per role**: Each ability can cost XP levels, items or hunger, with a set number of charges.
- [ ] **Upgrade tokens**: A custom named vanilla item that upgrades an ability from level 1 to 2 to 3. This sets up your future events system.
- [x] **Loadouts**: Save a set of abilities and traits, then apply it to yourself, a player or a whole role at once.

## 10. Event tools

- [x] **Teams**: Create teams with colours, team chat, friendly fire toggle and a shared team chest.
- [x] **Arena regions**: Select an area and set its rules, such as no building, PvP on or certain abilities disabled. Also a small line box around the area as a visual toggle too
- [x] **Arena reset**: Save an arena and restore it after a minigame. Includes its container contents like chests too
- [x] **Countdowns and titles**: Send big titles, boss bars, countdowns and sounds to everyone or a chosen group.
- [x] **Scoreboard and timer**: Custom sidebar with points, lives and time left. Auto set up on fail or death it greys them out but keeps their place location list 1st second third ect
- [x] **Random role draw**: Secretly assign roles such as a hunter or traitor, with a private reveal title.
- [ ] **Loot drops**: Drop a chest with configurable loot at a random or chosen spot, with a beacon style particle beam.
- [x] **Inventory save and restore**: Snapshot everyone's inventory, health and position before an event and give it back after.
- [x] **Polls**: Ask players a question with clickable answers and show live results.

## 11. UI and quality of life (Client)

- [ ] **Ability wheel**: Hold a key and flick the mouse toward a pinned ability.
- [x] **Custom keybinds**: Bind any ability, level or command to a key.
- [x] **Search bar**: Type to find any tool or setting from anywhere in the UI.
- [x] **HUD editor**: Drag cooldown icons, active ability indicators and the mini command line wherever you want them.
- [x] **Home layouts**: Save several pinned layouts, such as "Admin", "Event" and "Building".
- [x] **Folders**: Group pinned items into a folder with its own name and icon.
- [x] **Console helpers**: Autocomplete, command history with the up arrow, and clear error messages.
- [x] **Macros**: A pinned item that runs several commands in order, with delays between them.
- [x] **Themes**: Accent colour, transparency and UI scale.
- [x] **Recent and favourites**: A strip showing the last tools you used.

## 12. Testing and safety

- [x] **Test dummy**: Spawn a fake player you can hit, or that hits you, so you can test cloak and combat traits alone. Done using carpet but also giving the bot a better UI
- [x] **Debug overlay (Client)**: Shows your active abilities, cooldowns, permission level and current debuffs.
- [x] **Panic button**: One command turns off every ability for everyone and restores normal visibility.
- [ ] **Settings backup**: Automatic backups of roles, permissions, lives and Void chests, with restore.

---

## Short answers to the questions in your notes

- **How many mods?** One mod, one jar. Put it on the server and on your own game to get the UI. i think we should just have it as 1 jar mod and the server and every player has it tbh...
- **Does everyone need it?** Not for features that run on the server, as long as the mod adds no new blocks, items or entities. Players without it can't open the custom UI but can use commands they're permitted to. I think there should be a way to make it so that you can limit yourself if only the server and you have it so some commands wont work
- **Singleplayer?** The same jar works, because singleplayer runs a built in server. Yes it should be single player support too!
- **Hosting on your PC?** Works the same as any other server. I might host on my pc but im not sure yet
- **How are you owner?** Hardcode your account's UUID rather than the username, so a name change doesn't break it. I guess hardcode then sure
- **Void chest page cap?** I suggest 54 slots per page, 20 pages by default, adjustable up to 100 in server settings, saved per player and loaded only when opened. This is a starting point to test, not a measured limit. Tbh probably max 30 pages
