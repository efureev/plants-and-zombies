# Eyeblossom Watcher

**Plant · support** · Sprout Squad

A pale flower with one big orange eye and a bud with a small one that looks wherever it likes. It sleeps by day, a closed grey bud. At night the eye opens, and no zombie in its sight stays hidden.

| | |
|---|---|
| Id | `sproutsquad:eyeblossom_watcher` |
| Health | 16 |
| Sun cost | 5 |
| Size | 0.7 × 1.1 blocks |
| Attack | none; zombies it sees within 12 blocks are Spotted: they take 20% more damage from every hit |
| At night | awake; sleeps by day under the open sky |
| Limit | 30 within 32 blocks |
| How to get | crafting: an eyeblossom, open or closed, and 5 sun → Eyeblossom Watcher seed packet; now and then from a [Poppy Rattle](poppy_rattle.md) at night; 4% drop of the [Bedsheet Ghost](bedsheet_ghost.md), sometimes from the [Scarecrow Lord](scarecrow_lord.md) and his crows; Night of the Bedsheets rewards; the vault of a [Crypt](../STRUCTURES.md#crypt); grows wild in pale gardens and graveyards |

## Abilities

- Every two seconds it looks around and marks everybody it sees: the zombies, and once it is tamed the other monsters too. The mark lasts 5 seconds, so it holds for as long as the zombie stays in sight.
- A Spotted zombie glows orange, and you see it through walls. The Watcher itself does not see through them.
- Spotted zombies take 20% more damage from plants, players and everything else. Several Watchers do not add up.
- While it watches somebody, the eye narrows to a slit.
- It does not mark hypnotized zombies, plants or machines built by players.

| | Look | |
|---|---|---|
| <img src="../../images/characters/eyeblossom_watcher.png" alt="" width="112"> | Eyeblossom Watcher | with nobody in sight |
| <img src="../../images/characters/eyeblossom_watcher_alert.png" alt="" width="112"> | Alert (`alert`) | watching a zombie |

## Interactions

- Seed packet recipe on the crafting table:

  | | | |
  |---|---|---|
  | Sun | Sun | Sun |
  | Sun | Eyeblossom | Sun |

- Sleeps by day like the mushrooms. In caves and under a roof it is awake; a [Coffee Bean](coffeebean.md) keeps it awake in the sun.
- Sees who is under the sheet of a [Bedsheet Ghost](bedsheet_ghost.md): plants stop a Spotted one, and the first hit lands.
- Sees which of the scarecrows is the [Scarecrow Lord](scarecrow_lord.md): his straw doubles do not glow.
- Best behind the shooters: it has little health, and the more plants shoot at what it marks, the more it is worth.

## Card

| | |
|---|---|
| Idea | the eyeblossom of the pale garden |
| Sketch | none; textures are drawn by `art/eyeblossom_watcher/draw_eyeblossom_watcher.py` |
| Status | in code |
