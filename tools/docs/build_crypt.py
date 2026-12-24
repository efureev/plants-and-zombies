#!/usr/bin/env python3
"""Builds the pieces of the Crypt (docs/<locale>/STRUCTURES.md): the structure templates
data/sproutsquad/structure/graveyard_crypt/*.nbt that the world generation puts together with jigsaw blocks,
by the template pools in data/sproutsquad/worldgen/template_pool/graveyard_crypt/.

Usage (needs Pillow and numpy, from sketch_structures.py), from the repository root:
    python3 tools/docs/build_crypt.py

How the pieces fit together:
    entrance -> entry corridor -> grave_hall -> deep corridor -> trial -> vault_room
                    |                 |                 |
             (a fork: a room)  two side corridors  (a fork: a room)         the rooms: ossuary, chapel or nook
There are entrances of three depths: the world generation takes the shallowest that keeps every room under the ground
(structures/BuriedJigsawStructure.kt). Every piece is a full box: floor at y = 0, its own walls and ceiling, so a crypt has no holes wherever it lies. A
passage is three blocks wide; its jigsaw block lies in the floor, in the middle, at the edge of the box, and turns
into floor. Corridors are 7 wide, so that the walls have room for niches. `cap` closes a passage where nothing fits.
The corridors come in one template per place in the row (entry, deep, side): a jigsaw block names the pool of the next
piece. The Crypt's GameTests (structures/CryptGameTests.kt) lay out hundreds of crypts and walk through them.
"""
import os
import sys

sys.path.insert(0, "tools/docs")
import pictures as P  # noqa: E402
import sketch_structures as SK  # noqa: E402

NAME = "graveyard_crypt"
BRICK, CHISELED = "sproutsquad:grave_bricks", "sproutsquad:chiseled_grave_bricks"
BASE, CEILING, FLOOR = "deepslate_bricks", "tuff_bricks", "polished_deepslate"
LOOT = f"sproutsquad:chests/{NAME}/corridor"
DEPTHS = {"entrance": 14, "entrance_deep": 26, "entrance_deepest": 38}  # the layers that lie in the ground's surface: `depth` in the structure
MIRROR = {"east": "west", "west": "east"}


class Piece(SK.Scene):
    """A scene with block entities, whose size is that of the finished box."""

    def __init__(self, width, height, length, seed):
        super().__init__(seed)
        self.size = (width, height, length)
        self.nbt = {}
        self.residents = []

    def box(self, wall=1):
        """Floor, ceiling and walls; the walls to the west and east are `wall` thick."""
        w, h, d = self.size
        self.fill(0, 0, 0, w - 1, h - 1, d - 1, BASE)
        self.fill(0, 2, 0, w - 1, h - 2, d - 1, BRICK)
        self.fill(0, h - 1, 0, w - 1, h - 1, d - 1, CEILING)
        self.floor(0, 0, w - 1, d - 1)
        self.clear(wall, 1, 1, w - 1 - wall, h - 2, d - 2)

    def floor(self, x0, z0, x1, z1):
        self.fill(x0, 0, z0, x1, 0, z1, FLOOR)
        self.fill(x0, 0, z0, x1, 0, z1, "deepslate_tiles", chance=0.25)

    def jigsaw(self, x, z, facing, pool=None, first=False):
        """A passage out to a piece of `pool`, or, without one, the way into this piece. The main way (first) is laid before the side ones."""
        self.put(x, 0, z, "jigsaw", orientation=facing + "_up")
        self.nbt[(x, 0, z)] = {
            "id": "minecraft:jigsaw", "joint": "rollable", "final_state": "minecraft:" + FLOOR,
            "name": f"sproutsquad:{NAME}/in" if pool is None else "minecraft:empty",
            "target": "minecraft:empty" if pool is None else f"sproutsquad:{NAME}/in",
            "pool": "minecraft:empty" if pool is None else f"sproutsquad:{NAME}/{pool}",
            "placement_priority": 10 if first else 0, "selection_priority": 10 if first else 0}

    def passage(self, x, z, facing, pool=None, first=False, arch=True, depth=1):
        """An opening three wide and three high with an arch, through a wall `depth` thick, and its jigsaw block at the edge."""
        along = facing in ("north", "south")
        inward = {"north": (0, 1), "south": (0, -1), "west": (1, 0), "east": (-1, 0)}[facing]
        for k in range(depth):
            cx, cz = x + inward[0] * k, z + inward[1] * k
            for side in (-1, 0, 1):
                sx, sz = (cx + side, cz) if along else (cx, cz + side)
                self.clear(sx, 1, sz, sx, 3, sz)
                if arch and side:
                    away = ("west" if side < 0 else "east") if along else ("north" if side < 0 else "south")
                    self.put(sx, 3, sz, "tuff_brick_stairs", half="top", facing=away, shape="straight", waterlogged="false")
        self.jigsaw(x, z, facing, pool, first)

    def chest(self, x, y, z, facing, kind="single", loot=LOOT):
        self.put(x, y, z, "chest", facing=facing, type=kind, waterlogged="false")
        self.nbt[(x, y, z)] = {"id": "minecraft:chest", **({"LootTable": loot} if loot else {})}

    def pot(self, x, y, z, facing="north"):
        self.put(x, y, z, "decorated_pot", facing=facing, cracked="false", waterlogged="false")
        self.nbt[(x, y, z)] = {"id": "minecraft:decorated_pot", "LootTable": "sproutsquad:chests/mausoleum_pot"}

    def candles(self, x, y, z, count):
        self.put(x, y, z, "candle", candles=count, lit="true", waterlogged="false")

    def niche(self, x, z, count, y=2):
        """Candles in a niche of a thick wall, at the height of the eyes when y is 2."""
        self.candles(x, y, z, count)

    def skull(self, x, y, z, rotation):
        self.put(x, y, z, "skeleton_skull", rotation=rotation, powered="false")

    def grave(self, x, z, facing, epitaph):
        """A gravestone by the wall, its plot in front of it, and an epitaph on the wall above."""
        step = 1 if facing == "east" else -1
        self.put(x, 1, z, "sproutsquad:gravestone", facing=facing, waterlogged="false")
        self.fill(x, 0, z, x + 2 * step, 0, z, "coarse_dirt")
        self.put(x + 2 * step, 0, z, "pale_moss_block")
        self.put(x, 2, z, "pale_oak_wall_sign", facing=facing, waterlogged="false")
        lines = [{"translate": f"structure.sproutsquad.{NAME}.epitaph{epitaph}.line{i}"} for i in (1, 2, 3, 4)]
        self.nbt[(x, 2, z)] = {"id": "minecraft:sign", "is_waxed": P.Byte(1), "front_text": {"messages": lines}}

    def resident(self, mob, x, y, z, yaw=180.0):
        """Somebody who lives here from the start and does not despawn: hardly any monster comes out in a crypt by itself."""
        self.residents.append((f"sproutsquad:{mob}", (x, y, z), yaw))

    def mirrored(self):
        """The same piece as in a mirror, west and east swapped: a corridor that turns the other way."""
        w = self.size[0]
        other = Piece(*self.size, seed=1)
        for (x, y, z), (block, props) in self.grid.items():
            props = dict(props)
            if "facing" in props:
                props["facing"] = MIRROR.get(props["facing"], props["facing"])
            if "orientation" in props:
                front, top = props["orientation"].split("_")
                props["orientation"] = MIRROR.get(front, front) + "_" + top
            other.grid[(w - 1 - x, y, z)] = (block, props)
        other.nbt = {(w - 1 - x, y, z): nbt for (x, y, z), nbt in self.nbt.items()}
        other.residents = [(mob, (w - 1 - x, y, z), -yaw) for mob, (x, y, z), yaw in self.residents]
        return other

    def write(self, path):
        self.connect()
        w, h, d = self.size
        palette, index, blocks = [], {}, []
        for x in range(w):
            for y in range(h):
                for z in range(d):
                    block, props = self.grid.get((x, y, z), ("minecraft:air", {}))
                    key = (block, tuple(sorted(props.items())))
                    if key not in index:
                        index[key] = len(palette)
                        palette.append({"id": block, **({"properties": dict(sorted(props.items()))} if props else {})})
                    entry = {"pos": [x, y, z], "state": index[key]}
                    if (x, y, z) in self.nbt:
                        entry["nbt"] = self.nbt[(x, y, z)]
                    blocks.append(entry)
        outside = [pos for pos in self.grid if not all(0 <= a < b for a, b in zip(pos, self.size))]
        if outside:
            raise SystemExit(f"{path}: blocks outside the box: {outside[:5]}")
        out = os.path.join(SK.STRUCTURE_DATA, NAME, path + ".nbt")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        entities = [{"pos": [x + 0.5, float(y), z + 0.5], "blockPos": [x, y, z],
                     "nbt": {"id": mob, "PersistenceRequired": P.Byte(1), "Rotation": [P.Float(yaw), P.Float(0.0)]}}
                    for mob, (x, y, z), yaw in self.residents]
        P.write_nbt(out, {"size": [w, h, d], "entities": entities, "blocks": blocks, "palette": palette, "DataVersion": SK.DATA_VERSION})
        print(out, f"{w}x{h}x{d}", len(palette), "states")


# ================================================================ the way down

def entrance(depth):
    """A pavilion on the ground and a winding stair around a core with candles, `depth` steps down: 14, or whole rounds of 12 more,
    so that the stair always comes out at the same side of the pavilion."""
    s = Piece(7, depth + 7, 7, 2)
    s.fill(0, 0, 0, 6, depth, 6, BRICK)
    s.fill(0, 0, 0, 6, 1, 6, BASE)
    s.floor(0, 0, 6, 6)
    s.clear(1, 1, 1, 5, depth, 5)
    s.fill(2, 1, 2, 4, depth - 1, 4, BRICK)
    for x, z in ((2, 2), (4, 2), (2, 4), (4, 4)):
        s.fill(x, 1, z, x, depth - 1, z, "deepslate_tiles")
    s.fill(3, 1, 3, 3, depth - 1, 3, BASE)

    ring = [(3, 5), (2, 5), (1, 5), (1, 4), (1, 3), (1, 2), (1, 1), (2, 1), (3, 1), (4, 1), (5, 1), (5, 2), (5, 3), (5, 4), (5, 5), (4, 5)]
    corners = {(1, 5), (1, 1), (5, 1), (5, 5)}
    heads = {(0, -1): "north", (0, 1): "south", (-1, 0): "west", (1, 0): "east"}
    niches = {(1, 3): (2, 3), (3, 1): (3, 2), (5, 3): (4, 3), (3, 5): (3, 4)}  # in the core, beside the middle step of a side
    s.candles(3, 2, 4, 4)
    height, i = 0, 0
    while height < depth:
        i += 1
        (px, pz), (x, z) = ring[(i - 1) % 16], ring[i % 16]
        if (x, z) in corners:
            s.put(x, height, z, "polished_tuff")
        else:
            height += 1
            s.put(x, height, z, "tuff_brick_stairs", half="bottom", facing=heads[(x - px, z - pz)], shape="straight", waterlogged="false")
        # the first round stands on the ground, the next steps are the ceiling of an alcove, the others hang over the round below
        bottom = 1 if i <= 10 else 4 if i <= 15 else height - 1
        if height > bottom:
            s.fill(x, bottom, z, x, height - 1, z, BASE)
        elif i > 15:
            s.put(x, height - 1, z, BASE)
        if (x, z) in niches and height + 2 < depth:
            nx, nz = niches[(x, z)]
            s.candles(nx, height + 2, nz, 4)
    # the alcove under the stair
    s.pot(5, 1, 2, "south"); s.skull(5, 1, 3, 12); s.put(5, 3, 4, "cobweb"); s.candles(5, 1, 5, 3)
    s.passage(3, 6, "south", "entry", first=True)

    # the pavilion: the floor around the stairwell, a low wall by it, pillars and a roof
    y = depth
    for x in range(7):
        for z in range(7):
            edge = x in (0, 6) or z in (0, 6)
            if edge or (x, z) in ((1, 1), (2, 1), (3, 1), (4, 1), (5, 1), (1, 2), (1, 3), (5, 2)) or 2 <= x <= 4 and 2 <= z <= 4:
                s.put(x, y, z, "polished_tuff" if (x + z) % 3 else "tuff_bricks")
    s.put(3, y, 3, "chiseled_tuff")
    for x, z in ((6, 2), (6, 3), (6, 4), (6, 5), (5, 6), (4, 6), (3, 6), (2, 6), (1, 6), (0, 5), (0, 4), (5, 2), (4, 3), (4, 4), (3, 4), (2, 4)):
        s.put(x, y + 1, z, "tuff_brick_wall")
    for x, z in ((0, 0), (6, 0), (0, 6), (6, 6)):
        s.fill(x, y + 1, z, x, y + 3, z, "chiseled_tuff_bricks")
    for ring_y, a, b in ((y + 4, 0, 6), (y + 5, 1, 5)):
        for k in range(a, b + 1):
            for x, z, facing in ((k, a, "south"), (k, b, "north"), (a, k, "east"), (b, k, "west")):
                s.put(x, ring_y, z, "tuff_brick_stairs", half="bottom", facing=facing, shape="straight", waterlogged="false")
    s.fill(2, y + 5, 2, 4, y + 5, 4, "polished_tuff")
    s.fill(2, y + 6, 2, 4, y + 6, 4, "tuff_brick_slab", type="bottom", waterlogged="false")
    s.put(3, y + 6, 3, CHISELED)
    s.put(3, y + 4, 3, "soul_lantern", hanging="true", waterlogged="false")
    return s


# ================================================================ corridors

def tunnel(length, seed):
    """Walls two thick with a passage of 3x4 between them, open at the north end."""
    s = Piece(7, 6, length, seed)
    s.box(wall=2)
    s.clear(2, 1, 0, 4, 4, 0)
    s.jigsaw(3, 0, "north")
    return s


def rib(s, z):
    """An arch across the passage on two chiselled stones."""
    s.put(2, 4, z, "tuff_brick_stairs", half="top", facing="west", shape="straight", waterlogged="false")
    s.put(4, 4, z, "tuff_brick_stairs", half="top", facing="east", shape="straight", waterlogged="false")
    s.put(1, 3, z, CHISELED); s.put(5, 3, z, CHISELED)


def straight(pool, kind):
    s = tunnel(9, {"straight": 3, "chest": 4, "fork": 5}[kind])
    s.clear(2, 1, 8, 4, 4, 8)
    s.jigsaw(3, 8, "south", pool, first=True)
    for z in (1, 7):
        rib(s, z)
    if kind == "straight":
        s.niche(1, 3, 4); s.niche(5, 5, 3)
        s.put(2, 4, 4, "cobweb"); s.put(4, 4, 6, "cobweb")
    if kind == "chest":
        s.clear(1, 1, 4, 1, 2, 4); s.chest(1, 1, 4, "east")
        s.put(1, 3, 4, CHISELED)
        s.niche(5, 4, 4); s.put(4, 4, 3, "cobweb"); s.put(2, 4, 5, "cobweb")
    if kind == "fork":
        s.passage(6, 4, "east", "chamber", depth=2)
        s.niche(1, 4, 4); s.put(2, 4, 3, "cobweb")
        s.put(1, 1, 6, "bone_block", axis="x")
    return s


def corner(pool):
    """Turns east. Its second arm is long enough for the room behind it to stand clear of the room before it."""
    s = Piece(7, 6, 10, 6)
    s.box(wall=2)
    s.fill(5, 1, 1, 6, 4, 8, BRICK); s.fill(5, 1, 1, 6, 1, 8, BASE)
    s.fill(2, 1, 8, 4, 4, 8, BRICK); s.fill(2, 1, 8, 4, 1, 8, BASE)
    s.clear(2, 1, 0, 4, 4, 0)
    s.clear(5, 1, 5, 6, 4, 7)
    s.jigsaw(3, 0, "north")
    s.jigsaw(6, 6, "east", pool, first=True)
    rib(s, 1)
    s.niche(1, 6, 3); s.niche(3, 8, 4); s.niche(1, 3, 2)
    s.put(2, 4, 7, "cobweb"); s.put(4, 4, 3, "cobweb")
    return s


# ================================================================ rooms

def grave_hall():
    s = Piece(13, 8, 15, 7)
    s.box()
    s.fill(5, 0, 1, 7, 0, 13, "polished_tuff"); s.fill(1, 0, 6, 11, 0, 8, "polished_tuff")
    s.fill(6, 0, 1, 6, 0, 13, "chiseled_tuff", chance=0.35)
    s.grave(1, 2, "east", 1); s.grave(1, 4, "east", 2); s.grave(11, 2, "west", 3); s.grave(11, 4, "west", 4)
    s.grave(1, 11, "east", 5); s.grave(11, 11, "west", 6)
    for x, z in ((4, 5), (8, 5), (4, 9), (8, 9)):
        s.put(x, 1, z, CHISELED); s.fill(x, 2, z, x, 5, z, BRICK); s.put(x, 6, z, CHISELED)
    for x, z, n in ((3, 5, 4), (9, 5, 3), (3, 9, 3), (9, 9, 4)):
        s.candles(x, 1, z, n)
    # two lanterns over the aisle: the epitaphs are there to be read
    for z in (4, 10):
        s.put(6, 6, z, "iron_chain", axis="y", waterlogged="false"); s.put(6, 5, z, "lantern", hanging="true", waterlogged="false")
    # beams from pillar to pillar
    for x in (4, 8):
        s.fill(x, 6, 1, x, 6, 13, "pale_oak_log", axis="z"); s.put(x, 6, 5, CHISELED); s.put(x, 6, 9, CHISELED)
    s.pot(1, 1, 13, "east"); s.pot(11, 1, 9, "west"); s.pot(11, 1, 13, "west")
    s.put(1, 1, 9, "bone_block", axis="y"); s.skull(1, 2, 9, 4)
    for x, y, z in ((1, 6, 1), (11, 6, 1), (1, 5, 13), (11, 6, 13), (5, 6, 1), (7, 6, 12)):
        s.put(x, y, z, "cobweb")
    s.passage(6, 0, "north"); s.passage(6, 14, "south", "deep", first=True)
    s.passage(12, 7, "east", "side"); s.passage(0, 7, "west", "side")
    return s


def trial():
    s = Piece(13, 8, 13, 8)
    s.box()
    s.fill(4, 0, 4, 8, 0, 8, "polished_tuff"); s.fill(5, 0, 5, 7, 0, 7, CHISELED)
    s.fill(5, 0, 1, 7, 0, 3, "polished_tuff"); s.fill(5, 0, 9, 7, 0, 11, "polished_tuff")
    s.put(6, 1, 6, "trial_spawner", trial_spawner_state="inactive", ominous="false")
    config = f"sproutsquad:{NAME}/ghosts"
    s.nbt[(6, 1, 6)] = {"id": "minecraft:trial_spawner", "normal_config": config, "ominous_config": config}
    for x, z in ((3, 3), (9, 3), (3, 9), (9, 9)):
        s.put(x, 1, z, CHISELED); s.fill(x, 2, z, x, 5, z, "polished_tuff"); s.put(x, 6, z, CHISELED)
    for x, z, n in ((1, 1, 4), (11, 1, 4), (1, 11, 4), (11, 11, 4), (1, 6, 3), (11, 6, 3), (4, 3, 3), (8, 3, 4), (4, 9, 4), (8, 9, 3)):
        s.candles(x, 1, z, n)
    for x, z in ((0, 3), (0, 9), (12, 3), (12, 9)):
        s.put(x, 3, z, CHISELED)
    for x, y, z in ((1, 6, 1), (11, 6, 11), (2, 6, 1), (11, 5, 1)):
        s.put(x, y, z, "cobweb")
    s.passage(6, 0, "north"); s.passage(6, 12, "south", "vault", first=True)
    return s


def vault_room():
    s = Piece(9, 7, 9, 9)
    s.box()
    s.fill(3, 0, 1, 5, 0, 7, "polished_tuff")
    s.passage(4, 0, "north", arch=False)
    s.fill(3, 1, 0, 3, 3, 0, "iron_bars"); s.fill(5, 1, 0, 5, 3, 0, "iron_bars")
    s.fill(3, 1, 6, 5, 1, 7, "tuff_brick_stairs", half="bottom", facing="south", shape="straight", waterlogged="false")
    s.fill(3, 1, 7, 5, 1, 7, "polished_tuff"); s.put(4, 1, 6, CHISELED)
    s.put(4, 2, 6, "vault", facing="north", vault_state="inactive", ominous="false")
    s.nbt[(4, 2, 6)] = {"id": "minecraft:vault", "config": {"key_item": {"id": "sproutsquad:crypt_key", "count": 1},
                                                            "loot_table": f"sproutsquad:chests/{NAME}/vault"}}
    s.chest(1, 1, 7, "north"); s.chest(7, 1, 7, "north")
    s.candles(3, 2, 7, 4); s.candles(5, 2, 7, 4); s.candles(1, 1, 4, 4); s.candles(7, 1, 4, 4)
    s.pot(1, 1, 1, "south"); s.pot(7, 1, 1, "south")
    for x in (2, 6):
        s.put(x, 4, 7, "purple_wall_banner", facing="north")
    s.put(4, 4, 8, CHISELED); s.put(0, 3, 4, CHISELED); s.put(8, 3, 4, CHISELED)
    s.put(1, 5, 1, "cobweb"); s.put(7, 5, 7, "cobweb")
    return s


def ossuary():
    """Shelves of bones with skulls and pots on them."""
    s = Piece(9, 7, 9, 10)
    s.box()
    for x in (1, 7):
        s.fill(x, 1, 2, x, 1, 7, "bone_block", axis="z")
        face, turn = ("east", 4) if x == 1 else ("west", 12)
        for z, what in zip(range(2, 8), "pspcsp" if x == 1 else "scpsps"):
            if what == "p":
                s.pot(x, 2, z, face)
            elif what == "s":
                s.skull(x, 2, z, turn)
            else:
                s.candles(x, 2, z, 3)
        s.fill(x, 4, 2, x, 4, 7, "pale_oak_slab", type="top", waterlogged="false")
    s.fill(3, 1, 7, 5, 1, 7, "bone_block", axis="x"); s.put(4, 2, 7, "bone_block", axis="y")
    s.skull(3, 2, 7, 0); s.skull(5, 2, 7, 0); s.skull(4, 3, 7, 0)
    s.candles(2, 1, 1, 2); s.candles(6, 1, 1, 2)
    s.resident("zombat", 3, 2, 4); s.resident("zombat", 5, 3, 5)
    s.put(1, 5, 1, "cobweb"); s.put(7, 5, 6, "cobweb"); s.put(2, 5, 7, "cobweb")
    s.passage(4, 0, "north")
    return s


def chapel():
    """Pews before a coffin on a plinth; jack-o'-lanterns shine behind the purple windows."""
    s = Piece(11, 7, 14, 11)
    s.box(wall=2)
    s.fill(2, 1, 12, 8, 5, 12, BRICK); s.fill(2, 1, 12, 8, 1, 12, BASE)
    s.fill(4, 0, 1, 6, 0, 11, "polished_tuff")
    for z in (3, 6, 9):
        for x, out, face in ((1, 0, "east"), (9, 10, "west")):
            s.fill(x, 2, z, x, 4, z, "purple_stained_glass")
            s.put(out, 3, z, "jack_o_lantern", facing=face)
            s.put(x, 5, z, CHISELED)
    for z in (3, 5, 7):
        for x in (2, 3, 7, 8):
            s.put(x, 1, z, "pale_oak_stairs", half="bottom", facing="north", shape="straight", waterlogged="false")
    s.fill(4, 1, 9, 6, 1, 9, "polished_tuff_slab", type="bottom", waterlogged="false")
    s.fill(4, 1, 10, 6, 1, 11, "polished_tuff")
    s.chest(5, 2, 10, "west", kind="right"); s.chest(5, 2, 11, "west", kind="left", loot=None)
    for z in (10, 11):
        s.put(4, 2, z, "dark_oak_trapdoor", facing="west", half="bottom", open="true", powered="false", waterlogged="false")
        s.put(6, 2, z, "dark_oak_trapdoor", facing="east", half="bottom", open="true", powered="false", waterlogged="false")
    for x, n in ((2, 4), (3, 2), (7, 3), (8, 4)):
        s.candles(x, 1, 10, n)
    s.put(5, 4, 12, CHISELED)
    s.resident("bedsheet_ghost", 5, 1, 7)
    for x in (3, 7):
        s.fill(x, 2, 12, x, 4, 12, "purple_stained_glass"); s.put(x, 3, 13, "jack_o_lantern", facing="north")
    s.put(2, 5, 1, "cobweb"); s.put(8, 5, 11, "cobweb")
    s.passage(5, 0, "north")
    return s


def nook():
    """The smallest room, for where the others do not fit: a chest in a niche."""
    s = Piece(7, 6, 3, 12)
    s.box(wall=2)
    s.clear(2, 1, 0, 4, 4, 0)
    s.chest(3, 1, 1, "north"); s.candles(2, 1, 1, 3); s.put(4, 4, 1, "cobweb")
    s.put(3, 3, 2, CHISELED)
    s.jigsaw(3, 0, "north")
    return s


def cap():
    """Walls up a passage that leads nowhere, with a sleeping face in the middle."""
    s = Piece(5, 6, 1, 13)
    s.fill(0, 0, 0, 4, 5, 0, BRICK); s.fill(0, 1, 0, 4, 1, 0, BASE); s.fill(0, 5, 0, 4, 5, 0, CEILING); s.floor(0, 0, 4, 0)
    s.put(2, 2, 0, CHISELED)
    s.jigsaw(2, 0, "north")
    return s


def main():
    pieces = {**{name: entrance(depth) for name, depth in DEPTHS.items()}, "grave_hall": grave_hall(), "trial": trial(), "vault_room": vault_room(),
              "ossuary": ossuary(), "chapel": chapel(), "nook": nook(), "cap": cap()}
    for role, pool in (("entry", "hall"), ("deep", "trial"), ("side", "chamber")):
        for kind in ("straight", "chest"):
            pieces[f"corridor/{role}_{kind}"] = straight(pool, kind)
        if role != "side":  # a side corridor that turned could end where no room fits
            pieces[f"corridor/{role}_corner_left"] = corner(pool)
            pieces[f"corridor/{role}_corner_right"] = corner(pool).mirrored()
            pieces[f"corridor/{role}_fork_left"] = straight(pool, "fork")
            pieces[f"corridor/{role}_fork_right"] = straight(pool, "fork").mirrored()
    for path, piece in pieces.items():
        if path.startswith("corridor/deep_"):  # the way to the trial has its watchman
            piece.resident("lantern_keeper", 3, 1, 4)
        piece.write(path)


if __name__ == "__main__":
    main()
