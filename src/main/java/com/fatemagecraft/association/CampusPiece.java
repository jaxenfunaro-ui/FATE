package com.fatemagecraft.association;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;

/**
 * The Clock Tower's campus (TYPE-MOON wiki, "Clock Tower": Campus). Canon: "Mystile, the Faculty of
 * General Fundamentals ... serves as the main academic building ... and has a similar appearance to
 * Big Ben"; the town "looks like a normal old university on the outside", "a juxtaposition of
 * contemporary and medieval architecture", with "over 40 student dormitories and over a hundred
 * research buildings and school structures", hidden by Bounded Fields (see {@link Campus}). The
 * wiki's Case Files still shows Big Ben among Westminster's Gothic ranges, which this follows:
 * Mystile a honey limestone shaft with vertical panelling and corner piers, a clock stage standing
 * proud under wide cornices, an arcaded belfry with gilt-tipped corner pinnacles, and a steep dark
 * spire with gilded dormers up to a gilt finial; the halls buttressed and pinnacled, with tall
 * lancets under dark slate roofs.
 * Gap-fills: the plan, the gatehouse, the dormitory range, the grounds (fountain, trees, hedges,
 * lamps, ivy) and the interiors. Mystile stands at the centre of a walled quad entered by the
 * gatehouse, a lecture hall to one side, the records hall of the Department of Policies to the
 * other, a dormitory range at the back, and behind Mystile a sealed shaft down toward the
 * Spiritual Tomb of Albion.
 */
public class CampusPiece extends ScatteredFeaturePiece {
    public static final int SIZE = 61, HEIGHT = 78;
    /** Mystile: 7 wide, its clock stage from STAGE up, the bell at BELL_Y (both from the quad's floor). */
    private static final int MID = SIZE / 2, T0 = MID - 3, T1 = MID + 3, STAGE = 42;
    public static final int BELL_Y = STAGE + 11;
    /** The halls run north to south from H0 to H1: the lecture hall (west), the records hall (east). */
    private static final int H0 = 20, H1 = 40, LECTURE0 = 8, LECTURE1 = 17, RECORDS0 = 43, RECORDS1 = 52;
    /** The sealed shaft's centre, the dormitory range, and the gatehouse's depth. */
    private static final int SHAFT = 45, DORM0 = 51, DORM1 = 57, GATE = 6;

    public CampusPiece(RandomSource random, int west, int north) {
        super(ModStructures.CAMPUS_PIECE.get(), west, 64, north, SIZE, HEIGHT, SIZE, getRandomHorizontalDirection(random));
    }

    /** Part of the town (see {@link CampusStructure}): its corner and ground fixed, its turn shared. */
    public CampusPiece(int x, int y, int z, Direction dir) {
        super(ModStructures.CAMPUS_PIECE.get(), x, y, z, SIZE, HEIGHT, SIZE, dir);
        fixed = true;
    }

    public CampusPiece(CompoundTag tag) {
        super(ModStructures.CAMPUS_PIECE.get(), tag);
        fixed = tag.getBooleanOr("Fixed", false);
    }

    /** Whether the ground was set by the town rather than averaged under the quad. */
    private boolean fixed;

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putBoolean("Fixed", fixed);
    }

    // ---- helpers (local facings; placeBlock mirrors and rotates them) ----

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

    private static BlockState slab(Block block, SlabType type) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private static BlockState pane(boolean alongZ) {
        BlockState p = b(Blocks.GLASS_PANE);
        return alongZ ? p.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true)
                : p.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
    }

    private static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    /** A fixed one-in-n scatter, the same in every chunk that builds the block. */
    private static boolean worn(int x, int y, int z, int n) {
        return Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, n) == 0;
    }

    /** The point at lateral offset {@code off} from the middle of Mystile's face {@code f} (north, south, west, east), {@code out} blocks proud of it. */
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
        if (!fixed && !updateAverageGroundHeight(l, bb, 0)) return;
        BlockState air = b(Blocks.AIR), stone = b(Blocks.STONE_BRICKS);

        // Level the quad: lawn over a stone footing, clear the air above.
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                fillColumnDown(l, stone, x, -1, z, bb);
                placeBlock(l, b(Blocks.GRASS_BLOCK), x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        grounds(l, bb);
        gatehouse(l, bb);
        mystile(l, bb);
        hall(l, bb, LECTURE0, LECTURE1, true);
        hall(l, bb, RECORDS0, RECORDS1, false);
        dormitory(l, bb);

        // The sealed shaft down toward Albion: a chiselled ring over iron bars and a dark stair.
        shell(l, bb, MID - 3, 0, SHAFT - 3, MID + 3, 0, SHAFT + 3, b(Blocks.CHISELED_STONE_BRICKS));
        fill(l, bb, MID - 2, -6, SHAFT - 2, MID + 2, -1, SHAFT + 2, air);
        fill(l, bb, MID - 2, 0, SHAFT - 2, MID + 2, 0, SHAFT + 2, b(Blocks.IRON_BARS));
        fill(l, bb, MID - 2, -7, SHAFT - 2, MID + 2, -7, SHAFT + 2, b(Blocks.DEEPSLATE_BRICKS));

        station(l, bb, MID, T1 - 2);
        station(l, bb, (RECORDS0 + RECORDS1) / 2 + 1, H1 - 1);
    }

    /** The walks, the wall with ivy, the fountain plaza, trees and hedges on the lawns, lamp posts. */
    private void grounds(WorldGenLevel l, BoundingBox bb) {
        BlockState path = b(Blocks.POLISHED_ANDESITE), gravel = b(Blocks.GRAVEL);
        // the gate to the fountain, round the plaza, on to Mystile, the shaft and the dormitory;
        // across from hall to hall; a gravel walk round the inside of the wall
        for (int x = 1; x < SIZE - 1; x++)
            for (int z = 1; z < SIZE - 1; z++) {
                boolean ring = x <= 2 || z <= 2 || x >= SIZE - 3 || z >= SIZE - 3;
                boolean main = Math.abs(x - MID) <= 1 && z < DORM0, cross = Math.abs(z - MID) <= 1 && x > LECTURE1 && x < RECORDS0;
                boolean plaza = Math.abs(x - MID) <= 4 && z >= 11 && z <= 19;
                if (main || cross || plaza) placeBlock(l, path, x, 0, z, bb);
                else if (ring) placeBlock(l, gravel, x, 0, z, bb);
            }
        BlockState base = b(Blocks.CUT_SANDSTONE), honey = b(Blocks.SMOOTH_SANDSTONE), cap = b(Blocks.CHISELED_SANDSTONE);
        for (int i = 0; i < SIZE; i++)
            for (int y = 1; y <= 3; y++) {
                BlockState s = y == 1 ? base : y == 3 ? cap : honey;
                placeBlock(l, s, i, y, 0, bb);
                placeBlock(l, s, i, y, SIZE - 1, bb);
                placeBlock(l, s, 0, y, i, bb);
                placeBlock(l, s, SIZE - 1, y, i, bb);
            }
        for (int i = 4; i < SIZE - 4; i++)
            if (worn(i, 2, 0, 5)) {
                fill(l, bb, 1, 1, i, 1, 2, i, b(Blocks.VINE).setValue(VineBlock.WEST, true));
                fill(l, bb, SIZE - 2, 1, i, SIZE - 2, 2, i, b(Blocks.VINE).setValue(VineBlock.EAST, true));
            }
        // the fountain: a basin, a column in the middle with a lamp on it
        int fz = 15;
        fill(l, bb, MID - 2, 1, fz - 2, MID + 2, 1, fz + 2, b(Blocks.CHISELED_STONE_BRICKS));
        fill(l, bb, MID - 1, 1, fz - 1, MID + 1, 1, fz + 1, b(Blocks.WATER));
        fill(l, bb, MID, 1, fz, MID, 3, fz, b(Blocks.STONE_BRICK_WALL));
        placeBlock(l, b(Blocks.LANTERN), MID, 4, fz, bb);
        // trees on the lawns, and box hedges along the walks to Mystile
        for (int[] t : new int[][]{{12, 12}, {21, 12}, {39, 12}, {48, 12}, {4, MID}, {SIZE - 5, MID}, {12, 46}, {48, 46}}) tree(l, bb, t[0], t[1]);
        BlockState hedge = b(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
        for (int z = 20; z <= 24; z++) {
            placeBlock(l, hedge, MID - 2, 1, z, bb);
            placeBlock(l, hedge, MID + 2, 1, z, bb);
        }
        for (int x = LECTURE1 + 1; x <= T0 - 1; x++) {
            placeBlock(l, hedge, x, 1, MID - 2, bb);
            placeBlock(l, hedge, SIZE - 1 - x, 1, MID - 2, bb);
        }
        // lamp posts (the contemporary half of the town)
        for (int[] p : new int[][]{{MID - 2, 9}, {MID + 2, 9}, {MID - 5, 11}, {MID + 5, 11}, {MID - 5, 19}, {MID + 5, 19},
                {MID - 2, 38}, {MID + 2, 38}, {MID - 2, 49}, {MID + 2, 49}}) {
            fill(l, bb, p[0], 1, p[1], p[0], 2, p[1], b(Blocks.DARK_OAK_FENCE));
            placeBlock(l, b(Blocks.LANTERN), p[0], 3, p[1], bb);
        }
    }

    /** A small oak: a trunk and a round crown of leaves that do not decay. */
    private void tree(WorldGenLevel l, BoundingBox bb, int x, int z) {
        BlockState leaves = b(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                for (int y = 4; y <= 7; y++) {
                    int r = y == 7 ? 1 : 2;
                    if (Math.abs(dx) <= r && Math.abs(dz) <= r && !(Math.abs(dx) == 2 && Math.abs(dz) == 2)) placeBlock(l, leaves, x + dx, y, z + dz, bb);
                }
        fill(l, bb, x, 1, z, x, 5, z, b(Blocks.OAK_LOG));
    }

    /** The gatehouse in the north wall: an arched passage between two storeys of rooms, turrets at its outer corners. */
    private void gatehouse(WorldGenLevel l, BoundingBox bb) {
        BlockState honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE), chis = b(Blocks.CHISELED_SANDSTONE), air = b(Blocks.AIR);
        int x0 = MID - 8, x1 = MID + 8;
        shell(l, bb, x0, 1, 0, x1, 10, GATE, honey);
        shell(l, bb, x0, 1, 0, x1, 1, GATE, cut);
        fill(l, bb, x0 + 1, 5, 1, x1 - 1, 5, GATE - 1, b(Blocks.DARK_OAK_PLANKS));          // the upper floor
        fill(l, bb, x0, 10, 0, x1, 10, GATE, cut);
        for (int x = x0; x <= x1; x += 2) {                                                 // battlements
            placeBlock(l, chis, x, 11, 0, bb);
            placeBlock(l, chis, x, 11, GATE, bb);
        }
        // the passage, under pointed heads at both ends
        fill(l, bb, MID - 2, 0, 0, MID + 2, 0, GATE, b(Blocks.POLISHED_ANDESITE));
        fill(l, bb, MID - 3, 1, 1, MID - 3, 9, GATE - 1, honey);
        fill(l, bb, MID + 3, 1, 1, MID + 3, 9, GATE - 1, honey);
        fill(l, bb, MID - 2, 1, 0, MID + 2, 5, GATE, air);
        fill(l, bb, MID - 2, 6, 1, MID + 2, 7, GATE - 1, air);
        for (int z : new int[]{0, GATE}) {
            fill(l, bb, MID - 1, 6, z, MID + 1, 6, z, air);
            placeBlock(l, air, MID, 7, z, bb);
            placeBlock(l, stair(Blocks.SANDSTONE_STAIRS, Direction.WEST).setValue(StairBlock.HALF, Half.TOP), MID - 1, 7, z, bb);
            placeBlock(l, stair(Blocks.SANDSTONE_STAIRS, Direction.EAST).setValue(StairBlock.HALF, Half.TOP), MID + 1, 7, z, bb);
            placeBlock(l, chis, MID, 8, z, bb);
        }
        placeBlock(l, hanging(Blocks.LANTERN), MID, 7, GATE / 2, bb);
        // windows on both storeys and both faces, doors from the passage into the rooms
        for (int x : new int[]{MID - 6, MID - 5, MID + 5, MID + 6})
            for (int z : new int[]{0, GATE}) {
                fill(l, bb, x, 2, z, x, 3, z, pane(false));
                fill(l, bb, x, 7, z, x, 8, z, pane(false));
            }
        for (int x : new int[]{MID - 3, MID + 3}) fill(l, bb, x, 1, GATE / 2, x, 2, GATE / 2, air);
        // the turrets, crenellated
        for (int tx : new int[]{x0 - 1, x1 - 1}) {
            fill(l, bb, tx, 1, 0, tx + 2, 13, 2, cut);
            for (int dx = 0; dx <= 2; dx += 2)
                for (int dz = 0; dz <= 2; dz += 2) placeBlock(l, chis, tx + dx, 14, dz, bb);
        }
    }

    /**
     * Mystile, after Big Ben: a tall slim shaft, the clock stage high up, the belfry, pinnacles, the
     * spire; inside, a stair spiralling up the walls to the clock room and a ladder to the bell.
     */
    private void mystile(WorldGenLevel l, BoundingBox bb) {
        BlockState air = b(Blocks.AIR), honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE),
                chis = b(Blocks.CHISELED_SANDSTONE), floor = b(Blocks.DARK_OAK_PLANKS), gold = b(Blocks.GOLD_BLOCK);
        int shaftTop = STAGE - 1, stageTop = STAGE + 7, belfry = stageTop + 2, spire = BELL_Y + 2;
        // the shaft, on a plinth
        shell(l, bb, T0, 1, T0, T1, shaftTop, T1, honey);
        shell(l, bb, T0, 1, T0, T1, 2, T1, cut);
        fill(l, bb, T0 + 1, 1, T0 + 1, T1 - 1, shaftTop, T1 - 1, air);
        fill(l, bb, T0 + 1, 0, T0 + 1, T1 - 1, 0, T1 - 1, floor);
        // vertical panelling: mullion strips either side of the middle, lancets up all four faces
        for (int f = 0; f < 4; f++) {
            boolean alongZ = f >= 2;
            for (int off : new int[]{-1, 1}) {
                int[] p = face(f, off, 0);
                fill(l, bb, p[0], 3, p[1], p[0], shaftTop - 1, p[1], cut);
            }
            for (int off : new int[]{-2, 0, 2})
                for (int y = 6; y + 3 < shaftTop; y += 7) {
                    int[] p = face(f, off, 0);
                    fill(l, bb, p[0], y, p[1], p[0], y + 3, p[1], pane(alongZ));
                }
        }
        fill(l, bb, MID - 1, 1, T0, MID + 1, 4, T0, air);                                   // the door, facing the gate
        // the corner piers, up to gilt-tipped pinnacles beside the belfry
        for (int cx : new int[]{T0 - 1, T1 + 1})
            for (int cz : new int[]{T0 - 1, T1 + 1}) {
                int ix = cx < MID ? cx + 1 : cx - 1, iz = cz < MID ? cz + 1 : cz - 1;
                fill(l, bb, cx, 1, cz, cx, spire - 1, cz, cut);
                fill(l, bb, ix, 1, cz, ix, STAGE - 1, cz, cut);
                fill(l, bb, cx, 1, iz, cx, STAGE - 1, iz, cut);
                fill(l, bb, cx, spire, cz, cx, spire + 2, cz, b(Blocks.SANDSTONE_WALL));
                placeBlock(l, gold, cx, spire + 3, cz, bb);
            }
        // the clock stage, standing proud of the shaft between wide cornices
        fill(l, bb, T0 - 1, STAGE, T0 - 1, T1 + 1, stageTop, T1 + 1, honey);
        fill(l, bb, T0 + 1, STAGE, T0 + 1, T1 - 1, stageTop, T1 - 1, air);
        fill(l, bb, T0 - 2, STAGE - 1, T0 - 2, T1 + 2, STAGE - 1, T1 + 2, chis);
        fill(l, bb, T0 - 2, stageTop + 1, T0 - 2, T1 + 2, stageTop + 1, T1 + 2, chis);
        for (int cx : new int[]{T0 - 1, T1 + 1})
            for (int cz : new int[]{T0 - 1, T1 + 1}) fill(l, bb, cx, STAGE, cz, cx, stageTop, cz, cut);
        BlockState face = b(Blocks.CONCRETE.pick(DyeColor.WHITE)), hand = b(Blocks.CONCRETE.pick(DyeColor.BLACK));
        for (int a = -3; a <= 3; a++)
            for (int c = -3; c <= 3; c++) {
                boolean edge = Math.max(Math.abs(a), Math.abs(c)) == 3;
                boolean hands = (a == 0 && c >= 0) || (c == 0 && a >= 0 && a <= 2);
                BlockState s = edge ? gold : hands ? hand : face;
                for (int f = 0; f < 4; f++) {
                    int[] p = face(f, a, 2);
                    placeBlock(l, s, p[0], STAGE + 3 + c, p[1], bb);
                }
            }
        // the belfry: an arcade on each face, the bell hung inside
        fill(l, bb, T0, belfry, T0, T1, BELL_Y + 1, T1, honey);
        fill(l, bb, T0 + 1, belfry, T0 + 1, T1 - 1, BELL_Y, T1 - 1, air);
        for (int f = 0; f < 4; f++)
            for (int off : new int[]{-2, 0, 2}) {
                int[] p = face(f, off, 0);
                fill(l, bb, p[0], belfry, p[1], p[0], belfry + 1, p[1], air);
            }
        placeBlock(l, b(Blocks.BELL).setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), MID, BELL_Y, MID, bb);
        fill(l, bb, T0, BELL_Y + 1, T0, T1, BELL_Y + 1, T1, chis);
        // the spire: steep dark steps, each topped by a ring of stairs, gilded dormers on the first,
        // then the needle and the gilt finial
        for (int i = 0; i < 3; i++) {
            int lo = T0 + i, hi = T1 - i, y = spire + 4 * i;
            fill(l, bb, lo, y, lo, hi, y + 3, hi, b(Blocks.DEEPSLATE_TILES));
            for (int k = lo; k <= hi; k++) {
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH), k, y + 3, lo, bb);
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH), k, y + 3, hi, bb);
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST), lo, y + 3, k, bb);
                placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST), hi, y + 3, k, bb);
            }
        }
        for (int f = 0; f < 4; f++) {
            int[] p = face(f, 0, 0);
            placeBlock(l, b(Blocks.DEEPSLATE_TILES), p[0], spire + 4, p[1], bb);
            placeBlock(l, b(Blocks.DEEPSLATE_TILE_WALL), p[0], spire + 5, p[1], bb);
            placeBlock(l, gold, p[0], spire + 6, p[1], bb);
        }
        fill(l, bb, MID, spire + 12, MID, MID, spire + 19, MID, b(Blocks.POLISHED_BLACKSTONE_WALL));
        fill(l, bb, MID, spire + 20, MID, MID, spire + 21, MID, gold);

        // inside: the registry on the ground floor (carpet, desk, the clerk behind it, a lamp on a chain)
        fill(l, bb, MID - 1, 1, MID - 1, MID + 1, 1, MID + 1, b(Blocks.CARPET.pick(DyeColor.RED)));
        fill(l, bb, MID - 1, 1, MID, MID + 1, 1, MID, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        fill(l, bb, MID, 20, MID, MID, shaftTop, MID, b(Blocks.IRON_CHAIN));
        placeBlock(l, hanging(Blocks.LANTERN), MID, 19, MID, bb);
        // a stair spiralling up round the walls, from beside the door to the clock room
        int[][] ring = new int[16][];
        int n = 0;
        ring[n++] = new int[]{T1 - 1, T0 + 1};
        for (int z = T0 + 2; z <= T1 - 1; z++) ring[n++] = new int[]{T1 - 1, z};
        for (int x = T1 - 2; x >= T0 + 1; x--) ring[n++] = new int[]{x, T1 - 1};
        for (int z = T1 - 2; z >= T0 + 1; z--) ring[n++] = new int[]{T0 + 1, z};
        for (int x = T0 + 2; x <= T1 - 2; x++) ring[n++] = new int[]{x, T0 + 1};
        for (int k = 0; k < shaftTop - 1; k++) {
            int[] c = ring[k % 16], to = ring[(k + 1) % 16];
            Direction up = Direction.getApproximateNearest(to[0] - c[0], 0, to[1] - c[1]);
            placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, up), c[0], 1 + k, c[1], bb);
        }
        // the clock room: its floor over the stair's top, a lamp, a ladder up to the bell
        fill(l, bb, T0 + 1, STAGE - 1, T0 + 1, T1 - 1, STAGE - 1, T1 - 1, floor);
        for (int k = shaftTop - 5; k < shaftTop - 1; k++) placeBlock(l, air, ring[k % 16][0], STAGE - 1, ring[k % 16][1], bb);
        placeBlock(l, hanging(Blocks.LANTERN), MID, stageTop, MID, bb);
        fill(l, bb, T0 + 1, STAGE, T1 - 1, T0 + 1, stageTop + 1, T1 - 1, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.EAST));
    }

    /**
     * A buttressed Gothic hall from x0 to x1: pinnacles, a parapet, lancets and gable windows,
     * a slate roof with a flèche, lamps inside. The lecture hall gets a dais, a blackboard and
     * benches; the records hall its stacks and a desk.
     */
    private void hall(WorldGenLevel l, BoundingBox bb, int x0, int x1, boolean lecture) {
        BlockState air = b(Blocks.AIR), honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE),
                floor = b(Blocks.DARK_OAK_PLANKS), pinnacle = b(Blocks.SANDSTONE_WALL);
        shell(l, bb, x0, 1, H0, x1, 8, H1, honey);
        shell(l, bb, x0, 1, H0, x1, 1, H1, cut);
        fill(l, bb, x0 + 1, 0, H0 + 1, x1 - 1, 0, H1 - 1, floor);
        for (int z = H0; z <= H1; z += 4)
            for (int x : new int[]{x0 - 1, x1 + 1}) {
                fill(l, bb, x, 1, z, x, 7, z, cut);
                fill(l, bb, x, 8, z, x, 10, z, pinnacle);
            }
        for (int z = H0; z <= H1; z += 2) {
            placeBlock(l, cut, x0, 9, z, bb);
            placeBlock(l, cut, x1, 9, z, bb);
        }
        int half = (x1 - x0 - 2) / 2;
        for (int i = 0; i <= half; i++) {
            fill(l, bb, x0 + 1 + i, 9 + i, H0, x0 + 1 + i, 9 + i, H1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
            fill(l, bb, x1 - 1 - i, 9 + i, H0, x1 - 1 - i, 9 + i, H1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
            if (x0 + 2 + i <= x1 - 2 - i) {
                fill(l, bb, x0 + 2 + i, 9 + i, H0, x1 - 2 - i, 9 + i, H0, honey);
                fill(l, bb, x0 + 2 + i, 9 + i, H1, x1 - 2 - i, 9 + i, H1, honey);
            }
        }
        int cx = (x0 + x1) / 2;
        fill(l, bb, cx, 9 + half + 1, MID, cx + 1, 9 + half + 3, MID, b(Blocks.POLISHED_BLACKSTONE_WALL));
        // two-light lancets between the buttresses, each under a hood mould; a sloped plinth along the walls
        for (int z : new int[]{H0 + 2, H0 + 6, H1 - 6, H1 - 2}) {
            fill(l, bb, x0, 2, z, x0, 6, z + 1, pane(true));
            fill(l, bb, x1, 2, z, x1, 6, z + 1, pane(true));
            fill(l, bb, x0 - 1, 7, z, x0 - 1, 7, z + 1, stair(Blocks.SANDSTONE_STAIRS, Direction.EAST).setValue(StairBlock.HALF, Half.TOP));
            fill(l, bb, x1 + 1, 7, z, x1 + 1, 7, z + 1, stair(Blocks.SANDSTONE_STAIRS, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
        }
        for (int z = H0 + 1; z < H1; z++) {
            if (z % 4 == 0 || Math.abs(z - MID) <= 1) continue;
            placeBlock(l, stair(Blocks.SANDSTONE_STAIRS, Direction.EAST), x0 - 1, 1, z, bb);
            placeBlock(l, stair(Blocks.SANDSTONE_STAIRS, Direction.WEST), x1 + 1, 1, z, bb);
        }
        for (int z : new int[]{H0, H1}) fill(l, bb, cx, 3, z, cx + 1, 8, z, pane(false));
        for (int z = H0 + 3; z <= H1 - 3; z += 5)
            for (int x : new int[]{x0 + 1, x1 - 1}) placeBlock(l, hanging(Blocks.LANTERN), x, 8, z, bb);
        int door = lecture ? x1 : x0;                                                        // the door onto the quad
        fill(l, bb, door, 1, MID - 1, door, 3, MID + 1, air);
        if (lecture) {
            // the dais and the blackboard at the far wall, the lectern, benches facing them
            fill(l, bb, x0 + 1, 1, MID - 4, x0 + 2, 1, MID + 4, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            fill(l, bb, x0 + 1, 2, MID - 3, x0 + 1, 4, MID + 3, b(Blocks.POLISHED_BLACKSTONE));
            placeBlock(l, b(Blocks.LECTERN).setValue(net.minecraft.world.level.block.LecternBlock.FACING, Direction.EAST), x0 + 2, 1, MID, bb);
            BlockState bench = stair(Blocks.SPRUCE_STAIRS, Direction.EAST);
            for (int z = H0 + 2; z <= H1 - 2; z += 2)
                for (int x = x0 + 4; x <= x1 - 2; x += 2) if (Math.abs(z - MID) > 1) placeBlock(l, bench, x, 1, z, bb);
        } else {
            // the stacks: two along the walls, two back to back down the middle, a desk at the end
            for (int z = H0 + 2; z <= H1 - 2; z++) {
                if (Math.abs(z - MID) <= 2) continue;
                fill(l, bb, x0 + 2, 1, z, x0 + 2, 4, z, b(Blocks.BOOKSHELF));
                fill(l, bb, x1 - 2, 1, z, x1 - 2, 4, z, b(Blocks.BOOKSHELF));
                if (z <= H1 - 5) fill(l, bb, cx, 1, z, cx + 1, 4, z, b(Blocks.BOOKSHELF));
            }
            fill(l, bb, cx - 1, 1, H1 - 2, cx + 2, 1, H1 - 2, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        }
    }

    /** The dormitory range at the back of the quad: two storeys of beds under a slate roof with chimneys, ivy on its face. */
    private void dormitory(WorldGenLevel l, BoundingBox bb) {
        BlockState honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE), floor = b(Blocks.DARK_OAK_PLANKS);
        int x0 = 6, x1 = SIZE - 7;
        shell(l, bb, x0, 1, DORM0, x1, 9, DORM1, honey);
        shell(l, bb, x0, 1, DORM0, x1, 1, DORM1, cut);
        fill(l, bb, x0 + 1, 0, DORM0 + 1, x1 - 1, 0, DORM1 - 1, floor);
        fill(l, bb, x0, 5, DORM0, x1, 5, DORM1, cut);                                         // the floor band outside
        fill(l, bb, x0 + 1, 5, DORM0 + 1, x1 - 1, 5, DORM1 - 1, floor);                       // and the upper floor inside
        for (int i = 0; i < 4; i++) {
            fill(l, bb, x0, 10 + i, DORM0 + i, x1, 10 + i, DORM0 + i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
            fill(l, bb, x0, 10 + i, DORM1 - i, x1, 10 + i, DORM1 - i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
            for (int x : new int[]{x0, x1}) fill(l, bb, x, 10 + i, DORM0 + 1 + i, x, 10 + i, DORM1 - 1 - i, honey);
        }
        fill(l, bb, x0, 13, DORM0 + 3, x1, 13, DORM0 + 3, b(Blocks.DEEPSLATE_TILES));
        for (int x = x0 + 6; x < x1; x += 12) fill(l, bb, x, 13, DORM0 + 3, x, 15, DORM0 + 3, b(Blocks.BRICKS));   // chimneys
        // windows on both storeys and both faces, the door in the middle, ivy
        for (int x = x0 + 2; x <= x1 - 2; x += 4)
            for (int z : new int[]{DORM0, DORM1}) {
                fill(l, bb, x, 2, z, x, 3, z, pane(false));
                fill(l, bb, x, 7, z, x, 8, z, pane(false));
            }
        BlockState door = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, Direction.NORTH);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), MID, 1, DORM0, bb);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), MID, 2, DORM0, bb);
        for (int x = x0 + 1; x < x1; x++)
            if (worn(x, 4, DORM0, 4) && Math.abs(x - MID) > 1) fill(l, bb, x, 2, DORM0 - 1, x, 6, DORM0 - 1, b(Blocks.VINE).setValue(VineBlock.SOUTH, true));
        // dormers in the front slope of the roof, an oriel over the door
        for (int x = x0 + 4; x <= x1 - 6; x += 8) {
            if (Math.abs(x + 1 - MID) <= 2) continue;
            fill(l, bb, x, 10, DORM0 + 1, x + 2, 11, DORM0 + 2, honey);
            fill(l, bb, x + 1, 10, DORM0 + 1, x + 1, 11, DORM0 + 1, pane(false));
            placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST), x, 12, DORM0 + 1, bb);
            placeBlock(l, b(Blocks.DEEPSLATE_TILES), x + 1, 12, DORM0 + 1, bb);
            placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST), x + 2, 12, DORM0 + 1, bb);
        }
        fill(l, bb, MID - 1, 5, DORM0 - 1, MID + 1, 5, DORM0 - 1, stair(Blocks.SANDSTONE_STAIRS, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
        fill(l, bb, MID - 1, 6, DORM0 - 1, MID + 1, 7, DORM0 - 1, pane(false));
        fill(l, bb, MID - 1, 8, DORM0 - 1, MID + 1, 8, DORM0 - 1, slab(Blocks.SANDSTONE_SLAB, SlabType.BOTTOM));
        fill(l, bb, MID - 1, 6, DORM0, MID + 1, 7, DORM0, b(Blocks.AIR));
        // the common room at the west end: a hearth, armchairs on a rug, shelves
        int room = x0 + 8;
        fill(l, bb, room, 1, DORM0 + 1, room, 4, DORM1 - 1, b(Blocks.DARK_OAK_PLANKS));
        fill(l, bb, room, 1, DORM0 + 2, room, 2, DORM0 + 2, b(Blocks.AIR));
        fill(l, bb, x0 + 2, 0, DORM0 + 2, room - 2, 0, DORM1 - 2, b(Blocks.CARPET.pick(DyeColor.GREEN)));
        placeBlock(l, b(Blocks.CAMPFIRE), x0 + 1, 1, (DORM0 + DORM1) / 2, bb);
        fill(l, bb, x0 + 1, 2, DORM0 + 2, x0 + 1, 2, DORM1 - 2, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
        for (int z : new int[]{DORM0 + 2, DORM1 - 2}) placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.EAST), x0 + 3, 1, z, bb);
        placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.EAST), x0 + 5, 1, (DORM0 + DORM1) / 2, bb);
        fill(l, bb, x0 + 2, 1, DORM1 - 1, room - 1, 3, DORM1 - 1, b(Blocks.BOOKSHELF));
        // beds along the back wall on both floors (past the common room below), lamps, a ladder up
        BlockState bed = b(Blocks.BED.pick(DyeColor.BLUE)).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        for (int y : new int[]{1, 6})
            for (int x = x0 + 2; x <= x1 - 2; x += 3) {
                if (Math.abs(x - MID) <= 1 || (y == 1 && x <= room)) continue;
                placeBlock(l, bed.setValue(BedBlock.PART, BedPart.FOOT), x, y, DORM1 - 2, bb);
                placeBlock(l, bed.setValue(BedBlock.PART, BedPart.HEAD), x, y, DORM1 - 1, bb);
            }
        for (int x = x0 + 4; x <= x1 - 4; x += 8) {
            placeBlock(l, hanging(Blocks.LANTERN), x, 4, DORM0 + 2, bb);
            placeBlock(l, hanging(Blocks.LANTERN), x, 10, DORM0 + 1, bb);
        }
        fill(l, bb, x0 + 1, 1, DORM0 + 1, x0 + 1, 5, DORM0 + 1, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.EAST));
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
