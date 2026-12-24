# Lawn Mower

<p align="center"><img src="../../images/characters/lawn_mower.png" alt="Lawn Mower" width="320"></p>

**Machine · last line of defence** · Plants & Zombies (original): the handle and redstone; Sprout Squad: the last-defence run

A one-shot last line of defence, as in the original game. It waits until a monster walks right up to its front, then drives straight ahead and mows down every monster in its way. Until then it is a mower like any other: push it by its handle to cut grass, or let redstone drive it.

| | |
|---|---|
| Id | `sproutsquad:lawn_mower` |
| Health | 40; every hit counts tenfold (it breaks from a hit of more than 4 damage or a few weaker ones in a row, in Creative from any) |
| Size | 0.8 × 0.6 blocks |
| Run | 0.4 blocks per tick (8 blocks/s), at most 40 blocks or 10 s |
| Damage | on the run 1000 to every monster it touches (40 to bosses); pushed or driven by redstone 4 per touch |
| Blueprint cost | 14 Brainz Alloy |
| How to get a blueprint | the reward letter for a Robo Army raid wave and the workshop chest of the [Robo Junkyard](../STRUCTURES.md#robo-junkyard) (1 chest in 10); Engineers never build or drop it, and there is no spawn egg |

## Abilities

- Built from a `sproutsquad:blueprint` for the Lawn Mower (14 `sproutsquad:brainz_alloy` in the inventory, none in Creative; one of the blueprint's 20 uses). It is placed with its handle towards the player, so it will drive in the direction the player was looking.
- Waiting: every quarter of a second it checks the spot right in front of it. A monster coming from behind or from the side does not start it.
- The run: it drives straight ahead, hits each monster on its path once, and disappears in a puff of smoke when it reaches a wall, 40 blocks or 10 seconds. It is used up after one run.
- Hits only monsters hostile to players, whichever way it moves. Players, plants, pets and other animals, creepers, neutral mobs (endermen, zombified piglins), hypnotized zombies and player-built machines are neither hit nor make it start.
- **By the handle**: hold use on its handle and walk, and it follows you, turning where you look; let go to stop. It climbs one-block steps, cuts grass, flowers, crops and other small plants in its way (they drop as if broken by hand) and hurts monsters it touches. While you hold it you use nothing else.
- **By redstone**: any signal next to it starts it, and it drives straight ahead for 8 s, mowing in the same way.
- Pushed or driven, it is not used up. Water breaks its engine: it takes damage while it runs there, and blows up.
- Does not move when bumped into, so it holds its spot while waiting and keeps its line while driving.
- Only a player breaks it (and water while it runs); monsters, fire and other damage do nothing (`/kill` and the void still remove it). A broken mower drops the Brainz Alloy it was built from, nothing in Creative.
- Nobody can take hold of a mower on its run.
- The run is not saved: a mower unloaded in the middle of a run is back to waiting after a reload.

## Two kinds

Unlike the other machines, the lawn mower has no hostile version: Engineer zombies build only the [Zombie Turret](zombie_turret.md), the [Electro Turret](electro_turret.md) and the [Zombie Drone](zombie_drone.md). Any mower placed from a blueprint fights for the players.

## Interactions

- Hostile Engineer machines and [Garden Gnomes](gnome.md) count as monsters and get mowed down.
- Bosses (the Ender Dragon, the Wither, raid bosses) take 40 damage instead of being killed outright.
- Brainz Alloy: shapeless recipe, 1 brain + 1 gold ingot + 1 copper ingot + 1 iron ingot → 1 alloy.
