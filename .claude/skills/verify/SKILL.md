---
name: verify
description: Check Sprout Squad works, by eye — build, GameTests, the dedicated server, and screenshots of the real game client taken by a script (the client autopilot). Use before calling any change done, especially new or changed characters, models, textures and animations.
---

# Verify Sprout Squad

Green tests are not proof. Finish with screenshots of the real client and look at them.

JDK: `export JAVA_HOME=/opt/homebrew/opt/openjdk@25`. Pillow for image work: a venv in the scratchpad
(`python3 -m venv <dir> && <dir>/bin/pip install pillow numpy`).

## 1. Build and GameTests

```bash
./gradlew build
./gradlew runGameTestServer        # exits by itself; "All N required tests passed :)"
```
On failure: `grep -A10 "required tests failed"` in the output. `sproutsquad:squad_plants` lists what a new plant
still lacks (textures, icon, names, recipe, advancement).
Some of them only: `-Ptests='sproutsquad:ghost_*'` (one pattern). To see whether a test is stable, start it several
times that way: Minecraft's own `--repeatCount` puts the copies side by side, most of them outside the area that ticks.
`sproutsquad:squad_zombies` is the checklist of a new zombie.

## 2. Dedicated server

`./gradlew runServer` must reach `Done (…)! For help` with no `ERROR`/`Exception` (common code must not touch
client classes). Gradle does not pass stdin, so `stop` cannot be typed: once `Done` is in the log, kill the
server process. Its command line does not show `--nogui` (Gradle passes the arguments in a file), so a pattern on it
finds nothing and the server stays up holding `run/world/session.lock` (the next GameTest or server run then fails
with `already locked`). With no client running, `pgrep -f devlaunch.Main` lists it; kill that PID (never a process
under `.claude/worktrees`) and check that `pgrep` finds nothing afterwards.

## 3. The client, driven by a script (autopilot)

There is no keyboard or screen access from the terminal (macOS refuses keystrokes and screen capture),
so the client plays a script: `dev.efureev.sproutsquad.debug.client.Autopilot`.

1. **World** (once): a singleplayer copy of the server world —
   `rsync -a --exclude session.lock run/world/ run/saves/verify/`.
2. **Early window off** while checking: `earlyWindowControl = false` in `run/config/fml.toml`
   (macOS hangs in `SDL_GL_SwapWindow` when the window is not visible). Put it back to `true` afterwards.
3. **Script** (a text file in the scratchpad), one step per line; a line starting with `#` is a comment (only
   whole lines: `#` inside a command is a tag):
   - `wait <ticks>` (20 a second), `cmd <command without slash>` (as the player, full permissions),
     `hud on|off`, `shot <name>` → `run/screenshots/<name>.png`, `freeze <seconds>` (holds the render thread, as a
     frozen game: after 20 s the hang watchdog writes `run/logs/sproutsquad-hang-<time>.txt`; keep the log watchdog
     above the freeze), `quit`.
   - The player's hands: `hold <key>[+<key>…] <ticks>` presses and holds keys (`use`, `attack`, `forward`, `back`, `left`,
     `right`, `jump`, `sneak`, `sprint`), e.g. `hold use+forward 60` to push a Lawn Mower; `click <x> <y> [left|right|double]
     [shift]` clicks in the open screen, in GUI pixels **from the centre of the screen** (a menu's slot: its place in the menu
     minus half of the menu's size, plus 8); `close` closes the screen. Aim first with `cmd tp @s <x> <y> <z> facing …`; what a
     held key did shows in the world, so take a shot before and after.
   - The step after a `cmd` waits until the server has run it, but the result reaches the screen a few ticks
     later: put `wait 5` (or more) between a `cmd` and a `shot`. A `shot` itself waits for a frame drawn after the
     step before it (so `hud off` right before it is fine). Words are split on any whitespace.
   - A flat stage high up, cleared, daytime:
     ```
     wait 40
     cmd gamemode creative
     cmd weather clear
     cmd time set 6000
     cmd fill -12 149 -12 12 149 12 minecraft:grass_block
     cmd fill -12 150 -12 12 165 12 minecraft:air
     cmd kill @e[type=!minecraft:player,distance=..40]
     ```
   - Portraits: summon frozen and facing the camera, `{NoAI:1b,Rotation:[180f,0f],Invulnerable:1b}`, the camera
     at lower z with `cmd tp @s <x> 150 <z> facing <x> 150.9 <z>`. Put a reference next to it (the Sunflower,
     Citron, Super Brainz).
   - Behaviour (sun, attacks, sleeping): summon without NoAI; plants turn their heads at random, so take
     several shots. Night: `cmd time set 18000`, wait ~200 ticks.
   - Raids need real ground: on a stage in the sky a raid is called off (no place for zombies). Go down
     (`cmd tp @s 300 110 280`), `wait 200` for the land to load, put the Plantz Flag on the surface, then
     `cmd pz raid start` and `cmd pz raid wave_start <wave_type> [boss_type]`.
   - Always end with `quit`.
4. **Run** under a log watchdog (silence over 45 s → thread dump with `jcmd <pid> Thread.print`, then kill):
   ```bash
   ./gradlew runClient -Pautopilot=<script>
   ```
   The log shows every step (`Autopilot: …`) and every screen change (`Autopilot: screen …`). A screen that stays
   (`LoadingErrorScreen` with errors, `DisconnectedScreen` = no `verify` world) stops the script: read the log.
   Mod loading *warnings* (Kotlin for Forge's `logoFile`) are passed automatically.
   With Jade: add `-Pjade` (works for `runServer` and `runClient`); look at a plant, the tooltip shows its tier.
5. **Look** at every screenshot (downscale to ~1200 px wide to read it), crop and enlarge details. Show the
   owner the ones that matter, opened with `open <path>`.

## What to look at for a character

- From the front and at 3/4, next to its reference: silhouette, size, face readable.
- By day and at night (asleep pose, `_sleep` texture, glowing/emissive parts).
- Its action: glow before it, the result (sun count, projectiles, effects) in the world.
- The docs picture: `python3 tools/docs/render_character.py <id>` / `tools/docs/refresh.py` matches the game.

## Checklist from past misses

Run the items whose trigger the change touches.

- **A glow or emissive layer** (`_glow`, `_emissive`, `SquadPlantLook.lookGlow`): the texture lookup appends the
  layer's suffix to the plant's (`baby`, `sleep` while dying, a magic name) and falls back to a *plain* texture,
  drawing the whole plant full-bright. Check a baby (`{Age:-240000}`) and a plant dying during the glow: either
  give the variant its own sheet (`<id>_baby_glow.png`) or return no glow for it.
- **Server code that places things at a model part** (sun from a head, a projectile from a mouth): the model may turn
  that part with the head (`state.yRot`, i.e. `yHeadRot`), not the body. Use the same angle on the server, and check
  in game with the plant looking sideways.
- **A spawn point away from the plant's feet** (a head reaching past the box, a head near the top): it can land
  inside a wall or a ceiling. A `Sun` starts a little above the point and pushes itself out at most an eighth of a
  block (half its own size), so check the box the entity really gets (make it, test `noCollision(it, it.boundingBox)`, then add it),
  and test a two-block wall with the plant pushed flush against it and a ceiling two blocks above a plant raised half
  a block (`DoubleSunflowerGameTests.sunNotInWall`, `sunUnderLowCeiling`).
- **A flat plane in a model** (a zero-thickness `addBox`: leaves, petals, cards): both of its faces lie in one plane and
  `entity_cutout` draws back faces too, so they z-fight and the plane flickers between its two UV squares as the
  plant sways, wherever both UV squares are opaque. Give it one side, `addBox(..., PlaneSide.TOP)` (`PlaneSide.kt`:
  the side it is usually seen from; on a box turned 180° the front is `SOUTH`, a mirrored box swaps `WEST`/`EAST`).
  Check three shots a few ticks apart with the plant swaying: the plane must look the same in all of them.
- **A taller hitbox** (`height` in `SquadEntities`): the eye defaults to 0.85 of it, and above 1 block it ends up inside
  a ceiling one block up, where plants may be planted: the plant chokes (`in_wall`). Pin `eyeHeight` below 1 or add
  `hasRoomAt`; test it under a one-block ceiling (`PoppyRattleGameTests.underLowCeiling`).
- **A wide plant** (box wider than about 1.2 blocks, like the Corn Cannon's 2.4): vanilla's choke check (`isInWall`)
  spans 0.8 of the box width at eye height, so the plant chokes on any block beside it. Narrow the check
  (`CornCannon.isInWall`) and test walls beside it and a one-block ceiling (`CornCannonGameTests.underLowCeiling`).
- **A plant made bigger by the scale attribute** (`PlantAttributes(scale = …)`): the texels grow with it, coarser than
  every other plant's; draw a big plant at its real size instead. If the attribute is used anyway, the box and eyes are
  resized only when it *changes* (call `refreshDimensions()` in `init`), and plants already saved keep their old base
  scale (migrate them on load).
- **Who hands out a new plant**: the Poppy Rattle gives every `#sproutsquad:plant` not in
  `poppy_rattle_excluded.json`. Either exclude the plant or list the Poppy Rattle where the docs say how to get it.
- **A projectile that leaves a low plant** (spawn offset forward of the plant's feet): with a full block right in front
  of the plant, a projectile that starts inside that block is discarded on its first tick, with no hit or blast. Keep the
  spawn point inside the plant's own block, and test a one-block wall touching the plant (`CornCannonGameTests.wallInFront`).
- **A low plant that shoots over obstacles** (eyes under 1 block, a high arc): `NearestAttackableTargetGoal` needs line
  of sight even with `mustSee = false`, so a one-block wall in front hides every target. Call
  `targetConditions.ignoreLineOfSight()` when the plant is meant to fire blind.
- **A projectile that picks whom it may hit by its shooter** (`PazProjectile.entityOwner`): that field exists only on the
  server and only for a projectile made there; on the client and after a save and load it is null. Resolve the shooter
  from the projectile's synced, saved `owner` reference, do nothing in `onHit*` on the client, and fail safe when the
  shooter is gone. Test a save-and-load round trip (`CornCannonGameTests.cobAfterReload`).
- **A high-arc shooter that targets without line of sight**: a target under a roof or in a cave is reachable only
  through the roof, and the target goal never lets it go. Pick only targets under open sky by the projectile's own collision
  rules (a ray straight up with a context coming from above: leaves and scaffolding block, water does not; a heightmap
  alone gets water and non-solid colliders wrong, and scaffolding is not in `MOTION_BLOCKING`), check the shooter's own
  sky too, and test a roof, leaves and deep water (`CornCannonGameTests.coveredTarget`, `leafRoof`, `zombieInWater`).
- **Area damage of our own** (not `level.explode`): check exposure (a ray from the centre to the target) so walls shield,
  scale the radius with the projectile's scale, and let the hit block react (`state.onProjectileHit`) as `super` would.
- **Who counts as an ally of the players** in target filters: hypnotized mobs (`isHypnotized`) and a player's machines
  (`PlayerMachines.isPlayerMachine`) are `Zombie`/`Enemy` subclasses too.
- **A GameTest that spawns a long-range shooter**: tests run one after another in the same world, and a shooter left
  alive keeps firing at the next tests' mobs (a Corn Cannon killed the Squash test's zombie). Every such test discards
  what it spawned at the end, the shooter included.
- **A shooter that checks its shot before firing** (a simulated path): judge it by the same rule as the real hit, at the
  real burst point (first block the projectile meets, with its own collision at that height), with the target moved by
  its lead; a rule of its own refuses shots that would hurt and passes ones that fall short. Test a target out of reach
  and a canopy by the target (`CornCannonGameTests.outOfReachNotFired`, `canopyBesideTarget`).
- **A block entity in a structure template** (a mailbox, a container, anything with data in the `.nbt`): world generation
  loads it into a chunk still being generated, where it has *no level*, and `StructureTemplate.placeInWorld` then calls
  its `setChanged()`. Placing the template in a GameTest or with `/place` puts it into the loaded world, where it has a
  level, so the bug hides there (the Garden Shack's Mailbox crashed every new shack). Code it reaches (`setChanged`,
  `loadAdditional`) must not use `level!!`; test the generation path (`StructuresGameTests.gardenShackMailboxInNewChunk`),
  and in the client generate the structure in fresh chunks: a copy of `verify` without `dimensions/minecraft/overworld/
  {region,entities,poi}`, `cmd locate structure <id>`, then `tp` there in spectator mode (put the world back afterwards).
- **A watchdog or timer over game threads** (`HangWatchdog`): time the watcher itself missed (sleep, a stopped process)
  may be forgiven only for events from before the gap and never past `now`, and garbage collection pauses are not
  such time (they freeze the game too); the watcher must not log while it watches (the logger may be what hangs).
  Check every claim about when the game draws or ticks in the 26.3 sources, not from memory (`Minecraft.disconnect`
  keeps drawing frames while the world saves). Test with a made-up clock: a beat right after a long gap, back-to-back
  GC pauses (`HangWatchdogGameTests`).
- **A loot table or a modifier in it** (own, or one brought over from the original): 26.3 reads `condition` and `modifier`;
  the old `conditions` / `functions` are ignored without a word, so the drop is wrong and no log says so. Search the
  data for the old names and roll the table in a test (`ItemGameTests`).
- **A recipe class of our own**: the server sends it to every client, so its serializer needs a working stream codec that
  gives back an equal recipe; loading the data alone does not show a broken one. Encode and decode it in a test.
- **A system tied to a place** (a raid, a machine network): decide what it does while nobody is near and its chunks are not
  loaded, and what happens to its mobs when it ends without them. Check in the client: start it, `tp` 3000 blocks away
  for 30 s, come back; then again, but quit the world while away (a waiting raid lost its unloaded zombies from the
  save, `RaidGameTests.unloadedRaidersAreSaved`). `isAlive` is false for every removed entity, unloaded ones too.
- **A test that counts dropped items while random loot falls too** (Mailbox rewards): count an item that no loot table
  of the mod gives, or the test fails now and then.
- **A target filter of a plant**: a plant's own `canAttack`, the shots in flight (`PazProjectile`), beams and blasts each pick
  whom they hurt; a new ally or enemy has to be known to all of them.
- **A GameTest that loads or forces chunks**: do not un-force them in its cleanup. The runner lets them go itself, and the
  cleanup runs when the next test has already started, so that test never begins and the run hangs. Run GameTests
  under the log watchdog too, not only the client.
- **An autopilot script that comes back to a far place**: `positioned over <heightmap>` fails while the place is not loaded,
  and the camera stays where it was. `tp` to plain coordinates first, wait, then use the heightmap.
- **Anything a player carries that is an entity** (a worn plant, a passenger): it is saved with the player *before* the player
  is removed, and `RemovalReason.UNLOADED_WITH_PLAYER` (leaving the game) has `shouldSave() == false`, as does a change of
  dimension. "Not saved" does not mean "gone for good": drop things only when `shouldDestroy()`, or every logout makes a copy.
  Test save + `remove(UNLOADED_WITH_PLAYER)` and look for items on the ground
  (`UpstreamPortGameTests.wornPlantLeavesWithItsPlayer`).
- **A stat raised by a modifier that is not saved** (a plant's tier): vanilla cuts the health to the unmodified maximum on
  load. Apply the modifier in `readAdditionalSaveData`, then read `Health` again; test a hurt plant after a reload
  (`tierSurvivesReload`).
- **Saved lists that follow a registry or a tag** (the Almanac's packets): save by id, never by place in the list; a new entry
  shifts everything else.
- **A new plant**: it also needs `data/sproutsquad/plant_affinity/<id>.json` and an entry in
  `tags/entity_type/almanac_entries.json` (`ownPlantsHaveAffinity`). Bonuses on small whole numbers are lost to rounding: one
  sun plus 15% is still one sun.
- **A name with a suffix** (tier, variant): `getDisplayName()` is built from `getTypeName()`; add the suffix in one of them
  only, and check the Almanac, the name tag and Jade.
- **After a merge from the original**: `git cherry-pick` says nothing about code it moved past; run the GameTests, then walk
  what both sides changed in the client. `tools/upstream/rename_modid.py` also rewrites the string `"plantz:"` in
  `StructuresGameTests.kt`, which must stay: put that file back.
- **A GameTest that needs land far away**: load the chunks at once (`level.getChunk`), do not wait for background loading in
  ticks: it takes as long as the machine is busy.
- **Anything drawn by an entity's state** (a tint, an overlay, a layer that reads `getRenderData`): set render data in
  `PazRenderData` (a render state modifier). NeoForge clears it right after `extractRenderState`, so data set there by a
  mixin is lost without a word; for weeks no effect had a look and worn plants were invisible. No test sees it: line up a
  zombie under each effect (`hypnotize`, `chilled`, `frozen`, `buttered`, `painted/red`), one in roller skates and one with a
  worn plant (`"sproutsquad:AttachedPlant":{id:"sproutsquad:sunflower"}` and a pot helmet), next to a plain one.
- **A flat picture that faces the camera** (a mark, an icon in the world): give it the world's up as its normal
  (`setNormal(0f, 1f, 0f)`), not one turned with the pose, or it darkens as it turns. Look by day and by night, with a name.
- **A menu opened from an item in the hand** (the Almanac, a letter): fix the stack, its owner and the rights when it opens;
  `stillValid` asks for that very stack, and nothing is saved for a reader. Test a swap into the hand
  (`UpstreamReviewGameTests.almanacStaysWithTheOpenedOne`).
- **An entity mounted, tamed or registered before it is added to the level**: do every check that may refuse it first, or a
  refused one stays behind unseen (a plant in a minecart). Test the refusal and look at the vehicle.
- **A machine or a mob that breaks blocks**: with a player `mayInteract` and `mayBuild`, alone `canEntityGrief`; read what the
  tags it uses really hold (`#minecraft:replaceable` has light blocks and structure voids).
- **Movement that keeps a state between ticks** (grinding a rail, a dash): compare the state with the real position first; an
  ender pearl or a command moves the entity in between.
- **A saved field renamed, by us or by the original**: read the old name as the fallback, and test an old save.
- **Data of one plant merged into another** (a plant in a Pumpkin): list what belongs to the host (health, attributes, tier,
  state) and drop it. Test both with a tier.
- **Something that catches or changes shots flying by** (Torchwood): test a target at the end of the shooter's range, where
  shots fly in an arc over it, not only one close by (`TorchwoodGameTests`).
- **A hint for the player**: check that it can be seen with the default options (the Sun Info HUD is off by default).
- **An item that is used up and gives something** (a Gift Box, a letter): `ServerPlayerGameMode.useItem` empties the hand's slot
  after `use` when the used-up stack was the last one, with whatever was put there meanwhile. Give first, then `consume`, and open
  it in the test through `gameMode.useItem`, not `item.use` (`GiftBoxGameTests`). In the client hold the button longer than
  needed on the last one: nothing that came out may be used at once. Do it from the offhand too, with an empty main hand:
  that is the first free slot, and the button is for it first.
- **A GameTest that waits for something to happen to a mob or a block**: only the chunks the test's structure is in tick. Keep
  everything inside it (the default yard is 8x6x8) or name a bigger one (`gametest/lane`); outside, the test times out only
  when it lands on a chunk's edge, so it looks like a random failure.
- **A new zombie, or anything of ours that names a subclass of an original class** (`PazZombie`, `Plant`): its class
  initializer runs the parent's, which reads the original's registry objects; before the last `RegisterEvent` that is
  "Registry is already frozen" at start-up. Pass attributes and the like as a lambda and keep tags in `SquadEntities`; the
  build and a compile say nothing, only a start does.
- **A projectile that something lets through or turns back** (`Entity.deflection`), or a change in `PazProjectile`'s search
  for targets: the projectile is still inside that box on the next ticks. Whoever was met must not count again, or it
  hangs in the air, and on the client a piercing one loops forever. Test the shot flying on to a target behind
  (`BedsheetGhostGameTests.peaFliesOn`) and 200 shots from distances 0.05 apart (`OriginalBugsGameTests.shotsHitWhomeverTheyReach`).
- **Code that runs on the client too and loops until something changes** (`PazProjectile.stepMoveAndHit`): what changes it must
  happen on the client as well, and `onHitEntity` does nothing there. A GameTest has no client: play its side with a subclass
  whose hits do nothing, against targets that touch each other, from all around (`OriginalBugsGameTests.needleGetsThroughOnClient`);
  one target in the open shows nothing. Then summon the same shots in the client.
- **A structure bigger than a house, or one under the ground**: `/place` and a flat test world show nothing of what hills do to it.
  Lay out some hundred of them on the real overworld (`structure.generate` with a `NoiseBasedChunkGenerator`, as in
  `CryptGameTests.staysUnderTheGround`) and count rooms that stick out of slopes and entrances in water; every second Crypt
  had one. Then walk through one that the world generated itself, in fresh chunks.
- **Monsters promised for a structure** (`spawn_overrides`): caves and the surface use up the world's monsters, and in two and a
  half minutes nobody came out in the Crypt. Put the residents into the templates (persistent), and count them in the client.
  Nothing spawns around a player in spectator mode: count in creative or survival.
- **A rule "only at night"** (`SquadSpawnPlacements.checkNightSpawnRules`): by day it also holds under the ground. A new place
  where it is always night goes into the structure tag `always_night_inside`.
- **`refresh.py --force`** draws every picture again and changes the bytes of dozens of them: without `--force` it draws only the
  missing ones; delete a picture to have it drawn again.
- **A mob that hides among look-alikes or jumps to a new place** (the Scarecrow Lord): the server and the tests see a
  clean jump, the client gives him away. Take shots every few ticks right after it and look for: the model sliding to
  the new place, the red flash of the last hit, a glow, a name, a pose or a crow the others lack, and different health
  (health displays such as Jade show it). Shots from close by and from behind too.
- **The original's `SummonMinionsGoal` on a mob that can be interrupted** (dazed, hiding): its timer runs only while the
  goal ticks, and a call cut off between its beginning and the summoning never ends by itself. Keep "calls now" in the
  mob, with its own time limit, and test that he calls again after the interruption.
- **A raid in the client** (`/pz raid start`): it needs a planted flag nearby and natural, loaded ground. Teleport there,
  wait about 260 ticks for the chunks, and only then ask for `positioned over world_surface`; on a platform high up the
  raid finds no place for the zombies and is called off.
- **A field of a mob passed to a goal in `registerGoals`**: the constructor of `Mob` calls it before the Kotlin fields of the
  class are set, so the goal gets null for good, and a nullable parameter hides it. Pass `{ field }`, and check the
  result in the world (what was saved, how many there are), not only the goal by itself
  (`FighterGameTests.summonersKnowTheirMinions`).
- **"Every N seconds" from a goal, in code, docs or a test**: goals tick every second game tick unless
  `requiresUpdateEveryTick`, and only while `canUse` holds (a zombie in a fight at close range is "aggressive" about half
  of the time). Measure it in the game before writing it down, and make the test last longer than two of them.
- **Numbers read from saved data that are used as an index or a limit**: `coerceIn` on loading; test with -1 and
  `Int.MAX_VALUE` (`ScarecrowLordGameTests.brokenData`).
- **`wait` of more than 800 ticks in an autopilot script**: the log is silent, and the watchdog takes it for a hang. Split
  it with commands that answer in the chat.
- **A test that reads light or asks a spawn rule that does**: the light engine is a thread of its own, and a test tick takes
  about a millisecond, so waiting for ticks fails on a busy computer. Call `finishLight()` first
  (`fixes/GameTestLight.kt`). To see such a race on purpose, fill `Util.backgroundExecutor()` with sleeping tasks.
- **A test of something drawn by lot** (a trial's mobs, loot): work out how often a correct run would fail; it must be under
  one in a few thousand. Check the table it is drawn from, or draw more often.
- **Something that keeps mobs off** (a hat, an effect): test it with somebody else beside the protected one. Refused only in
  `setTarget`, the search finds the same nearest target again and again, and the neighbours are safe too; refuse in
  `LivingEntity.canAttack`.
- **New headgear or armor**: `minecraft:head_armor` (`chest_armor`, …) in `data/minecraft/tags/item`, or no enchantment fits.
