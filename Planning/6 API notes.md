# API notes for 1.21.11

Every chat adds what it learns here. Keep it short: exact names, one line each.

Phase numbers in this file mean the phases of 1.0.0, except under "Update 1.1.0" at the bottom.

## How to look things up

- The mapped Minecraft jars are the best source. A local `./gradlew build` creates them even if the build fails later on. They are in `~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/`, in `minecraft-common` and `minecraft-clientonly`. Use `javap -p -cp <common jar>:<client jar> <class>`.
- Gradle must run on Java 25, because this Loom version needs it. The mod itself still targets Java 21. In the cloud: `apt-get install -y openjdk-25-jdk-headless`, then `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build`.
- Local cloud builds work with a mirror. Maven Central randomly answers 404 and 429 there, but `https://maven-central.storage-download.googleapis.com/maven2/` is fine. Write an init script outside the repo that swaps the URL of every repository containing `repo.maven.apache.org` (in `beforeSettings` for `pluginManagement`, and in `allprojects`), and run `./gradlew --init-script <file> build`. The first time also add `--refresh-dependencies`. After that a build takes seconds.
- `./gradlew genSources` takes about a minute and gives readable source of all of Minecraft in `.gradle/loom-cache/minecraftMaven/`, in the `-sources.jar` files. The Fabric API sources are in `.gradle/loom-cache/remapped_mods/`.

## Confirmed in the NeoForge 1.21.11 primer (vanilla changes, Mojang names)

Source: https://github.com/neoforged/.github/blob/main/primers/1.21.11/index.md

- `ResourceLocation` is now `Identifier`. `ResourceKey#location` is now `identifier`. Buffers use `readIdentifier` and `writeIdentifier`. `ResourceLocationArgument` is now `IdentifierArgument`.
- `net.minecraft.Util` is now `net.minecraft.util.Util`.
- `net.minecraft.advancements.critereon` is now `net.minecraft.advancements.criterion`.
- Many entity and model classes moved into subpackages, for example `world.entity.monster.zombie.Zombie`, `world.entity.projectile.arrow.Arrow`, `client.model.player.PlayerModel`.
- `RenderType` constants moved to `RenderTypes`. Custom ones use `RenderSetup.builder(pipeline)` and `RenderType.create(name, setup)`. `RenderStateShard` is gone.

## Confirmed in the mapped 1.21.11 jar

- `Commands.hasPermission(PermissionCheck)` returns a `PermissionProviderCheck`. `Commands.LEVEL_ALL`, `LEVEL_MODERATORS`, `LEVEL_GAMEMASTERS`, `LEVEL_ADMINS` and `LEVEL_OWNERS` are `PermissionCheck`s from `net.minecraft.server.permissions`.
- `Player#permissions()` returns a `PermissionSet`. There is no `hasPermissions(int)`.
- Game rules are in `net.minecraft.world.level.gamerules`. `GameRules#get(rule)` and `GameRules#set(rule, value, server)`. Example key: `GameRules.SPAWN_MOBS`.
- `AbstractWidget#renderWidget(GuiGraphics, int, int, float)` is still abstract and can be overridden. `AbstractButton#renderWidget` is final, so buttons override `renderContents`.
- `LivingEntity#onClimbable()` and `LivingEntity#canStandOnFluid(FluidState)` exist. Candidates for Wall Climb and Water Walker.
- `Minecraft#shouldEntityAppearGlowing(Entity)` exists on the client. Candidate for X-Sense.
- `net.minecraft.world.entity.decoration.Mannequin` extends `Avatar`, with a profile, pose, immovable flag and description. Used for Decoy levels 1 and 2 and the replay ghost.
- `net.minecraft.gizmos.Gizmos` exists. Candidate for arena outlines.

- `GameProfile` is a record: `id()` and `name()`. `NameAndId(id, name)` in `net.minecraft.server.players` is used for players who may be offline. `ServerPlayer#nameAndId()`.
- `server.services().nameToIdCache()` finds offline players. `get(String)` asks Mojang and blocks, `get(UUID)` only looks in the cache.
- `CommandSourceStack#sendSystemMessage` answers the entity, not whoever typed the command. The private field `source` is who really typed it, also after `/execute as`. `CommandSourceStackAccessor` reads it.
- Command requirements are also tested with a source whose server is null, to find restricted commands and to read functions. A click on a restricted command asks for confirmation, so use `ClickEvent.SuggestCommand`.
- Unquoted word arguments only allow letters, numbers and `_ - . +`. Use a greedy string at the end for anything with `*`, `,`, `#` or `:`.
- `Inventory#clearOrCountMatchingItems(predicate, 0, craftSlots)` only counts. Any other number takes that many.
- `Component.translatableWithFallback` arguments must be text, numbers, booleans or components. Write `%%` for a percent sign.
- `net.minecraft.util.Util` has `NIL_UUID` and `getMillis()`. `@Nullable` is `org.jspecify.annotations.Nullable`.

### Screens and drawing

- Input methods take events: `mouseClicked(MouseButtonEvent, boolean doubleClick)`, `keyPressed(KeyEvent)`, `charTyped(CharacterEvent)`. `KeyEvent` has `isEscape()`, `isConfirmation()`, `isCycleFocus()` and more.
- `ContainerEventHandler#mouseClicked` gives true when there is any child under the mouse, also when the child did nothing. Releases and drags only go to the focused child, and only for the left button.
- `Screen#init` only runs the first time. After that, and when resizing, `repositionElements` runs.
- `GuiGraphics#nextStratum()` puts what follows over everything before it. The blur can only be used once per frame.
- `EditBox` scrolls its text out of sight when the text is set before it has a width. `TextField` fixes that.
- Text that can be clicked: draw it with `graphics.textRenderer(...)` and find the click with `ActiveTextCollector.ClickableStyleFinder`.
- `KeyMapping.Category.register(Identifier)`, named by `key.category.<namespace>.<path>`.
- `StringWidget.clipText(text, font, width)` shortens text with dots.

### Order of packets

- On the server, custom payloads and chat commands wait in different queues, so their order is not kept. That is why the console sends the command inside its own payload.
- Custom payloads and movement packets do share a queue on the server, `PacketProcessor`. So something sent before a move is always handled before it.
- On the client, custom payloads and system messages stay in order.
- `SignableCommand.hasSignableArguments(parseResults)` tells if a command needs a signature. Those only work with `connection.sendCommand`.

### Health

- `LivingEntity#onAttributeUpdated(Holder<Attribute>)` runs once per tick for every attribute that changed. For `MAX_HEALTH` it lowers the health to the new maximum.
- `AttributeInstance#addOrUpdateTransientModifier` is not saved with the player. The client works out attributes from the modifiers itself, so changing only the result on the server shows wrong hearts.
- Golden hearts are `getAbsorptionAmount`, limited by the `MAX_ABSORPTION` attribute. `Player` keeps them in its own `internalSetAbsorptionAmount`. When they are 0, the absorption effect ends.
- While a player loads, the absorption is set before the health.

- While a player loads, their health is cut off at the maximum without modifiers that are not saved. After a respawn the same happens. `Health` puts it back.

### Damage and drops

- `LivingEntity#hurtServer` is where all damage goes through. `Player` and `ServerPlayer` refuse some before it. In it: refusals and `ALLOW_DAMAGE`, then blocking, then `actuallyHurt` (armour, golden hearts, health), then `checkTotemDeathProtection`, then `die`.
- `AFTER_DAMAGE` does not come for hits that kill, and its numbers are from before armour. Compare the health around `actuallyHurt` for what was really lost.
- `@Mixin(priority = 1500)` puts an injection after the one of Fabric at the same place.
- Frost thaws by 2 ticks each tick, and `setTicksFrozen` can go above `getTicksRequiredToFreeze()`. So a higher number stays completely frozen for longer without any code that ticks.
- `LootTableEvents.MODIFY_DROPS` also runs for loot tables inside others. Compare the table with `getLootTable()` of the mob or block, otherwise it counts twice. Equipment of mobs does not come through it.
- A block is already gone when its drops are made. `PlayerBlockBreakEvents.BEFORE` is the last moment to look at it.
- World generation never uses `LevelChunk#setBlockState`, so everything that comes through there was changed later. It gives null when nothing changed.
- Data attachments (`AttachmentRegistry`) on chunks are saved with the chunk and are written on the server thread. Without `syncWith` players never hear of them. Changing a value in place needs `chunk.markUnsaved()`.
- `Entity#fireImmune` covers fire, lava and burning. `WATER_MOVEMENT_EFFICIENCY` is what Depth Strider uses, and `BLOCK_BREAK_SPEED` is for mining. Both are sent to the player's own game.
- Entities only tell others about a new speed with `needsSync = true`.

### Moving

- `ServerGamePacketListenerImpl#handleMovePlayer` has three checks. "Moved too quickly" looks at the way since the start of the tick. "Moved wrongly" moves the player again and only compares sideways, and is off during `applyPostImpulseGraceTime`. Flying kicks after 80 ticks with nothing but air around, unless `allowFlight()`.
- The server also moves every player by itself in `doTick`, with gravity, and puts them back after. The blocks on that way still count, so someone who stands on nothing gets burned by lava far below. Set `setDeltaMovement` on the server too when the player's own game does something new. It is not sent to the player without `hurtMarked`.
- That also changes `onGround()` and `isInWater()` on the server between packets. Use `packet.isOnGround()` and `FluidSurface.isWet`.
- `LivingEntity#canStandOnFluid` is not good enough for players. It only holds on still water, at half the height, where the player is wet and cannot sprint.
- `LocalPlayer#tick` moves first, then sends keys, sprinting and the place. Right before `AbstractClientPlayer#aiStep` in `LocalPlayer#aiStep`, all keys are read and nothing has moved yet.
- `Entity.collideBoundingBox(entity, way, box, level, List.of())` tells how far any box can move.

### What the server tells players

- `ServerCommonPacketListenerImpl#send(Packet, ChannelFutureListener)` is the one place every packet to a player goes through. Bundles come in as one packet with others inside.
- A game disconnects when a signed chat message (`ClientboundPlayerChatPacket`) is missing, because they are counted. Decide before `sendPlayerChatMessage`, and use `sendDisguisedChatMessage` for a message without a sender.
- A game also disconnects when it is told to take a name out of a scoreboard team that the name is not in.
- A game cannot show a player without a `ClientboundPlayerInfoUpdatePacket` entry. Entries that are not listed still show up in command suggestions.
- When the player in `ClientboundTakeItemEntityPacket` is unknown, the item flies to whoever looks at it.
- Entity data up to `SLEEPING_POS_ID` is the same for players and mobs. A wrong type after that disconnects the game.
- `ChunkMap.TrackedEntity#updatePlayer` does not look at the dimension of the player, so check it first.
- `ServerPlayerEvents.JOIN` comes after the join message and the tab list. `PlayerList#placeNewPlayer` at `HEAD` is before everything. `LEAVE` comes after the leave message.
- Names in messages made by `getDisplayName` have a `HoverEvent.ShowEntity` with the UUID. That is how a name can be found in any message.
- `Entity#isIgnoringBlockTriggers` is for tripwires and pressure plates. `LivingEntity#canBeSeenByAnyone` is for all mob targeting except the Warden, which has `canTargetEntity`.
- All sounds in the world go through `PlayerList#broadcast`, and all vibrations through `ServerLevel#gameEvent`. Standing on a sculk sensor goes around that, in `SculkSensorBlock#stepOn`.
- `ContainerOpenersCounter` counts players per container. A player must be taken out before they stop counting, or the lid stays wrong for good.
- Entity event 22 hides the coordinates on the debug screen, and 23 shows them.
- `services().profileResolver().fetchByName` finds the skin of anyone and blocks, so use another thread.

### Containers and saving players

- `PlayerList#save` is where every save of a player goes through, but it is only called on autosave, `/save-all`, `/reload`, leaving and stopping. In singleplayer, `IntegratedPlayerList#save` also keeps the host for `level.dat`, and the host is loaded from there and not from their own file. That file is written by `storageSource.saveDataTag`, after all chunks.
- `PlayerList#loadPlayerData` runs twice while joining. First in `PrepareSpawnTask#start`, only for the place and maybe on another thread, and then on the server thread right before `placeNewPlayer`.
- When a player leaves, they are saved first and the container is closed after it. What is on the cursor is then dropped in the world.
- `AbstractContainerMenu#removed` puts the cursor in the inventory. For someone who died but did not respawn yet, that inventory is lost. So close a menu at the start of `ServerPlayer#die`, and not by letting `stillValid` give false.
- A respawn makes a new `ServerPlayer` with a new `Inventory`. Anything that keeps the old one has to check that `getPlayerList().getPlayer(id)` is still the same object.
- `AbstractContainerMenu#moveItemStackTo` does not ask `mayPlace` when it fills up stacks. The same container slot twice in one menu doubles items.
- `PlayerEnderChestContainer#stopOpen` forgets which chest is open, whoever closed it.
- `ItemStackWithSlot.CODEC` is how Minecraft saves items with slots. In the file of a player: `Inventory` for 0 to 35, `equipment` by the name of the slot, and `EnderItems`. After changing one, also call `NbtUtils.addCurrentDataVersion`.
- `SimpleContainer#setItem` cuts off stacks that are larger than normal. Its `items` list does not.
- `EnchantmentMenu#slotsChanged` counts bookshelves in a lambda, which is called `method_17411` in mixins. Lambdas have no Mojang names.
- A `@ModifyArg` on the `super(...)` call of a constructor needs a static method.
- `getBlockCollisions` leaves out chunks that are not loaded. Load the chunk with `getChunkAt` first.

## Reported from the primer in summary, so check first

- `Mth#clampedLerp` has a different argument order.

## Fabric API

- `HudElementRegistry` replaces the old HUD callback. Docs: https://docs.fabricmc.net/develop/rendering/hud
- World render events were redone for 1.21.11 and separate extraction from rendering. Post: https://fabricmc.net/2025/12/05/12111.html
- Payloads are registered with `PayloadTypeRegistry.playC2S()`, `playS2C()`, `configurationC2S()` and `configurationS2C()`, then `.register(TYPE, CODEC)`.
- `PayloadTypeRegistry#registerLarge(type, codec, maxSize)` splits payloads that are too large for one packet. It works in both directions. `ByteBufCodecs.STRING_UTF8` stops at 32767 characters, also in a large payload. Use `stringUtf8(max)` for more.
- Play payload handlers run on the server or client thread. Everything in the configuration phase runs on the network thread, including `ServerConfigurationConnectionEvents.CONFIGURE` and its payload handlers.
- `ServerPlayerEvents.JOIN` and `LEAVE` are the best moments to add and clean up player state. `LEAVE` comes before the player is saved. The command list is sent before `JOIN`.
- `SERVER_STOPPING` comes before players are saved and removed. `ServerLivingEntityEvents.AFTER_DEATH` also fires for players.

## Carpet

- 1.4.194 is the newest for 1.21.11, MIT licence. Modrinth version ID `HzPcczDK`, file `fabric-carpet-1.21.11-1.4.194+v251223.jar`. Page: https://modrinth.com/mod/carpet
- It comes from the Modrinth Maven, `maven.modrinth:carpet:<version ID>`, and is in the jar with `include`. Readable source is at https://masa.dy.fi/maven/carpet/fabric-carpet/, only for the build `v260107` of the same version.
- `EntityPlayerMPFake.createFake` looks up a real account and joins like a player. `respawnFake` only makes the body, and `new NetHandlerPlayServerFake(...)` gives it a connection. That is what Omen uses.
- `EntityPlayerActionPack` sets `zza` of a bot again every tick, so moving goes through `setForward`. Jumping works with `setJumping`.
- `EntityPlayerMPFake#kill` goes through `onDisconnect`, which closes a singleplayer world when the name is the one of the host. `mixin/bot/ServerGamePacketListenerImplMixin` stops that.

## Bots, for later phases

- `omen.bots` makes and removes bots. A `Bot.Life` says what it does and what happens without health. `BotService.isBot(entity)` is quick. Only `CarpetBots` may use Carpet.
- Bots are not in `PlayerList`, so everything that goes through `getPlayerList().getPlayers()` leaves them out by itself. That is right for lives, teams, polls, saving and snapshots. `ServerLevel#players()` and `@e` do have them.
- Things that happen to a `ServerPlayer` can be about a bot, such as damage. Bots never really die: `ALLOW_DEATH` stops it, so `AFTER_DEATH` never comes for them. Lives (phase 9) are safe because of that.
- `getPlayerList().getPlayer(id)` is null for a bot. Use `omen.bots.body(id)` too when a target can be one.
- `omen.dummies` has the test dummies, and `omen.decoys` the decoys. Decoys of level 1 and 2 are a `DecoyBody`, a mannequin that is never saved. The replay ghost of phase 10 can work the same way. `MannequinInvoker` sets the profile and hides the text under the name.
- `Walker` moves any body: `walkTo`, `stroll`, `face` and `stand`.
- `Seen.by(omen, viewer)` gives everyone who looks like a player to someone, decoys and dummies too. Use it for everything that finds players.
- `omen.identity.shownProfile`, `nameFor`, `look` and `looksLikePlayer` tell how someone looks without telling who they are.
- `Ability#takeBack` is for abilities that are over right away but leave something behind. It runs for death, logout, panic and lockdown. Check `isStillAllowed` now and then for lost access. `Feature#isFree` is for uses without cost, such as removing something.
- `ListenerService#sent` gets every sound in the world. Private chat of phase 9 and 12 does not reach it, because it only hears `CHAT_MESSAGE` and `COMMAND_MESSAGE`.

## Sounds, outlines and lines in the world

- Every sound near a place goes through `PlayerList#broadcast`. Breaking blocks is level event 2001, and 1000 to 1099 are only sounds. Explosions go around it, in `ServerLevel#explode`.
- `Minecraft#shouldEntityAppearGlowing` gives an entity an outline, and `getTeamColor` in `EntityRenderer#extractRenderState` is its colour.
- `Gizmos` made in `END_CLIENT_TICK` are drawn until the next tick, and `setAlwaysOnTop` shows them through walls. Can be used for arena outlines (EVT-02).
- `ServerLevel#sendParticles(player, ...)` with `true` as the first flag reaches further than 32 blocks.
- `ServerPlayer` cannot be hurt until its game has loaded. `connection.handleAcceptPlayerLoad` skips that.

## Omen framework, for later phases

- A new feature extends `Ability`, `Trait` or `Tool`, takes a `FeatureInfo`, and is registered with `FeatureRegistry.register` from `Omen#onInitialize`. Commands, permission, settings page, limits and debuffs follow by themselves.
- Own settings: `this.setting(Setting.of(key, type, default).name(...).describe(...))` in the constructor. Read them with `activation.setting(...)` or `omen.settings.get(setting, uuid)`.
- Refuse in `canActivate` by throwing `RefusedException`. After that the cost is taken.
- An ability must undo everything in `stop`, for every `StopReason`. Rules of the feature itself end it with `omen.features.stop(activation, StopReason.BROKEN)`.
- `Trait#apply` can be called again at any time, so replace what was there. One use of a trait, such as a jump, goes through `omen.features.trigger(player, trait)`.
- New admin tools go in `AdminTool`. New server settings pages are registered in `core/ServerSettings`.
- Steps that phases 12 and 14 add to the activation path go in `FeatureService#requireNotStopped` (freeze) and `requireReady` (arena rules).
- Messages use `Text.tr(key, fallback, args)`, and the same text goes in `en_us.json`.
- Raise `Handshake.PROTOCOL` whenever a payload changes.
- On the client, `ClientState` has what the server sent. `UsePayload` asks the server to use a feature.

- `Choice` texts are translated with `choice.<class>.<id>`, all in lower case. An enum inside another class is `choice.debuff.type.hunger`.
- `omen.settings.canSee` and `canEdit` tell what someone may do with a settings page. `SettingLayer` with `snapshot`, `differences` and `load` is how presets work.
- `Names.check` and `Names.id` are for names that people make up, such as roles, presets, loadouts and teams.
- Max hearts: `MaxHearts.limit()` gives the most health in half hearts. Nothing else is needed, because `setHealth`, absorption and the max health attribute are limited already. Phase 6 can add hearts with normal attribute modifiers, and phase 9 can put more settings on `ServerSettings.LIVES_PAGE`.
- In commands, `CommandTools.whenRead` goes on after something was read on the IO thread, and answers in the right place.

- Features are registered in `features/Features`, and rules that need events in `registerRules` of the feature.
- `Setting.Builder#forAdmins(value)` gives admins another default. `omen.permissions.isAdmin(id)` tells who that is.
- `Ability#joining` comes before anyone is told that a player joins, for abilities that are on again at login.
- `OnlineNames.get()` gives names for suggestions, on the server and in the UI.

- A trait that does something only when the player uses it is made with `super(info, true)`. A use starts with `trigger` and ends with `omen.features.finish(player, trait)`. `isInUse` tells if one goes on, `busy` when its time counts, and `interrupted` is for the panic button. Debuffs then follow the use. Traits that are always on, such as Health, keep `super(info)`.
- `omen.features.isStillAllowed(activation)` is for abilities that wait before they do something.
- `LimitService.checkCost` also works on the player's own game.
- `Trait#tick` runs every tick for everyone who has the trait. `omen.features.tryOnce(player, trait)` is for uses that are over right away and that nobody asked for, and `tryTrigger` is the same for uses that go on. Both give false instead of a refusal.
- `FeatureInfo.neverUsed()` leaves out the cooldown, charges, cost and debuffs. `cooldowns(...)` gives every level a cooldown setting of its own.
- Traits can have options too. Using one with an option, such as `/element fire`, does not switch it off but goes through `canActivate` and `triggered`. `omen.settings.choose(player, setting, value)` keeps what a player picked as their own value of a setting.
- `StopReason.USED_UP` is for abilities that wait for one moment, such as the next hit.
- `combat/Combat` has the fixed order of everything that changes a hit. More of it, such as a grace period, friendly fire or arena rules, should go through there or refuse it in `ALLOW_DAMAGE`, which comes before.
- `PlacedOres` knows which ores are not from the world itself.
- The access page of a player opens the settings of a feature for that player. `SettingsPage.ofPlayer` takes a name or UUID.

- `Tool#use` can refuse with a `RefusedException`. Tools have no cost, so nothing is lost.
- A feature with one level and options takes no level, see `Feature#takesLevel`. So `/voidchest 3` and `/omen use void_chest 3` give 3 to the option. Options with several words, such as `rename 3 Ores`, are one option with its own `SettingType`.
- Override `Feature#suggest` for suggestions that depend on the player.
- A tool with a page of its own in the UI goes in `ui/page/FeaturePages`. Its row then gets an Open button.

## Storage, for later phases

- Every container screen of Omen implements `OmenMenu`, so that it is closed before the player dies and before the server stops. When its items are not saved with the player, it implements `StorageMenu`. Then `omen.storage` saves both together. In `removed`, call `omen.storage.saveNow(player)` after `super.removed` when something changed.
- The shared team chest (EVT-01) can work like `VoidChestMenu`: one container object for everyone who has it open, returned by `storage()`. `VoidChests` shows how to load, share, save and let go of pages.
- `NbtFile` reads and writes compressed files with a version, and `ItemSlots` turns containers into NBT and back without losing items that cannot be read. Snapshots (EVT-07) and arenas (EVT-03) can use both. Copy what was encoded before giving it to another thread, because it can share parts with the real items.
- The mace tracker (RUL-05) and item limits (RUL-06) can read all pages of someone with `VoidChests#takeAll`, which is only for its own package now. Pages have to be given back. Offline inventories are in `OfflineInventories`. The Ender Chest container always has 54 slots, also when fewer rows are shown.
- `omen.movement.teleport(player, level, place, yaw, pitch)` works between worlds.
- `omen.homes` knows who fought another player. Freeze and arenas can use `omen.features.isStillAllowed`, which already stops trips home and closes screens.
- `ServerSettings` has the page Storage.

## Movement, for later phases

- `omen.movement.cause(player)` tells what Omen did that explains how a player moves right now, or null. The cheat flags of phase 12 have to ask this first, for speed and flying. It counts a moment longer than the movement itself.
- `omen.movement.teleport(player, place, keepSpeed)` is for every teleport within a world, such as homes. It handles vehicles, beds and falling, and counts as a cause. `TeleportEffects.show` has the sound and particles.
- `MovementService` is the server's side, `ClientMovement` the player's side, and `MovePhysics` and `FluidSurface` are shared.
- Freeze (phase 12) can go in `MovePhysics.isOnFoot` on the server, next to `FeatureService#requireNotStopped`, which already refuses new uses.
- A new kind of movement gets a `MovePayload.Kind` and an `OwnTrait` in `ClientMovement`. The server answers through `ActivityPayload.lastMove`, so that cooldowns and charges are right with a high ping.

## Identity, for later phases

- `omen.identity` is the only place that decides how players look. Set something with `setCloak`, `setDisguise` or `setSilentStep`, and call `omen.identity.changed()` when anything else that matters changed. Everyone's game follows at the end of the tick.
- `mayKnow(viewer, target)` tells if someone may know that a player is here. Use it for everything that finds or reveals players, such as X-Sense, Tracker, Footprints and Spectate. `known(actor)` gives the list, and `seesThrough(viewer)` is for admins who see everything.
- `IdentityService.isHidden(entity)`, `cloak(entity)` and `disguise(entity)` are quick and safe to call from mixins.
- Messages made with `getDisplayName()` get the right name for every reader by themselves. A plain text with a name in it does not, so never put a player's name in a message as text when others read it.
- `PacketFilter` changes what Minecraft sends. A new packet that can give someone away gets a line there.
- Life colours (phase 9) go in `NameTeams.look`, as another colour for the made up team. That covers the name tag and the tab list. Chat names are in `SpokenNames`.
- Phase 9 can hide or change death and join messages in `SpokenNames.givesAway`, or before they are sent.
- `Quiet.enter(player)` and `Quiet.leave(before)` mark whose actions run now. Sounds, particles and vibrations inside are kept from everyone who may not know about that player. It is already around everything a player's game sends, payloads too, around the ticks of players and their projectiles, and around `start`, `tick`, `triggered` and `use` of features. Commands are left out, so `/playsound` works for everyone. Anything a feature does at another moment, such as from the scheduler, needs it by hand.
- LIF-05 can use `omen.identity.describe(player)` for how someone looked when they killed someone.

## Omen interface, for later phases

- Colours only come from `ui/Theme`. Shared drawing is in `ui/Draw`.
- `UiScreen` holds layers. `UiScreen.show(layer)` opens a `Popup`, `ConfirmPopup` or `Menu` on top, and Escape closes the top one.
- Widgets are in `ui/widget`: `UiButton`, `Toggle`, `Slider`, `TextField` (with `suggest` for autocomplete), `Dropdown`, `TickBox`, `ListView`, `Label`, and the containers `Group`, `ScrollPanel`, `Form` and `RowList`. Place them with `Group.put`, which also arranges what is inside. `Form` makes rows with a label, for popups.
- A new tab extends `Tab` and goes in the list in `OmenScreen`. Tabs that are lists of things extend `ListTab`.
- Everything the UI does goes through `ui/Actions`. `Actions.open(page)` opens a page on top of the tab, with a back button. Escape goes back. Admin tools open their page in `Actions.openTool`.
- A page that shows something from the server extends `ui/page/ViewPage`. Add a kind to `WatchPayload.Kind`, a record to `View` with its number and codec, and build it in `ViewService`, with an access check in `requireAccess`. The page gets it again after every change.
- `ViewService` looks for changes when something goes in the audit log and when players join or leave. Anything else that changes a view has to call `omen.views.changed()`.
- `ViewService` shows hidden players as offline to admins who cannot see them. A new view that lists players has to use `omen.identity.known(actor)`.
- `SettingsPage.ofPlayer(page, id, name)` opens a settings page for one player. Phase 13 can use it for every page, and add roles the same way with a new `Kind` in `ViewService`. `/omen reset` knows the server, `me` and `player`, and not roles yet.
- Settings pages make their widgets in `ui/setting/SettingEditors`. A new `SettingType` without its own widget gets a text field with suggestions. The debuff editor is `DebuffEditor`, and it comes with every feature that has debuffs.
- `RowList` has rows of different heights: `EntryRow`, `FieldRow`, `Heading`, `Label` and everything else that is a `Row`. `ValueField` and `NumberField` are for values that are kept on the server. They send on Enter and when the player goes on to something else.
- Pickers are in `ui/pick`: `PickPopup` for any list with a search field, `ItemPopup`, `PlayerPopup`, `ColourPopup` and `TextPopup`. `Entries.pick` opens the right one for a type.
- A tab with a command line overrides `showsConsole`, `fill` and `consoleFocus`.
- `Console.run(command)` runs a command and shows the answer in the console. Commands that answer later, such as after reading a file, wrap the answer in `omen.console.later(...)`.
- Console commands arrive as `RunPayload` and not as a chat packet. Anything that blocks commands, such as freeze (phase 12) or switching commands off (phase 11), must hook `Commands#performCommand` and not the chat packet.
- `UsePayload` is what keys (UI-09) use, because its answers go to chat and the action bar.
- `ClientState.status(feature)` has what is on, the time left, the cooldown and the charges. `ClientState.access(id)` and `has(node)` tell what the player may do.
- `FeatureOption` types are asked for suggestions on the client in the UI, and on the server in commands.
- `ClientData` is `client.json`. Call `ClientData.changed()` after changing it.
- New UI text needs its key in `en_us.json` too.

## Lives and messages (phase 9)

- `omen.lives` decides lives, out of lives rules and colours. `apply(player)` can be called any time. `omen.lives.isOut(id)` and `LivesService.isGhost(entity)` are for restrictions, such as SPC-03 in phase 10. `omen.lives.log` is the life and health log.
- `omen.identity.person(player)` is how someone looks right now, for logs that may later need the real name.
- Death messages are sent in `ServerPlayer#die`, by `broadcastSystemMessage`, `broadcastSystemToTeam` or `broadcastSystemToAllExceptTeam`. Join is in `PlayerList#placeNewPlayer`, leave in `ServerGamePacketListenerImpl#removePlayerFromWorld`, advancements in the lambda `method_53637` of `PlayerAdvancements`. All chat to everyone ends in the private `PlayerList#broadcastChatMessage`.
- A player who does not get a signed chat message at all is fine, as long as `sendPlayerChatMessage` is not called for them.
- `UserBanList` entries have a source and end date, and Minecraft lifts expired ones itself.
- A player's name colour in name tags and the list comes from the team, so only `ChatFormatting` colours work. `NameTeams` now also makes a team for players themselves.
- `cdn.modrinth.com` can be blocked in the cloud, so Carpet cannot be downloaded. For a local compile check, copy the project elsewhere, drop the Carpet lines from `build.gradle` and replace `bot/CarpetBots.java` with an empty `BotMaker`.

## Spectating and replay (phase 10)

- `omen.spectate.start(activation, scene)` shows a player anything through a camera and puts them back after it. A `Scene` is a player or a replay. The watch party can be another one. `SpectateService.isWatching(entity)` is quick and safe for mixins.
- While someone watches, their game mode is spectator. Use `omen.spectate.modeOf(player)` for the real one, and `omen.spectate.stop(player, null)` before changing something about them that has to stay, such as a game mode or place.
- `omen.dead` (`DeadRules`) has what players without lives may not do. Teammates only (EVT-01) is an entry in `WatchRule` and a line in `DeadRules#allows`. A new kind of chat, such as team chat, has to ask `omen.dead.mayRead(reader, writer)`.
- `FeatureInfo.forEveryone()` is for features that everyone has unless denied, and `withoutLives()` for what players without lives can use too. Everything else is off for them.
- `PlayerData.away` is how someone was before watching. `Away.of` and `restore` could be useful for snapshots (EVT-07), but have no items, health or effects.
- `ServerPlayer#setCamera` also teleports, into other dimensions too, and `ServerPlayer#tick` moves the viewer along. When the camera's entity goes to another dimension, Minecraft takes viewers there and resets their camera.
- A game ignores `ClientboundSetCameraPacket` for an entity that it does not have yet, and keeps looking through the old body when an entity is sent again. `Scene#appeared` tells when an entity was sent.
- Short commands are skipped when the name is taken, also by Minecraft itself. `SpectateCommandMixin` renames Minecraft's command to make room. Look in `Commands` first when a new one gets a name.
- `setGameMode(SPECTATOR)` drops the parrots from the shoulders. A spectator who dies keeps their items, and the void hurts them.
- Entities that are never added to the world can be shown to one player with packets by hand: `ClientboundAddEntityPacket`, the entity data from `getNonDefaultValues`, `ClientboundEntityPositionSyncPacket`, and `ClientboundRemoveEntitiesPacket`. An empty `Display.ItemDisplay` with `setPosRotInterpolationDuration` is a smooth camera.
- Invisible entities are see-through figures for spectators.
- `updateAwaitingTeleport` in `handleMovePlayer` is the place to ignore where a player's game says it is, such as for freeze (MOD-01). A flying speed of 0 in `ClientboundPlayerAbilitiesPacket` stops a flying player in their own game.
- Private messages do not go through `PlayerList`, but call `ServerPlayer#sendChatMessage` in `MsgCommand` and `TeamMsgCommand`.

## World rules (phase 11)

- All container clicks go through `AbstractContainerMenu#clicked`. Shift clicks end in `moveItemStackTo`, and everything that goes onto the cursor or into a bundle in `Slot#tryRemove`. Swapping with a number key, and swapping the cursor with a slot, ask neither.
- `Inventory#add(ItemStack)` is for things that are picked up or given. It gives true when only a part fitted, and the rest stays in the stack. `placeItemBackInInventory` is for what a screen gives back.
- Only `ResultContainer`, `MerchantResultSlot` and the last slot of the loom hold results. `Slot#allowModification` is false for them and for furnace results.
- Every recipe is found by `RecipeManager#getRecipeFor`. Crafters remember recipes in the static `RecipeCache` of `CrafterBlock`. `ResultSlot#getRemainingItems` looks for the recipe a second time, and gives all ingredients back when there is none.
- Players only know recipes through their recipe book and the stonecutter list in `ClientboundUpdateRecipesPacket`. What is picked in a stonecutter is only a number, so both sides need the same list.
- `RecipeDisplay#result` with `SlotDisplayContext.fromLevel` tells what a recipe makes. Special recipes such as dyeing have no display.
- `EnchantmentHelper#updateEnchantments` and `setEnchantments` are where all enchantments are put on items. The enchantment registry belongs to the world, so a setting can only check names on the server thread (`OmenServer.ifOnThread()`).
- What is inside of shulker boxes and bundles cannot be changed in place. `ItemTree` in `storage` reads, counts and changes it.
- `Level#blockEntityChanged` hears of every change in a container block, also from hoppers. `getItem` on a container with a loot table fills it, so check `getLootTable()` first.
- An entity that is removed has a `getRemovalReason()` in `ENTITY_UNLOAD`. Null means that it only went out of sight. `isPositionEntityTicking` with `areEntitiesLoaded` tells that everything at a place is there.
- The world border is saved per dimension now, and `lerpSizeBetween` counts in ticks. `PlayerList` sends its changes to players.
- `GameRules#get` can be answered differently without changing the rule, see `WorldClock.rule`. The time packet has to follow, with `forceTimeSynchronization`.
- `PortalProcessor#getPortalDestination` is the place to stop a portal before it makes one on the other side. `findRespawnPositionAndUseSpawnBlock` decides where dying leads.
- `MinecraftServer#getProfilePermissions` decides the operator level of everyone in the game, and `sendPlayerPermissionLevel` tells them.
- `Commands#performCommand` is where all commands of players end. `ParseResults#getContext` and `getChild` have the parts of `/execute ... run`. A new part starts at the root of the dispatcher.

For later phases:

- Items that are given to a player from code go through `ItemLimits` only with `Inventory#add`. Snapshots (EVT-07) should set the slots, so that nobody loses anything.
- Every new storage of its own, such as the team chest (EVT-01), has to call `Maces.containerChanged(container, place)` when it is loaded and when it changes. A new kind of place is one more `MacePlace.Kind`.
- Rollback (MOD-03) and arena reset (EVT-03) can bring back a mace that exists somewhere else. The tracker gives the second one a new ID by itself.
- `Actor.OMEN` is for what Omen changes by itself, such as when a date comes.
- `Announcements` in `rules` has titles and sounds for everyone, and can be the start of EVT-04.
- `omen.grace` blocks damage in `ALLOW_DAMAGE` and bad effects in `addEffect`. Friendly fire (EVT-01) needs the same two places.
- Lists with a number for each entry implement `Counted`. `MomentType` is a date and time, `CommandNameType` a command, and `RegistryType.POTION` a potion.

## Moderation (phase 12)

- Everything that a player's game sends on the server thread goes through `PacketProcessor$ListenerAndPacket#handle`. That is the place to ignore packets, see `FreezeService.refuses`. Chat, chat commands and sign texts come in on the network thread and do not go through it.
- Transient attribute modifiers for movement speed, jump strength, gravity and both interaction ranges stop a player in their own game without any fighting back. A walking speed of 0 in `ClientboundPlayerAbilitiesPacket` keeps the view from zooming, because it is only used for that.
- `LevelChunk#setBlockState` is where every change of a block ends. The block entity is still there with everything in it before it runs, and drops its items inside of it.
- `Block.UPDATE_SKIP_ALL_SIDEEFFECTS` with `UPDATE_CLIENTS` puts a block somewhere without drops, neighbours and `onPlace`. After many of those, `Block.updateFromNeighbourShapes` makes fences and double chests fit again.
- `BlockEntity#saveWithoutMetadata` and `loadWithComponents` with `TagValueInput` copy everything that is stored in a block.
- `getChunkNow` with `addTicketWithRadius(TicketType.PLAYER_SPAWN, chunk, 0)` loads a chunk without holding up the server. `getChunkFuture` waits when it is called on the server thread.
- `BlockStateParser.serialize` and `parseForBlock`, `CompoundTag#toString` and `TagParser.parseCompoundFully`, and `ItemStack.CODEC` with registry ops all work on other threads, as long as nobody else changes the object.
- The game of every player sends `ServerboundClientTickEndPacket` once per tick. When it stops, the connection stands still.
- `ServerMessageEvents.ALLOW_CHAT_MESSAGE` with false drops a chat message for everyone. The first listener that says no is the last one that runs.
- `Player#entityAttackRange` is different for spears, and has a shortest distance too. `distanceToSqr` of the bounding box is what to compare with.

For later phases:

- `Quiet.current()` tells which player is behind what happens right now, also for their projectiles.
- `omen.blockLog.add` logs something. An arena reset (EVT-03) should not go in there, and does not as long as it runs from a tick and not while a player does something. `RollbackJob` shows how to change many blocks in small batches and how to undo it, which arena reset can use the same way.
- `BlockLog#read` gives all entries of an area, newest first, on its own thread.
- `FreezeService.isFrozen(entity)` is quick and safe for mixins. `requireNotStopped` in `FeatureService` refuses all features for frozen players already.
- Team chat (EVT-01) should check `omen.punishments.isMuted` and `omen.dead.mayRead`. `AdminChat` shows how to take over the normal chat of a player.
- `omen.flags` ignores everything for which `omen.movement.cause` gives a reason, and everyone who was teleported or pushed. New movement of Omen only has to set a cause.
- `ViewService#sendLater` sends a page of something that has to be read first. `LogPage` and `LogList` show it in the UI.
- An `IoThread` has a name now. Use a new one for work that can take long, so that saving does not wait for it.

## Role extras (phase 13)

- `omen.roles.of(player)` includes temporary roles, `permanentOf` does not. `omen.temporary` has what is given for a time, changes go through `omen.access`.
- `PermissionService.holds` leaves temporary access out, so it cannot be passed on. Use it for giving anything.
- `ClientState.access`, `has`, `status` and `activity` are what the interface shows, which is someone else's during a preview. What the player's own game does must use `ownAccess`, `ownStatus` and `ownActivity`.
- `ViewPage#previewView` is what a page shows in a preview, or null for a placeholder. `Console.run` and `Watching.watch` do nothing in a preview. A new client payload that changes something has to check `ClientState.previewing()`.
- A loadout is a map of feature ID to `Grant`. Phase 14 role draw can hand one out with `omen.loadouts.applyToPlayer`.
- `SettingsPage.ofRole` and `ofPlayer` open a page for one role or player.

## Event tools (phase 14)

- `BlockItem#place` calls `placeBlock`, which beds and doors override. Stop placing at that call and not in the method. `ItemStack#useOn` comes after the block had its turn, so chests still open. `Player#mayUseItemAt` is asked for buckets, spawn eggs on water, item frames and paintings.
- `ServerExplosion#calculateExplodedPositions` gives the blocks that an explosion breaks.
- `BlockAttachedEntity`, `ItemFrame` and `ArmorStand` each have their own `hurtServer`.
- `TeleportCommand#performTeleport` is where `/tp` ends for every entity.
- `areEntitiesLoaded` can still be false when `getChunkNow` gives a chunk. Entities are read later.
- An `Objective` with a scoreboard of its own, `ClientboundSetScorePacket` with a display text and a `FixedFormat`, makes a sidebar that is only in the game of one player. The number of the score only decides the order.
- While mods load, `Holder#value()` fails for vanilla sounds and everything else in a registry, because Fabric freezes the registries later. So no `SoundEvents.X.value()` in a static field or enum that settings use.
- `ClickEvent.RunCommand` runs without a question when no part of the command has a requirement, such as `/omen vote`.
- `AttachmentRegistry` works for players too. With `copyOnDeath` it stays after a respawn. It is in the same file as the inventory, so both are always written together.
- The game of a player only hears about new experience when `setExperienceLevels` changes the level.
- `FoodData#addAdditionalSaveData` and `readAdditionalSaveData` with `TagValueOutput` and `TagValueInput` copy everything about hunger.

For later phases:

- `combat/Attacks` is the one place that decides if a player may hurt another one, also for potions. Grace period, arenas and friendly fire are asked there.
- `omen.arenas.blocks(player, feature)` tells if something does not work where they are. `requireMove` refuses a teleport over the edge of an arena, and `Arenas.letPass(player)` allows the next one.
- `Audience` is who something is for. `Audience.groups` has all that can be picked, and `EventFields.Who` is the field for it in the UI.
- `FormPopup` asks for several things at once.
- `messages/Announcements` has titles and sounds, for everyone or for some players.
- `storage/BlockData` copies what is stored in a block.
- `omen.teams.areTogether(one, two)` tells if two players are in the same team.
- `IdentityService#colour` and `teamTag` have the colour and team of a name. Every message gets them in `SpokenNames`, once.

## Interface extras (phase 15)

- `KeyMapping#click(Key)` is called for every key and mouse button that is pressed during the game, again and again while a key is held, and right after `KeyMapping#set(key, true)`. A screen that is opened from there gets the same key typed in its text field, so wait for the next tick.
- `InputConstants.getKey(name)` and `Key#getName` save and read a key. `KeyBindingHelper.getBoundKeyOf(mapping)` gives the key of a mapping.
- `Minecraft#setScreen` calls `removed()` of the old screen, then `added()` of the new one, and only then `init` with the size of the window. So the GUI scale can be changed in those two with `Window#setGuiScale`. `Minecraft#resizeDisplay` sets it again when the window changes. `Window#calculateScale` never lets a screen get smaller than 320 by 240.
- `GuiGraphics#pose()` is a `Matrix3x2fStack` with `pushMatrix`, `translate(x, y)` and `scale(factor)`. Items and text follow it.
- `ClientSendMessageEvents.COMMAND` hears of commands from chat, and also of those that go through `connection.sendCommand`.
- A record component cannot be called `wait`, `notify`, `hashCode` or anything else that `Object` has without arguments.
- To compile locally without Carpet: a copy of the project without the two Carpet lines in `build.gradle` and with an empty `CarpetBots`.

For later phases:

- `ClientData` has layouts, macros, keys, stars, theme and HUD places. When `client.json` changes, add a step to its list of upgrades. `PinTarget` is what pins, keys and stars do, and a new kind needs a line in `Actions.run`, `KeyBinds.run`, `PinBoard.runLabel` and `PinTarget.read`.
- `Actions.run(target)` does what a pin does. `Quick.used(target)` puts something in the strip on Home. `Console.run` finds out by itself when a command uses a feature.
- A new part of the game screen is a `HudPart` with its first place and a `HudPanel` that draws from 0, 0. `HudParts` puts both together, and the HUD editor has it by itself.
- Colours that should follow the transparency go through `Theme.glass`.
- A new page that belongs in the search bar goes in `SearchPopup`. Features, admin tools and settings are found by themselves.
- `SettingsPage.reveal(setting)` scrolls to a setting. `Actions.openSetting` opens the page with it.
- `Layer#takesAllKeys` keeps keys such as `Ctrl + F` from doing anything while a popup waits for a key.
- `Form.empty`, `ScrollPanel.reveal`, `Slider.follow` and `Dropdown.follow` are for popups that change while they are open.

## Final pass (phase 16)

- `ServerLevel#explode` makes a `ClientboundExplodePacket` for every player within 64 blocks and sends it to each connection directly. `playerKnockback` is empty when it does not push them. `PacketFilter` hides it.
- Loom writes the mixin targets into the jar with their real names, so there is no refmap. To check them all without the game, read the annotations in the finished jar with ASM and look for the methods in `minecraft-common-intermediary` and `minecraft-clientonly-intermediary`, in `~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/`. A mixin with two target classes can list a method that only one of them has.
- `api.modrinth.com` could be reached from the cloud this time, so a complete local build with Carpet works.

For later work:

- Every answer to an admin that depends on someone being online has to ask `IdentityService#mayKnow`, also when it is only a number. In commands, use `CommandTools.isOnline` and `CommandTools.online`.
- A new part that does something every tick goes in `OmenServer#tick` with `guard`, so that a mistake in it does not stop the server.
- Anything that an admin does as another player has to call `PermissionService#requireNotOwner`.

# Update 1.1.0

New notes go here, with a heading for each phase.

## Found while planning

These names were looked up in Mojang's mapping file for 1.21.11, so they exist. How they behave still has to be checked in the code.

- The mapping file is a quick way to find a name without a build: `https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`, then the entry for 1.21.11, then `downloads.client_mappings`.
- `FishingRodItem#use` and `InstrumentItem#use` are where a rod and a goat horn start.
- `PrimedTnt` is in `world.entity.item` and has a private `explosionPower`, next to `setFuse`. `WitherSkull` is in `world.entity.projectile.hurtingprojectile`, and `setDangerous(true)` makes it blue. `ThrownEnderpearl` is in `world.entity.projectile.throwableitemprojectile`.
- `Attributes` has `SCALE`, `LUCK`, `BLOCK_INTERACTION_RANGE` and `ENTITY_INTERACTION_RANGE`.
- `TrimPatterns.FLOW`, `TrimMaterials.NETHERITE` and `TrimMaterials.QUARTZ` are resource keys.
- `PathNavigation` and `PathFinder#findPath` both want a `Mob`, and a bot is a `ServerPlayer`.
- `SkinManager#createLookup(profile, requireSecure)` in the client: other players need a skin that is signed by Mojang. `ResolvableProfile` also has a `PlayerSkin.Patch`, which gives mannequins a texture from a resource pack, but not players.
- `Input` has forward, backward, left, right, jump, shift and sprint, and `ServerboundPlayerInputPacket` sends it. `LocalPlayer#sendPosition` and `isControlledCamera` are the places to look at for Possess.
- `RecipeManager` keeps a `RecipeMap`, `allDisplays` and `recipeToDisplay`, and fills the last two in `finalizeRecipeLoading`.
- `NaturalSpawner#isValidSpawnPostitionForType` and `spawnCategoryForPosition` are candidates for how often a mob spawns. The spelling mistake is Minecraft's.
- `PlayerList#canPlayerLogin(address, nameAndId)` gives a message when someone may not join. Candidate for maintenance mode.
- `Display.TextDisplay` and `Interaction` exist, for floating leaderboards and NPCs.

## Phase 1: Items, ability items and recipes

Minecraft:

- `CustomData` only gives copies of its tag. `CustomDataAccessor` reads it without copying, for places that are asked very often.
- `ServerPlayerGameMode#useItemOn` first asks the block with the item, then the block without it when the answer is `TRY_WITH_EMPTY_HAND`, and then `ItemStack#useOn`. After a use on a block that did something on the player's own game, no `UseItem` packet comes, so both have to be handled.
- A left click in the air is only a `ServerboundSwingPacket`. The same packet comes for hits, mining, dropping and most right clicks, right after the packet for those.
- A button that is held down clicks every 4 ticks.
- On the player's own game, `UseItemCallback` only tells the server when it gives exactly `InteractionResult.SUCCESS`. `UseBlockCallback` does for everything that consumes the action.
- `stack.remove(type)` also takes off what a vanilla item has by default, such as `CONSUMABLE` or `DEATH_PROTECTION`. Then the game of a player without Omen does not try to use it either.
- `UseCooldown` with a group shows a cooldown on all items of that group. `ItemCooldowns#addCooldown(group, ticks)` starts it.
- `AbstractContainerMenu#doClick` asks `Slot#mayPlace` nearly everywhere, but for an empty slot it calls `safeInsert` right away.
- `RecipeManager#finalizeRecipeLoading` is called for every new manager and can be called again. Own recipes are put in at its start. After that send `ClientboundUpdateRecipesPacket` and `sendInitialRecipeBook`, because the recipe book tells recipes apart by their place in the list.
- `SERVER_STARTING` comes before a dedicated server has a player list.
- `ServerPlayer#triggerRecipeCrafted` comes once for everything taken out of a crafting table or stonecutter, also in a shift click. For furnaces it comes when the result is taken, and `setRecipeUsed` when something is done.
- Furnaces always add one item to a result that is there already, whatever the recipe makes. `AbstractFurnaceBlockEntityMixin` changes that.
- `RecipeInput` has `getItem` and `size` for every kind of recipe.
- `cdn.modrinth.com` was blocked again, so the local build was without Carpet.

For later phases:

- **A new kind of Omen item** extends `ItemKind` and is registered in `ItemKinds`. It says which entries there are and what `use` does. Uses, cooldown, look, keeping up with changes, and everything the item must not be used for come by themselves. `keeps()` keeps parts of the vanilla item, such as `DEATH_PROTECTION` for the Totem of Null or `INSTRUMENT` for a goat horn. Items that are not saved by an admin, such as task books, only need an `ItemEntry` with a key.
- **Kinds that admins make, such as super weapons,** extend `SavedKind`. The settings are defined on its `page`, like those of a feature. `new ItemStore(omen, "weapons.json", tool)` is a whole file with create, copy, rename, change and delete, and `ItemCommands.common` makes the commands for it. `ItemPage` builds itself from the settings, but it and `ItemsPage` only ask for `items.json` now.
- `use` gives `USED`, `STARTED` for something that the same item can end, or `FREE`. Throw a `RefusedException` and nothing is taken. For `STARTED`, `isWaiting` in `OmenItems` has to know when it is over, and `ended` breaks what has no uses left.
- `omen.items.give`, `create`, `hand` and `entries()` are for shops, rewards and loot. `hand` puts any stack in an inventory or at the feet. `require("weapon.nuke")` finds an entry for commands, and `ItemEntry#key` is what to save, not the ID.
- `ItemRules.isOmenItem` is quick. Everything that takes items from players, such as tasks and trades, should ask it.
- Entries of all kinds can be the result and an ingredient of custom recipes without doing anything for it. Call `omen.ownRecipes.itemsChanged()` when entries outside of an `ItemStore` change.
- `FeatureService#useItem` with an `ItemPass` uses an ability without the permission. `requireNotStopped` is public now, and silence (ABL-16) belongs in there. It covers all Omen items.
- `SettingPage.saved` is for values that belong to one saved thing. `SettingLayer#read` can get its settings from there, and `SettingRow` shows one.
- `AdminTool` needs a `Section`, and the order in the enum is the order in the tab.
- `SettingService#change` is for tools that change a setting with a permission of their own.
- `LinesType` is text with several lines, `EnchantmentLevelType.LIST` enchantments on an item, and `ListPopup` can be used outside of settings.

## Phase 2: Super weapons

Minecraft:

- `Level#getBlockState` and `clip` on the server load missing chunks and wait for them. `getChunkSource().getChunkNow` does not, on both sides. `BlockGetter.traverseBlocks` walks along a line block by block.
- `TicketType.ENDER_PEARL` loads and ticks chunks, ends by itself after 40 ticks and is never saved. With `addTicketWithRadius`, a radius of 2 makes only the middle chunk tick entities, and every one more adds a ring. `isPositionEntityTicking` tells when it is there.
- An entity with `shouldBeSaved()` false is not removed when its chunk unloads. It stays there without ticking, so something else has to remove it.
- The game of a player removes TNT by itself when the fuse that it was told is over. Every change of the fuse is sent, so do not count it down on the server.
- `accelerationPower` of skulls and fireballs is only sent together with a changed speed, and with `needsSync`. A blue wither skull keeps 0.73 of its speed in each tick.
- `ServerExplosion` only has `explode` in public. `ServerExplosionInvoker` has the single steps, already without blocks that an arena protects.
- `Block.UPDATE_KNOWN_SHAPE` without `UPDATE_NEIGHBORS` changes a block without telling the ones next to it. `UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS` keeps what is in a chest from dropping.
- Normal TNT only breaks one block deep into stone.
- `cdn.modrinth.com` was blocked again.

For later phases:

- **A new super weapon** extends `WeaponKind`: its own settings go on `this.what` in the constructor, `size` says how large the area is, and `load` gives a `Salvo`. Register it in `ItemKinds`, add the ready made ones to `Arsenal`, and add its texts to `en_us.json`. Aiming, warning, circle, limits, rules, log, UI, commands and ceasefire come by themselves. `Arsenal` also adds new ones to worlds that have weapons already.
- A weapon that is not aimed by looking, such as the Null horn, overrides `WeaponKind#aim`. The circle in the UI still shows where the player looks, see `Sights`.
- A `Salvo` makes as much as `strike.hasRoom()` allows in each tick and hands it to `strike.add(entity, life)`. The entity has to implement `Explosive` and give false in `shouldBeSaved`. `strike.isReady(x, z)` tells if a place ticks, and `strike.above(x, z, height)` where something has to start, also in caves.
- Every explosion goes through `Strike#explode`. Ask `strike.mayExplode()` first, and try again in the next tick when it gives false.
- Bubbles (ABL-15) belong in `Strike#mayHurt` for players and mobs, and in `Weapons#mayChange` for blocks.
- `omen.weapons.stopAll()` stops everything, and `stop(uuid)` what one player fired.
- `Attacks.allows(attacker, victim)` asks the rules without telling anyone. `BlockWatcher.explodeFor(person, action)` logs blocks for someone who can be offline.
- `SavedKind#matters` hides settings on the page that do nothing with the values of now. `ItemShelf` in the UI is one file of saved items.
- `AdminTool#hasPage` is false for a permission without a page.
- A key of a `SettingGroup` is shared by all pages, so two groups with different names need different keys.

## Phase 3: Null members

Minecraft:

- `ChunkMap#skipPlayer` decides if a player keeps the world around them loaded. Bots with `loadsChunks()` false are left out, and need a ticket of their own, see `NullMember#tick`.
- Players always tick, also in a chunk that is not loaded, and then every look at a block loads it and waits.
- Fabric asks `ALLOW_DEATH` before Minecraft looks for a totem. So the totem of a bot goes through `LivingEntityInvoker`.
- With no health left, `tickDeath` removes a body after 20 ticks, also when `die` was never called. That is how null members fall over.
- A hit is critical while falling, not on the ground, and only without sprinting. An attack while sprinting pushes further and ends the sprint. Both need a charge above 0.9.
- Any hit with an axe breaks a shield, whatever the charge. The attributes of an item in the hand count from the next tick on.
- `ServerPlayerGameMode#useItem` asks Fabric's events and all cooldowns, `Player#attack` does not. So call `AttackEntityCallback` before it for a bot.
- `getKnownMovement` is always zero for bots, so what they throw does not get their speed.
- `PathFinder` with a `WalkNodeEvaluator` of our own can find ways that mobs cannot walk, see `PlayerSteps`. There is room for 32 neighbours. Raising `costMalus` of a node stays for the whole search.
- `PathNavigationRegion` never loads chunks. Its first corner has to be the lower one.
- `SkinManager#get(GameProfile)` is where every skin in the game is looked up. Games ignore properties on a profile that they do not know, so those can tell games with Omen something.
- `nameToIdCache().get(name)` asks Mojang for names it does not know. `UserNameCacheAccessor` only looks.
- `ItemStack` has no `equals`. A `View` with stacks in it needs its own, with `ItemStack.listMatches`, or it is sent again all the time.
- Messages to a bot were kept in its connection forever. Nothing is sent to bots anymore.
- `cdn.modrinth.com` was blocked again. A local compile works with a copy of the project without Carpet, see phase 15 above. `genSources` and `compileJava` cannot run in the same call of Gradle.

For later phases:

- **Any bot can get a brain:** `omen.brains.add(bot, cause, skill, tricks)`, then `brain.tick()` in every tick, and `omen.brains.remove(brain)` before it goes. The `Cause` says who leads it, who it fights and who it spares. The brain asks every time. Do not use `bot.walker()` next to it.
- `Skill` only has numbers. Something that only some bots can do is a `Trick`.
- `Senses#isThere` and `mayFight` decide who a bot can know about. Smoke (ABL-14) belongs in the first one, for whoever is inside.
- `NullArmy#leaderIdOf` is the one place for who leads whom. The Totem of Null (NUL-08) and raids (NUL-10) only have to change the answer. Bots go to their new group by themselves.
- `NullArmy#call` makes null members without asking for a permission, for the horn and the rod. `spawn` is the same for admins.
- `NullArmy#attacked(leader, victim)` sets who an army fights. For "whoever attacked their leader" (NUL-05), call it the other way around in `Combat#raise`.
- Orders (NUL-07) fit in `NullMember`, in `leader`, `post`, `enemies` and `spares`. Hold is a `leader` of null, and Formation needs its own places in `Footwork#findSpot`.
- `NullArmy#died` and `gone` are where NUL-09 can bring them back, and `enter` puts one in the world, like after stasis.
- `NullArmy#behind(player)` gives whose team and rules count for a null member.
- `NullLook#profile` makes the black skin for any name, also for the null disguise (NUL-11).
- `Attacks` asks `NullArmy#refusal` first, also for mobs.
- `BotService.life(entity)` tells what kind of bot something is. `isListed` puts a bot in the player list.
- `BrainService.findPlace` finds room for someone near a place.
- `Messages#arrivalOf` and `crowd` are join and leave messages for those who are no players.

## Phase 4: The Null army

Minecraft:

- `checkTotemDeathProtection` only looks at what is in the hands, and uses the totem up with `ItemStack#shrink` in the middle of it. `DeathProtection.TOTEM_OF_UNDYING` makes any item a totem.
- `ServerPlayer#die` at `HEAD` is the last moment at which everything is still in the inventory. `AFTER_DEATH` is too late.
- Curse of Vanishing does nothing with the game rule for keeping the inventory.
- A `ThrownEnderpearl` without an owner teleports nobody. On `onHit`, the game of each player makes the particles itself.
- `SoundEvents.GOAT_HORN_SOUND_VARIANTS` has the 8 horns in order. The range of an instrument is its volume times 16.
- `ClientboundSetScorePacket` and `ClientboundResetScorePacket` have the real name of a player as text. `PacketFilter` changes both.
- `ServerGamePacketListenerImpl#signBook` writes the name of the author into the book for good.
- `ServerPlayer#isShiftKeyDown` is right on the server when a click comes in, also for players without Omen.
- `cdn.modrinth.com` was not tried again. The local compile was without Carpet.

For later phases:

- **A weapon that does not explode** gives `WeaponKind` a `Shared`, which says if it is aimed and if it explodes. The settings that make no sense are then not there. `playUse` is its sound.
- `Salvo#waits` runs during the delay, and `Salvo#ended` always runs once at the end, also after a ceasefire. Clean up there.
- `ItemKind` has more to override now: `takesLeft` knows the player and if the click was in the air, `finish` changes a new item, `isDead` and `deadReason` are for items that lost their power, and `isWaiting` with `waitingReason` for items without uses that stay for a while.
- `ItemTag#made` is when an item was made. Items from before have 0.
- `ItemStore#requireReady` gives a ready made item, and makes it again when it was deleted.
- `omen.army.leaderIdOf(member)` is still the only place for who leads whom. `omen.army.totem.carrier()` is who carries the totem, and can be asked at any time. `shownLeader` is for everything that people read.
- `omen.army.startRaid(actor, goal, plan)` starts a raid, for the event builder (EVT-09). `Plan.normal(omen)` has the settings. `omen.army.raid()` is null when it is over.
- A trade (SOC-04), a shop or anything else with items needs nothing for the totem. It is looked for in the inventories in every tick.
- Null members look at `NullMember#enemies` and `spares`. Smoke and bubbles belong in the brain and in `Attacks`, and not there. For Mob Command (ABL-18), leave out everything where `BotService.isBot` is true.
- `Features.NULL_DISGUISE.isTakenForOne(omen, entity)` tells if null members believe that someone is one of them.
- `Cause#spot` puts a bot on an exact place next to its leader.
- `IdentityService#ownShownName` has nicknames too. `seenName(viewer, entity)` is the name of anyone for one reader, without telling who is behind a mob. `byOwnShownName` finds someone by a nickname, only for people who see through them.
- `omen.players.hasPlayed(name)` knows everyone who was here with Omen. `isKnownName` also has accounts that somebody only looked up.
- A profile page (SOC-01) must not open for a nickname, unless the reader sees through it.

## Phase 5: New abilities and traits

Minecraft:

- `Consumable#onConsume` is where everything that is eaten or drunk goes through. `FoodProperties#onConsume` fills the food, and `ApplyStatusEffectsConsumeEffect` and `SUSPICIOUS_STEW_EFFECTS` give effects with `addEffect`. Cake goes around it, in `CakeBlock#eat`.
- `RandomizableContainer#unpackLootTable` and `ContainerEntity#unpackChestVehicleLootTable` both end in `LootTable#fill`, with `THIS_ENTITY` when a player looks. `LootPool#addRandomItems` adds the bonus rolls of luck with `Mth.floor`.
- `EnchantmentMenu#getEnchantmentList` is asked for what the table shows and again for the click. `Player#onEnchantmentPerformed` comes between that and the new seed.
- `Attributes.SCALE` also changes the hitbox. `LivingEntity#getDimensions(pose)` has the scale in it already.
- A local compile works without `cdn.modrinth.com`: a copy of the project without the Carpet lines in `build.gradle`, and with a `CarpetBots` that implements `BotMaker` and does nothing.

For later phases:

- `omen.features.lend(player, trait, level)` and `endLending` give a trait for a while. `traitLevel` counts it, `ownTraitLevel` does not. The skill tree and secret task rewards (ability or trait for a time) may want this too.
- `omen.lastHits.of(player, within)` is the last player that someone hit, for bounties and the boogeyman. It is filled in `Combat#dealt`.
- `Ability#ownTime` is a time limit that the ability has by itself.
- Silence is asked in `FeatureService#requireNotSilenced`, for abilities only. `omen.features.silenced(player)` turns off abilities and keeps traits.
- `HomeService.requirePlace` has the rules for a teleport to a saved place.
- `omen.lives.expectHearts(player)` keeps a change of max hearts out of the life log, for what goes away by itself.
- Bubble Shield (ABL-15) has to think of `SizeShift`: a player can be much bigger than one block.

## Phase 6: Smoke, shields and traps

Minecraft:

- `Projectile#hitTargetOrDeflectSelf` is where every projectile ends up right before it hits something. It is at the place of the hit already then, and `oldPosition()` is where it was at the start of the tick. `ProjectileDeflection.REVERSE` as the answer stops an arrow with Piercing.
- `ServerExplosion#hurtEntities` asks `ignoreExplosion` of everything first, so that is the place to leave something out of any explosion. `calculateExplodedPositions` has the blocks. Firework rockets do their damage without an explosion.
- `LivingEntity#canAttack(LivingEntity)` is asked by all target goals, by brains (`StartAttacking`, `StopAttackingIfTargetInvalid`) and by `NeutralMob`. Only the Warden has `canTargetEntity` instead, and it needs anger to keep a target.
- Mobs with a brain keep their target in `MemoryModuleType.ATTACK_TARGET`, and `setTarget` alone does nothing for them. Setting and erasing a memory that a mob does not have is safe, but `getMemory` throws.
- `TrackedEntity#updatePlayer` sends or removes a body for one game at once, whatever changed about who may see it.
- The locator bar and shared maps show players too.
- Fog is worked out in `FogRenderer#setupFog`, in a `FogData`. Name tags are drawn through fog.
- `DamageSource#getDirectEntity` is null for lightning. `sourcePositionRaw` has the place for beds and respawn anchors.
- `Event#addPhaseOrdering` puts a listener after all others.
- `cdn.modrinth.com` was blocked again. A local compile works without Carpet, see phase 15 above.

For later phases:

- **A new kind of area** extends `Area`, and `omen.areas.add` puts it in the world. Ask with `Areas.having(Kind.class, level)`, which is null when there is none, and then `at` or `near`. With a time of its own it ends by itself and stays when its owner leaves. With time 0, the ability that made it has to end it. `omen.areas.takeBack` is for `Ability#takeBack`, and `move` for areas that go along with someone.
- `Area#isFriend` counts the team, null members, pets and decoys of the owner. `Area#mayHurt` asks the rules, also while the owner is offline.
- `omen.arenas.requireWorksAt` is for abilities that put something somewhere else.
- **Smoke:** everything new that finds or shows players has to ask `omen.smoke.conceals(viewer, target)`, or `isBetween` when the distance matters. The ping marker (SOC-03) and Possess (ABL-13) need it.
- **Bubbles:** new weapons and hits need nothing when they use `hurtServer` with a source, a `Projectile` or `Strike#explode`. Something else that flies into a bubble belongs in `BubbleRules.isWatched` and `moved`. `Forceful` tells how much something costs a bubble, and `Explosive#caught` that it lies on one.
- **Possess:** `Pack#canJoin` has to leave out a possessed mob, and `Pack.spares` tells if a mob obeys someone.
- `omen.identity.nameTagsChanged()` updates only name tags, and is much cheaper than `changed()`.

## Phase 7: Possess

Minecraft:

- `Entity#isClientAuthoritative` on the server and `isLocalClientAuthoritative` in a game decide who moves an entity. With both true for a mob, that game ignores what the server says about its place, and on the server its AI, gravity and `travel` stand still. That is how horses and boats work too, and nothing of it is saved.
- `LivingEntity#applyInput` is right before jumping and moving. `xxa`, `zza`, `setSpeed` and `setJumping` belong there. An Enderman takes back its jump before that.
- For a mob, `zza` is its speed and not 1. So its real speed goes with the square of `MOVEMENT_SPEED`, and is about 2.2 times that square on the ground. Many mobs have a value that only fits to their AI, such as 0.7 for fish.
- `ServerLevel#tickNonPassenger` is the one place where mobs tick. Everything in `getDeltaMovement` that was not there after it came from outside, such as hits, explosions and other mobs.
- A mob that is moved by a player needs `horizontalCollision` and `onGround` told, because on the server it never bumps into anything.
- The entry in the player list has the game mode, and everyone gets it. The own game of a player finds out from the same entry if they are a spectator.
- Spectators see everything that is invisible, and other spectators.
- `Camera#setup` asks its entity for the view with `getViewYRot` and `getViewXRot` in every frame.
- `Mob#isPersistenceRequired` is only the answer. The value that is saved is read from its field.
- `randomTeleport` works for every living entity, and gives false when there is no room.
- `cdn.modrinth.com` was blocked again. A local compile works without Carpet, see phase 15 above. The build on GitHub has it.

For later phases:

- `omen.possess.conceals(viewer, target)` is for everything new that finds or shows players, next to `omen.smoke.conceals`. The ping marker (SOC-03) and profiles (SOC-01) need it.
- `Attacks.playerBehind(entity)` gives the player inside of a mob too, and for what that mob shot. Bounties and the boogeyman can ask it with `source.getEntity()`. `omen.lastHits` does not know those hits.
- `PossessService.isPossessed(entity)` is quick and safe for mixins. Mob tuning (WLD-02) must not count twice for such a mob: `MobDrive` reads `MOVEMENT_SPEED` for all of them, also for those that fly or swim.
- **A new right click** is a `PowerKind` with a `Power`, and a text in `en_us.json`. `inside.aim` is the place that the player looks at, and `inside.target` who they clicked on. After moving the mob, call `inside.putHere`.
- A `Scene` can do more than showing something now: `isOnlyWatched` false for something that the player controls, `wayBack` for coming out somewhere else, and `over` for what happens after that.
- `Landing.find` looks for a good place for a player on the ground, near something or far below it. `Ground` in `bot.brain` is public for that.
- `omen.arenas.requireMove(player, from, to)` is for something that a player moves and that is not the player.

## Phase 8 part 1: Ammo, limits and storms

Minecraft:

- `AbstractArrow#setOwner` with a player makes the arrow one that can be picked up, so set `pickup` after it. The damage is `baseDamage` times the speed at the hit, rounded up.
- A projectile that goes through a portal is made again from its type, so an own subclass turns into the normal one. `Entity#canUsePortal` stops that. `StrikeSkull` does not have it yet.
- `LightningBolt#tick` cleans copper and powers rods also when it is only visual. The game of a player shows the bolt by itself, so the server can do something else in `tick`. `Entity#thunderHit` has fixed damage and no attacker.
- `AnvilMenu#onTake` damages and removes the anvil at its end. For a normal click its stack is what goes onto the cursor, and for a shift click it is empty.
- `ItemStack#isDamageableItem` needs `MAX_DAMAGE` and `DAMAGE` and no `UNBREAKABLE`. The components `TOOL` and `WEAPON` are what makes an item wear off.
- `cdn.modrinth.com` was blocked again. A local compile without Carpet works, see phase 15 of 1.0.0 above.

For later phases:

- **New weapons:** `new WeaponKind(id, name, breaks, ammo)` is a fishing rod from the sky, and `Shared` is for everything else. `breaks` false leaves out the settings about blocks. Ammo, limit, tracker, durability and "for one use" come by themselves.
- `Strike#asShooter` runs something that changes blocks and counts it for the shooter. Ask `Weapons#mayChange` and `ArenaRules.spare` first.
- **Everything that gives Omen items** (shops, rewards, loot, tasks) has to call `omen.items.requireRoom(entry, count)` before it takes a price. `omen.items.give` counts new ones at once.
- `ItemTracker.containerChanged`, `crafted` and `blockChanged` tell every tracker. A new storage only has to call them once, like before with `Maces`.
- `tracker.hasRoomFor(stack)` is for anything that copies an item with everything in it.
- `ItemKind#showsUses` shows the uses of an item as its durability.
- `FormationTile` draws its picture from the same code as the real thing, in the UI. Good for other weapons with a pattern too.
- To see a pattern without the game, a small Java class with the compiled classes and the Minecraft jar in the class path can draw it.

## Phase 8 part 2: Wolves and portals

Minecraft:

- `Display` has public setters for everything in 1.21.11, such as `setTransformation`, `setTransformationInterpolationDuration`, `setBrightnessOverride` and `BlockDisplay#setBlockState`. The yaw and pitch of the entity turn the whole picture, with +Z as the front. So many displays at the same place with the same rotation stay together as one thing.
- A display only grows smoothly when games knew the small size first. Wait 2 ticks, then set the size with a duration.
- Displays are in the list of an explosion like everything else. `ignoreExplosion` leaves them out before the slow part.
- Entities only send changes to players while their chunk ticks, so displays far away need a ticket too.
- `MinecartTNT` explodes by itself in `tick`, `causeFallDamage`, `hurtServer`, `destroy` and on activator rails. All of that ends in `explode(DamageSource, double)`, which can be overridden. Entity event 10 makes it blink.
- A minecart is turned by `yRot` as `atan2(-z, -x)` of its speed, and tilted up by a negative `xRot`.
- `Wolf#actuallyHurt` gives all damage to the armour while there is some. `MAX_DAMAGE` on the armour item says how much.
- `NeutralMob#updatePersistentAnger` calls `startPersistentAngerTimer` in every tick with a target, and `stopBeingAngry` when it is over. The red eyes come from `setPersistentAngerEndTime`.
- `LivingEntity#setLastHurtByPlayer(player, ticks)` gives a player the kill and the XP, without making the mob angry at them.
- Damage of the type `mob_attack` only depends on the difficulty when a player did not cause it.
- `Holder#value()` of a `MobEffects` field does not work while the mod loads, like with sounds. `EffectAmount` keeps the holder.
- `cdn.modrinth.com` was blocked again. A local compile without Carpet works, see phase 15 of 1.0.0 above.

For later phases:

- **Portals:** `omen.portals.find(level, new PortalField(...), random)` and then `open(level, spot, longest)`. `Portal#isOpen` tells when something can come out, `spot().front()` where to, and `spot().threshold()` is on the ground in the middle of it. `highest` 0 is for portals that someone walks through. A portal that null members come out of only needs these.
- **Creatures of a weapon** implement `Explosive` with `isVulnerable` true, and `OnBehalf`, so that `Attacks.playerBehind` knows who they fight for. `WolfPack` shows how one `Salvo` leads them until the last one is gone. `Strike#add` says now if something came into the world.
- `WeaponKind.Shared` has `self` now, for weapons that can never hurt whoever uses them.
- **Effects in settings:** `EffectAmountType.list(most)` is a list of potion effects with a strength and a time, with its editor in the UI. `EffectAmount#create` makes the effect. Good for fighting styles, the boss, and armour sets.
- `NullSight.anyone(viewer, range)` is public, for who someone looks at.
- `NullMember#leaveTo` sends one somewhere and makes it ignore everything else. `NullExit` takes it out of the world. Part 3 has to keep that a leaving member does not go into stasis or come back.
- `NullArmy#leaveAll` is like `sendAllAway`, but through portals.
- A new order needs a line in `NullOrdersPage` (icon and text), and in `NullOrders#give` and `giveAll` when it is not only a way to behave.
- **Chest menus (UI-18):** no screen with items as buttons exists yet. `InventoryViewMenu.Filler` is the only slot that cannot be taken.

## Phase 8 part 3: Null fighting styles and the boss

Minecraft:

- Bots glide like players: `setItemSlot(CHEST, elytra)`, a jump, and then `Player#tryToStartFallFlying` in the air. The server moves them by itself. A rocket works with `gameMode.useItem` while they glide, and its `FireworkRocketEntity` pushes them where they look until it is removed.
- `updateFallFlyingMovement` in `LivingEntity` is all of the gliding. It can be worked out in advance, see `Flight#glide`. While someone goes down slower than 0.5 blocks per tick, their fall distance is set back to 1.
- A mace only smashes when its user falls more than 1.5 blocks and does not glide. `stopFallFlying` is enough for that, and the fall distance stays. Wind Burst throws a bot up like a player.
- `BowItem` shoots with `releaseUsingItem` after 20 ticks. A crossbow loads by itself in `onUseTick`, and shoots with the next `useItem`. Arrows of a player can be picked up, so set `pickup` after the shot.
- A thrown potion flies 20 degrees higher than where its user looks, with a speed of 0.5. So it gets about 5 blocks far.
- `DataComponents.MAX_STACK_SIZE` makes potions and minecarts stack, also for games without Omen.
- A shield has its design in `BASE_COLOR` and `BANNER_PATTERNS`. `BannerPatterns.CIRCLE_MIDDLE` is the dot.
- After `ALLOW_DEATH` said no, someone still needs more than 0 health, or they fall over.
- A complete local build with Carpet worked this time, because `api.modrinth.com` could be reached.
- A small Java class with the class path of the client can start `Bootstrap.bootStrap()` and read all settings with their names. That is a quick way to find what is missing in `en_us.json`.

For later phases:

- **A new way to fight** is a `Craft` in `bot.brain` with a `Trick`. `tick` gives true when it moved the bot by itself. `isBusy` stops everything else, such as eating and thinking about where to walk. `Footwork` has `hover`, `watch`, `turn`, `lookAt` and `press` for it. Moves that bots learn (part 4) fit in there, and have to go before `Flight` in the list of `Brain`.
- `Habits` has the numbers for those, and is set again every second like the `Skill`.
- `Belt#use` uses an item like a right click. The places in the hotbar are fixed: `SPECIAL` for mace or bow, `TOOL` for what is used up, and `SPARE` for elytra or chestplate.
- `Cause#friends` is who a bot helps, and `Cause#placeCart` puts down a cart. The brain still knows nothing about Null.
- **A new style** needs an entry in `NullStyle` and `NullKit`, its settings in `NullStyleSettings`, its items in `NullGear#pack`, a colour in `NullGear#colour`, and a field in `NullPage`.
- `NullForce` is how many of which kind come. `NullArmy#muster`, `Plan` of a raid and horns use it.
- `CartDrop.place` shows how a bot can use something of the super weapons: a `Strike` that is started with `Weapons#start`, with the name for the block log, and `Salvo#spares` for who it never hurts. `Strike#shooter` knows bots now.
- `NullArmy#reached` decides who a splash potion of a null member works on.
- `omen.army.boss()` is the fight that runs, or null. `startBoss` starts one, for the event builder (EVT-09). `NullRewards` can give any prize later when somebody is dead or offline, and could be used for rewards of events and tasks.
- `MaxHearts.limit(player)` is the limit for one player, because a boss has none.
- `Entries.pick` knows choices now, so a `ListType` of a `ChoiceType` has its editor in the UI. With `entry -> new Object()` as the key, the same entry can be in a list twice.

## Phase 8 part 4: Bots that learn

Minecraft:

- `ServerPlayer#getLastClientInput` has the keys of a player on the server, also for players without Omen.
- The attack of a spear is `PiercingWeapon#attack`, from the packet `STAB`. It goes around `Player#attack` and `AttackEntityCallback`. The charge with it is `KineticWeapon`, and does damage by `getKnownSpeed`.
- `ServerPlayer#setKnownMovement` can be called for a bot. Then spears hit, and what it throws gets its speed like for a player.
- A right click with a sword also sends a use packet, before the one for the other hand. So `UseItemCallback` comes for items that do nothing.
- Weapons are ready again by `attackStrengthTicker`, which only starts over in the next tick after another item is in the hand. So a hit in the same tick as the change still has the charge of the old one.
- `hurtTime` is 10 right after a hit, and 9 at the end of a tick when a packet did it.
- `MinecartTNT#isPrimed` is false for carts of strikes, because they only show that they burn.
- A complete local build with Carpet worked, with the mirror from the top of this file. `genSources` too.

For later phases:

- **Another thing that clever players do** goes in `Caution`, with `brain.thinksOf()` asked once when it begins. `Footwork`, `Swordplay` and `Belt` ask `Caution` what to do.
- `Cause#isHarmless` and `Explosive#spares` tell if an explosive cannot hurt a bot. A new explosive of a weapon should override `spares`.
- `Belt#hold(Predicate)`, `useAny` and `count` work with everything that a bot has, wherever it is. The fixed places in the hotbar are only for the normal way to fight.
- `Ballistics.aim` and `Gliding` are for everything that flies. `Archery` and `Flight` use them too.
- `Brain#perform(routine, target)` plays a motion at once, and `outcome` tells how it went. `Brain.findStart` finds a place to start from. Good for a boss with moves of its own, or for bot duels.
- `Need` is an item as a move needs it: any sword, or exactly one item.
- `ShareFolder` is for everything that can be exported. One more needs a constant in there, and a line in `OmenNetworking`, `FileTransfer` and a page with an `ImportPopup`.
- `SettingPage.saved` with a `SettingLayer` in each saved thing works well for new kinds of saved things. `MovePage` shows how little a page needs for it.
- `NullGear#carried` is a list of what a kit has, without making a bot.
