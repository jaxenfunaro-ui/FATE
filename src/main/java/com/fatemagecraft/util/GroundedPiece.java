package com.fatemagecraft.util;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * A one-piece structure set on the real ground before the terrain is shaped. Vanilla's
 * {@code updateAverageGroundHeight} only levels a piece when its first chunk is built, from that
 * chunk's share of the footprint, while the terrain adaptation (beard) has already shaped the land
 * round the piece's box at y 64. Grounding the piece when the structure is planned puts the box,
 * and so the beard, where the building will stand; a footprint across a cliff is skipped.
 */
public abstract class GroundedPiece extends ScatteredFeaturePiece {
    /** The most the ground may rise or fall across a footprint (beard_thin evens out about this much). */
    public static final int MAX_SPREAD = 10;
    /** The deepest water a footprint's samples may stand in: none, or a keep ends up wading in a shallow river. */
    public static final int MAX_WATER = 0;

    protected GroundedPiece(StructurePieceType type, int x, int y, int z, int width, int height, int depth, Direction dir) {
        super(type, x, y, z, width, height, depth, dir);
    }

    protected GroundedPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
    }

    // ---- variants: one plan, its materials swapped as it is placed ----

    /** Which of {@code n} variants a structure whose corner is (x, z) is: the same from every chunk that builds it. */
    public static int variant(int x, int z, int n) {
        return (int) Math.floorMod(Mth.getSeed(x, 7, z) >> 8, (long) n);
    }

    protected int variant(int n) {
        return variant(boundingBox.minX(), boundingBox.minZ(), n);
    }

    /** The variant's block for one the plan places at local (x, y, z); the plan's own by default. */
    protected BlockState swap(BlockState s, int x, int y, int z) {
        return s;
    }

    /** {@code s} as the block {@code swaps} names for it, keeping every property both share. */
    protected static BlockState swap(BlockState s, Map<Block, Block> swaps) {
        Block to = swaps.get(s.getBlock());
        return to == null ? s : to.withPropertiesOf(s);
    }

    @Override
    protected void placeBlock(WorldGenLevel level, BlockState s, int x, int y, int z, BoundingBox bb) {
        super.placeBlock(level, swap(s, x, y, z), x, y, z, bb);
    }

    @Override
    protected void fillColumnDown(WorldGenLevel level, BlockState s, int x, int y, int z, BoundingBox bb) {
        super.fillColumnDown(level, swap(s, x, y, z), x, y, z, bb);
    }

    /** Plans the structure on the ground under the piece, or nowhere if that ground is a cliff or under water. */
    public static Optional<Structure.GenerationStub> stub(Structure.GenerationContext context, GroundedPiece piece) {
        if (!plant(context, piece)) return Optional.empty();
        return Optional.of(new Structure.GenerationStub(piece.getBoundingBox().getCenter(), builder -> builder.addPiece(piece)));
    }

    /** Sets the piece on the ground under it; false, leaving it unplaced, if that ground is a cliff or under water. */
    public static boolean plant(Structure.GenerationContext context, GroundedPiece piece) {
        // a flat world has no terrain to fit: keep averaging the real blocks when built (the tour raises ground for cellars)
        if (context.chunkGenerator() instanceof FlatLevelSource) return true;
        BoundingBox b = piece.getBoundingBox();
        OptionalInt y = ground(context, b.minX(), b.minZ(), b.maxX(), b.maxZ(), 3, MAX_SPREAD, MAX_WATER);
        if (y.isEmpty()) return false;
        piece.move(0, y.getAsInt() - b.minY(), 0);
        piece.heightPosition = y.getAsInt();   // updateAverageGroundHeight now keeps it
        return true;
    }

    /**
     * The mean first-free height over an n by n grid across (x0, z0)..(x1, z1), or empty when the
     * samples spread more than {@code maxSpread} blocks or any stands in more than {@code maxWater} of water.
     */
    public static OptionalInt ground(Structure.GenerationContext context, int x0, int z0, int x1, int z1, int n, int maxSpread, int maxWater) {
        int sum = 0, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                int x = x0 + (x1 - x0) * i / (n - 1), z = z0 + (z1 - z0) * j / (n - 1);
                int h = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
                int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                        context.heightAccessor(), context.randomState());
                if (h - floor > maxWater) return OptionalInt.empty();   // a river, lake or the sea under part of it
                sum += h;
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
        return hi - lo > maxSpread ? OptionalInt.empty() : OptionalInt.of(Math.round((float) sum / (n * n)));
    }
}
