# Omen

A server management, ability and event tool mod for Minecraft 1.21.11 on Fabric. One jar runs on a server, on a player's game and in singleplayer.

- **Abilities and traits:** Cloak, Disguise, X-Sense, Tracker, Decoy, Blink, Swap, double jump, dash, wall climb, extra hearts, lifesteal and more. Every one has its own settings, cooldowns, charges, costs, time limits and debuffs.
- **Utility:** Void chest, portable crafting stations, homes, viewing inventories, spectating and death replays.
- **Server settings:** lives, health, combat, items and recipes, enchantment caps, world border, grace period, maces, messages and commands. Many can be different for a role or one player, and all of them can be reset.
- **Moderation:** freeze, warn, mute, kick, ban, block and chest logs, rollback, cheat flags and an audit log.
- **Events:** teams, arenas with reset, titles, countdowns, a sidebar, a secret role draw, snapshots and polls.
- **Access:** roles, permissions for every single thing, temporary access and loadouts.

There are no new blocks, items or entities, so players can also join without the mod.

## What you need

| | |
| --- | --- |
| Minecraft | 1.21.11 |
| Java | 21 or newer |
| [Fabric Loader](https://fabricmc.net/use/) | 0.20.1 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | a version for 1.21.11 |

Carpet is inside the Omen jar, so it does not have to be installed.

## Get the jar

1. Open the **Actions** tab of this repository on GitHub and click the newest run with a green check.
2. Download **Artifacts** at the bottom of the page. GitHub only shows it when you are logged in.
3. Unzip it and take `omen-1.0.0.jar`. The one that ends in `-sources` is not needed.

To build it yourself, install Java 25 and run `./gradlew build`. The jar is in `build/libs/`. Only building needs Java 25, and playing works with 21.

## Install

### In your own game

1. Install Fabric Loader for Minecraft 1.21.11.
2. Put the Omen jar and Fabric API in the `mods` folder of the game.
3. Join a world and press `O`.

### On a server

1. Make a backup of the world.
2. Set up a Fabric server for 1.21.11.
3. Put the same two jars in the `mods` folder of the server, and start it.
4. Make yourself admin from the server console: `omen role add admin <your name>`.

Players and the server need the same version of Omen. After an update, replace the jar everywhere.

### Players without Omen

The setting **Who needs Omen**, in Server settings under Client mode, decides this:

- **Optional** (the default): anyone can join. Players without Omen have everything that works with commands, chat and normal chest screens. What needs Omen on their own game, such as X-Sense and double jump, is refused with a message.
- **Everyone:** players without the same Omen are kicked with an explanation.

### Owner

The owner can use everything, and nobody else can change what they have. The host of a singleplayer world and the server console are always owner. To make one account the owner of every server, put its UUID in `src/main/java/com/forsakenblank/omen/core/OwnerIds.java` and build the jar again.

### Before removing Omen

An Ender Chest can have up to 6 rows with Omen. Take everything out of rows 4 to 6 first, because Minecraft deletes those items without Omen. Void chests and team chests cannot be opened without Omen either.

## First steps

- `O` or `/omen` opens Omen. `/omen help` prints every command that you can use.
- New players have no abilities, traits or admin tools. They only have team chat, the team chest, polls and the replay of their own death. Give them more in the Admin tab, under Manage roles or Manage access.
- The Admin role has everything, and you can make more roles.
- Right click anything on Home to change it. The strip at the top has your stars and what you used last.
- Almost every button in Omen runs a command, and the Console tab shows which one.

## Default keys

They can be changed in Minecraft's controls, under Omen.

| Key | What it does |
| --- | --- |
| `O` | Open or close Omen |
| `I` | Type a command in the small command line |
| `R` | Dash, for players with that trait |
| `K` | Stop every macro |
| not set | Show or hide the debug overlay |

`Ctrl + F` searches for tools, settings, players and pages while Omen is open. Keys for abilities, commands and macros can be chosen in Omen, under Interface, Keys.

## Commands

`<this>` has to be typed and `[this]` can be left out. Everyone only sees the commands that they have access to.

### Short commands

| Command | What it does |
| --- | --- |
| `/cloak [level]` | Become invisible |
| `/disguise [level] <mob or player>` | Look like a mob or another player |
| `/silentstep [level]` | Walk without sounds |
| `/xsense [level]` | See players through walls |
| `/tracker [level] <player>` | An arrow that points at someone |
| `/footprints [level]` | See where players walked |
| `/eavesdrop [level] [place, remove or clear]` | Listen from a block |
| `/decoy [level]` | Leave a copy of yourself |
| `/blink [level]` | Teleport the way you look |
| `/swap [level]` | Switch places with the player you look at |
| `/freezetouch [level]` | Your next hit slows the target |
| `/element <fire, water or earth>` | Pick your element |
| `/voidchest [page, list, deposit, search, rename or icon]` | Your own extra storage |
| `/home [name, set, delete or list]` | Save places and go back to them |
| `/craft`, `/anvil`, `/grindstone`, `/stonecutter`, `/smithing`, `/enchanting` | Use a station anywhere |
| `/invsee <player> [ender]` | See and change an inventory or Ender Chest |
| `/spectate <player, next, previous, list or stop>` | Watch through someone's eyes |
| `/replay` | See your last death again |
| `/teamchat [message]` | Write to your team |
| `/teamchest` | Open the chest of your team |
| `/polls` | See the polls and vote |
| `/gift <player>` | Give one of your lives away |
| `/ac [message]` | Write to the other admins |

Minecraft's own spectate command is `/minecraft:spectate` while Omen is installed. When another mod has one of these names already, use `/omen use <feature>` instead.

### Access and settings

| Command | What it does |
| --- | --- |
| `/omen` | Open Omen, or print the help without Omen on your game |
| `/omen help` | Every command that you can use |
| `/omen use <feature> [level] [options]` | Use an ability, trait or tool |
| `/omen usefor <player> <feature> [level] [options]` | Use something as another player |
| `/omen settings [page] [setting] [set, reset, role, player or me]` | See and change settings |
| `/omen reset <feature, setting, group, page or all>` | Put settings back to their defaults |
| `/omen preset <list, save, use, update, rename, delete, export or import>` | Save all settings under a name, and switch between them |
| `/omen role <list, info, create, delete, rename, colour, move, inherit, add, remove or permission>` | Manage roles |
| `/omen access <player> [allow, deny, clear or check]` | Manage the access of one player |
| `/omen temp <list, role, give or remove>` | Give a role or ability for a while |
| `/omen loadout <list, info, create, save, set, unset, rename, delete, apply or undo>` | Save sets of abilities and traits, and give them at once |
| `/omen preview <player or role>` | See the screen as a player or role would |
| `/omen identity <player> [name, skin, offlist, hidetag or reset]` | See and change the name and looks of one player |
| `/omen seehidden [on or off]` | See cloaked and disguised players as they really are, or not |

### Lives and world

| Command | What it does |
| --- | --- |
| `/omen lives [get, give, take, set, reset, log, undo or reveal]` | See and change lives, and read the life log |
| `/omen gift <player>` | Give one of your lives to another player |
| `/omen maces [list or forget]` | See how many maces there are and where they were last seen |
| `/omen grace [start or stop] [time]` | A time in which players cannot hurt each other |
| `/omen border [size, centre, start or stop]` | See and change the world border, and start its stages |
| `/omen dummy <list, spawn, remove, health, armour, hold, offhand, rate, follow or copy>` | Make test dummies and change them |

### Moderation

| Command | What it does |
| --- | --- |
| `/omen freeze <player> [off]` | Keep a player where they are |
| `/omen warn <player> <reason>` | Give a player a warning |
| `/omen mute <player> <time or forever> [reason]`, `/omen unmute <player>` | Stop a player from using chat |
| `/omen kick <player> [reason]` | Kick a player |
| `/omen ban <player> <time or forever> [reason]`, `/omen unban <player>` | Ban a player |
| `/omen history [player <player>]` | See who was warned, muted, kicked and banned |
| `/omen inspect [on or off]` | Click on blocks to see what happened to them |
| `/omen blocklog <near or at> [player:<name>] [time:<time>]` | See who changed blocks and took items in an area |
| `/omen rollback <count, confirm, cancel or undo>` | Undo what one player changed in an area |
| `/omen flags [player <player>]` | See who did something that is not possible |
| `/omen adminchat [message]` | Write to the other admins, or switch your chat over to them |
| `/omen lockdown <player> [off]` | Stop a player from using anything in Omen |
| `/omen panic [hold or release]` | Turn off every ability for everyone |
| `/omen audit [page]`, `/omen audit player <player> [page]` | See what admins did |

### Events

| Command | What it does |
| --- | --- |
| `/omen team <list, create, delete, rename, colour, friendlyfire, add, remove, clear or chest>` | Make teams, and choose who is in them |
| `/omen arena <list, info, select, corner, create, area, rename, delete, rule, block, unblock, box, colour, save or reset>` | Areas with their own rules that can be put back how they were |
| `/omen show <title, bar, countdown, sound or stop>` | Titles, boss bars, countdowns and sounds for everyone or a group |
| `/omen score <on, off, add, take, set, out, in, remove or reset>` | The sidebar with points and lives |
| `/omen timer <start, add, take, pause, resume or stop>` | The time that is left in the sidebar |
| `/omen draw <add, remove, count, colour, text, loadout, start, who or clear>` | Give secret roles to random players |
| `/omen snapshot <list, save, restore, cancel or delete>` | Save what players have, and give it back once |
| `/omen poll <start, results or end>` | Ask players something |
| `/omen vote <poll> <answer>` | Vote in a poll |
| `/omen myrole` | See your secret role again |

Times are typed like `10s`, `5m`, `1h30m` or `7d`.

## Where things are saved

| Place | What is in it |
| --- | --- |
| `omen/` in the folder of the world | Everything of the server: settings, roles, players, Void chests, arenas and logs. Copy it together with the world. |
| `config/omen/client.json` on your own computer | Home layouts, pins, macros, keys and the theme. The same on every server. |
| `config/omen/presets/` | Settings presets that were exported |

## Plans

What the mod does in detail, how it is built and what is next is in the [Planning](Planning/README.md) folder.

## License

CC0. See [LICENSE](LICENSE).

The jar also contains [Carpet](https://github.com/gnembon/fabric-carpet) by gnembon, under the MIT licence. Its text is in the jar, in `licenses/LICENSE_carpet`.
