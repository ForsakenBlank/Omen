# API notes for 1.21.11

Every chat adds what it learns here. Keep it short: exact names, one line each.

## How to look things up

- After Gradle has set up once, the mapped Minecraft jar is in the Loom cache under `~/.gradle/caches/fabric-loom/` or `.gradle/loom-cache/`. Use `javap -p -cp <jar> <class>` to see real signatures, or `./gradlew genSources` for readable code.
- Gradle needs these hosts: `maven.fabricmc.net`, `piston-meta.mojang.com`, `piston-data.mojang.com`, `libraries.minecraft.net`. Carpet also needs `api.modrinth.com`. If one is blocked, use the GitHub Actions build.

## Confirmed in the NeoForge 1.21.11 primer (vanilla changes, Mojang names)

Source: https://github.com/neoforged/.github/blob/main/primers/1.21.11/index.md

- `ResourceLocation` is now `Identifier`. `ResourceKey#location` is now `identifier`. Buffers use `readIdentifier` and `writeIdentifier`. `ResourceLocationArgument` is now `IdentifierArgument`.
- `net.minecraft.Util` is now `net.minecraft.util.Util`.
- `net.minecraft.advancements.critereon` is now `net.minecraft.advancements.criterion`.
- Many entity and model classes moved into subpackages, for example `world.entity.monster.zombie.Zombie`, `world.entity.projectile.arrow.Arrow`, `client.model.player.PlayerModel`.
- `RenderType` constants moved to `RenderTypes`. Custom ones use `RenderSetup.builder(pipeline)` and `RenderType.create(name, setup)`. `RenderStateShard` is gone.

## Reported from the same primer in summary, so check the signature first

- `Commands.hasPermission` takes a `PermissionCheck`, not an `int`. `Commands.LEVEL_*` are `PermissionCheck`s, in `net.minecraft.server.permissions`. `CommandSourceStack` uses a `PermissionSet`. `Player#hasPermissions(int)` is replaced by `permissions`.
- `GameRules#get` replaces `getBoolean` and `getInteger`, and `GameRules#set(rule, value, server)` sets them. Some keys were renamed, for example `RULE_DOMOBSPAWNING` to `SPAWN_MOBS`.
- `AbstractWidget#renderWidget` is final. Override `renderContents`.
- `Mth#clampedLerp` has a different argument order.
- Vanilla `Gizmos` can draw debug style lines and boxes. A candidate for arena outlines.

## Fabric API

- `HudElementRegistry` replaces the old HUD callback. Docs: https://docs.fabricmc.net/develop/rendering/hud
- World render events were redone for 1.21.11 and separate extraction from rendering. Post: https://fabricmc.net/2025/12/05/12111.html
- Payloads are registered through `PayloadTypeRegistry`. Check the method names in the jar.

## Carpet

- 1.4.194 supports 1.21.11, MIT licence: https://modrinth.com/mod/carpet

## Ideas to check when the phase comes, not confirmed

- Wall Climb: `LivingEntity#onClimbable`. Water Walker: `LivingEntity#canStandOnFluid`. X-Sense: the client check for whether an entity glows. Mannequin: vanilla entity since 1.21.9.
