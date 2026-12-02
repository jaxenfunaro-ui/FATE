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
 * An External Branch Chapter of the Mage's Association. Canon (TYPE-MOON wiki, "Clock Tower"): "The
 * Clock Tower has other branches outside the United Kingdom across the globe ... so they can help
 * enforce magecraft copyright". Its look is a gap-fill: a small grey stone hall with a columned
 * porch, shelves of records and a clerk at his desk under a hanging bell.
 */
public class BranchChapterPiece extends ScatteredFeaturePiece {
    public static final int WIDTH = 9, HEIGHT = 9, LENGTH = 11;
    private static final int MID = WIDTH / 2, PORCH = 2;

    public BranchChapterPiece(RandomSource random, int west, int north) {
        super(ModStructures.BRANCH_CHAPTER_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public BranchChapterPiece(CompoundTag tag) {
        super(ModStructures.BRANCH_CHAPTER_PIECE.get(), tag);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState wall = Blocks.STONE_BRICKS.defaultBlockState(), trim = Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),
                floor = Blocks.POLISHED_DEEPSLATE.defaultBlockState(), air = Blocks.AIR.defaultBlockState(),
                pillar = Blocks.QUARTZ_PILLAR.defaultBlockState(), roof = Blocks.STONE_BRICK_SLAB.defaultBlockState(),
                glass = Blocks.GLASS_PANE.defaultBlockState(), shelf = Blocks.BOOKSHELF.defaultBlockState();

        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                fillColumnDown(l, wall, x, -1, z, bb);
                placeBlock(l, floor, x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        // The hall behind the porch, a hollow stone shell with a chiselled cornice and a slab roof.
        generateBox(l, bb, 0, 1, PORCH, WIDTH - 1, 5, LENGTH - 1, wall, air, false);
        generateBox(l, bb, 0, 5, PORCH, WIDTH - 1, 5, LENGTH - 1, trim, trim, false);
        generateBox(l, bb, 0, 6, 0, WIDTH - 1, 6, LENGTH - 1, roof, roof, false);
        generateBox(l, bb, 1, 5, PORCH + 1, WIDTH - 2, 5, LENGTH - 2, wall, wall, false);
        // The porch: two columns either side of the door under the roof's overhang, and steps.
        for (int x : new int[]{1, 3, 5, 7}) generateBox(l, bb, x, 1, 0, x, 5, 0, pillar, pillar, false);
        placeBlock(l, air, MID, 1, PORCH, bb);
        placeBlock(l, air, MID, 2, PORCH, bb);
        placeBlock(l, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), MID, 0, 0, bb);
        // Windows down both sides.
        for (int z = PORCH + 2; z < LENGTH - 1; z += 3) {
            generateBox(l, bb, 0, 2, z, 0, 3, z, glass, glass, false);
            generateBox(l, bb, WIDTH - 1, 2, z, WIDTH - 1, 3, z, glass, glass, false);
        }
        // Records along the side walls, the clerk's desk across the back, and the bell above it.
        for (int z = PORCH + 1; z < LENGTH - 3; z++)
            for (int y = 1; y <= 3; y++) {
                if (z % 3 == (PORCH + 2) % 3 && y > 1) continue;   // leave the windows clear
                placeBlock(l, shelf, 1, y, z, bb);
                placeBlock(l, shelf, WIDTH - 2, y, z, bb);
            }
        BlockState desk = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP);
        generateBox(l, bb, MID - 2, 1, LENGTH - 4, MID + 2, 1, LENGTH - 4, desk, desk, false);
        placeBlock(l, Blocks.LECTERN.defaultBlockState(), MID - 3, 1, LENGTH - 3, bb);
        placeBlock(l, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), MID, 4, LENGTH - 3, bb);
        placeBlock(l, Blocks.LANTERN.defaultBlockState(), MID - 2, 2, LENGTH - 4, bb);
        placeBlock(l, Blocks.LANTERN.defaultBlockState(), MID + 2, 2, LENGTH - 4, bb);
        placeBlock(l, Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.BLUE).defaultBlockState(), MID, 1, PORCH + 1, bb);

        BlockPos post = getWorldPos(MID, 1, LENGTH - 3);
        if (bb.isInside(post)) {
            var clerk = ModEntities.ASSOCIATION_CLERK.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
            if (clerk != null) {
                clerk.snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0, 0);
                l.addFreshEntity(clerk);
            }
        }
    }
}
