# API notes for 1.21.11

Every chat adds what it learns here. Keep it short: exact names, one line each.

## How to look things up

- The mapped Minecraft jars are the best source. A local `./gradlew build` creates them even if the build fails later on. They are in `~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/`, in `minecraft-common` and `minecraft-clientonly`. Use `javap -p -cp <common jar>:<client jar> <class>`.
- Gradle must run on Java 25, because this Loom version needs it. The mod itself still targets Java 21. In the cloud: `apt-get install -y openjdk-25-jdk-headless`, then `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build`.
- Local cloud builds did not finish while planning. Maven Central randomly answered 404 and 429 for files that exist. The Minecraft, Fabric and Modrinth sites are allowed and worked. The GitHub Actions build works, so use that as the real check.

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

## Reported from the primer in summary, so check first

- `Mth#clampedLerp` has a different argument order.

## Fabric API

- `HudElementRegistry` replaces the old HUD callback. Docs: https://docs.fabricmc.net/develop/rendering/hud
- World render events were redone for 1.21.11 and separate extraction from rendering. Post: https://fabricmc.net/2025/12/05/12111.html
- Payloads are registered through `PayloadTypeRegistry`. Check the method names in the jar.

## Carpet

- 1.4.194 is the newest for 1.21.11, MIT licence. Modrinth version ID `HzPcczDK`, file `fabric-carpet-1.21.11-1.4.194+v251223.jar`. Page: https://modrinth.com/mod/carpet
