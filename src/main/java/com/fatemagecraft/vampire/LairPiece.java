package com.fatemagecraft.vampire;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import com.fatemagecraft.util.GroundedPiece;

import java.util.UUID;

/**
 * A Dead Apostle's lair (TYPE-MOON wiki, "Dead Apostle": Society): "most Dead Apostles choose their
 * hiding place close to or in a human city ... and built it into a strong castle. ... They also
 * prepare, deep within these castles, a coffin for themselves to sleep in"; the lairs are
 * "enshrouded by darkness". So: a small dark keep with four corner turrets, a parapet out on
 * corbels, tinted slits for windows and a portcullised gate; a great hall with the Dead standing in
 * it, lit only by soul fire, the lord's throne at its end; and down a stair the vaulted crypt where
 * the coffin lies, the lord who sleeps in it and its Ghouls. The lord is an unnamed Dead Apostle
 * (the user's choice). Canon shows no lair: the whole look (a European keep of deepslate and
 * blackstone, the throne, the hearth, the crypt's skulls and chains) is a gap-fill.
 * Local axes: x and z 0..14 (turrets at the corners, walls 1 and 13, inside 2..12), y up from the
 * hall floor (0; the crypt from -5 to -2, its floor -6), the gate on the z = 1 side.
 */
public class LairPiece extends GroundedPiece {
    public static final int SIZE = 15, HEIGHT = 11, CELLAR = 6;
    private static final int MID = SIZE / 2, LO = 1, HI = SIZE - 2;
    /** How far the lord and its brood stroll from their posts (out of the sun). */
    public static final int HOME = 4;
    private static final int[][] PILLARS = {{4, 4}, {10, 4}, {4, 10}, {10, 10}};

    public LairPiece(RandomSource random, int west, int north) {
        super(ModStructures.LAIR_PIECE.get(), west, 64, north, SIZE, HEIGHT, SIZE, getRandomHorizontalDirection(random));
    }

    public LairPiece(CompoundTag tag) {
        super(ModStructures.LAIR_PIECE.get(), tag);
    }

    /**
     * Three keeps, picked from the lair's position: the plan's deepslate, black blackstone, and a grey
     * stone keep gone to moss, since canon's Dead Apostles "make things appear not out of the
     * ordinary" (TYPE-MOON wiki, "Dead Apostle"). All three are gap-fills.
     */
    private static final java.util.List<java.util.Map<Block, Block>> KEEPS = java.util.List.of(java.util.Map.of(),
            java.util.Map.of(Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS,
                    Blocks.COBBLED_DEEPSLATE, Blocks.BLACKSTONE, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    Blocks.DEEPSLATE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_WALL),
            java.util.Map.of(Blocks.DEEPSLATE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
                    Blocks.COBBLED_DEEPSLATE, Blocks.MOSSY_STONE_BRICKS, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.STONE_BRICK_STAIRS,
                    Blocks.DEEPSLATE_BRICK_SLAB, Blocks.STONE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_WALL, Blocks.STONE_BRICK_WALL));

    @Override
    protected BlockState swap(BlockState s, int x, int y, int z) {
        return swap(s, KEEPS.get(variant(KEEPS.size())));
    }

    /** The lord's identity, the same from whichever chunk of the lair is built first, so its Dead know their sire. */
    public UUID lordId() {
        return Mth.createInsecureUUID(RandomSource.create(Mth.getSeed(boundingBox.minX(), 0, boundingBox.minZ())));
    }

    // ---- block helpers (local facings; placeBlock mirrors and rotates them) ----

    private void box(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, s, s, false);
    }

    private static BlockState b(Block block) { return block.defaultBlockState(); }

    private static BlockState stair(Block block, Direction back) {
        return block.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    private static BlockState upsideDown(Block block, Direction back) {
        return stair(block, back).setValue(StairBlock.HALF, Half.TOP);
    }

    /** Deepslate brick, cracked or cobbled here and there: the same in every chunk that builds it. */
    private static BlockState stone(int x, int y, int z) {
        int h = Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, 12);
        return b(h == 0 ? Blocks.COBBLED_DEEPSLATE : h < 3 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS);
    }

    private void masonry(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++) placeBlock(l, stone(x, y, z), x, y, z, bb);
    }

    /** The four sides' outer rows between the turrets: (x, z) of the i-th block along side s, and its inward facing. */
    private static int[] side(int s, int i) {
        return switch (s) {
            case 0 -> new int[]{i, 0};
            case 1 -> new int[]{i, SIZE - 1};
            case 2 -> new int[]{0, i};
            default -> new int[]{SIZE - 1, i};
        };
    }

    private static Direction inward(int s) {
        return switch (s) {
            case 0 -> Direction.SOUTH;
            case 1 -> Direction.NORTH;
            case 2 -> Direction.EAST;
            default -> Direction.WEST;
        };
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState air = b(Blocks.AIR);
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                fillColumnDown(l, b(Blocks.DEEPSLATE_BRICKS), x, -CELLAR - 1, z, bb);
                for (int y = 0; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        crypt(l, bb);
        keep(l, bb);
        hall(l, bb);

        int floor = -CELLAR + 1;
        UUID lord = lordId();
        BlockPos seat = getWorldPos(MID, floor, MID - 2);
        if (bb.isInside(seat)) {
            DeadApostle apostle = ModEntities.DEAD_APOSTLE.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
            if (apostle != null) {
                apostle.setUUID(lord);
                apostle.makeLord();
                apostle.setHomeTo(seat, HOME);   // it keeps to its crypt: the stair up no longer seals it in
                apostle.snapTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, 0, 0);
                l.addFreshEntity(apostle);
            }
        }
        for (int[] c : new int[][]{{3, 3}, {SIZE - 4, 3}, {3, SIZE - 4}, {SIZE - 4, SIZE - 4}}) minion(l, bb, ModEntities.THE_DEAD.get(), c[0], 0, c[1], lord);
        minion(l, bb, ModEntities.GHOUL.get(), SIZE - 4, floor, 3, lord);
        minion(l, bb, ModEntities.GHOUL.get(), 3, floor, SIZE - 4, lord);
    }

    /** The outside: walls, the sloped plinth, corbels and parapet, the turrets, the slits and the gate. */
    private void keep(WorldGenLevel l, BoundingBox bb) {
        BlockState air = b(Blocks.AIR);
        // the walls up to the roof, the roof itself (the hall's ceiling)
        for (int x = LO; x <= HI; x++)
            for (int z = LO; z <= HI; z++)
                if (x == LO || x == HI || z == LO || z == HI) masonry(l, bb, x, 0, z, x, 6, z);
        box(l, bb, LO + 1, 6, LO + 1, HI - 1, 6, HI - 1, b(Blocks.DEEPSLATE_TILES));
        // each side between the turrets: a sloped plinth, corbels, the parapet set out over them, crenels
        for (int s = 0; s < 4; s++) {
            Direction in = inward(s);
            for (int i = 3; i <= SIZE - 4; i++) {
                int[] p = side(s, i);
                placeBlock(l, stair(Blocks.DEEPSLATE_BRICK_STAIRS, in), p[0], 0, p[1], bb);
                placeBlock(l, upsideDown(Blocks.DEEPSLATE_BRICK_STAIRS, in), p[0], 5, p[1], bb);
                placeBlock(l, stone(p[0], 6, p[1]), p[0], 6, p[1], bb);
                placeBlock(l, stone(p[0], 7, p[1]), p[0], 7, p[1], bb);
                if (i % 2 == 1) placeBlock(l, stone(p[0], 8, p[1]), p[0], 8, p[1], bb);
            }
        }
        // the turrets, crenellated, a slit in each outer face
        for (int tx : new int[]{0, SIZE - 3})
            for (int tz : new int[]{0, SIZE - 3}) {
                masonry(l, bb, tx, 0, tz, tx + 2, 9, tz + 2);
                for (int dx = 0; dx <= 2; dx += 2)
                    for (int dz = 0; dz <= 2; dz += 2) placeBlock(l, stone(tx + dx, 10, tz + dz), tx + dx, 10, tz + dz, bb);
                int ox = tx == 0 ? 0 : SIZE - 1, oz = tz == 0 ? 0 : SIZE - 1;
                box(l, bb, ox, 4, tz + 1, ox, 5, tz + 1, b(Blocks.TINTED_GLASS));
                box(l, bb, tx + 1, 4, oz, tx + 1, 5, oz, b(Blocks.TINTED_GLASS));
            }
        // slits in the walls (no windows: the lair keeps its darkness)
        for (int i : new int[]{4, SIZE - 5}) {
            box(l, bb, LO, 2, i, LO, 3, i, b(Blocks.TINTED_GLASS));
            box(l, bb, HI, 2, i, HI, 3, i, b(Blocks.TINTED_GLASS));
            box(l, bb, i, 2, HI, i, 3, HI, b(Blocks.TINTED_GLASS));
        }
        // the gate: a pointed arch, the portcullis half raised, soul torches either side
        box(l, bb, MID - 1, 0, 0, MID + 1, 2, LO, air);
        placeBlock(l, air, MID, 3, LO, bb);
        placeBlock(l, upsideDown(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.WEST), MID - 1, 3, LO, bb);
        placeBlock(l, upsideDown(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST), MID + 1, 3, LO, bb);
        box(l, bb, MID - 1, 2, LO, MID + 1, 2, LO, b(Blocks.IRON_BARS));
        placeBlock(l, b(Blocks.IRON_BARS), MID, 3, LO, bb);
        for (int x : new int[]{MID - 2, MID + 2})
            placeBlock(l, b(Blocks.SOUL_WALL_TORCH).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), x, 2, 0, bb);
    }

    /** The great hall: beams on blackstone pillars, soul lanterns, a soul-fire hearth, the throne, the stair down. */
    private void hall(WorldGenLevel l, BoundingBox bb) {
        box(l, bb, LO + 1, -1, LO + 1, HI - 1, -1, HI - 1, b(Blocks.POLISHED_DEEPSLATE));
        for (int[] p : PILLARS) {
            box(l, bb, p[0], 0, p[1], p[0], 3, p[1], b(Blocks.POLISHED_BLACKSTONE_BRICKS));
            placeBlock(l, b(Blocks.CHISELED_POLISHED_BLACKSTONE), p[0], 4, p[1], bb);
        }
        BlockState beam = b(Blocks.DARK_OAK_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int z : new int[]{4, MID, 10}) box(l, bb, LO + 1, 5, z, HI - 1, 5, z, beam);
        for (int z : new int[]{4, 10}) hangingSoulLantern(l, bb, MID, 4, z);
        // the carpet up to the throne on its dais, under three red banners
        for (int z = LO + 1; z <= 10; z++) placeBlock(l, b(Blocks.CARPET.pick(DyeColor.RED)), MID, 0, z, bb);
        box(l, bb, MID - 2, 0, 11, MID + 2, 0, 12, b(Blocks.POLISHED_BLACKSTONE_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH), MID, 0, 12, bb);
        placeBlock(l, b(Blocks.POLISHED_BLACKSTONE_WALL), MID - 1, 0, 12, bb);
        placeBlock(l, b(Blocks.POLISHED_BLACKSTONE_WALL), MID + 1, 0, 12, bb);
        for (int x : new int[]{MID - 2, MID, MID + 2})
            placeBlock(l, b(Blocks.WALL_BANNER.pick(DyeColor.RED)).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), x, 3, 12, bb);
        // the hearth in the west wall, burning soul fire
        placeBlock(l, b(Blocks.SOUL_CAMPFIRE), LO + 1, 0, MID, bb);
        placeBlock(l, b(Blocks.DEEPSLATE_BRICKS), LO + 1, 0, MID - 1, bb);
        placeBlock(l, b(Blocks.DEEPSLATE_BRICKS), LO + 1, 0, MID + 1, bb);
        box(l, bb, LO + 1, 1, MID - 1, LO + 1, 1, MID + 1, upsideDown(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.WEST));
        // the stair down to the crypt along the east wall, railed at the top
        stairDown(l, bb);
        box(l, bb, HI - 2, 0, 5, HI - 2, 0, 8, b(Blocks.DARK_OAK_FENCE));
        for (int[] c : new int[][]{{3, 3}, {HI - 2, 3}, {3, HI - 2}, {HI - 2, HI - 2}}) placeBlock(l, b(Blocks.COBWEB), c[0], 4, c[1], bb);   // the hall's corners
    }

    private void stairDown(WorldGenLevel l, BoundingBox bb) {
        int x = HI - 1;
        box(l, bb, x, -1, 5, x, -1, 8, b(Blocks.AIR));
        for (int i = 0; i < 4; i++) {
            int z = 8 - i, y = -2 - i;
            placeBlock(l, stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.SOUTH), x, y, z, bb);
            box(l, bb, x, y + 1, z, x, -1, z, b(Blocks.AIR));
        }
    }

    private void hangingSoulLantern(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        placeBlock(l, b(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, true), x, y, z, bb);
    }

    /** The crypt: a vault on four pillars, the coffin on its dais among soul lanterns and candles, skulls in the niches. */
    private void crypt(WorldGenLevel l, BoundingBox bb) {
        int floor = -CELLAR + 1;
        for (int x = LO; x <= HI; x++)
            for (int z = LO; z <= HI; z++)
                if (x == LO || x == HI || z == LO || z == HI) masonry(l, bb, x, -CELLAR, z, x, -1, z);
        box(l, bb, LO, -CELLAR, LO, HI, -CELLAR, HI, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, LO + 1, floor, LO + 1, HI - 1, -2, HI - 1, b(Blocks.AIR));
        // the vault: each pillar fanning out in ribs under the ceiling
        for (int[] p : PILLARS) {
            box(l, bb, p[0], floor, p[1], p[0], -2, p[1], b(Blocks.POLISHED_DEEPSLATE));
            for (Direction d : Direction.Plane.HORIZONTAL)
                placeBlock(l, upsideDown(Blocks.POLISHED_DEEPSLATE_STAIRS, d.getOpposite()), p[0] + d.getStepX(), -2, p[1] + d.getStepZ(), bb);
        }
        // the coffin on its dais, a soul lantern at each end, candles at the corners
        box(l, bb, MID - 2, floor, MID - 1, MID + 2, floor, MID + 1, b(Blocks.POLISHED_BLACKSTONE_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        box(l, bb, MID - 1, floor, MID, MID + 1, floor, MID, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, MID - 1, floor + 1, MID, MID + 1, floor + 1, MID, b(Blocks.DARK_OAK_SLAB));
        placeBlock(l, b(Blocks.SOUL_LANTERN), MID - 2, floor, MID, bb);
        placeBlock(l, b(Blocks.SOUL_LANTERN), MID + 2, floor, MID, bb);
        BlockState candles = b(Blocks.CANDLE).setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true);
        for (int[] c : new int[][]{{MID - 2, MID - 1}, {MID + 2, MID - 1}, {MID - 2, MID + 1}, {MID + 2, MID + 1}})
            placeBlock(l, candles, c[0], floor, c[1], bb);
        // skulls in niches along the side walls, chains and a lantern from the vault, cobwebs
        for (int z = 3; z <= HI - 1; z += 3) {
            placeBlock(l, b(Blocks.SKELETON_SKULL), LO, -4, z, bb);
            placeBlock(l, b(Blocks.SKELETON_SKULL), HI, -4, z, bb);
        }
        placeBlock(l, b(Blocks.IRON_CHAIN), MID, -2, 10, bb);
        hangingSoulLantern(l, bb, MID, -3, 10);
        placeBlock(l, b(Blocks.IRON_CHAIN), MID, -2, 3, bb);
        hangingSoulLantern(l, bb, MID, -3, 3);
        for (int[] c : new int[][]{{2, 2}, {2, HI - 1}, {HI - 1, HI - 1}}) placeBlock(l, b(Blocks.COBWEB), c[0], -2, c[1], bb);
    }

    private void minion(WorldGenLevel l, BoundingBox bb, EntityType<? extends TheDead> type, int x, int y, int z, UUID lord) {
        BlockPos pos = getWorldPos(x, y, z);
        if (!bb.isInside(pos)) return;
        TheDead dead = type.create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (dead == null) return;
        dead.setSire(lord);
        dead.setPersistenceRequired();
        dead.setHomeTo(pos, HOME);
        dead.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        l.addFreshEntity(dead);
    }
}
