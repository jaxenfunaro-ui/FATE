package com.fatemagecraft.field.places;

import com.fatemagecraft.field.BoundedFieldBlock;
import com.fatemagecraft.field.BoundedFieldMode;
import com.fatemagecraft.field.WorkshopBlockEntity;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.util.GroundedPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A canon Magical Workshop generated as a structure (Workshops step 7): the Tohsaka residence, Garan no
 * Dou, the Twin Towers of Iselma and Adra Castle. Each holds an unclaimed Workshop Core where canon puts
 * the Workshop, generated already {@link #HISTORICAL} (gap-fill: canon calls them old family seats, so the
 * finder who claims one inherits a historical Workshop), and where canon names one, its Bounded Field.
 * Local axes: x across, z from the front back, y up from the ground floor.
 */
public abstract class PlacePiece extends GroundedPiece {
    /** The age a canon Workshop is generated with: the historical tier. */
    public static final long HISTORICAL = WorkshopBlockEntity.TIER_DAYS[WorkshopBlockEntity.TIER_DAYS.length - 1] * WorkshopBlockEntity.DAY;

    protected PlacePiece(StructurePieceType type, RandomSource random, int west, int north, int width, int height, int length) {
        super(type, west, 64, north, width, height, length, getRandomHorizontalDirection(random));
    }

    protected PlacePiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
    }

    /** The Workshop Core's local position. */
    protected abstract BlockPos coreAt();

    /** A local position in the world (for the tour's views). */
    public BlockPos world(int x, int y, int z) {
        return getWorldPos(x, y, z);
    }

    /** Where the Workshop Core stands in the world. */
    public BlockPos core() {
        return getWorldPos(coreAt().getX(), coreAt().getY(), coreAt().getZ());
    }

    protected abstract void build(WorldGenLevel l, BoundingBox bb, RandomSource random);

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        build(l, bb, random);
        BlockPos c = coreAt();
        placeBlock(l, ModBlocks.WORKSHOP_CORE.get().defaultBlockState(), c.getX(), c.getY(), c.getZ(), bb);
        if (bb.isInside(core()) && l.getBlockEntity(core()) instanceof WorkshopBlockEntity w) w.setHeritage(HISTORICAL);
    }

    // ---- helpers (local facings; placeBlock mirrors and rotates them) ----

    /** Levels the footprint: {@code under} filled down beneath it, {@code top} at y 0, air up to {@code height}. */
    protected void ground(WorldGenLevel l, BoundingBox bb, BlockState under, BlockState top, int height) {
        BoundingBox b = getBoundingBox();
        for (int x = 0; x < b.getXSpan(); x++)
            for (int z = 0; z < b.getZSpan(); z++) {
                fillColumnDown(l, under, x, -1, z, bb);
                placeBlock(l, top, x, 0, z, bb);
                for (int y = 1; y < height; y++) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
            }
    }

    protected void box(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, s, s, false);
    }

    protected void walls(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        box(l, bb, x0, y0, z0, x1, y1, z0, s);
        box(l, bb, x0, y0, z1, x1, y1, z1, s);
        box(l, bb, x0, y0, z0, x0, y1, z1, s);
        box(l, bb, x1, y0, z0, x1, y1, z1, s);
    }

    /** A Bounded Field anchor already set to {@code mode}; unowned, it stays dormant until a magus claims it. */
    protected void field(WorldGenLevel l, BoundingBox bb, Block anchor, BoundedFieldMode mode, int x, int y, int z) {
        placeBlock(l, anchor.defaultBlockState().setValue(BoundedFieldBlock.MODE, mode), x, y, z, bb);
    }

    protected static BlockState b(Block block) { return block.defaultBlockState(); }

    protected static BlockState stair(Block block, Direction back) {
        return block.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    protected static BlockState upsideDown(Block block, Direction back) {
        return stair(block, back).setValue(StairBlock.HALF, Half.TOP);
    }

    /** A pane joined along x, or along z. */
    protected static BlockState pane(Block block, boolean alongZ) {
        BlockState p = b(block);
        return alongZ ? p.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true)
                : p.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
    }

    /** A fixed one-in-n scatter, the same in every chunk that builds the block. */
    protected static boolean worn(int x, int y, int z, int n) {
        return Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, n) == 0;
    }
}
