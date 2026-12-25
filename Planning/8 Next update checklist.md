# Next update checklist

New ideas for the update after 1.0.0. Change `[ ]` to `[x]` on the ones you want. Add your own at the bottom, and write notes next to any of them.

None of these are in 1.0.0, and none are features you left unticked last time. All of them can be made with the systems 1.0.0 will have.

**(Client)** needs Omen on the player's game. **(Big)** takes about a whole phase by itself.

---

## 1. Events system

- [x] **Event builder (Big)**: Build an event from steps in the UI: teleport players and where to with one or multiple locations, countdown, set rules, start timer, wait for a winner, give everything back. Save it and run it again in one click.
- [x] **Session manager**: Start, pause and end a server session with a time limit, break timer and warnings, like a Life series episode.
- [x] **Boogeyman rules**: A secretly chosen player must kill someone before the session ends or loses a life. Settings for number chosen, cure rules and punishment.
- [x] **Secret tasks**: Give each player a private task from an editable list. Admins mark pass or fail, with rewards such as hearts. Editable with what tasks are given, some tasks can be non managed by admins like collect 50 of this item and then when you click yet in the book then it takes the items from you ect. All tasks should be editable and also be able to give these tasks whenever in the console 
- [ ] **Game templates**: Ready made King of the Hill, Capture the Flag, Manhunt and Last One Standing, using arenas and teams.
- [ ] **Ability progression**: Abilities go up a level through goals you set, such as kills, survival time or event wins, and can drop a level on death. I was thinking of a special UI for this where it is a skill tree and then each ability has a managed cost to upgrade and also the players can select which ones to start with and thats done through unlock tokens (some green texture) and well the cost to unlock can also be managed and also settings for if the price increases/changes when you get more. This will be paired with the traits UI. The skill tree should also be fully manageable with icons being minecraft textures and entering player names for their heads as skins. The skill tree should be managed by admins. So this is difficult and its a skill tree creator too.
- [x] **Points shop**: Spend event points on items, hearts, lives or abilities, with stock limits. Using a command or some other way managed in settings to access this.
- [x] **Bounties**: Put items on a player's head. Whoever kills them gets the reward.
- [ ] **Blood Moon and world events**: Scheduled or random nights with stronger mobs, faster spawning or low gravity, announced with a boss bar.

## 2. New abilities (all with 3 levels)

- [ ] **Rewind**: Go back to where you were 3, 6 or 10 seconds ago. Level 3 also brings back your health.
- [x] **Size Shift**: Shrink or grow. Level 1 is 75%, level 2 is half size, level 3 is anything from a quarter to 3 times. Slightly reduces and increases health a bit when shrinking or enlarging.
- [x] **Possess (Big)**: Go inside a mob and control it. Level 1 passive mobs, level 2 hostile, level 3 larger ones like ravagers and iron golems. Cannot control nametagged entities.
- [ ] **Time Stop**: Freeze mobs and projectiles around you. Level 3 also slows players.
- [x] **Smoke Bomb**: A cloud that hides name tags and blocks vision inside it. Level controls size and time.
- [x] **Bubble Shield**: A dome that attacks from outside cannot pass through. Level controls size, time and strength. Heals you and people on your team when in it a little bit.
- [x] **Silence**: The next person you hit becomes the target and cannot use abilities for 5, 10 or 15 seconds.
- [x] **Mimic**: Copy (settings for random or selected) one trait from the last player you hit for a limited time.
- [ ] **Soul Link**: Link with a player so damage is shared. Level 3 also shares healing.
- [x] **Mob Command**: Nearby hostile mobs ignore you and then attack who you are attacking.
- [x] **Trap Rune**: Place a hidden rune that sets off when someone steps on it: poison, small explosion, slow, glow, launch or alarm. Settings for if only the person who placed it can see it or teammates too.
- [x] **Recall Mark**: Place one mark and teleport back to it. Level 3 can bring a teammate.

## 3. New traits

- [x] **Long Reach**: Reach further for blocks.
- [ ] **Low Gravity**: Jump higher and fall slower, all the time.
- [x] **Iron Stomach**: Any food is safe, fills more, and level 3 gives a small effect from it. Enchanted Golden apples max out hunger and saturation.
- [x] **Night Creature**: Stronger at night, weaker in sunlight.
- [x] **Lucky**: Better fishing, enchanting and loot chest results.

## 4. Watching and recording

- [ ] **Watch party**: Put a chosen group's cameras on one player at once, with a host who controls who is being watched.
- [ ] **Watch party screen (Client) (Big)**: A giant screen in the world showing a player's view. Their game sends small, low frame rate pictures, so it will look rough and use bandwidth. The watched player has to accept.
- [ ] **Camera paths (Client)**: Set points, then play a smooth camera flight for yourself or everyone. Good for intros.
- [ ] **Full replay (Big)**: Record everyone's movement in an arena during an event and watch it again with ghost figures.
- [ ] **Photo mode (Client)**: Hide the HUD and move, zoom, tilt and slow the camera for screenshots.
- [ ] **Highlight clips**: Save the death replay buffer when something big happens, such as a win or a multi kill, and list them after the event.

## 5. Players and social

- [x] **Player profile page**: Lives, kills, deaths, playtime, roles and event wins in one page.
- [x] **Leaderboards**: Choose which stats count, and show them in the UI or as floating text.
- [ ] **Session recap**: A summary at the end of a session: kills, deaths, lives lost, longest survivor.
- [ ] **Kill feed (Client)**: Recent deaths in a corner of the screen, respecting cloak and disguise.
- [x] **Ping marker (Client)**: Point at a spot and press a key so teammates see a marker.
- [ ] **Waypoints (Client)**: Personal or team markers with a name, icon and distance.
- [x] **Safe trade screen**: Two players put items in and both must accept.
- [ ] **Mail**: Send a message or items to someone offline.
- [ ] **Chat styles**: Role prefixes, colours, mentions with a sound, and an ignore list.

## 6. World building and items

- [ ] **Floating text**: Place and edit hologram text, including live values such as time left or top player.
- [x] **NPCs**: Player shaped figures with any skin that run a command or open a shop when clicked.
- [x] **Ability items**: Turn any vanilla item into one that activates an ability, with limited or infinite uses.
- [x] **Custom recipes**: Create your own recipes with vanilla items, including named and enchanted results.
- [x] **Loot editor**: Change what mobs, blocks and structure chests drop.
- [x] **Mob tuning**: Health, damage, speed, size and spawn rate per mob type.
- [ ] **Land claims**: Players protect an area and choose who they trust. Limits per role.
- [ ] **Undo for building**: Fill, replace, copy and paste for admins, with undo.

## 7. Running the server

- [ ] **Staff mode**: One button gives an admin cloak, flight and tools with a separate inventory, then puts everything back.
- [ ] **Scheduled actions**: Run commands or settings presets at set times or on repeat.
- [ ] **Performance page**: Server speed, memory, and which chunks have the most entities, with a teleport button.
- [ ] **Welcome and rules popup**: New players must read and accept the rules before they can move.
- [x] **Maintenance mode**: Only chosen roles can join, with a custom message. A kick button to kick all players that are in the server that are not allowed in with the selected roles.
- [ ] **Death and activity map**: A map in the UI showing where deaths and fights happened.
- [ ] **Watch list**: Mark a player with a private note, and tell admins when they join.
- [ ] **Discord messages**: Send joins, deaths, event results or admin alerts to a Discord channel. You would paste in a webhook link.

## 8. Interface

- [x] **First time guide**: A short tour of the UI, and hints that can be turned off. With contextual tutorials that highlight a certain part of the screen and explain it with forward and backward or skip buttons
- [ ] **Share codes**: Copy a loadout, preset, layout or macro as text and paste it to someone else.
- [ ] **Colour blind and large text options**: For life colours, outlines, team colours and the UI.
- [ ] **Compare roles**: Two roles side by side with the differences marked.
- [ ] **Undo history**: Undo recent settings and permission changes from a list.

## 9. Your own ideas

- [x] Super weapons. Unstable Universe style.
Some that i have thought of which most are activated with fishing rod:
A few variations and changeable tnt orbital strike cannons
Blue skull wither cannon this can also be changed for the amount of rounds it has per shot and also the power of each blue skull

goat horn that after a few seconds spawns in a changeable amount of null members around you that attack who you attack or who has attacked you last (with some way of stopping them or controlling them) This feature is a lot more difficult because it require a lot of stuff. There should also be this variant and also the fishing rod variant that sends down enderpearls of the null members also there should be a new feature where you can disguise yourself as a null member (null members have a random username of abc's lower and uper case and also underscores and a fully black skin, but also chaange your skin by inputting someones username but also nick yourself into a custom name) null member gear should also be changed but the default is full netherite maxed out with netherite flow trims. For commanders (with there names being just underscores or ____[randomletter]____ those guys are a lot better so much better AI and they have jsut a white flow trim chestplate.
The null system will have to be expanded but is kinda complex too. There is the item called the totem of null too which is an enchanted totem with curse of vanishing, if you die or pop it then all null members stop and then short delay and then all die.
Also settings for if bots should be kicked upon death too, on by default. 
This is a lot, also expand a little on the null system from what you know about unstable smp. and if you have any ideas for more super weapons, if you need to make another checklist for this then sure.
