# API notes for 1.21.11

Every chat adds what it learns here. Keep it short: exact names, one line each.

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
- On the client, custom payloads and system messages stay in order.
- `SignableCommand.hasSignableArguments(parseResults)` tells if a command needs a signature. Those only work with `connection.sendCommand`.

## Reported from the primer in summary, so check first

- `Mth#clampedLerp` has a different argument order.

## Fabric API

- `HudElementRegistry` replaces the old HUD callback. Docs: https://docs.fabricmc.net/develop/rendering/hud
- World render events were redone for 1.21.11 and separate extraction from rendering. Post: https://fabricmc.net/2025/12/05/12111.html
- Payloads are registered with `PayloadTypeRegistry.playC2S()`, `playS2C()`, `configurationC2S()` and `configurationS2C()`, then `.register(TYPE, CODEC)`.
- Play payload handlers run on the server or client thread. Everything in the configuration phase runs on the network thread, including `ServerConfigurationConnectionEvents.CONFIGURE` and its payload handlers.
- `ServerPlayerEvents.JOIN` and `LEAVE` are the best moments to add and clean up player state. `LEAVE` comes before the player is saved. The command list is sent before `JOIN`.
- `SERVER_STOPPING` comes before players are saved and removed. `ServerLivingEntityEvents.AFTER_DEATH` also fires for players.

## Carpet

- 1.4.194 is the newest for 1.21.11, MIT licence. Modrinth version ID `HzPcczDK`, file `fabric-carpet-1.21.11-1.4.194+v251223.jar`. Page: https://modrinth.com/mod/carpet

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

## Omen interface, for later phases

- Colours only come from `ui/Theme`. Shared drawing is in `ui/Draw`.
- `UiScreen` holds layers. `UiScreen.show(layer)` opens a `Popup`, `ConfirmPopup` or `Menu` on top, and Escape closes the top one.
- Widgets are in `ui/widget`: `UiButton`, `Toggle`, `Slider`, `TextField` (with `suggest` for autocomplete), `Dropdown`, `ListView`, `Label`, and the containers `Group`, `ScrollPanel` and `Form`. Place them with `Group.put`, which also arranges what is inside. `Form` makes rows with a label, for settings pages. `ItemPopup` picks an item.
- A new tab extends `Tab` and goes in the list in `OmenScreen`. Tabs that are lists of things extend `ListTab`.
- Everything the UI does goes through `ui/Actions`. Phase 3 only has to change `openPage` and `openTool` to open its own pages. Pins follow by themselves.
- `Console.run(command)` runs a command and shows the answer in the console. Commands that answer later, such as after reading a file, wrap the answer in `omen.console.later(...)`.
- Console commands arrive as `RunPayload` and not as a chat packet. Anything that blocks commands, such as freeze (phase 12) or switching commands off (phase 11), must hook `Commands#performCommand` and not the chat packet.
- `UsePayload` is for keys (UI-09), because its answers go to chat and the action bar.
- `ClientState.status(feature)` has what is on, the time left, the cooldown and the charges. `ClientState.access(id)` and `has(node)` tell what the player may do.
- `FeatureOption` types are asked for suggestions on the client in the UI, and on the server in commands.
- `ClientData` is `client.json`. Call `ClientData.changed()` after changing it.
- New UI text needs its key in `en_us.json` too.
