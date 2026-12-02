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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;

/**
 * The Clock Tower's campus (TYPE-MOON wiki, "Clock Tower": Campus). Canon: "Mystile, the Faculty of
 * General Fundamentals ... serves as the main academic building ... and has a similar appearance to
 * Big Ben"; the town "looks like a normal old university on the outside", "a juxtaposition of
 * contemporary and medieval architecture", hidden by Bounded Fields (see {@link Campus}). Its plan
 * is a gap-fill: Mystile's clock tower at the centre of a walled quad, a lecture hall to one side,
 * the records hall of the Department of Policies to the other, and at the back a sealed shaft down
 * toward the Spiritual Tomb of Albion.
 */
public class CampusPiece extends ScatteredFeaturePiece {
    public static final int SIZE = 41, HEIGHT = 46;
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

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState air = Blocks.AIR.defaultBlockState(), stone = Blocks.STONE_BRICKS.defaultBlockState(),
                pale = Blocks.SMOOTH_SANDSTONE.defaultBlockState(), trim = Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),
                path = Blocks.POLISHED_ANDESITE.defaultBlockState(), grass = Blocks.GRASS_BLOCK.defaultBlockState(),
                tile = Blocks.DEEPSLATE_TILES.defaultBlockState(), glass = Blocks.GLASS_PANE.defaultBlockState(),
                floor = Blocks.DARK_OAK_PLANKS.defaultBlockState();

        // Level the quad: lawn over a stone footing, clear the air above, paths in a cross.
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                fillColumnDown(l, stone, x, -1, z, bb);
                placeBlock(l, Math.abs(x - MID) <= 1 || Math.abs(z - MID) <= 1 ? path : grass, x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        // The wall round the quad, with the gate on the north side.
        for (int i = 0; i < SIZE; i++)
            for (int y = 1; y <= 3; y++) {
                BlockState s = y == 3 ? trim : stone;
                if (Math.abs(i - MID) > 1) placeBlock(l, s, i, y, 0, bb);
                placeBlock(l, s, i, y, SIZE - 1, bb);
                placeBlock(l, s, 0, y, i, bb);
                placeBlock(l, s, SIZE - 1, y, i, bb);
            }
        for (int x : new int[]{MID - 2, MID + 2}) fill(l, bb, x, 1, 0, x, 5, 0, Blocks.QUARTZ_PILLAR.defaultBlockState());
        fill(l, bb, MID - 2, 6, 0, MID + 2, 6, 0, trim);

        // Mystile: the clock tower, pale stone over a stone base, four clock faces, a tiled spire.
        shell(l, bb, T0, 1, T0, T1, 33, T1, pale);
        fill(l, bb, T0, 1, T0, T1, 2, T1, stone);
        shell(l, bb, T0, 1, T0, T1, 2, T1, stone);
        fill(l, bb, T0 + 1, 1, T0 + 1, T1 - 1, 2, T1 - 1, air);
        fill(l, bb, T0 + 1, 0, T0 + 1, T1 - 1, 0, T1 - 1, floor);
        fill(l, bb, MID - 1, 1, T0, MID + 1, 4, T0, air);                           // the door, facing the gate
        for (int y = 8; y <= 22; y += 7) {                                            // narrow windows up the shaft
            fill(l, bb, MID, y, T0, MID, y + 2, T0, glass);
            fill(l, bb, MID, y, T1, MID, y + 2, T1, glass);
            fill(l, bb, T0, y, MID, T0, y + 2, MID, glass);
            fill(l, bb, T1, y, MID, T1, y + 2, MID, glass);
        }
        fill(l, bb, T0, 25, T0, T1, 25, T1, trim);
        fill(l, bb, T0, 33, T0, T1, 33, T1, trim);
        BlockState face = Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState(), hand = Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState(),
                rim = Blocks.GOLD_BLOCK.defaultBlockState();
        for (int a = -3; a <= 3; a++)
            for (int b = -3; b <= 3; b++) {
                boolean edge = Math.max(Math.abs(a), Math.abs(b)) == 3;
                boolean hands = (a == 0 && b >= 0) || (b == 0 && a >= 0 && a <= 2);
                BlockState s = edge ? rim : hands ? hand : face;
                int y = 29 + b, h = MID + a;
                placeBlock(l, s, h, y, T0 - 1, bb);
                placeBlock(l, s, h, y, T1 + 1, bb);
                placeBlock(l, s, T0 - 1, y, h, bb);
                placeBlock(l, s, T1 + 1, y, h, bb);
            }
        for (int i = 0; i <= 4; i++) fill(l, bb, T0 + i, 34 + i * 2, T0 + i, T1 - i, 35 + i * 2, T1 - i, tile);
        fill(l, bb, MID, 44, MID, MID, 45, MID, Blocks.GOLD_BLOCK.defaultBlockState());
        // Inside Mystile: the registry desk under a bell, and the stair of records up the walls.
        BlockState desk = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP);
        fill(l, bb, MID - 2, 1, T1 - 3, MID + 2, 1, T1 - 3, desk);
        placeBlock(l, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), MID, 6, MID, bb);
        fill(l, bb, MID, 7, MID, MID, 24, MID, Blocks.IRON_CHAIN.defaultBlockState());
        for (int z = T0 + 2; z <= T1 - 4; z++) {
            placeBlock(l, Blocks.BOOKSHELF.defaultBlockState(), T0 + 1, 1, z, bb);
            placeBlock(l, Blocks.BOOKSHELF.defaultBlockState(), T1 - 1, 1, z, bb);
        }

        // The lecture hall (west) and the records hall of the Department of Policies (east).
        for (int[] w : new int[][]{{3, 12}, {28, 37}}) {
            shell(l, bb, w[0], 1, 10, w[1], 7, 30, stone);
            fill(l, bb, w[0], 7, 10, w[1], 7, 30, trim);
            BlockState westRoof = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST),
                    eastRoof = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
            int half = (w[1] - w[0]) / 2;
            for (int i = 0; i <= half; i++) {
                fill(l, bb, w[0] + i, 8 + i, 10, w[0] + i, 8 + i, 30, westRoof);
                fill(l, bb, w[1] - i, 8 + i, 10, w[1] - i, 8 + i, 30, eastRoof);
            }
            fill(l, bb, w[0] + 1, 0, 11, w[1] - 1, 0, 29, floor);
            for (int z = 13; z <= 27; z += 4) {
                fill(l, bb, w[0], 3, z, w[0], 5, z, glass);
                fill(l, bb, w[1], 3, z, w[1], 5, z, glass);
            }
        }
        fill(l, bb, 12, 1, MID - 1, 12, 3, MID + 1, air);                            // doors onto the quad
        fill(l, bb, 28, 1, MID - 1, 28, 3, MID + 1, air);
        BlockState bench = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        for (int z = 12; z <= 28; z += 2)
            for (int x = 6; x <= 10; x += 2) if (Math.abs(z - MID) > 1) placeBlock(l, bench, x, 1, z, bb);
        placeBlock(l, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, Direction.EAST), 4, 1, MID, bb);
        for (int z = 12; z <= 28; z++)
            for (int x = 30; x <= 35; x += 5)
                if (Math.abs(z - MID) > 2) fill(l, bb, x, 1, z, x, 4, z, Blocks.BOOKSHELF.defaultBlockState());
        fill(l, bb, 32, 1, 27, 34, 1, 27, desk);

        // The sealed shaft down toward Albion: a chiselled ring over iron bars and a dark stair.
        shell(l, bb, MID - 3, 0, 31, MID + 3, 0, 37, trim);
        fill(l, bb, MID - 2, -6, 32, MID + 2, -1, 36, air);
        fill(l, bb, MID - 2, 0, 32, MID + 2, 0, 36, Blocks.IRON_BARS.defaultBlockState());
        fill(l, bb, MID - 2, -7, 32, MID + 2, -7, 36, Blocks.DEEPSLATE_BRICKS.defaultBlockState());

        station(l, bb, MID, T1 - 2);
        station(l, bb, 33, 28);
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
