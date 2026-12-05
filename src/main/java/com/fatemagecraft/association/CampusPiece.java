package com.fatemagecraft.association;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;

/**
 * The Clock Tower's campus (TYPE-MOON wiki, "Clock Tower": Campus). Canon: "Mystile, the Faculty of
 * General Fundamentals ... serves as the main academic building ... and has a similar appearance to
 * Big Ben"; the town "looks like a normal old university on the outside", "a juxtaposition of
 * contemporary and medieval architecture", hidden by Bounded Fields (see {@link Campus}). The
 * wiki's Case Files still shows Big Ben among Westminster's Gothic ranges, which this follows:
 * Mystile a honey limestone shaft with vertical panelling and corner piers, a wider clock stage
 * with white dials, an arcaded belfry with corner pinnacles, and a steep dark spire to a gilt
 * finial; the halls buttressed and pinnacled, with tall lancets under dark slate roofs.
 * Its plan is a gap-fill: Mystile at the centre of a walled quad, a lecture hall to one side, the
 * records hall of the Department of Policies to the other, and at the back a sealed shaft down
 * toward the Spiritual Tomb of Albion.
 */
public class CampusPiece extends ScatteredFeaturePiece {
    public static final int SIZE = 41, HEIGHT = 54;
    private static final int T0 = 16, T1 = 24, MID = 20;

    public CampusPiece(RandomSource random, int west, int north) {
        super(ModStructures.CAMPUS_PIECE.get(), west, 64, north, SIZE, HEIGHT, SIZE, getRandomHorizontalDirection(random));
    }

    public CampusPiece(CompoundTag tag) {
        super(ModStructures.CAMPUS_PIECE.get(), tag);
    }

    private void fill(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, s, s, false);
    }

    private void shell(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState wall) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, wall, Blocks.AIR.defaultBlockState(), false);
    }

    private static BlockState b(Block block) { return block.defaultBlockState(); }

    private static BlockState stair(Block block, Direction back) {
        return block.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    private static BlockState pane(boolean alongZ) {
        BlockState p = b(Blocks.GLASS_PANE);
        return alongZ ? p.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true)
                : p.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
    }

    /** The point at lateral offset {@code off} from the middle of the tower's face {@code f} (north, south, west, east), {@code out} blocks proud of it. */
    private static int[] face(int f, int off, int out) {
        return switch (f) {
            case 0 -> new int[]{MID + off, T0 - out};
            case 1 -> new int[]{MID + off, T1 + out};
            case 2 -> new int[]{T0 - out, MID + off};
            default -> new int[]{T1 + out, MID + off};
        };
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState air = b(Blocks.AIR), stone = b(Blocks.STONE_BRICKS), path = b(Blocks.POLISHED_ANDESITE), grass = b(Blocks.GRASS_BLOCK);

        // Level the quad: lawn over a stone footing, clear the air above, paths in a cross.
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                fillColumnDown(l, stone, x, -1, z, bb);
                placeBlock(l, Math.abs(x - MID) <= 1 || Math.abs(z - MID) <= 1 ? path : grass, x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        quad(l, bb);
        mystile(l, bb);
        halls(l, bb);

        // The sealed shaft down toward Albion: a chiselled ring over iron bars and a dark stair.
        BlockState ring = b(Blocks.CHISELED_STONE_BRICKS);
        shell(l, bb, MID - 3, 0, 31, MID + 3, 0, 37, ring);
        fill(l, bb, MID - 2, -6, 32, MID + 2, -1, 36, air);
        fill(l, bb, MID - 2, 0, 32, MID + 2, 0, 36, b(Blocks.IRON_BARS));
        fill(l, bb, MID - 2, -7, 32, MID + 2, -7, 36, b(Blocks.DEEPSLATE_BRICKS));

        station(l, bb, MID, T1 - 2);
        station(l, bb, 33, 28);
    }

    /** The wall round the quad in the same stone, the gate between pinnacled piers, lamps along the paths. */
    private void quad(WorldGenLevel l, BoundingBox bb) {
        BlockState base = b(Blocks.CUT_SANDSTONE), honey = b(Blocks.SMOOTH_SANDSTONE), cap = b(Blocks.CHISELED_SANDSTONE);
        for (int i = 0; i < SIZE; i++)
            for (int y = 1; y <= 3; y++) {
                BlockState s = y == 1 ? base : y == 3 ? cap : honey;
                if (Math.abs(i - MID) > 1) placeBlock(l, s, i, y, 0, bb);
                placeBlock(l, s, i, y, SIZE - 1, bb);
                placeBlock(l, s, 0, y, i, bb);
                placeBlock(l, s, SIZE - 1, y, i, bb);
            }
        for (int x : new int[]{MID - 2, MID + 2}) {
            fill(l, bb, x, 1, 0, x, 5, 0, base);
            fill(l, bb, x, 7, 0, x, 8, 0, b(Blocks.SANDSTONE_WALL));
        }
        fill(l, bb, MID - 2, 6, 0, MID + 2, 6, 0, cap);
        // lamp posts along the paths (the contemporary half of the town)
        for (int[] p : new int[][]{{MID - 2, 8}, {MID + 2, 8}, {MID - 2, 13}, {MID + 2, 13}, {MID - 2, 28}, {MID + 2, 28}}) {
            fill(l, bb, p[0], 1, p[1], p[0], 2, p[1], b(Blocks.DARK_OAK_FENCE));
            placeBlock(l, b(Blocks.LANTERN), p[0], 3, p[1], bb);
        }
    }

    /** Mystile, after Big Ben: shaft, clock stage, belfry, pinnacles, spire. */
    private void mystile(WorldGenLevel l, BoundingBox bb) {
        BlockState air = b(Blocks.AIR), honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE),
                chis = b(Blocks.CHISELED_SANDSTONE), floor = b(Blocks.DARK_OAK_PLANKS);
        // the shaft, on a plinth, its door facing the gate
        shell(l, bb, T0, 1, T0, T1, 33, T1, honey);
        shell(l, bb, T0, 1, T0, T1, 2, T1, cut);
        fill(l, bb, T0 + 1, 1, T0 + 1, T1 - 1, 24, T1 - 1, air);
        fill(l, bb, T0 + 1, 0, T0 + 1, T1 - 1, 0, T1 - 1, floor);
        // vertical panelling: mullion strips, narrow lancets between them, on all four faces
        for (int f = 0; f < 4; f++) {
            boolean alongZ = f >= 2;
            for (int off : new int[]{-3, -1, 1, 3}) {
                int[] p = face(f, off, 0);
                fill(l, bb, p[0], 3, p[1], p[0], 24, p[1], cut);
            }
            for (int off : new int[]{-2, 0, 2})
                for (int y = 6; y <= 20; y += 7) {
                    int[] p = face(f, off, 0);
                    fill(l, bb, p[0], y, p[1], p[0], y + 3, p[1], pane(alongZ));
                }
        }
        fill(l, bb, MID - 1, 1, T0, MID + 1, 4, T0, air);                         // the door
        // the corner piers, up to pinnacles above the belfry
        for (int cx : new int[]{T0 - 1, T1 + 1})
            for (int cz : new int[]{T0 - 1, T1 + 1}) {
                int ix = cx < MID ? cx + 1 : cx - 1, iz = cz < MID ? cz + 1 : cz - 1;
                fill(l, bb, cx, 1, cz, cx, 37, cz, cut);
                fill(l, bb, ix, 1, cz, ix, 33, cz, cut);
                fill(l, bb, cx, 1, iz, cx, 33, iz, cut);
                fill(l, bb, cx, 38, cz, cx, 40, cz, b(Blocks.SANDSTONE_WALL));
            }
        // string courses under and over the clock stage
        fill(l, bb, T0 - 1, 25, T0 - 1, T1 + 1, 25, T1 + 1, chis);
        fill(l, bb, T0 - 1, 33, T0 - 1, T1 + 1, 33, T1 + 1, chis);
        // the clock faces
        BlockState face = b(Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE)),
                hand = b(Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK)), rim = b(Blocks.GOLD_BLOCK);
        for (int a = -3; a <= 3; a++)
            for (int c = -3; c <= 3; c++) {
                boolean edge = Math.max(Math.abs(a), Math.abs(c)) == 3;
                boolean hands = (a == 0 && c >= 0) || (c == 0 && a >= 0 && a <= 2);
                BlockState s = edge ? rim : hands ? hand : face;
                for (int f = 0; f < 4; f++) {
                    int[] p = face(f, a, 1);
                    placeBlock(l, s, p[0], 29 + c, p[1], bb);
                }
            }
        // the belfry: an arcade on each face, the bell hung inside
        fill(l, bb, T0, 34, T0, T1, 37, T1, honey);
        fill(l, bb, T0 + 1, 34, T0 + 1, T1 - 1, 36, T1 - 1, air);
        for (int f = 0; f < 4; f++)
            for (int off : new int[]{-2, 0, 2}) {
                int[] p = face(f, off, 0);
                fill(l, bb, p[0], 34, p[1], p[0], 35, p[1], air);
            }
        placeBlock(l, b(Blocks.BELL).setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), MID, 36, MID, bb);
        fill(l, bb, T0, 37, T0, T1, 37, T1, chis);
        // the spire: steep dark steps, each topped by a ring of stairs, then the needle and the gilt finial
        for (int i = 0; i < 4; i++) {
            int lo = T0 + i, hi = T1 - i, y = 38 + 2 * i;
            fill(l, bb, lo, y, lo, hi, y + 1, hi, b(Blocks.DEEPSLATE_TILES));
            for (int k = lo; k <= hi; k++) {
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH), k, y + 1, lo, bb);
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH), k, y + 1, hi, bb);
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST), lo, y + 1, k, bb);
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST), hi, y + 1, k, bb);
            }
        }
        fill(l, bb, MID, 46, MID, MID, 49, MID, b(Blocks.POLISHED_BLACKSTONE_WALL));
        fill(l, bb, MID, 50, MID, MID, 51, MID, b(Blocks.GOLD_BLOCK));
        // inside: the registry desk, and the records along the walls
        BlockState desk = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP);
        fill(l, bb, MID - 2, 1, T1 - 3, MID + 2, 1, T1 - 3, desk);
        for (int z = T0 + 2; z <= T1 - 4; z++) {
            placeBlock(l, b(Blocks.BOOKSHELF), T0 + 1, 1, z, bb);
            placeBlock(l, b(Blocks.BOOKSHELF), T1 - 1, 1, z, bb);
        }
        for (int z : new int[]{T0 + 2, T1 - 2}) placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), MID, 6, z, bb);
        fill(l, bb, T0 + 1, 7, T0 + 1, T1 - 1, 7, T1 - 1, floor);   // a ceiling, so the lamps hang from something
    }

    /** The lecture hall (west) and the records hall of the Department of Policies (east): buttressed Gothic ranges. */
    private void halls(WorldGenLevel l, BoundingBox bb) {
        BlockState air = b(Blocks.AIR), honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE),
                floor = b(Blocks.DARK_OAK_PLANKS), pinnacle = b(Blocks.SANDSTONE_WALL);
        int z0 = 10, z1 = 30;
        for (int[] w : new int[][]{{3, 12}, {28, 37}}) {
            int x0 = w[0], x1 = w[1];
            shell(l, bb, x0, 1, z0, x1, 8, z1, honey);
            shell(l, bb, x0, 1, z0, x1, 1, z1, cut);
            fill(l, bb, x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, floor);
            // buttresses with pinnacles along both long sides, the parapet between them
            for (int z = z0; z <= z1; z += 4)
                for (int x : new int[]{x0 - 1, x1 + 1}) {
                    fill(l, bb, x, 1, z, x, 7, z, cut);
                    fill(l, bb, x, 8, z, x, 10, z, pinnacle);
                }
            for (int z = z0; z <= z1; z += 2) {
                placeBlock(l, cut, x0, 9, z, bb);
                placeBlock(l, cut, x1, 9, z, bb);
            }
            // the slate roof inside the parapet, its gables, a flèche on the ridge
            int half = (x1 - x0 - 2) / 2;
            for (int i = 0; i <= half; i++) {
                fill(l, bb, x0 + 1 + i, 9 + i, z0, x0 + 1 + i, 9 + i, z1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
                fill(l, bb, x1 - 1 - i, 9 + i, z0, x1 - 1 - i, 9 + i, z1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
                if (x0 + 2 + i <= x1 - 2 - i) {
                    fill(l, bb, x0 + 2 + i, 9 + i, z0, x1 - 2 - i, 9 + i, z0, honey);
                    fill(l, bb, x0 + 2 + i, 9 + i, z1, x1 - 2 - i, 9 + i, z1, honey);
                }
            }
            int cx = (x0 + x1) / 2;
            fill(l, bb, cx, 9 + half + 1, 20, cx + 1, 9 + half + 3, 20, b(Blocks.POLISHED_BLACKSTONE_WALL));
            // lancets down the long walls, a tall window in each gable
            for (int z : new int[]{12, 16, 24, 28}) {
                fill(l, bb, x0, 2, z, x0, 6, z, pane(true));
                fill(l, bb, x1, 2, z, x1, 6, z, pane(true));
            }
            for (int z : new int[]{z0, z1}) fill(l, bb, cx, 3, z, cx + 1, 8, z, pane(false));
            // lamps under the roof
            for (int z : new int[]{13, 18, 23, 27})
                for (int x : new int[]{x0 + 1, x1 - 1}) placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), x, 8, z, bb);
        }
        fill(l, bb, 12, 1, MID - 1, 12, 3, MID + 1, air);                            // doors onto the quad
        fill(l, bb, 28, 1, MID - 1, 28, 3, MID + 1, air);
        BlockState bench = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        for (int z = 12; z <= 28; z += 2)
            for (int x = 6; x <= 10; x += 2) if (Math.abs(z - MID) > 1) placeBlock(l, bench, x, 1, z, bb);
        placeBlock(l, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, Direction.EAST), 4, 1, MID, bb);
        for (int z = 12; z <= 28; z++)
            for (int x = 30; x <= 35; x += 5)
                if (Math.abs(z - MID) > 2) fill(l, bb, x, 1, z, x, 4, z, b(Blocks.BOOKSHELF));
        BlockState desk = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP);
        fill(l, bb, 32, 1, 27, 34, 1, 27, desk);
    }

    private void station(WorldGenLevel l, BoundingBox bb, int x, int z) {
        BlockPos pos = getWorldPos(x, 1, z);
        if (!bb.isInside(pos)) return;
        var clerk = ModEntities.ASSOCIATION_CLERK.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (clerk == null) return;
        clerk.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        l.addFreshEntity(clerk);
    }
}
