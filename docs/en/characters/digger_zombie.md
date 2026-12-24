# Digger Zombie

<p align="center"><img src="../../images/characters/digger_zombie.png" alt="Digger Zombie" width="320"></p>

**Zombie · tunneller** · Plants & Zombies (original)

A miner with an iron pickaxe that lives deep underground. From a distance it burrows into the ground and pops up close to its target, skipping walls and defences.

| | |
|---|---|
| Id | `sproutsquad:digger_zombie` |
| Health | 35 |
| Armor | 0 |
| Damage | 2 (base) |
| Speed | 0.225 |
| Knockback resistance | 0.2 |
| Size | 0.63 × 1.95 blocks |
| Spawns | in the dark below Y = 10 in `#sproutsquad:zombie/has_digger` (the [Browncoat](browncoat.md) biomes): weight 8, alone; and in `#sproutsquad:zombie/has_digger_alt` (cave biomes, `#c:is_underground`): weight 11, groups of 1–2; inside mineshafts at any height and light level; out of Gravestones (2 of 53 spawns) |
| Raids | regular waves from wave 4 |
| Leader / boss | no |
| Variants | Digger Zombie, Explorer Zombie |
| Drops | 8 %: [Cherry Bomb](cherrybomb.md) seed packet, if killed by a player or a plant |

## Abilities

- Digs through blocks in its way when its target cannot be reached on foot (a wall it can walk around is left alone): stone, dirt, sand, gravel, bricks and stone bricks, cobblestone, terracotta, concrete, glass, rails and plant pots (`#sproutsquad:digger_breakable`), about 1.5 s per block; the blocks drop as if mined with its pickaxe. It jumps 1-block steps instead of digging them and does not dig towards targets far above or below. Needs `mobGriefing`; claim protection mods can stop it (Sprout Squad).
- Tunnelling: when its target (in a raid without a target: the Plantz Flag) is 16–40 blocks away, it stops, sinks into the ground and after about 2 s resurfaces 78–93 % of the way there, on solid ground with room to stand. The whole move takes about 4 s.
- After a tunnel (and after spawning) it waits 16–20 s before the next one; it does not tunnel while in water.
- Carries an iron pickaxe that it never drops; does not pick up armour; breaks doors.
- Shares the [traits of all mod zombies](browncoat.md#traits-of-all-mod-zombies).

## Variants

| | Variant | Where |
|---|---|---|
| <img src="../../images/characters/digger_zombie.png" alt="" width="112"> | Digger Zombie | default |
| <img src="../../images/characters/digger_zombie_explorer.png" alt="" width="112"> | Explorer Zombie (`explorer`) | always in deserts and badlands (`#sproutsquad:zombie/has_browncoat_desert`); a looks-only variant |

## Interactions

- Walls between it and its target do not stop the tunnel: the exit point is chosen near the target, not along a path.
- Leader groups and Gravestones can also bring Digger Zombies to the surface.
