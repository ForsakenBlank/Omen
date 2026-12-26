# Homebase checklist

Ideas for update 1.1.0, taken from what you sent: two videos about the Homebase plugin and three pictures of menus. The files are in the folder `Homebase Features`. Change `[ ]` to `[x]` on the ones you want, write notes next to any of them, and add your own at the bottom.

Phase 8 part 5 builds what is ticked here. More can be ticked until that part starts, on the branch that is named in the next prompt.

- **(Part 3)** and **(Part 4)** fit into a part that comes before that. They are built there when they are ticked before that part starts, and otherwise in part 5.
- **(Client)** needs Omen on the player's game.
- **(Big)** takes about half a phase by itself.

Only ideas are taken, and never code from Homebase. As you asked, everything with structures is left out: the cities and maps, their guards, the prison, the Farlands, the Underworld, and bots that build from a file.

In the update already, so not in this list: orbital cannons with formations, the skull cannon, the Null horn, rod and totem, orders and formations of the army, giving bots moves to learn (part 4), and the portal barrage.

---

## 1. Super weapons

- [ ] **Portal ambush**: Throw a rod at a player, up to 100 blocks away. A portal opens right in front of them, and you step out of it. Uses the portals of the portal barrage.
- [ ] **Portal ambush with an army**: The same, but null members walk out after you and attack that player. The portal breaks when the last one is out. Settings for how many.
- [ ] **Railgun**: Charges for a second with a rising sound, then a thin beam goes straight through everything for up to 200 blocks. Settings for damage, width, and if it breaks blocks.
- [ ] **Pearl drill**: Up to 3000 ender pearls spin down from the sky in a ring and drill a wide, round hole to bedrock.
- [ ] **Warden call**: Wardens dig themselves out of the ground around a spot, hunt for a while, and dig back in. They drop nothing.
- [ ] **Wither call**: One or more real Withers that hunt who you look at for 30 seconds and then vanish. No nether star.
- [ ] **Shockwave**: Wind charges burst around you and throw everyone close by away. Breaks no blocks.
- [ ] **Stasis totem**: A totem that remembers a place. When it pops, you are back there at once with an ender pearl sound, instead of standing in the fight.
- [ ] **Rings editor (Client)**: Draw your own nuke: how many rings, how wide each one is, how much TNT is in it, and gaps. With a picture from above, like the formations have.

## 2. Null and bots

- [ ] **Protect the totem (Part 3)**: Null members near whoever carries the Totem of Null throw healing potions at them when they are low, and turtle master potions when they are attacked.
- [ ] **Quiet pearls**: When the Null horn is blown and you have not hit anyone yet, only the pearls fall. The army comes at your first hit.
- [ ] **Army presets**: Save an army with its own name, kind of names, skin, gear, how good they are, and team. Spawn it with one click, or use it in a raid.
- [ ] **Better spawn window (Client)**: One window to spawn bots: which army, how many, gear or what you carry right now, netherite or diamond, how good, who leads them, and which team.
- [ ] **Extras for videos**: Bots with normal names and skins that walk around, look at each other, jump, crouch, sit and stop, so that a place looks full of players. They never fight.
- [ ] **Stand in line**: Bots and extras stand in a line, a square or a crowd, and all look at one spot or at you.
- [ ] **Bot duels**: Two bots fight each other in an area that you pick, the winner stays, and the next one steps in. The others stand around it and watch.
- [ ] **Hunted**: One bot hunts one player through the whole world until one of them is dead, and shows how far away it is, if you want that.
- [ ] **Getting out of traps (Part 4)**: Bots use water against cobwebs, chorus fruit against holes and boxes, and pearls against cages.
- [ ] **All weapons (Part 4)**: Bots also use spears, bows, crossbows and wind charges when they have them, and pick the right one for the distance.

## 3. How the menus look

From the pictures. All of it is **(Client)**.

- [ ] **Big rows**: Pages show their entries as rows with a picture, a name, one line that explains it, and an arrow, like the Home page in the Homebase picture. A switch goes back to small rows.
- [ ] **Counters on the tabs**: Every tab on the left has a small number: how many things are in it, or how many of them are on.
- [ ] **Status line**: Under the title: the version of Omen, how many features are on, players online, and how fast the server runs (TPS).
- [ ] **Glowing tabs**: The picked tab has a coloured bar and a soft glow, with round corners.
- [ ] **Locked tabs**: Tabs without access are grey with a lock instead of not being there. Off by default, because it tells what exists.
- [ ] **Ready made themes**: Pick a whole look with one click: Omen, Midnight (dark blue and purple, like Homebase), Stone and gold (like the Council Hall picture), and Clean (light).
- [ ] **Theme editor**: Change every colour, the border, how round the corners are and the pattern behind it, with a picture that changes along. Save, export and import themes.
- [ ] **Own pictures for items**: Super weapons and ability items have their own pictures instead of a fishing rod. Players without Omen still see the vanilla item.
- [ ] **Two part pages**: Pages for one thing, such as a weapon, have it on the left with a picture and text, and its tabs and buttons on the right, like the Council Hall picture.

## 4. On the screen while playing

From the HUD picture. All of it is **(Client)**, and can be moved in the HUD editor. Players without Omen get the closest thing: a boss bar, the sidebar or text above the hotbar.

- [ ] **Info boxes**: Small dark boxes at the top with a picture and a number: time left, points, place, kills, lives. Pick which ones and in which order.
- [ ] **Event message**: A line under them with a message from the host, such as "The border shrinks soon".
- [ ] **Goal line**: One line with what you have to do right now, from an admin, an event or your secret task.
- [ ] **Progress bar**: A wide bar with a text on it, for a team goal, a level, a capture or anything that a command sets.
- [ ] **Player card**: Your face, name, team and points in a corner.
- [ ] **Info panel**: Your own side panel with a title, date and time, lines with a picture and a colour, and a line at the bottom. With words that fill themselves in, such as `{player}`, `{team}`, `{lives}` and `{online}`.

## 5. Tools for the server

- [ ] **Item bans**: Ban an item with one click. It cannot be picked up, crafted, bought or used, for everyone or for roles, and can be allowed again. What players already have stays locked in their inventory, or is put away until then.
- [ ] **Switch for every feature**: One page with a switch for each feature of Omen. Off means that nobody can use it, whatever their role says, and that its page is not shown.
- [ ] **Look up a player**: One page with everything about them right now: abilities that are on, cooldowns, effects, items, team, role, place, and the last things that they did.
- [ ] **Slow motion**: Buttons to make the whole game slower or faster, stop it, and go on one step at a time. Good for videos.
- [ ] **Star single settings**: Put a star on one setting, such as the size of the nuke, and change it right on Home.
- [ ] **Team projects (Big)**: A goal that players fill up together with items or points, with a progress bar, what everyone gave, and a reward for all when it is full. Like the Council Hall picture. As a page of Omen, and as a chest menu for players without it.

## 6. Your own ideas

- [ ]
