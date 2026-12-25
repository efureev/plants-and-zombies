# Syncing with the original

Original: https://github.com/joshxviii/plants-and-zombies (remote `upstream`, branch `26.3`).

Fork point: `977cfb46` (tag `upstream-base-977cfb46`, mod v1.5.2).

Changes from the original are brought over only via `git cherry-pick`.

Brought over up to `4f9319c4` (8 December 2026; the original was at version 1.5.3).

Since milestone M8 the fork has its own mod id `sproutsquad`, while the original uses `plantz`, so its commits are translated first: paths, ids and structures, with the author, date and message kept. What still conflicts then is a real clash of two changes; the fork's version wins.

```bash
python3 tools/upstream/translate_commits.py <last brought over>..upstream/26.3 > commits.txt   # requires nbtlib
git cherry-pick <translated hash>                        # each of them, oldest first
```

A commit picked without that needs, afterwards:

```bash
python3 tools/upstream/rename_modid.py .                 # strings in code and resources
python3 tools/upstream/nbt_rename.py <new .nbt files>    # structures (requires nbtlib)
```

Move any files that land in `assets/plantz` or `data/plantz` to `assets/sproutsquad` / `data/sproutsquad`.

## Viewing new commits

```bash
git fetch upstream
git log --oneline 4f9319c4..upstream/26.3
```

The original's branch `neoforge-port` (its own NeoForge build of the mod, together with newer content) is not brought over.

## Log

"Conflicts" lists the files where both sides had changed the same lines. After the commits, one more (`24077327`) fits them to NeoForge and to the fork's own changes.

What the fork kept against the original: its single-use Squash attack, the Lawn Mower's last-defence run and its sparing of friends, the plant limits and planting rules, raids that wait and are called off, and the Time Machine recipe. What it took: the reward letters for special waves, brains and the new Brainz Alloy recipe, the smaller panic distances of plants, and the Browncoat's equipment rules.

| Date | Upstream commit | Fork commit | What | Note |
|---|---|---|---|---|
| 2026-11-10 | `ed7c5270` | `dbd27958` | Electric spin attack | conflicts: `PazModels.kt` |
| 2026-11-10 | `745de9c1` | `60bf79a7` | Squash attack | conflicts: `PazEntities.kt`, `Squash.kt` |
| 2026-11-10 | `b90b237b` | `c10429dd` | gameplay tweaks | conflicts: `PazEntities.kt`, `Squash.kt`, `ZombieRaids.kt`, `mausoleum.nbt` |
| 2026-11-10 | `416fa3a4` | `4aab5899` | Plant attachment updates | conflicts: `LivingEntityMixin.java`, `ServerLevelMixin.java`, `Utils.kt`, `Plant.kt` +1 |
| 2026-11-11 | `1c733fd5` | `b433bc61` | gameplay tweaks |  |
| 2026-11-12 | `a4bb97e3` | `3bc765e5` | Almanac setup | conflicts: `EntityProjectileDeflectionMixin.java`, `PazScreens.kt`, `Plant.kt`, `MailCollectionBoxScreen.kt` +3 |
| 2026-11-12 | `0bbbc64a` | `4aaa1fc4` | sun sfx |  |
| 2026-11-12 | `8311c509` | `68b3d130` | dispenser minecraft + save data | conflicts: `PlantPotMinecart.kt`, `Plant.kt`, `PlantUtils.kt`, `SeedPacketItem.kt` |
| 2026-11-12 | `817e4d55` | `eb43c028` | Raid music fix |  |
| 2026-11-13 | `4d16f4e8` | `b2609965` | Garg pirate update | conflicts: `SunBatteryBlock.kt`, `MailboxManager.kt`, `AbstractMailboxMenu.kt` |
| 2026-11-13 | `76054a64` | `fed2da7f` | almanac assets |  |
| 2026-11-09 | `d9344f5c` | `e2b6f7e2` | updated languages (Chinese/Japanese) |  |
| 2026-11-09 | `3babdcab` | `8c8517ea` | minor adjustment (zh_hk/zh_tw) |  |
| 2026-11-09 | `6500935b` | `3c8a450a` | minor adjustment |  |
| 2026-11-10 | `b8c1cb77` | `8334c93d` | updated languages (Chinese/Japanese) |  |
| 2026-11-10 | `dffb7a88` | `6398ea84` | minor adjustment (zh_hk) |  |
| 2026-11-10 | `5444d695` | `00caa09b` | Update pt_br.json | conflicts: `pt_br.json` |
| 2026-11-14 | `36ef674a` | `2a3e43ab` | Electric Slide spawning |  |
| 2026-11-14 | `be9a8c18` | `12a87b3c` | Almanac updates | conflicts: `PazEntities.kt`, `PazItems.kt` |
| 2026-11-14 | `ac41bab8` | `67f8b646` | almanac entry tag list |  |
| 2026-11-14 | `83ba94f5` | `4779ca66` | Music updates | conflicts: `RaidMusicManager.kt`, `en_us.json` |
| 2026-11-14 | `3e8a43c6` | `b012c56d` | Flag render fix |  |
| 2026-11-15 | `abf329e8` | `134b5782` | gameplay tweaks | conflicts: `PlantModel.java`, `ZombieRaid.kt` |
| 2026-11-15 | `2596592e` | `0f3c4540` | rail grinding init | conflicts: `HumanoidModelMixin.java`, `LivingEntityRendererMixin.java`, `PazModels.kt` |
| 2026-11-15 | `e5d1cfba` | `dd83f3b3` | rail grinding behavior | conflicts: `LivingEntityMixin.java` |
| 2026-11-15 | `7f12bda2` | `5d2a3370` | Updated pt_br.json | conflicts: `pt_br.json` |
| 2026-11-15 | `d33cd5b8` | `e9babf27` | updated languages (Chiense/Japanese) | conflicts: `ja_jp.json`, `zh_cn.json`, `zh_hk.json`, `zh_tw.json` |
| 2026-11-15 | `63da0421` | — | updated Chinese | nothing taken: ours is kept |
| 2026-11-15 | `803d3dde` | `829382c4` | Pumpkin Head assets |  |
| 2026-11-16 | `79499ed4` | `43f7b74a` | Ra Zombie init | conflicts: `PlantModel.java`, `PazDataSerializers.kt`, `PazModels.kt`, `PlantRenderer.kt` |
| 2026-11-16 | `cef9605d` | `af710404` | Digger zombie variant init |  |
| 2026-11-16 | `45786db3` | `7b1d14eb` | Grind spark particle |  |
| 2026-11-16 | `ea6829e7` | `55ffa851` | Engineer / Digger zombie texture adjustments |  |
| 2026-11-16 | `4f55e365` | `85cc4285` | Explorer zombie assets |  |
| 2026-11-16 | `3fa58245` | `e19d27b9` | Imp mummy assets |  |
| 2026-11-16 | `687e322e` | `b7cd0b92` | Ra zombie assets |  |
| 2026-11-16 | `99b28d1a` | `b91562d0` | desert zombies |  |
| 2026-11-16 | `b28ce82c` | `ef7d5a80` | Marigold Colors | conflicts: `PazDataSerializers.kt`, `PlantRenderer.kt` |
| 2026-11-16 | `9d6a48f1` | `e397f2af` | spark particle | conflicts: `PazParticles.kt`, `Plant.kt` |
| 2026-11-16 | `42c472ab` | `e9504063` | pumpkin helemet update |  |
| 2026-11-16 | `61eea5cf` | `ae2b4f3e` | optional data retention for packets + colors | conflicts: `Plant.kt` |
| 2026-11-16 | `b5ce3059` | `2d811130` | Marigold seed packet colors |  |
| 2026-11-16 | `f68d4e41` | `c6d9fabb` | Letter asset changes |  |
| 2026-11-16 | `cba88502` | `e49df5bc` | Lawn mower texture adjustment |  |
| 2026-11-17 | `f941674a` | `51e2d369` | gameplay tweaks |  |
| 2026-11-17 | `5669e5f9` | `ed25d6bb` | letter mail rewards | conflicts: `MailboxBlockEntity.kt`, `WaveType.kt` |
| 2026-11-17 | `86b3a28b` | `afa6bea8` | Engineer Model fix |  |
| 2026-11-17 | `a0cb1388` | — | Update CHANGELOG.md | nothing for the fork in it |
| 2026-11-17 | `52e3e5d1` | `a8895dcf` | graveyard spawn location updates | conflicts: `MailboxBlockEntity.kt` |
| 2026-11-17 | `e738cdc8` | `e74508af` | lawn mower behavior init | conflicts: `PazClientNetwork.kt`, `PazModels.kt`, `PazNetwork.kt`, `LawnMower.kt` |
| 2026-11-17 | `df4120ff` | `7e5dcae3` | mowing blocks + auto mow | conflicts: `LawnMower.kt` |
| 2026-11-17 | `d01931a7` | — | Update LawnMower.kt | nothing taken: ours is kept |
| 2026-11-18 | `11967cc6` | `14c933be` | Bot explosions | conflicts: `LawnMower.kt` |
| 2026-11-18 | `a52d508b` | `75964a66` | new bonkchoy sfx |  |
| 2026-11-18 | `ae8e8e7a` | `e7f73b52` | mower damage tags | conflicts: `LawnMower.kt` |
| 2026-11-18 | `551142a2` | `66775d54` | Add files via upload | conflicts: `uk_ua.json` |
| 2026-11-18 | `37ecf531` | `00f340e0` | slightly updated zombie variant names |  |
| 2026-11-18 | `caee1d4a` | `61b233a1` | Disco Imp |  |
| 2026-11-18 | `335a43da` | `c8831059` | Browncoat Super Brainz transformation |  |
| 2026-11-18 | `b10dde71` | `7822e949` | updated CHANGELOG.md |  |
| 2026-11-18 | `848cb2f2` | `6e63d4e2` | Disco Ball Imp assets |  |
| 2026-11-18 | `555a5922` | `fbd5d1ed` | Imp model update + texture updates |  |
| 2026-11-18 | `64d75f1b` | `517ec13f` | expolsion texture change |  |
| 2026-11-18 | `d435a4de` | `b0934b90` | letter crafting | conflicts: `WaveType.kt`, `treasure.json`, `treasure.json`, `mail_reward_zomboween.json` +5 |
| 2026-11-18 | `9f5a146d` | `1b0710fe` | Added Brain item material |  |
| 2026-11-18 | `5cd6825c` | `d34e7fa3` | brain crafting |  |
| 2026-11-18 | `04376310` | `33867dd9` | more brain implementation | conflicts: `PazZombie.kt`, `WaveType.kt`, `mail_reward_zomboween.json` |
| 2026-11-18 | `9ac99d8e` | `10f40fe2` | Update PazCreativeTabs.kt |  |
| 2026-11-18 | `ef05948a` | `f25510f2` | Mausoleum loot update |  |
| 2026-11-19 | `6900fb8a` | `96fabb0a` | Add files via upload |  |
| 2026-11-16 | `c99d91b9` | `7e9cabd5` | updated languages (Chinese/Japanese) |  |
| 2026-11-16 | `f390d419` | `5c4fd43a` | bruh |  |
| 2026-11-17 | `56ea8ae8` | `622a0e74` | new things |  |
| 2026-11-17 | `80cbb2e8` | `5a3f1123` | adjustment |  |
| 2026-11-17 | `6b2c965a` | `0c87b602` | adjustment (place holder) |  |
| 2026-11-17 | `c10bb34b` | `ea8999eb` | delete place holder |  |
| 2026-11-18 | `af8e25c1` | `fc9e1700` | maybe finished |  |
| 2026-11-18 | `441de5b1` | `b900170e` | minor adjustment |  |
| 2026-11-19 | `2c7b7d60` | `d51a2973` | finished |  |
| 2026-11-19 | `a753361b` | `b15615ef` | gameplay tweaks |  |
| 2026-11-19 | `e80f9b9f` | `6731aedd` | Marigold texture fixes | conflicts: `brain.png` |
| 2026-11-20 | `2ff2ef19` | `adb28c75` | more gameplay tweaks | conflicts: `LawnMower.kt` |
| 2026-11-20 | `436b96de` | `925be3e7` | Jade compat | conflicts: `Plant.kt` |
| 2026-11-20 | `e21e908c` | `e6efee2f` | Rail grinding sounds | conflicts: `PazClient.kt` |
| 2026-11-21 | `b695e24e` | `73ee40d6` | Add files via upload |  |
| 2026-11-20 | `1c5a17b8` | `d88c539b` | Updated pt_br.json |  |
| 2026-11-20 | `3c176642` | `fbff8f7f` | miinor adjustment (zh_tw/ja_jp) |  |
| 2026-11-20 | `cd10ffb2` | `0357e61a` | maybe last changes |  |
| 2026-11-20 | `fa5d7adf` | `60582779` | ahh some adjustment |  |
| 2026-11-22 | `6470e8f9` | `ec4619b4` | Rending optimizations | conflicts: `PazClient.kt`, `RenderingUtils.kt`, `PlantRenderer.kt` |
| 2026-11-23 | `0c853d80` | `503c9e3d` | Head Marker improvements |  |
| 2026-11-23 | `c048001e` | `4ceeac84` | Head marker render head items fix | conflicts: `newspaper_zombie.json` |
| 2026-11-23 | `a2a956e2` | `f1ba27e1` | Head markers for non-humanoid models |  |
| 2026-11-23 | `081e35be` | `7c5090f2` | Raid join logic + more rendering | conflicts: `PazZombie.kt`, `ZombieRaid.kt` |
| 2026-11-24 | `a2c4c791` | `efee1418` | Marigold colors for creative tab |  |
| 2026-11-24 | `99bae5eb` | `746f8e37` | Drone model update |  |
| 2026-11-24 | `cd938956` | `5601b928` | Wallnut damage type | conflicts: `BrownCoat.kt` |
| 2026-11-24 | `19e5a775` | `c2b1d81f` | Update PazZombie.kt |  |
| 2026-11-24 | `a43f789f` | `1a2e2851` | more rail grindable block options |  |
| 2026-11-24 | `e6e5dcad` | `31458cc3` | Update Imp.kt |  |
| 2026-11-24 | `0efc6e63` | `c084d99d` | door loot table fix | conflicts: `brainz_alloy_door.json` |
| 2026-11-24 | `d6ddc4ff` | `ebdcaa5d` | collision check updates | conflicts: `Utils.kt`, `Plant.kt` |
| 2026-11-25 | `10c941ac` | `77181ae6` | classic mode |  |
| 2026-11-25 | `0e463338` | `35bcb369` | last minute game breaking changes | conflicts: `PazItems.kt`, `mail_reward_zomboween.json` |
| 2026-11-25 | `527340f8` | — | Update gradle.properties | nothing for the fork in it |
| 2026-11-25 | `66449776` | `21f39176` | Terrablender incompatibility fix | conflicts: `PazWorldGen.kt` |
| 2026-11-25 | `ad08d250` | `bf5a88fb` | Water plants behavior fix |  |
| 2026-11-25 | `5ce583e1` | `4499b84f` | i didn't see that the Marigolds changed!! |  |
| 2026-11-25 | `feedafc5` | `cfed6f86` | Squash knockback fix |  |
| 2026-11-25 | `4edb21f9` | `5d969edc` | walking plants valid ground fix |  |
| 2026-12-07 | `bc4159f0` | `5f39eeb7` | 1.5.3 init | conflicts: `ZombieMixin.java`, `Plant.kt` |
| 2026-11-27 | `411f5762` | `effca2f8` | update languages (Chinese/Japanese) |  |
| 2026-11-28 | `59997925` | `6dc525bd` | collection box fix |  |
| 2026-12-04 | `382f2e12` | `5e4fd44f` | minor adjustment |  |
| 2026-12-05 | `0a5c2c33` | `3295eaf5` | Add files via upload |  |
| 2026-12-05 | `fe9d7064` | `93e0351f` | Add files via upload |  |
| 2026-12-05 | `2752241f` | `8af79107` | Add files via upload |  |
| 2026-12-05 | `04294d99` | `a3b18a64` | Add files via upload |  |
| 2026-12-07 | `051f6d41` | `6a857770` | mower / engi sounds | conflicts: `PazClient.kt`, `LawnMower.kt` |
| 2026-12-07 | `8a0e9d93` | `a63a9ef9` | Plant tier icons | conflicts: `PazDataSerializers.kt`, `PazModels.kt`, `Plant.kt`, `BatteryFullness.kt` |
| 2026-12-08 | `4f9319c4` | `176c56d8` | Plant Affinities and Tiers | conflicts: `PazClient.kt`, `PazEntities.kt`, `PazRegistries.kt`, `WakeUpSleepingPlantsGoal.kt` +3 |

## Original-mod bugs fixed in the fork

Found while launching the port; they are present in the Fabric version too. Fixed in the `fix/upstream-data` branch; these files may conflict when changes are brought over from the original.

| Problem | Fix |
|---|---|
| The `bigger_three`/`biggest_three` advancements did not load: the parent `plantz:robo_zombie` does not exist | The parent is `plantz:big_three`; the Robo-Zombie criterion label is fixed |
| The taco recipe uses the empty tags `c:crops/tomato`, `c:crops/onion`, `c:foods/leafy_green` (without farming mods) | The recipe and its unlock advancement load only when the tags are non-empty (`neoforge:conditions`) |
| 58 untranslated subtitles; five death sounds use the key `"subtitles"`, the gnome's keys lack the prefix, `scaredyshroom.peek` and `super_brainz.punch/lazer` have other sounds' subtitles | Keys in `sounds.json` fixed, texts added to `en_us` and `ru_ru` |
| `music.gnome_space` pointed to the nonexistent `music/raid/low.ogg` | Now points to `music/raid/loon_griefers_low.ogg` |
| The sounds `entity.gnome.voice_1.jump`, `voice_2.jump`, `entity.snowchunk` are registered but not defined in `sounds.json` | Added (the jump uses the shared gnome sound, the snow chunk uses the vanilla snow sound) |
| No texture for the Giga-Gargantuar spawn egg | Drawn in the style of the Giga-Football Zombie egg: charcoal clothing, bright red details |
| The Time Machine portal particle texture has the wrong namespace | `plantz:block/time_machine/portal1` |
| Door Shield model: wrong door texture paths, no particle texture | Paths `minecraft:block/oak_door_*`, `particle` |
| `LivingEntityAccessor` — `@Invoker` on the mod's own methods (Mixin warnings) | Replaced with a plain interface `PazEffectFlags` |
| The pot particle textures `plant_pot_particle` and `zen_plant_pot_particle` are 14×14, so Minecraft disabled mipmaps for the whole block atlas; half of the Zen Plant Pot texture is transparent | Redrawn at 16×16: the center is the block's top face, surrounded by a border (terracotta / bamboo stand) |
| Russian localization: 111 untranslated strings, 13 obsolete keys, 3 strings missing `%s`, typos | Translation completed to 100%, obsolete keys removed |
| F2: Brainzium cannot be obtained in survival (the only source is the ZOMBOSS wave reward with weight 0) | Temporary source: 25% in the boss bonus (`raid/mail_reward_bonus`), a rare chance in the treasure of post-credits waves (`raid/army/treasure`, `raid/league/treasure`) |
| F2: the Party Hat never drops (the disco wave zombies have a 0 chance, no loot) | Backup Dancer loot table (8%); the Disco Party wave has its own reward `raid/mail_reward_disco` with the treasure `raid/disco/treasure` (`WaveType.DISCO_PARTY`, `PazLootTables.MAIL_REWARD_DISCO`) |
| F2: `smooth_brainz_alloy_block` has no recipe, loot table, name or place in the creative tab | Furnace and stonecutter recipes from the alloy block, loot table, translation, creative tab, unlock in `recipes/brainz_alloy_blocks` |
| F2: the Lawn Flamingo `lawn_flamingo` breaks into nothing | Block loot table |
| F2: empty treasures `raid/winter`, `raid/zomboween`, `raid/zomboss`; the Zomboween reward used `default_hard/treasure`; `raid/zomboween/seeds` has an inverted roll range (min 2, max 1) | Treasures filled; the Zomboween reward points to its own treasure, range 1–2; the Zomboss reward also rolls its own treasure |
| F2: no loot tables for Imp, Pirate Captain, Pirate Captain Ghost, Zombat, Zombie Goat, Backup Dancer, Gnome | Added, as for the other zombies — only when killed by a player or a plant; the gnome drops a statuette of its own color (`minecraft:nbt` predicate) |
| F2: the Hypnosis, Buttered and Electricity potions are registered but cannot be brewed | Brewing recipes `recipe/brewing/*` (in 26.3 brewing is defined by recipes): Awkward Potion + Red Mushroom, Honeycomb or Lightning Rod (`#minecraft:lightning_rods`), gunpowder and dragon's breath as for vanilla potions; arrow names |
| F2: the Brainz Flag is only found in the mausoleum treasure chest (the first raid depends on a graveyard) | The Grave Digger drops the flag (5%), the Wandering Trader sells it (rare trade, 12 emeralds) |
| F2: the taco can only be crafted with farming mods | Added a vanilla recipe `taco_from_vanilla` (bread, cooked beef, beetroot, carrot); the tag-based recipe is untouched |
| F2: no mobs spawned in Ancient Egypt, Dark Ages, Far Future and Jurassic Period: the lists were in the old `spawners` field, which the 26.x biome codec ignores | The lists moved to the `minecraft:gameplay/natural_mob_spawns` attribute, as in vanilla biomes. The ocelot in the Jurassic Period stays in `monster` — that is how it is defined in vanilla jungles too |
| F2: Squash has no attack (`attackGoals() {}`), although it grows in the wild | `SquashAttackGoal`: leaps onto a zombie within 3 blocks, squashes it in one hit and disappears (single-use, as in the original game). Squashes only zombies (a tamed one also other monsters), leaves nearby players, plants, villagers and pets alone; bosses take 40 damage instead of being killed. If the target died or left before the jump, it stays in place. Does not attack from a pot on someone's head or from a minecart |
| F2: a machine built from a blueprint is hostile to the player — the owner is never set (the line is commented out in `BlueprintItem`), the "owner" target goals come after a `return` and never run; the machine goes off to break the flag, despawns like a monster, and none of the mod's zombies attack zombies | A "player machine" mark (`dev.efureev.sproutsquad.machines.PlayerMachines`, saved in the world): the machine attacks only hostile mobs (not creepers or neutral mobs), plants and player machines are allies (they do not target each other, and stray projectiles hit neither them nor players), leaves the flag alone, does not despawn (on Peaceful difficulty as well); the Engineer does not treat other machines as its own. Works even when the owner is offline: the turret's projectiles hurt zombies even though the owner is not in the world |
| F2: a player turret with a 0.5 shot took more than a minute to kill an ordinary zombie | The player turret's shot uses the attack attribute (2); enemy turrets are unchanged |
| F2: the Lawn Mower is a stub with no behavior and breaks from any hit | `LawnMowerDrive`: waits for a monster to come close, drives forward (up to a wall or 40 blocks), mows down every monster in its path (bosses take 40 damage) and disappears; does not touch plants or players. Triggers only on a monster in front of it, is placed with its handle toward the player. Only a player can break it |
| F2: blueprints cannot be obtained in survival | The Engineer drops a complete blueprint of one of its machines with an 8.5% chance (loot table, if killed by a player or a plant); the Robo Army treasure holds blueprints of all four machines |
| F2: the Zombie Goat exists only as a spawn egg | Spawns at night on slopes and peaks, in groves and on windswept hills (`#sproutsquad:zombie/has_zombie_goat`; not in meadows or cherry groves), 40% of the time with an imp rider if one fits (except from spawn eggs and commands) |
| F2: a player on balloons gets kicked from the server for flying (TODO in `entity/Balloon.kt`) | While a balloon is actually pulling the player (more than 2 blocks above them) or their vehicle, the server's "floating in the air" counters are reset (`fixes/BalloonFlight.kt`, fields opened in `accesstransformer.cfg`); the flight anti-cheat still works in all other cases |
| The seed timer of plants ran several times per tick (the grow check, called by goals, rendering and `isGrowingSeeds`, also counted the timer down and counted rain) | The check is pure; the timer and rain run once per server tick, so seeds take the configured time |
| Flint and steel never lit Cherry Bomb, Potato Mine, Doom Shroom or Ice Shroom (`ExplosivePlant` required `cooldown < 0`) | Lights any idle, awake explosive plant; the lighter wears, someone else's tamed plant follows the ownership rules |
| Browncoats never spawned as babies (`PazZombie.finalizeSpawn` read `isBaby` before setting it) | Vanilla baby odds (5%) for zombies with baby models (Browncoat) |
| Spawn rules: Digger in mineshafts and Yeti on snow/ice skipped the Peaceful and light checks; Doom Shroom on netherrack skipped the spawn check and then dried out; Lightning Reed spawned on blocks it cannot live on | Operator precedence fixed; Doom Shroom survives on netherrack; Lightning Reed needs plantable ground |
| `plantCooldownEnabled` never applied to planting from seed packets, and the cooldown group sat only on the stack that was used | Planting puts the plant type on cooldown for every stack of it (`fixes/PlantingCooldown.kt`); a gardening glove move does not |
| The Plant Pot Helmet farmer trade was in no trade level | Farmer level 4 |
| `ZombieRobot` dropped its saved action timer; the Engineer searched 28 blocks for its machines but its range was 16; the Newspaper Zombie loot table used the Baron Von Bats random sequence | Fixed |
| Digger Zombie never mined blocks (`digger_breakable` tag, mining animation and `MinerNodeEvaluator` unused) | `DiggerMineGoal`: digs through `#sproutsquad:digger_breakable` blocks only when its target cannot be reached on foot; respects `mobGriefing` and claim protection |
| 16 dye-colour and rainbow Marigold textures were never used | Marigolds can be dyed with any dye; a Marigold named "Rainbow" is rainbow (`fixes/MarigoldColors.kt`) |
| Citron never switched to its ball form (`BALL_TRANSFORMATION` is never set) | A gardening glove push turns it into a ball for 15 s |
| Emissive layers fell back to plain variants: with no `<variant>_emissive` texture, the lookup drew e.g. the `_sleep`, `_baby` or `_damage_low` texture full-bright, so sleeping plants, damaged Wall Nuts and (once babies spawn) baby zombies glowed | The glow layer is `<drawn texture>_emissive.png` or nothing (`getEmissiveTextureLocation`) |
| With three or more texture suffixes, a variant named after the first two could never be found: the shorter fallbacks were joined without `_` (`baby` + `sleep` → `babysleep`). No texture of the mod is named that way yet, so nothing changes on screen | Joined with `_` like the full name (`RenderingUtils.permutationsDescending`) |
| A Sunflower or Sun-shroom killed shortly before its sun lit up whole: while dying the renderer draws the `_sleep` texture, and the glow lookup fell back to it, drawn full-bright | No glow while dying (`PlantRenderer.extractRenderState`) |
| A Mailbox loaded without an `EjectTimer` tag (placed by a structure template or by a command with NBT) crashed: `getInt("EjectTimer").get()` | Missing timer reads as 0 (`MailboxBlockEntity.loadAdditional`) |
| A mod zombie placed by a structure during world generation (the Mausoleum's Grave Digger, the Robo Junkyard's turrets) was set up with the main world's random generator on a generation thread: `finalizeSpawn` handed `level() as ServerLevel` to the vanilla setup instead of the generation region, and `ServerLevel.random` throws when two threads use it at once, which could crash the server | The vanilla setup gets the level it was given; the `ServerLevel` is used only to find a raid (`PazZombie.finalizeSpawn`) |
| On Hard a battle machine that was hit could call a reinforcement of its own type, like any zombie (the vanilla setup gives each a 0–10% chance, a leader 50–75% more), at a random spot 7–40 blocks away; machines have no spawn rules, so the turret or drone could appear in the air or underground | A machine never comes as a reinforcement: the machines' spawn rule refuses it (`machines/MachineReinforcements.kt`); in the fork this also keeps a player's machine from calling a hostile one |
| A mob wearing a plant in a Plant Pot Helmet ticked twice per game tick: the plant's tick ticked its wearer once more (`ServerLevelMixin`), so a mob wearing a plant moved and attacked twice as fast, and a player's server-side counters (such as the block breaking check) ran double | The wearer ticks once; the plant is moved onto the wearer's head after the wearer's tick (`ServerLevelMixin.tickSyncPlant`) |
| Taking off a Ducky Tube left the mob's water pathfinding penalty at 0, so it kept walking into water; putting one on kept the penalty (only a mob loaded from a save got 0) | Putting the tube on sets the penalty to 0, taking it off restores the mob's own value (`LivingEntityMixin`) |
| Frozen mobs kept the pose of the renderer, i.e. of their entity type: every frozen zombie of a type took the pose and the facing of the last one of that type drawn unfrozen | The pose is kept per mob (`LivingEntityRendererMixin`) |
| Every letter loaded the target mailbox's chunk on the server thread (`getBlockEntity` loads the chunk), so the mail queue for unloaded mailboxes was never used; queued mail would also have stayed in the sender (the Mailbox slot, the Collection Box), to be queued again on the next send or redstone pulse. The server took a Collection Box's new target from the client for any box in the level and for any position | Mail for an unloaded mailbox is queued without loading its chunk and leaves the sender (`SendMailRequestPayload.trySendStack`, `MailCollectionBoxEntity.trySendMail`); the target is changed only for the box the player has open, and only to a mailbox the server listed (`UpdateCollectionBoxPayload`) |
| Pumpkin armor from a Pumpkin seed packet ignored the sun cost check: a player without sun armored a plant, and the cost was taken from whatever sun they had | Without enough sun the packet does nothing (`pumpkinSeedInteraction`) |
| A client connected to a dedicated server saved that server's config into its own `config/sproutsquad/server.json` when a tooltip asked for a cost missing from the synced config; in singleplayer the client thread changed the config map the server thread was using | Missing defaults are written only by the server thread (`PazConfig.getSunCost`/`getAlloyCost`); the singleplayer client keeps its server's config object |
| A Chomper removed any target its bite killed (`target.remove(KILLED)`), not only the mobs it swallows: a player killed by a wild Chomper was taken out of the level before respawning (the world went empty behind the death screen), and a boss it finished skipped its own death (the Ender Dragon left no portal or egg) | Only a target it can chomp (not in `cannot_be_chomped`, at most 100 health) is swallowed; the others die their own way (`Chomper.ChompAttackGoal`) |
| A plant planted into a Pumpkin took over the Pumpkin's attributes (its whole save was merged in, the attribute list included): a Citron or Royal Sunflower could not walk, and every plant got the Pumpkin's damage and range | The Pumpkin's attributes are left out of the merge (`pumpkinSeedInteraction`) |
| Planting into a Minecart with Plant Pot skipped every planting rule: no sun cost, no entity limit, no planting cooldown, the packet's data (name) lost; a packet with no plant was used up for nothing | The same checks and costs as planting on the ground (`PlantPotMinecart.interact`) |
| Roller Skates and the Football Helmet remove their temporary modifiers only from their own inventory tick, so skates that broke while sprinting left the wearer frictionless (sliding on every block as on ice) with extra step height until they rejoined; the same for the helmet's charge speed | The modifiers are removed when the item leaves its slot in any way (`fixes/WornItemModifiers.kt`) |
| The Newspaper Zombie's anger (speed, damage, breaking doors) was applied only when the newspaper was taken with `setItemSlot`; a newspaper torn while blocking (the usual way) gave the angry look without the boost, and an angry zombie lost the boost after its chunk reloaded | The boost follows the off hand every tick (`NewspaperZombie.tick`) |
| The Solar Battery did not mark its sun as changed: within one fill level (about 34 sun at the default capacity) sun put in or taken out was lost on unload or restart | `setChanged` after every change (`SunBatteryBlockEntity`) |
| A Gravestone forgot a zombie only once it saw it dead; zombies that despawned, were discarded on Peaceful or fell out of the world stayed tracked, and with two of them the gravestone never spawned again (the list is saved) | A zombie missing from the world for 2 minutes of the gravestone's ticks is forgotten (`GravestoneBlockEntity.FORGET_MISSING_TICKS`) |
| The raid's panic teleport (far raiders brought back 30 s before a loss) needed the wave timer to be exactly 600 on one of the raider checks made every 20 ticks, so it ran in about 1 wave of 20 | It runs on the check that falls in the last 20 ticks before 600 (`ZombieRaid.isPanicCheck`) |
| When one player left the raid area or died, the raid's end was sent to every participant: everyone's raid HUD vanished and the raid music restarted from silence | Only the player who left gets it (`ZombieRaid.updatePlayers`) |
| The client never cleared its raid data on disconnect: on the title screen the menu music stayed muted, and on the next server the old raid's HUD and flag beams showed up | Cleared on logout (`PazClientNetwork`) |
| A Dye Blaster shot wore the blaster by 2: once in `onUseTick` and once more in the vanilla `shoot` | Worn by 1 per shot |
| An unknown state number in a zombie's or a plant's saved data (edited NBT, a newer version) crashed loading the chunk: the enum was indexed with no bounds check | Loads idle (`PazZombie`, `Plant`) |
| 19 blocks (alloy blocks, flags, pots, the Gravestone…) had no `block.*` name, only their item's, so mods that show block names (Jade and the like) printed the key | Names added in en_us and ru_ru |
| F2: the Zombie Goat's entity type is a `CREATURE`, so its night spawns from the monster lists did not count against the monster cap (goats kept spawning past it) and took the animals' cap | A `MONSTER`, like the other zombies |
| Shears took pumpkin armor off anyone's plant (no ownership check, unlike the shovel and the glove) and did not wear | The usual ownership rules; the shears lose 1 durability |
| A Grave Buster vanished before checking that its gravestone was still there: one broken during the wind-up left nothing; with the Coffee Bean it also destroyed its pumpkin armor | Checks first; both leave their pumpkin behind |
| A Coffee Bean was used up when the plant it was going to wake woke up or left during the wind-up (waking nobody counted as a success) | Used up only if somebody woke up (`WakeUpSleepingPlantsGoal`) |
| A newly planted Citron never went after its target: the walk goal was added only on a reload or a ball-form change (`registerGoals` runs before the goal exists) | Added when the Citron is created |
| The Mailbox and Collection Box address lists scrolled until a single address was left (the range was `size - 1` instead of `size - shown rows`) | The last page is full |
| The Letter menu read the letter from the hand each time, so another letter switched into the hand with the screen open (possible with a modified client) got the attachment while the first kept it | The menu stays on the letter it was opened on and closes if it leaves the hand |
| Raiders in unloaded chunks counted as alive even when they do not count towards the raid health (an Engineer's bots), so the final wave could not be won | Counted like loaded raiders (`ZombieRaid.getAliveRaiders`) |
| `LetterDataComponent` holds an `ItemStack`, which has no value equality, so two letters with the same content were different components | `equals`/`hashCode` compare the attachment by content |
| Without the `boss_slayer` advancement (removed by a datapack) a boss kill threw inside the raid tick | The trigger does nothing then (`BossDefeatTrigger`) |
| A Potatomine touched by the local player, or an explosive plant whose fuse the client counted to the end first, exploded on the client too, where the explosion does nothing and the plant was only discarded: if the server saw no contact, the plant vanished from the screen but stayed armed | Explosive plants explode only on the server (`PotatoMine.doPush`, `ExplosivePlant.tick`) |
| A Flag's passive healing changed its health without marking it for saving: the healing was lost on unload until the next hit | Marked on every healing step (`FlagBlockEntity.tick`) |
| A plant converted by lightning (Peashooter into Electric Peashooter) lost its pumpkin armor and the Pumpkin in it: the conversion copies only vanilla data | The armor and the Pumpkin's data go to the new plant (`Plant.convertToPlantType`) |
| Seeds came after one sun more than the plant needs (`receivedSun++ >= required` compared before counting the new sun) | After exactly the required sun |
| A raider whose joining the level was cancelled (by another mod's join event) stayed in the raid without ever ticking, so it was never removed and the wave could not be won | Taken out of the raid if it did not make it into the level (`ZombieRaid.joinRaid`) |
| Head protection (Cone, buckets) wore, rolled its break chance and played the block sound before checking that the hit came from above, so side and low hits it did not block still broke it | The direction is checked first (`LivingEntityProtectsHeadMixin`) |
| Hero of the Garden particles on Mailboxes: one flag on the renderer, which every mailbox shares, let a single mailbox show particles at a rate that followed the frame rate | Rolled per mailbox, once every 5th tick (`MailboxRenderer`) |
| A rolling plant (Citron's ball, Explode-O-Nut) turned by a whole tick's distance on every frame, so it spun faster the higher the frame rate, and twice as fast when worn | Turned by the time that passed since the last frame (`PlantRenderer.updateClientRoll`) |
| The Football Helmet's description was in the language files but never added to its tooltip; the Roller Skates had neither | Both tooltips shown; the skates' description added in en_us and ru_ru |
| Zombies on their way to the Flag stopped for 100 ticks after being hurt by their target instead of 40 (`lastHurtByMobTimestamp < tickCount + 40` is always true) | The intended 40 ticks (`PathfindToFlagGoal`) |
| Small ones: a dead plant ended the overlap check before the others were looked at; an unknown `weather` in a seed mutation threw instead of giving a parse error; picking a Solar Battery in Creative gave the block's own stack | Fixed |
| A Browncoat placed by a structure template during world generation crashed the generation: its `finalizeSpawn` cast the generation region to `ServerLevel` (for the shipwreck check) | No shipwreck check when the level is not a `ServerLevel` (`BrownCoat.finalizeSpawn`) |
| The mailbox list was built with `getBlockEntity`, which loads the chunk: opening any mailbox loaded the chunks of all the known mailboxes on the server thread. The list was never cleared either, so in singleplayer the previous world's mailbox positions were looked up (and their chunks generated) in the next world | Each mailbox's data is kept with its position and used while its chunk is not loaded, and follows renames and dyes; a mailbox is forgotten however it is removed (only a player's break did that); the list is cleared when a server starts (`MailboxManager`) |
| The integrated server's data reload cleared the client's raid data from the server thread | Cleared on the client thread (`PazClient`) |
| Plant spawn rules: `A && B || C && D` gave natural spawns no 60% roll (the doc of `checkValidSpawn` asks for it), and the collision check asked the block at the spawn position for its shape one block higher | Spacing (or a spawner) and then the 60% roll; the shape is taken at the position (`Plant.checkValidSpawn`) |
| Plants are spawned from the biomes' AMBIENT lists, but their entity types were CREATURE, so they took the animals' mob cap and not the ambient one | Plant types are AMBIENT and keep spawning far from players as before; the Garden Shack's plants are an `ambient` spawn override (`PazEntities.registerPlant`, `SquadEntities`) |
| Head protection and blocking items without a break chance never wore on mobs (an All Star's Football Helmet, a mob's shield): `BlockingItemBreakChance` returned true for them with nothing applied | They wear like on players (`BlockingItemBreakChance.handle`) |
| The low-gravity mixin for Gnome Space (`EntityMixin`) was registered on the branch that added it but is missing from the merged 26.3 mixin config | Registered. A behaviour change: gravity there is a quarter of the usual, jumps reach about 3.5 blocks, projectiles and items fly farther |
| A Hero of the Garden reward list loaded from a save is the codec's immutable list; the Mailbox cleared it after ejecting the rewards and crashed the server ("Ticking block entity") | The list is always a mutable copy (`LivingEntityMixin.plantz$setWaveList`) |
| A second hero using a Mailbox while it was still ejecting replaced its reward list without resetting the position, and both players lost rewards; an unload during the ejection lost the rest (the effect is already gone) | One hero at a time; the rewards still to come are saved with the Mailbox |
| The saved copy of a plant worn on a player's head was taken when it was put on and never refreshed: a relog brought back its health, sun and broken pumpkin armor. The plant was also saved in the chunk, so after a crash it came back twice | The copy is refreshed whenever the wearer is saved; a plant on a player's head is not saved in the chunk (`Plant.wearerSnapshot`, `Plant.shouldBeSaved`) |
| A Pirate Captain's ghost asked `isActiveInRaid()` inside `die()`, where health is 0, so it never joined the raid and the wave could be won while it was still around | It joins the raid if the captain was in one (`PirateCaptain.convertToGhost`) |
| A plant converted by lightning took its owner through `owner`, which resolves only an online owner: with the owner away the new plant was wild | The owner reference and the tame state are copied (`Plant.convertToPlantType`) |
| A respawn that keeps everything (leaving the End after the credits) re-added Hero of the Garden to the new player with an empty reward list, which the effect filled with plain waves: the boss bonus and the waves' own loot were lost | The list is copied to the new player (`fixes/HeroRewardsClone.kt`) |
| A Letter's author had no length limit in the save codec but 64 characters in the network codec, so a Letter given with a longer one kicked the client | 64 in both |
| Planting into a Pumpkin skipped the plant limit, and a failed spawn still counted as a success (sun and packet taken, nothing planted) | The limit applies; only a planted plant is a success (`pumpkinSeedInteraction`) |
| A Gardening Glove that broke from mining (it wears like a tool) lost the plant it held | The plant drops as its seed packet (`GardeningGloveItem.mineBlock`) |
| The Mailbox menu was always valid (`ContainerLevelAccess.NULL.evaluate` never runs its check): a modified client could keep sending mail from anywhere | The mailbox's own reach check, as the Collection Box menu has (`MailboxMenu.stillValid`) |
| With `plantCooldownEnabled` a glove move onto a Pumpkin or as a Coffee Bean put that plant's cooldown group on the glove for good | No planting cooldown on gloves (a glove move is not planting) |
| Blocking items sent back piercing projectiles, although vanilla shields let them through and the original's changelog says Block Projectile items do | Piercing arrows and peas pass (`EntityProjectileDeflectionMixin`) |
| The zombies' "walked into a plant" target goal searched every plant within the zombie's whole follow range, for every zombie every other tick, to find one touching its hitbox | It searches the hitbox only |
| A Pea asked whether it is on fire on the client too (fire rendering) and cast the level to `ServerLevel` there | No cast on the client |
| Blocking sent back every projectile, fireballs, potions, wind charges and pearls included | Only arrows, tridents and the mod's projectiles are sent back (`EntityProjectileDeflectionMixin`) |
| The knockback of a partly blocked hit was cancelled for every blocking item, other mods' included | Cancelled only for the mod's own blockers (`LivingEntityMixin.plantz$preventKnockbackWhileBlocking`) |
| A Watering Can with 1 water left gave a plant 2 | It gives what it has |
| A dispenser with no player within 64 blocks planted a wild plant, which fights players and plants | It plants nothing then (`SeedPacketItem.tryPlantFromDispenser`) |
| Taking sun out of a Solar Battery onto a slot ignored what the slot accepts: 64 sun went into the Letter's 1-item attachment slot and were sealed into the letter | Only what the slot takes (`SunBatteryItem`) |
| Every flag drew its cracks with breaker id 0, and a client keeps one crack per id: of several damaged flags only one showed cracks | Each flag has its own id (`FlagBlockEntity.crackId`) |
| Villagers fled every zombie of the `zombie_raider` tag, hypnotized ones and players' machines included | Not those (`VillagerHostilesSensorMixin`) |
| Every zombie outside `can_be_leader` lost vanilla's leader bonus, zombie villagers and zombified piglins included | Only the mod's own zombies lose it (`ZombieMixin.checkForLeader`) |
| A plant worn by a mob that left without it (through a portal, by converting, by despawning) kept its on-head state: no collisions but gravity again, so it fell through the world | After 2 seconds without its wearer it drops as its seed packet, and it does not fall while it waits (`Plant.tick`) |
| A dispenser skipped the plant limit, so a redstone clock planted without end | The owner's limit applies (`SeedPacketItem.tryPlantFromDispenser`) |
| A dispenser planted into a solid block in front of it (both branches of the spot check were the same position) | It needs a free spot |
| A wearer riding something is ticked through `tickPassenger`, so its plant lagged a tick behind it on the server | The plant follows riding wearers too (`ServerLevelMixin`) |
| `canBeAffected` (a check, asked on every potion cloud tick and before an effect exists) also resynced the effect flags and built a new paint map each time | No side effects there: adding, updating, removing and loading effects sync the flags |
| The frozen-pose cache compared entities with `Entity.equals`, i.e. by id, so a new entity with a reused id (another world) took a stale pose | Compared by identity (`LivingEntityRendererMixin`) |
| The Digger Zombie spawn rule cast the level to `ServerLevel` | Uses `ServerLevelAccessor.getLevel()` |
| A raid nobody was near went on: its waves ran out of time and the flag was lost while its area was not even loaded | The raid waits until a player is back (`ZombieRaid.tick`) |
| With no ground for zombies around the flag (a sky island) a raid never started its first wave and never ended | It is called off with a message after a few failed searches (`ZombieRaid.callOffWithoutSpawn`) |
| Zombies of a raid that had ended while they were unloaded stayed in the world for good | They vanish (`PazZombie`, `ZombieRaids.hasRaider`) |
| Winning a second raid before collecting the first one's rewards threw the first ones away | They add up (`RaidUtils.setPlayerRewards`) |
| A Mailbox could stay stuck throwing out rewards, and breaking it lost the mail and rewards still to come | It recovers by itself and drops them (`MailboxBlockEntity`) |
| A config file with a typo was silently replaced by the defaults | A copy is kept as `<name>.broken` (`PazConfig`) |
| Zombies retreating or vanishing at the end of a raid took the gear they had picked up from players with them | They drop it (`PazZombie.vanish`) |
| Loot tables used the old field names `conditions` / `functions`, which 26.3 ignores: a Brainz Alloy Door dropped two doors, the Gargantuar 1 Brainz Alloy instead of 18–25 (the original later made them brains), Super Brainz its alloy always instead of 70% of the time | `condition` / `modifier` |
| Plants shot zombies hypnotized to fight for them | They spare them, and shots fly through (`Plant.canAttack`, `PazProjectile`) |
| A plant's beam (Fume-shroom, Citron, Royal Sunflower) hurt villagers, pets and players in its way, and its kills counted for nobody | It hurts only monsters and its target; the plant is the killer (`BeamAttackGoal`) |
| Pults did not aim at a zombie behind a wall, though they throw over it: vanilla's target goal looks for new targets only in line of sight | They do when both stand under open sky (`PultTargetGoal`) |
| Explode-o-nut, the other exploding plants and Potato Mine could blow up twice; a pea lit by fire turned into two | Once; one fire pea |
| With `coopPlanting` off the plant limit was checked before the plant had an owner, so it never applied | The owner is set first (`SeedPacketItem`, `PlantUtils`, `PlantPotMinecart`) |
| A path to the target was searched for every tick by the zombies that keep their distance or follow a target, a full search each time when it could not be reached | Every 4–10 ticks (`NavigateToTargetGoal`) |
| On Hard a boss could call copies of itself as reinforcements and got vanilla's leader bonus to its health | Neither (`MachineReinforcements`, `ZombieMixin`) |
| The Balloon Zombie's look was replaced by the biome's; the Pirate Captain's ghost no longer went through walls after a reload; a Grave Digger summoned by a command left at once; the Gargantuar's Imp could start inside a wall | Fixed in `BrownCoat`, `PirateCaptainGhost`, `GraveDigger`, `Gargantuar` |
| A Disco Zombie and Baron Von Bats are meant to have at most three minions of their own, but none was ever counted: the goal got the list before it was made. A call that was cut off was the last one | The list is asked for each time; the call starts anew (`SummonMinionsGoal`) |
| A Door Shield made from an enchanted or named shield lost its enchantments and name; its recipe could not be sent to a client | Both kept; one shared recipe instance (`DoorShieldRecipe`) |
| The Lime Mailbox recipe gave another color; the Gardening Glove harvested things that are not crops; the Watering Can put out lava in protected areas | Fixed (`lime_mailbox.json`, `GardeningGloveItem`, `WateringCanItem`) |
| A worn plant was both saved with its player and dropped as a seed packet when the player left the game: endless seeds | Only saved (`PlantHeadAttachment.onWearerRemoved`) |
| A plant of a high tier lost health with every load of its chunk; its name showed the tier twice | The health is read once the tier has raised the maximum; the tier is named once (`Plant`) |
| The Almanac saved packets by their place in the list, so a new plant (an addon, an update) moved every packet to a wrong one | Saved by plant (`AlmanacMenu`) |
| A letter swapped in the hand with its screen open got a copy of the first letter's attachment | Only the letter the screen was opened on (`LetterMenu`) |
| Raid music reset the player's Music Frequency option | It leaves it alone (`RaidMusicManager`) |
| With another Almanac swapped into the hand while its screen was open, one player's packets came out of another's; a reader's old copy was saved over the owner's | The menu stays with the Almanac it was opened on and closes without it; a reader never saves (`AlmanacMenu`) |
| A dispenser put any number of plants into one Minecart with Plant Pot, and a plant refused by the limit stayed in it unseen | One plant to a cart; it gets in only when nothing refuses it (`SeedPacketItem.tryPlantFromDispenser`) |
| A skater moved away while grinding (an ender pearl, a command) was put back on the old rail | The grind ends (`RailGrinding.tick`) |
| The Lawn Mower cut plants in protected areas, in Adventure mode and with `mobGriefing` off, and also light blocks and structure voids | It asks the same permissions as its player, or as a mob when alone (`LawnMower.mowBlocks`, `lawn_mowable.json`) |
| Two plants could stand in one block when one of them was tall or wide: the box was cut around its middle | Cut from the feet; whole boxes count when planting (`clampSize`, `Plant.isInsideAnother`) |
| A plant planted into a Pumpkin took the Pumpkin's tier, and the Pumpkin's seed packet lost its own | Each keeps its own (`PlantUtils`, `Plant.pumpkinTier`) |
| Browncoats of a raid or called by another zombie were never babies | One in twenty, as everywhere (`PazZombieGroupData.babies`) |
| An Imp saved without its barrel by an older version got it back | The old field is read too (`Imp`) |
| Newspapers were made of any letter, and an item attached to it was lost | Of a blank letter only (`newspaper.json`) |
| A shot flew through a target whose box had come over it between two ticks: about one pea in ten through a standing zombie, one in five through one walking up | A target the shot is already inside counts as hit, once (`PazProjectile.alreadyInside`) |
| On the client a piercing needle did not remember whom it had pierced (`onHitEntity` stops there before it notes it): between two plants side by side it went back and forth within one tick for good, and the game froze | Everybody it has met is left out of the next search (`PazProjectile.stepMoveAndHit`) |
