# Lantern Keeper

**Zombie · support** · Sprout Squad

The night watchman of the Graveyard, called out of bed in his nightcap, striped pyjamas and slippers. He sees badly, walks slowly and yawns, but whoever goes by his lantern knows the way and hurries.

| | |
|---|---|
| Id | `sproutsquad:lantern_keeper` |
| Health | 24 |
| Armor | 0 |
| Damage | 2 |
| Speed | 0.21; half of that without the lantern |
| Knockback resistance | 0.2 |
| Size | 0.6 × 1.95 blocks |
| Spawns | at night in `#sproutsquad:zombie/has_lantern_keeper` (the Graveyard): weight 12, alone; one in every [Crypt](../STRUCTURES.md#crypt), in the corridor before the trial |
| Raids | every regular wave from wave 4: one, later sometimes two; Night of the Bedsheets: 1–3 |
| Leader / boss | no |
| Drops | 8 %: Keeper's Lantern (`sproutsquad:keepers_lantern`); 4 %: seed packet of the [Firefly Buddy](firefly_buddy.md); both only if killed by a player or a plant |

## Abilities

- While the lantern burns, the other zombies within 8 blocks have Speed II. Several Keepers do not add up, and machines do not need a lantern.
- The fourth hit knocks the lantern out of his hand. In the dark he is lost: he walks at half speed, sees only 6 blocks far and forgets whom he was after. The others slow down 2 seconds later.
- Hypnotized, he lights the way for the zombies on your side and no longer for the rest.
- Shares the [traits of all mod zombies](browncoat.md#traits-of-all-mod-zombies).

| | Look | |
|---|---|---|
| <img src="../../images/characters/lantern_keeper.png" alt="" width="112"> | Lantern Keeper | half asleep |
| <img src="../../images/characters/lantern_keeper_lost.png" alt="" width="112"> | Lost (`lost`) | no lantern, wide awake |

## Interactions

- It is the number of hits that counts, not their strength: a [Repeater](repeater.md) or a [Needle Spruce](needle_spruce.md) puts out the lantern sooner than one heavy blow.
- The [Hypno Shroom](hypnoshroom.md) turns him into a helper for other hypnotized zombies.
- The Keeper's Lantern is a block: it hangs or stands like a vanilla lantern and is just as bright, with a green flame.

## Card

| | |
|---|---|
| Idea | a night watchman who would rather be asleep |
| Sketch | none; textures are drawn by `art/lantern_keeper/draw_lantern_keeper.py` |
| Status | in code |
