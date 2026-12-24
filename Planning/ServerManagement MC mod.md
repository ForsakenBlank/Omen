I want to make a server management / tool mod for minecraft 1.21.11 for my server

So there are a few features i am thinking of to add to this and also some sort of UI too!
Also i want this on cloud session and then ported over to my local pc where i can test (i would prefer to test rather than you please)
Since i am wanting this mod to be a mod rather than a plugin i dont know how that would work, if i am deciding to run it on the server and the client to access the UI would we need 2 mods for that? or just the same mod in both instances? but also if we do visual changes then that means that everyone would need the mod which would get really difficult to manage so can you explain how that mod stuff will work for server and everyone seeing it, mod for client where i run the server on my pc, mod for singleplayer too (because i would want to test out the fun tools and features there first)

Now there needs to be a way to add admins but also how would i be in the admin thingy? because i was thinking i am just the default in the code since im not giving the mod out to anyone else

For all settings there should be a reset button to reset to defaults!
Also for all sounds please just use the minecraft sounds

The UI and main access

There will be the console and also Home as the main 2 UIs the console just allows you to input commands and then run any ability or tool from there instead of using the UI tabs. On home page you can pin all the stuff you want there for easy access so i can pin a mini command line and select where it will stick to (which side like the bottom, left, bottom left ect.) and also the other tools, now when you pin something like the cloak tool you can right click it > settings and then there should be settings for the default which will activate OR bring up a popup asking you to select which one you want at the time. You should also be able to pin settings too. Some button to auto organise all the pinned stuff. You should also be able to right click on somewhere that has no pinned stuff > create new > command and then right click on that command > settings and then change the command that will be ran in there when it has been 

Oh also you should be able to change the icon and name of every pinned item and the icon will just be a minecraft item and you can select which minecraft item will display as the icon. (not actually giving the item tho)

The settings page must be organised since it has a LOT of stuff. The server settings which changes the game for everyone
Some of the server settings i have though of:
The amount of lives each player has
Max amount of hearts the player can have, even if you get stuff to go above it, it never goes higher than this amount
Ender Chest size with max being a double chest amount



There will also be the admin page and the owner (me, ForsakenBlank) will be able to add people and edit the permission of people too. So you would be able to add roles too and add people to those roles, and the roles just have manageable permissions.
The permissions is kinda complicated since you should be able to edit every little thing to them, giving them access to EVERY feature and also the level of access that feature. Example i can select level 1 and 3 or just 2 or 1 and 2 or all 3 on cloak and then they can then access only the selected levels. But also you should be able to select if they can change their permissions for that one tool or not or if they can only use it.
Some sort of lock down feature too to make sure that it stops a selected player from using anything just incase of an emergancy.



Most of the features would also be used in event and other stuff so i am really just making the functionality so i can implement it into the events system later on! Where some people will have different powers and can upgrade them, thats why there are 3 levels to cloak but also admins can use level 3 because then they can monitor the world and find cheaters too so its works for both ends!

For now the admins will just get full access to all these abilities since they don't participate in the actual game so they can just test everything.


Debuff feature: So in the settings of certain commands and traits you can enable a debuff and then select a debuff and edit how bad it is. So you can select hunger and then input the amount of hunger points will be removed when you use the trait / ability ect. you should also be able to select anything and also potion effects even including positive effects just in case.

Features:
Commands:
Cloak - FULLY invisible toggle
expanded to Cloak 1, 2 and 3 if none specified then just cloak 3 by default
Cloak 1 just gives the invisible effect without particles, 2 makes you mostly invisible, no particles, no foot particles when uncroutched either, but chests and tripwires, pressure plates ect still go through. level 3 makes you fully invisible, when opening chests it opens for you but doesnt play a sound or have an animation same for tripwires, they do not activate at all and the best part about level 3 is that it hides your name in chat and when you kill someone by disguising your name as 20 characters of ABC's randomly uppercase and lowercase and also underscores too. However, if the play is not an admin (or changed in settings) then when the player is attacked in 2 then it brings them out of invisibility. when attacked in 3 it doesnt even register at all but only when hit by another player so other sources of damage can still bring you out of invis like lava, dripstone, fall damage ect.  and when the invis player hits another player (not mobs) then it brings them out of invis in 2 and 3. 
i think that is all for cloak now, there will be time limits later on when we make them into abilities.

Void chest, a double chest sized storage that can be accessed from command now but , and then the number, if no number specificed then just defaults to page 1. This is like an "infinite" storage feature. but its not really infinite because there should be a cap on the amount of pages but you decide that because i dont know what would be optimal in size and performance

Some sort of spectate feature. So like you can input the player and then it will show you there screen and health bar / hunger / hotbar and stuff. This will be used for when a player dies in a minigame they can spectate a player and you should also be able to select or go through each player too
This will also be used later on for like a giant watch party screen for every player to watch a persons perspective like the final life episode 8 minecraft thing . So just for now and testing purposes it should just be the command!


Traits, these are built into the person and can be managed in the access page.
Double jump, self explanatory but can be changed too, input a number of jumps max probably 100, also the power of the jump and stuf oh also you should be able to change the debuff that you get from it and that would be a debuff feature which should be in every command or trait or whatever which was said above. It would just be a sound effect and smoke particles.
Also this is the exact same but for the dashes trait

Health trait too, but there isnt any debuff for this because it cant be activated and is just permanent.
