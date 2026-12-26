# Progress

Update 1.1.0. Tick a phase when it is finished and pushed. The notes of 1.0.0 are in `Archive/1.0.0/7 Progress.md`.

- [x] Phase 1: Items, ability items and recipes
- [x] Phase 2: Super weapons
- [x] Phase 3: Null members and how they fight
- [x] Phase 4: The Null army
- [x] Phase 5: New abilities and traits
- [x] Phase 6: Smoke, shields and traps
- [x] Phase 7: Possess
- [x] Phase 8 part 1: Ammo, limits and storms
- [x] Phase 8 part 2: Wolves and portals
- [x] Phase 8 part 3: Null fighting styles and the boss
- [x] Phase 8 part 4: Bots that learn
- [ ] Phase 8 part 5: Ideas from Homebase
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

### Phase 4: The Null army

Branch: `claude/vibrant-feynman-0uffds`. Build: confirmed by GitHub Actions.

Server and players need this same build, because the network protocol number went up to 18.

**What differs from the plan, or was decided:**

- **Horn and rod.** They are in the list of super weapons, also in worlds that have weapons already. The delay is 3 seconds for both. They have no settings about explosions, and the horn has no range and no circle.
- A horn or rod with one use does not break at the click. It stays with 0 uses until everyone it called is gone, so that it can still give orders.
- "How many (default 10)" are the soldiers. The commander comes on top.
- Whoever comes down more than 40 blocks away from their leader stays there and fights around that place. They follow again when their leader is within 24 blocks or gives an order. Otherwise a rod that is aimed far away would only teleport them back at once.
- With the rod, a player counts as the target when the aim is close to them, and more generously further away. Someone who looks like a mob is never a target like that, because it would tell who it is.
- **Orders.** An order belongs to the leader. When the totem goes to someone else, their own order counts, which is Follow at first.
- Sneaking and using goes through Follow, Attack, Attack everyone near, Hold, the three formations, and Stop. Send away is not in there, because hitting the air does that, and one click too many would lose the army.
- Attack while going through the orders waits until someone is looked at for half a second. With `/null attack` it is whoever is looked at right now.
- "Everyone near" are players and hostile mobs. Cows and villagers are left alone. The order has its own permission, "Null: attack everyone", which only admins have at first.
- Stop also means that they do not hit back.
- The same can be done with `/omen null order <order>` for all null members, also those of others and of a raid.
- **Totem of Null.** "Anywhere in the inventory" is every slot, the other hand, the cursor and the small crafting grid. In a shulker box or bundle it counts as put away, so nobody leads with it.
- Every totem knows when it was made. It counts from the first time that someone has it, so one that is still in a crafter does not end the old one.
- When there are two of the same, such as after a snapshot, a rollback or a copy in creative mode, the one of who carries it now stays, and the other one is dead. A totem that popped or was lost works again when a snapshot gives it back, as long as nobody made a newer one.
- When its carrier dies and keeps their inventory, the army still dies, and they keep the totem.
- Someone who is locked down carries it but leads nobody. Lockdown also sends away everyone that player called.
- When its carrier is hidden, admins who cannot see that player are shown that nobody has it.
- RUL-04 can switch off totems. Then this one does not save anyone either.
- **Dying.** In a raid they never come back, also when "Kicked when they die" is off.
- **Raid.** One at a time. The next wave comes 20 seconds after the last one was beaten. `here` attacks everyone who comes within 48 blocks of that place.
- A target who dies once is out of the raid. Someone who is offline, or too far away from a place that is attacked, is out after 30 seconds. Players in creative mode are never attacked.
- Raiders run after their target, and get there with a teleport when it is far away, also in other dimensions.
- **Null disguise.** It ends a normal disguise, and the other way around. Someone who looks like a null member is in the player list with the made up name, also when null members are not in it.
- **Nickname and skin.** They need their permission all the time. Without it, or during a lockdown, the real name is back. The nickname itself is kept and counts again later.
- Nicknames of others are refused too, not only real names. When someone joins who really has that name, the nickname is taken back.
- Admins who see hidden players see "Real name (Nickname)" in chat, and the note in the player list. In commands they can use both names.

**Places where a name could leak that were fixed on the way.** Most of them were there before, for names given by admins:

- Scores on Minecraft's own sidebar, player list and below names used the real name.
- The author of a signed book was the real name.
- Spectating someone who is disguised as a mob and has another name answered with the real name.
- An admin who does not see hidden players and typed a made up name in a command could hit the real account with that name. Now there is no such player.

**Known limits:**

- Your own game shows you as yourself, like with every disguise.
- The names of players who were here before Omen was installed are only known for about a month, because Minecraft forgets them.
- The owner of a tamed pet is sent to games with the ID of the real account. Minecraft shows it nowhere, but a changed game could read it.

### Phase 5: New abilities and traits

Branch: `claude/kind-heisenberg-o6s9p0`. Build: confirmed by GitHub Actions.

Server and players should use this same jar. No network payload changed, so the protocol number stayed at 18.

**What differs from the plan, or was decided:**

- **Commands.** `/size [level] [size]`, `/silence`, `/mimic [level] [trait]`, `/recall [set or with <player>]` and `/omen recall accept` for the teammate. The default level of each is 3.
- **Size Shift.** The size at level 3 is a number such as 1.5, from 0.25 to 3 (both are settings). Without a number it is 2 (setting). Health changes at once, and only the size takes half a second. Turned off where there is no room, the player stays small and grows back as soon as there is room. The life log leaves these heart changes out, because undoing one there would give hearts for good.
- **Silence.** Using a silenced player's abilities is refused, also the ones that only place or take back something. It stays through relogging, and a restart ends it. Test dummies can be silenced, to try it alone. Hitting the owner says why, and keeps Silence waiting.
- **Mimic.** A test dummy has the traits that the user may have, at the highest level. So to try it alone, switch one of your own traits off, hit a dummy and use Mimic. With Elemental Affinity the element of the other one comes along, and it is not offered when they have none. Other values, such as the number of extra hearts of Health, are the user's own settings. A player who is hidden or disguised as a mob has nothing to copy. The setting "Which trait" picks random or a list. The list comes as clickable names in chat.
- **Recall Mark.** The mark is saved with the player, so it stays through relogging and restarts, and its 30 minutes go on while they are away. The cooldown starts when the warm up starts, also when damage then ends it. The blocked time after a fight of Homes does not count for it. A teammate is asked first and the cooldown starts when they accept. It does not work with a mark that was used through an item.
- **Iron Stomach.** Only meals that it changes count as a use. Cake fills more too.
- **Night Creature.** Night is from 13000 to 23000. Sun is from 0 to 12000 with open sky and no rain. Dusk and dawn change nothing.
- **Lucky.** The extra roll is one more roll of the first pool of the table that applies. Only the most expensive offer of a table can get better, and what the table shows is what comes out. A better offer is used up when it is taken.
- **Lent traits.** A trait from Mimic is in the Traits tab while it lasts, with its one level. It cannot be switched off there.

### Phase 6: Smoke, shields and traps

Branch: `claude/pensive-cori-ut72oi`. Build: confirmed by GitHub Actions.

Server and players need this same build, because the network protocol number went up to 19.

**What differs from the plan, or was decided:**

- **Commands.** `/smoke [level]`, `/bubble [level]`, `/mobcommand [level]` and `/rune [level] [effect]`. The default level of each is 3. A rune without an effect is Slow. None of them has a cooldown by default, like the other abilities, so set one before a real event.
- **What stays.** Smoke and runes stay when their owner dies or leaves. Panic, lockdown, freezing, a lost permission and a restart take them away. A bubble and Mob Command are abilities that are on, so they end with the player, and using them again turns them off. Nothing of this works inside of an arena where the ability is switched off, also when it is thrown in from outside.
- **Smoke Bomb.** It lands at once where the player looks and falls down to the ground from there, with a trail of smoke. Dropping it at the feet needs a key or an ability item, because nobody can sneak while typing.
- Whoever is completely inside is not sent to other games at all until someone is within 3 blocks (the 2 blocks of sight and 1 more). That counts for mobs, bots and decoys too, because otherwise only players would vanish. Whoever sticks out of the smoke is seen.
- Admins who see hidden players still get the bodies. The setting for the user and their team counts for fog, bodies, name tags, X-Sense and Tracker.
- Tracker keeps pointing at where someone was before they went in. Null members, decoys and dummies lose people in smoke. Swap, null orders and the locator bar do not find them, footprints in there are not shown, and shared maps do not show them.
- With Omen, someone inside does not see name tags further away than the fog, because Minecraft draws them through it.
- **Bubble Shield.** Where something comes from decides: a hit by where the attacker stands, an explosion by where its middle is. TNT lies on the dome and goes off there. Arrows and tridents bounce off and can be picked up. Ender pearls land on the dome. Other projectiles are gone.
- Also stopped: splash potions that break next to it, lingering clouds and dragon breath, lightning, guardians, sonic booms, evoker fangs, falling anvils and dripstone. Armour stands, item frames, crystals and vehicles inside are safe too. Sand can fall in, and players can still build and break inside from outside.
- Every explosion that reaches it costs what it would do to someone at the edge, also when nobody is inside. One normal TNT takes 57, so it bursts levels 1 and 2. The hit that bursts it is still stopped.
- **Mob Command.** Mobs that obey cannot hurt the user, the team or each other at all, also not with an arrow that was meant for someone else. A mob that the user attacks does not join. The user sees on the action bar how many obey.
- A possessed mob is not possible before phase 7. That phase has to leave it out, see the API notes.
- **Trap Rune.** It does not set off for anyone with Cloak 3, like pressure plates, and not where the owner could not hurt that player (grace period, arenas without PvP). Someone on a horse sets it off with the feet of the horse. The alarm says where, and not who.
- Someone else's rune on the same block is not told to a player who places one there.

**Known limits:**

- Without Omen, blindness is a bit further than 2 blocks, stops sprinting, and does not hide name tags of players outside.
- That a body disappears tells a changed game that someone went out of sight, but not where they are.

### Phase 7: Possess

Branch: `claude/jolly-bell-ollkav`. Build: confirmed by GitHub Actions.

Server and players need this same build, because the network protocol number went up to 20.

**What differs from the plan, or was decided:**

- **Command.** `/possess [level]`, level 3 by default. Using it again gets out, like holding sneak for a second.
- **How it moves.** The player's own game moves the mob right away, like it does with a horse that the player rides. So a high ping does not matter. The server checks every step: speed, walls, flying, arenas and the world border. When a step is not possible, the mob is put back.
- Mobs that fly or swim go where the player looks, and jump goes up. Sneak does not go down, because it is for getting out.
- "Its own speed" is how fast the mob walks around by itself. Sprinting is about 1.7 times as fast, for every mob. A few that would hardly move, such as camels, are a bit faster than normal.
- Slimes and rabbits only get forward by hopping, because sliding over the ground would give them away.
- **Attacks.** Left click hits once per second, like mobs do. Mobs without an attack, such as cows, do nothing with it. For mobs that only shoot or throw, such as ghasts and witches, left and right click are the same. A bee can only sting once.
- **Right click** also has something for these mobs, besides the ones in the plan: witch, snow golem, llama, drowned with a trident, everyone with a bow or crossbow, breeze, evoker, shulker, guardian, Warden, chicken (one egg), pufferfish, squid and armadillo.
- A creeper burns its fuse as long as always, and another right click puts it out. When it explodes, the player loses no hearts.
- An iron golem throws up everything in front of it, without other damage than from falling. A spider climbs while right click is held.
- **Large** is everything with more room than 4 blocks: also ghasts, camels, sniffers, elder guardians and big slimes. Those and the Warden need level 3.
- **Where the player comes out.** On the ground at or near the mob, also far below it when it flies. They never come out in a wall, in lava, in a portal or in the air. When there is no such place, such as over the void, they are back where they went in. After a crash too.
- A mob that goes through a portal leaves the player on the side where they were.
- **Rules.** What the mob does counts as done by the player for the grace period, teams, arenas, the block log and the life log. Whoever is hit only sees the mob, also in the death message.
- **What others notice.** The body is gone, and the player list does not show that the player is a spectator. Tracker keeps pointing at where they went in. X-Sense, footprints, the locator bar, shared maps and chat through Eavesdrop do not find them.
- Admins who see hidden players see "<name> is inside" above the mob, and a note in the player list.
- Nobody can ride a mob while someone is inside, and it does not get into boats. That is the only thing that a very careful player could notice.
- A mob without AI cannot be possessed. Trying it on a mob where someone is inside already gives the same message as looking at nothing.
- Whoever is inside does not see invisible players or spectators, although Minecraft shows those to spectators.
- "Turn on again at login" does nothing useful here, because the player would have to look at a mob again.

**Known limits:**

- Mobs that are possessed do not feel the pull of a lead. It breaks when they are too far away.
- Someone who uses `/spectate` on a player who is inside of a mob is told that they are not playing right now.
- Operators with cheats can still find the place of a player with Minecraft's own commands, such as `/tp`.
- The beam of a guardian is only seen by others and in third person, because Minecraft does not draw it for the mob itself.

### Phase 8 part 1: Ammo, limits and storms

Branch: `claude/ecstatic-albattani-e6k4w0`. Build: confirmed by GitHub Actions.

Server and players need this same build, because the network protocol number went up to 21.

Phase 8 was split into four parts, made from what was ticked in the checklist and from your own ideas. The numbers of the other phases stayed the same. SWP-11 and SWP-12 were asked for in the chat while this part was made.

**What differs from the plan, or was decided:**

- **Ammo.** What is missing is said before anything else, so also when the aim is not good either. A ceasefire does not give ammo back, like it does not give back a use.
- **Limit and tracker.** A weapon that was used up counts for up to 3 more seconds, because it is searched for first. So a new one can be made shortly after.
- A limit stops giving and crafting. Copies from creative mode and snapshots are counted, but not stopped.
- When there are too many for everyone who should get one, nobody gets one.
- **Arrow storm and lightning storm** have no settings about breaking blocks. Fire of lightning is its own switch, and is in the block log as done by the shooter.
- **Lightning.** Someone who is hidden by Cloak 3 or in smoke is never hunted, but can still be hit by chance. It does not charge creepers, turn mobs into others, clean copper, or power lightning rods.
- **Formations.** Weapons from before keep the clean rings. The radius of Double rings is twice the number in the settings, and 100 at most.
- **For one use.** 1 durability is 1 of 64, like a fishing rod that is about to break. Weapons with more uses show their uses as durability. So super weapons with limited uses do not have what makes a tool or a sword wear off anymore, such as mining quickly with a pickaxe that is a nuke.
- **Anvil dupe.** The item has to be taken out with a normal click, because with a full inventory a shift click does nothing. The copy lies where the anvil was, and anyone can pick it up. When there is no room for one more mace or weapon in it, nothing is doubled.

**Known limits:**

- Someone who was just hurt is safe for half a second, like always in Minecraft. So hundreds of arrows on one player do not hurt hundreds of times.
- Weapons that exist already show their durability only after something about the weapon was changed.
- Weapons in places that are not loaded count once they are seen, like maces.

### Phase 8 part 2: Wolves and portals

Branch: `claude/blissful-cori-kivltb`. Build: confirmed by GitHub Actions.

Server and players need this same build, because the network protocol number went up to 22.

Nothing was ticked in sections 1 and 3 of the checklist, so all of section 2 that was ticked is done.

**What differs from the plan, or was decided:**

- **Portals** are pictures made of block displays, and not real blocks. That is the only way in which nothing can stay behind after a crash, nobody can go to the Nether, and arenas and the block log have nothing to do. You can walk through the frame, and explosions do not break them.
- They open with a sound, and break apart with the sound of glass. In narrow places they are up to half as large.
- **Portal barrage.** 20 portals with 12 carts each are 240 explosions with a power of 6 in about 7 seconds. "Most explosives at once" still counts, so with many of them the rest comes later.
- A cart goes off at the first thing that it hits, also in the air when someone is in the way. It flies through people that it must not hurt, and through those who are hidden.
- The hole gets deeper while it goes on, because later carts fly into the crater.
- Where no portal has room, the use is refused before anything is taken.
- **Wolf shot.** Without someone to hunt, the wolves only wait until their user looks at the next one. Only wolves that were called to a place look for someone by themselves.
- Bites on players count as done by the user, also in the death message. A mob that is bitten fights back against the wolves, but the kill and its XP count for the user.
- The wolves can be killed, also by other super weapons. They do not hit back at whoever attacks them, and only hunt.
- They also hunt players on Peaceful. The damage of a bite does not depend on the difficulty.
- "Hurts whoever used it" is not a setting of the wolves, because they never do.
- **Leaving through portals.** `/null leave`, and `/omen null order leave` for admins. Everyone opens a portal of their own when there is room for it, and otherwise goes to the closest one.
- A ceasefire also takes these portals away. Then whoever is still on the way leaves in smoke.

**Known limits:**

- Portals can be seen from up to about 160 blocks away, and the minecarts only from about 57, like TNT. From further away, only the explosions can be seen.
- The picture of a portal does not give light to the blocks around it.
- A null member that is frozen by an admin cannot walk to its portal, and leaves in smoke when the time is over.

**Also done in this chat, because you asked for it:**

- The files about Homebase are in `Planning/Homebase Features`, and `10 Homebase checklist.md` has ideas from them to tick. A new part 5 of phase 8 builds those.
- Chest screens with items as buttons got their own feature, UI-18, with a rule for every chat: a click only does what the button is for, and nobody can ever take the item out. Phase 10 builds it, and the shop and bounties in phase 11 use it. Nothing in the mod has such a screen yet. The grey glass panes in the inventory view of admins could be copied with a middle click in creative mode. That is fixed.

### Phase 8 part 3: Null fighting styles and the boss

Branch: `claude/intelligent-keller-czazaa`. Build: confirmed by GitHub Actions.

Server and players need this same build, because the network protocol number went up to 23.

Everything that was ticked in section 4 is done. Nothing with (Part 3) was ticked in the Homebase checklist, so "Protect the totem" is not in it.

**What differs from the plan, or was decided:**

- **Styles.** A commander has one too, with a setting, and Basic at first. It keeps its own gear. The rockets, arrows, potions and carts it gets are the numbers of that style.
- Horns and rods from before still call the same army. The new "Null war horn" has one of each style in it, also in worlds that have weapons already.
- Commanders have 4 enchanted golden apples and no normal ones now, also in worlds from before. Numbers that you changed yourself stay.
- When there is not enough room for all, commanders come first, then the styles in turn, and then the basic ones.
- **Divers** wear their chestplate on the ground and their elytra only in the air, so their trims can be seen. They take off when they and their target have open sky above them. How good they are decides how often they dive next to their target. A shield stops the mace like always.
- The mace has no Density, because one hit would kill through full netherite. Put it on in the gear of divers to make them deadly.
- **Archers:** nobody can pick up their arrows, because null members leave nothing behind.
- **Healers** also heal their leader and the team of their leader. Their potions do nothing at all to everyone else, so an enemy who stands next to it is not healed either. Whoever hides with Cloak 3 or in smoke is not healed, because that would show where they are.
- **Cart users** need no rails. Their carts are in no log of super weapons, but broken blocks are in the block log, as done by whoever leads them. A ceasefire takes away the ones that burn, and they put down new ones after it.
- **Black shields** also count for shields that were saved with another design. The switch for it is under Null, Settings.
- **The boss** is a commander, so its phases are times in stasis. A totem that you give it saves it within a phase, and is no phase of its own.
- The boss has no leader, and nobody can get one with a horn. It never attacks players in creative mode.
- Only one boss at a time. When there is one already, the last wave of a raid comes without it.
- When the boss is beaten, everyone who came with it leaves. In a raid the others go on.
- Who did the most damage is counted over all phases. When nobody hurt it at all, such as with `/kill`, there is no reward.
- A reward that waits for someone is in `null-rewards.json`. An Omen item that cannot be given is told to the owner.

**Commands:** `/omen null spawn 6 1 me diver 2, archer 1` has the styles at the end, and so does a raid. `/omen null boss start [soldiers] [commanders] [styles]`, `/omen null boss stop` and `/omen null boss`. `/omen null gear <soldier, diver, archer, healer, cart, commander or boss>`.

**Known limits:**

- The mace of a diver also pushes null members away who stand next to the target, like in Minecraft. It does not hurt them.
- Divers need a rocket for every take off, and fight on the ground when they have none left.
- The dive and the shots were worked out with numbers, and not seen in game. If divers miss too often or too rarely, "How good they are" under Null styles changes it.

### Phase 8 part 4: Bots that learn

Branch: `claude/magical-hopper-9d5slu`. Build: confirmed by GitHub Actions.

Server and players need this same build, because the network protocol number went up to 24.

Both things that were ticked in section 5 are done, as NUL-16 and NUL-17. Nothing with (Part 4) was ticked in the Homebase checklist, so "Getting out of traps" and "All weapons" are not in it.

**What the bots did badly before**, from reading `bot.brain`:

- They stood still next to burning TNT, burning carts and creepers, and only stepped out of fire while nobody fought them.
- They ran straight at someone with a bow, and never raised their shield against arrows.
- They did nothing about someone who came down on them with a mace.
- They walked up to someone and hit without a jump, so the first hit of a fight was mostly a plain one.
- They let themselves be pushed off edges, and never pushed anyone else.
- In a group they all hit at the same time, and most of those hits did nothing, because someone who was just hurt is safe for half a second.
- Soldiers ate while someone was hitting them, and nobody ate in a quiet moment.
- They did not change anything about how they moved when they were hit.

All of that is better now, more so the better they are. Weak ones do none of it, so they fight like before.

**What differs from the plan, or was decided:**

- **Whoever has no items cannot use a move.** Only divers have an elytra, a mace and rockets. The page of a move says what it needs and who has all of it. The setting "Items for this many uses" gives everyone who may use it the same items that you used, so with it soldiers can do an elytra dive too.
- **Recording** starts when you do something, and what comes after the last hit is left out when you only walk away. So there is no hurry with the menu. One command starts and stops it, which is good for a key (Interface, Keys, a command).
- It is against one target: whoever you look at when it starts, or the closest dummy. Hits on others are not in it.
- What the traits of Omen do for you, such as Dash and Double jump, no bot can do. A move with those is stopped where the bot cannot follow.
- Bots do not use your exact timing. They follow your way around the target, and wait for a hit until they are close enough. So a target that moves is fine, and rockets with another strength too.
- **Tries.** The bot for it is as good as Extreme and does not count for the most null members at once. It never attacks anyone but the dummy. When there is no room around the dummy, nothing appears and a message says so.
- **Single bots** are chosen by their name. Null members get a new name every time, so a name goes away from the list when that one leaves. The name of the boss stays.
- Commanders are "Basic" in the list of styles, unless you gave them another style in the Null settings.
- When a bot takes over a move while it could also dive by itself, the move goes first.
- An exported move has no names of bots in it.

**Commands:** `/omen moves` with `record`, `stop [name]`, `cancel`, `info`, `try <move> [dummy]`, `on`, `off`, `set`, `reset`, `rename`, `copy`, `delete`, `export` and `import`.

**Known limits:**

- A move that goes through a door, over a wall or around a corner is only played where the same is free. Bots check the way first, and do not play it when something is in it.
- The other hand is only in a move when it was used, such as for a shield or rockets. Changing what is in it is not.
- Flying and hitting were worked out with numbers, and not seen in game. If a move fails often, the message of Try says why. Cutting off the start or the end, or allowing more distance, helps the most.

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
