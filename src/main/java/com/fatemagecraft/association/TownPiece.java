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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;

/**
 * One piece of the Clock Tower's college town round the quad (see {@link CampusStructure}): the
 * streets, or one building. Canon gives the town's makeup ("over 40 student dormitories and over a
 * hundred research buildings and school structures ... as well as the business districts", "a
 * juxtaposition of contemporary and medieval architecture") but no plans or pictures of them: every
 * building here is a gap-fill in the manner of an old English university town.
 * <p>
 * Buildings are drawn in their own frame: u across the front (0..width-1), v back from it
 * (0..depth-1), the front facing north. {@link #front} turns that frame to face its street.
 */
public class TownPiece extends ScatteredFeaturePiece {
    public enum Kind {
        STREETS(CampusStructure.SITE, CampusStructure.SITE, 10),
        SHOPS(25, 20, 19),
        RESEARCH(26, 22, 21),
        MODERN(24, 20, 23),
        LIBRARY(40, 24, 24),
        DINING(40, 24, 22),
        COLLEGE(25, 20, 19);

        public final int width, depth, height;

        Kind(int width, int depth, int height) {
            this.width = width;
            this.depth = depth;
            this.height = height;
        }
    }

    private final Kind kind;
    /** The side (piece-local) the building's front faces. */
    private final Direction front;

    public TownPiece(Kind kind, Direction front, int x, int y, int z, Direction orientation) {
        super(ModStructures.CAMPUS_TOWN_PIECE.get(), x, y, z,
                front.getAxis() == Direction.Axis.X ? kind.depth : kind.width, kind.height,
                front.getAxis() == Direction.Axis.X ? kind.width : kind.depth, orientation);
        this.kind = kind;
        this.front = front;
        this.heightPosition = y;   // the town shares the quad's ground: no averaging per piece
    }

    public TownPiece(CompoundTag tag) {
        super(ModStructures.CAMPUS_TOWN_PIECE.get(), tag);
        kind = Kind.valueOf(tag.getStringOr("Kind", "STREETS"));
        front = Direction.from2DDataValue(tag.getIntOr("Front", 2));
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name());
        tag.putInt("Front", front.get2DDataValue());
    }

    public Kind kind() { return kind; }

    // ---- the building frame ----

    private Rotation turn() {
        return switch (front) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private int px(int u, int v) {
        return switch (front) {
            case EAST -> width - 1 - v;     // width here is the piece's own x extent (the building's depth)
            case SOUTH -> width - 1 - u;
            case WEST -> v;
            default -> u;
        };
    }

    private int pz(int u, int v) {
        return switch (front) {
            case EAST -> u;
            case SOUTH -> depth - 1 - v;
            case WEST -> depth - 1 - u;
            default -> v;
        };
    }

    private void put(WorldGenLevel l, BoundingBox bb, int u, int y, int v, BlockState s) {
        placeBlock(l, s.rotate(turn()), px(u, v), y, pz(u, v), bb);
    }

    private void box(WorldGenLevel l, BoundingBox bb, int u0, int y0, int v0, int u1, int y1, int v1, BlockState s) {
        for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++)
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                for (int v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) put(l, bb, u, y, v, s);
    }

    /** The walls of a box (its four sides, all heights), hollow. */
    private void walls(WorldGenLevel l, BoundingBox bb, int u0, int y0, int v0, int u1, int y1, int v1, BlockState s) {
        box(l, bb, u0, y0, v0, u1, y1, v0, s);
        box(l, bb, u0, y0, v1, u1, y1, v1, s);
        box(l, bb, u0, y0, v0, u0, y1, v1, s);
        box(l, bb, u1, y0, v0, u1, y1, v1, s);
    }

    private static BlockState b(Block block) { return block.defaultBlockState(); }

    /** A stair whose tall back is toward {@code back} (building frame: north is the front). */
    private static BlockState stair(Block block, Direction back) {
        return block.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    private static BlockState upsideDown(Block block, Direction back) {
        return stair(block, back).setValue(StairBlock.HALF, Half.TOP);
    }

    private static BlockState slab(Block block, SlabType type) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    /** A pane in a wall running across the front (u) or back from it (v). */
    private static BlockState pane(Block glass, boolean alongV) {
        BlockState p = b(glass);
        return alongV ? p.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true)
                : p.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
    }

    private static BlockState hanging() {
        return b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true);
    }

    private void door(WorldGenLevel l, BoundingBox bb, int u, int y, int v, Direction facing) {
        BlockState d = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, facing);
        put(l, bb, u, y, v, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        put(l, bb, u, y + 1, v, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void bed(WorldGenLevel l, BoundingBox bb, int u, int y, int v, DyeColor color) {
        BlockState s = b(Blocks.BED.pick(color)).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        put(l, bb, u, y, v, s.setValue(BedBlock.PART, BedPart.FOOT));
        put(l, bb, u, y, v + 1, s.setValue(BedBlock.PART, BedPart.HEAD));
    }

    private void ladder(WorldGenLevel l, BoundingBox bb, int u, int y0, int y1, int v) {
        box(l, bb, u, y0, v, u, y1, v, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.NORTH));   // on a wall behind it (south)
    }

    /** A pitched roof over u0..u1 running back from v0 to v1, ridge along v, gables at both ends. */
    private void roof(WorldGenLevel l, BoundingBox bb, int u0, int u1, int v0, int v1, int y, BlockState gable, Block tiles) {
        int half = (u1 - u0) / 2;
        for (int i = 0; i <= half; i++) {
            box(l, bb, u0 + i, y + i, v0, u0 + i, y + i, v1, stair(tiles, Direction.EAST));
            box(l, bb, u1 - i, y + i, v0, u1 - i, y + i, v1, stair(tiles, Direction.WEST));
            if (u0 + i + 1 <= u1 - i - 1) {
                box(l, bb, u0 + i + 1, y + i, v0, u1 - i - 1, y + i, v0, gable);
                box(l, bb, u0 + i + 1, y + i, v1, u1 - i - 1, y + i, v1, gable);
            }
        }
    }

    /** A pitched roof over v0..v1 running across from u0 to u1, ridge along u (eaves to the street). */
    private void roofAcross(WorldGenLevel l, BoundingBox bb, int u0, int u1, int v0, int v1, int y, BlockState gable, Block tiles) {
        int half = (v1 - v0) / 2;
        for (int i = 0; i <= half; i++) {
            box(l, bb, u0, y + i, v0 + i, u1, y + i, v0 + i, stair(tiles, Direction.SOUTH));
            box(l, bb, u0, y + i, v1 - i, u1, y + i, v1 - i, stair(tiles, Direction.NORTH));
            if (v0 + i + 1 <= v1 - i - 1) {
                box(l, bb, u0, y + i, v0 + i + 1, u0, y + i, v1 - i - 1, gable);
                box(l, bb, u1, y + i, v0 + i + 1, u1, y + i, v1 - i - 1, gable);
            }
        }
    }

    private static boolean worn(int x, int y, int z, int n) {
        return Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, n) == 0;
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (kind == Kind.STREETS) {
            streets(l, bb);
            return;
        }
        // level the plot: footing, a lawn, air above
        for (int x = 0; x < width; x++)
            for (int z = 0; z < depth; z++) {
                fillColumnDown(l, b(Blocks.STONE_BRICKS), x, -1, z, bb);
                placeBlock(l, b(Blocks.GRASS_BLOCK), x, 0, z, bb);
                for (int y = 1; y < height; y++) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
            }
        int U = kind.width, V = kind.depth;
        box(l, bb, 0, 0, 0, U - 1, 0, 1, b(Blocks.POLISHED_ANDESITE));   // the pavement along the front
        switch (kind) {
            case SHOPS -> shops(l, bb);
            case RESEARCH -> research(l, bb);
            case MODERN -> modern(l, bb);
            case LIBRARY -> gothicHall(l, bb, true);
            case DINING -> gothicHall(l, bb, false);
            case COLLEGE -> college(l, bb);
            default -> {}
        }
    }

    // ---- the streets ----

    /** The ring road round the quad, the high street north from the gate and the street south; lamps along them. */
    private void streets(WorldGenLevel l, BoundingBox bb) {
        int q0 = CampusStructure.QUAD - 6, q1 = CampusStructure.QUAD + CampusPiece.SIZE + 5, mid = CampusStructure.QUAD + CampusPiece.SIZE / 2;
        for (int x = 0; x < width; x++)
            for (int z = 0; z < depth; z++) {
                boolean ringX = x >= q0 && x <= q1 && ((z >= q0 && z < q0 + 6) || (z > q1 - 6 && z <= q1));
                boolean ringZ = z >= q0 && z <= q1 && ((x >= q0 && x < q0 + 6) || (x > q1 - 6 && x <= q1));
                boolean high = Math.abs(x - mid) <= 2 && (z < q0 || z > q1);
                if (!(ringX || ringZ || high)) continue;
                fillColumnDown(l, b(Blocks.STONE_BRICKS), x, -1, z, bb);
                // a smooth carriageway between kerbs of polished andesite
                boolean kerb = high ? Math.abs(x - mid) == 2
                        : ringX && ringZ ? false
                        : ringX ? (z == q0 || z == q0 + 5 || z == q1 || z == q1 - 5)
                        : (x == q0 || x == q0 + 5 || x == q1 || x == q1 - 5);
                placeBlock(l, b(kerb ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE), x, 0, z, bb);
                for (int y = 1; y < height; y++) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
                boolean lampRow = high ? Math.abs(x - mid) == 2 && z % 8 == 4
                        : ringX && !ringZ ? (z == q0 || z == q1) && x % 8 == 2
                        : ringZ && !ringX && (x == q0 || x == q1) && z % 8 == 2;
                if (lampRow) {
                    for (int y = 1; y <= 3; y++) placeBlock(l, b(Blocks.DARK_OAK_FENCE), x, y, z, bb);
                    placeBlock(l, b(Blocks.LANTERN), x, 4, z, bb);
                }
            }
    }

    // ---- the buildings ----

    /** A terrace of four shop-houses: shopfronts under striped awnings, two floors of rooms above, gables to the street. */
    private void shops(WorldGenLevel l, BoundingBox bb) {
        Block[] fronts = {Blocks.BRICKS, Blocks.SMOOTH_SANDSTONE, Blocks.CALCITE, Blocks.MUD_BRICKS};
        DyeColor[][] awning = {{DyeColor.RED, DyeColor.WHITE}, {DyeColor.GREEN, DyeColor.WHITE}, {DyeColor.BLUE, DyeColor.WHITE}, {DyeColor.BLACK, DyeColor.YELLOW}};
        int v0 = 2, v1 = 13;
        for (int i = 0; i < 4; i++) {
            int u0 = 6 * i, u1 = u0 + 6, c = u0 + 3;
            BlockState wall = b(fronts[i]);
            walls(l, bb, u0, 1, v0, u1, 12, v1, wall);
            box(l, bb, u0 + 1, 0, v0 + 1, u1 - 1, 0, v1 - 1, b(Blocks.SPRUCE_PLANKS));
            box(l, bb, u0 + 1, 5, v0 + 1, u1 - 1, 5, v1 - 1, b(Blocks.SPRUCE_PLANKS));
            box(l, bb, u0 + 1, 9, v0 + 1, u1 - 1, 9, v1 - 1, b(Blocks.SPRUCE_PLANKS));
            // the shopfront: a stallriser, wide windows, the door, a fascia, a striped awning
            box(l, bb, u0 + 1, 1, v0, u1 - 1, 4, v0, b(Blocks.DARK_OAK_PLANKS));
            for (int u : new int[]{u0 + 1, u0 + 2, u1 - 2, u1 - 1}) box(l, bb, u, 2, v0, u, 3, v0, pane(Blocks.GLASS_PANE, false));
            door(l, bb, c, 1, v0, Direction.NORTH);
            for (int u = u0 + 1; u <= u1 - 1; u++)
                put(l, bb, u, 4, v0 - 1, slab(Blocks.WOOL_SLAB.pick(awning[i][u % 2]), SlabType.TOP));
            // the upper floors: sash windows, a bay window on alternate houses, a cornice
            for (int y : new int[]{6, 10})
                for (int u : new int[]{u0 + 2, u1 - 2}) box(l, bb, u, y, v0, u, y + 1, v0, pane(Blocks.GLASS_PANE, false));
            if (i % 2 == 1) {
                box(l, bb, c - 1, 5, v0 - 1, c + 1, 5, v0 - 1, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
                box(l, bb, c - 1, 6, v0 - 1, c + 1, 7, v0 - 1, pane(Blocks.GLASS_PANE, false));
                box(l, bb, c - 1, 8, v0 - 1, c + 1, 8, v0 - 1, slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
                box(l, bb, c - 1, 6, v0, c + 1, 7, v0, b(Blocks.AIR));
            }
            box(l, bb, u0, 12, v0, u1, 12, v0, b(Blocks.STONE_BRICKS));
            roof(l, bb, u0, u1, v0, v1, 13, wall, Blocks.DEEPSLATE_TILE_STAIRS);
            put(l, bb, c, 15, v0, pane(Blocks.GLASS_PANE, false));                            // a window in the gable
            box(l, bb, u0, 13, v1 - 1, u0, 17, v1 - 1, b(Blocks.BRICKS));                     // chimney on the party wall
            // inside: the counter and the shelves below, a table and a bed on each floor above, a ladder up
            box(l, bb, u0 + 1, 1, v0 + 5, u1 - 2, 1, v0 + 5, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
            box(l, bb, u0 + 1, 1, v1 - 1, u1 - 2, 2, v1 - 1, b(i % 2 == 0 ? Blocks.BARREL : Blocks.BOOKSHELF));
            put(l, bb, c, 4, v0 + 3, hanging());
            for (int y : new int[]{6, 10}) {
                bed(l, bb, u0 + 1, y, v1 - 3, DyeColor.values()[(i * 3 + y) % 16]);
                put(l, bb, u0 + 3, y, v0 + 2, b(Blocks.DARK_OAK_FENCE));
                put(l, bb, u0 + 3, y + 1, v0 + 2, b(Blocks.CARPET.pick(DyeColor.WHITE)));
                put(l, bb, c, y + 2, v0 + 5, hanging());
            }
            ladder(l, bb, u1 - 1, 1, 9, v1 - 1);
            // the yard behind, fenced
            box(l, bb, u0, 1, V_YARD, u1, 1, V_YARD, b(Blocks.SPRUCE_FENCE));
            box(l, bb, u0, 1, v1 + 1, u0, 1, V_YARD, b(Blocks.SPRUCE_FENCE));
        }
        box(l, bb, 24, 1, v1 + 1, 24, 1, V_YARD, b(Blocks.SPRUCE_FENCE));
    }

    private static final int V_YARD = 19;

    /** A red-brick Victorian laboratory: three floors on a stone base, a portico, stone dressings, tall chimneys. */
    private void research(WorldGenLevel l, BoundingBox bb) {
        int u0 = 1, u1 = 24, v0 = 3, v1 = 18, c = 12;
        BlockState brick = b(Blocks.BRICKS), stone = b(Blocks.STONE_BRICKS), floor = b(Blocks.SPRUCE_PLANKS);
        walls(l, bb, u0, 1, v0, u1, 13, v1, brick);
        walls(l, bb, u0, 1, v0, u1, 1, v1, stone);
        for (int y : new int[]{5, 9}) {
            box(l, bb, u0 + 1, y, v0 + 1, u1 - 1, y, v1 - 1, floor);
            walls(l, bb, u0, y, v0, u1, y, v1, stone);                                       // string courses
        }
        box(l, bb, u0 + 1, 0, v0 + 1, u1 - 1, 0, v1 - 1, floor);
        for (int[] q : new int[][]{{u0, v0}, {u1, v0}, {u0, v1}, {u1, v1}})                   // quoins
            for (int y = 1; y <= 13; y += 2) put(l, bb, q[0], y, q[1], stone);
        walls(l, bb, u0, 13, v0, u1, 13, v1, stone);
        // the hipped slate roof and two tall chimneys
        for (int i = 0; i < 4; i++) {
            box(l, bb, u0 + i, 14 + i, v0 + i, u1 - i, 14 + i, v0 + i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
            box(l, bb, u0 + i, 14 + i, v1 - i, u1 - i, 14 + i, v1 - i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
            box(l, bb, u0 + i, 14 + i, v0 + i + 1, u0 + i, 14 + i, v1 - i - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
            box(l, bb, u1 - i, 14 + i, v0 + i + 1, u1 - i, 14 + i, v1 - i - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
        }
        box(l, bb, u0 + 4, 17, v0 + 4, u1 - 4, 17, v1 - 4, b(Blocks.DEEPSLATE_TILES));
        for (int u : new int[]{u0 + 4, u1 - 4}) box(l, bb, u, 14, v0 + 7, u, 20, v0 + 8, brick);
        // windows on every floor and every side, each under a stone head
        for (int y : new int[]{2, 6, 10}) {
            for (int u = u0 + 2; u <= u1 - 2; u += 3) {
                if (y == 2 && Math.abs(u - c) <= 1) continue;
                for (int v : new int[]{v0, v1}) {
                    box(l, bb, u, y, v, u, y + 1, v, pane(Blocks.GLASS_PANE, false));
                    put(l, bb, u, y + 2, v, stone);
                }
            }
            for (int v = v0 + 2; v <= v1 - 2; v += 3)
                for (int u : new int[]{u0, u1}) {
                    box(l, bb, u, y, v, u, y + 1, v, pane(Blocks.GLASS_PANE, true));
                    put(l, bb, u, y + 2, v, stone);
                }
        }
        // the portico: steps, two columns, a pediment over the door
        box(l, bb, c - 2, 1, v0 - 2, c + 2, 1, v0 - 1, slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
        for (int u : new int[]{c - 2, c + 2}) box(l, bb, u, 1, v0 - 2, u, 4, v0 - 2, b(Blocks.QUARTZ_PILLAR));
        box(l, bb, c - 2, 5, v0 - 2, c + 2, 5, v0 - 1, stone);
        put(l, bb, c - 1, 6, v0 - 2, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
        put(l, bb, c, 6, v0 - 2, stone);
        put(l, bb, c + 1, 6, v0 - 2, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST));
        door(l, bb, c, 1, v0, Direction.NORTH);
        // inside: the laboratory benches below, the reading room above, offices at the top, a ladder up
        for (int v = v0 + 3; v <= v1 - 3; v += 4) {
            box(l, bb, u0 + 3, 1, v, u1 - 3, 1, v, slab(Blocks.SMOOTH_STONE_SLAB, SlabType.TOP));
            for (int u = u0 + 4; u <= u1 - 4; u += 4) put(l, bb, u, 2, v, b(Blocks.BREWING_STAND));
            put(l, bb, u0 + 3, 1, v, b(Blocks.CAULDRON));
        }
        for (int u = u0 + 2; u <= u1 - 2; u++) box(l, bb, u, 6, v1 - 1, u, 7, v1 - 1, b(Blocks.BOOKSHELF));
        for (int u = u0 + 4; u <= u1 - 4; u += 5) put(l, bb, u, 6, v0 + 6, b(Blocks.LECTERN));
        for (int u = u0 + 3; u <= u1 - 3; u += 5) {
            put(l, bb, u, 10, v0 + 4, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
            put(l, bb, u, 10, v0 + 5, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
        }
        for (int y : new int[]{4, 8, 12}) for (int u = u0 + 5; u <= u1 - 5; u += 7) put(l, bb, u, y, (v0 + v1) / 2, hanging());
        ladder(l, bb, u0 + 1, 1, 9, v1 - 1);
    }

    /** The contemporary building: a concrete frame wrapped in glass, four open floors, a roof terrace. */
    private void modern(WorldGenLevel l, BoundingBox bb) {
        int u0 = 1, u1 = 22, v0 = 3, v1 = 18;
        BlockState frame = b(Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY)), slabFloor = b(Blocks.CONCRETE.pick(DyeColor.WHITE));
        for (int y : new int[]{0, 5, 10, 15, 20}) box(l, bb, u0, y, v0, u1, y, v1, slabFloor);
        // the curtain wall, then the columns and floor edges over it
        for (int y = 1; y <= 19; y++) {
            if (y % 5 == 0) continue;
            box(l, bb, u0, y, v0, u1, y, v0, pane(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE), false));
            box(l, bb, u0, y, v1, u1, y, v1, pane(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE), false));
            box(l, bb, u0, y, v0, u0, y, v1, pane(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE), true));
            box(l, bb, u1, y, v0, u1, y, v1, pane(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE), true));
        }
        for (int u = u0; u <= u1; u += 7)
            for (int v : new int[]{v0, v1}) box(l, bb, u, 1, v, u, 19, v, frame);
        for (int v = v0; v <= v1; v += 5)
            for (int u : new int[]{u0, u1}) box(l, bb, u, 1, v, u, 19, v, frame);
        // the double-height entrance, a canopy over it
        int c = (u0 + u1) / 2;
        box(l, bb, c - 1, 1, v0, c + 1, 3, v0, b(Blocks.AIR));
        box(l, bb, c - 2, 4, v0 - 2, c + 2, 4, v0 - 1, slab(Blocks.SMOOTH_STONE_SLAB, SlabType.TOP));
        // the roof terrace's railing
        for (int u = u0; u <= u1; u++) for (int v : new int[]{v0, v1}) put(l, bb, u, 21, v, b(Blocks.IRON_BARS));
        for (int v = v0; v <= v1; v++) for (int u : new int[]{u0, u1}) put(l, bb, u, 21, v, b(Blocks.IRON_BARS));
        // inside: desks with chairs, plants, ceiling lights, a ladder up
        for (int y : new int[]{1, 6, 11, 16}) {
            for (int u = u0 + 3; u <= u1 - 3; u += 4)
                for (int v = v0 + 4; v <= v1 - 3; v += 4) {
                    put(l, bb, u, y, v, slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.TOP));
                    put(l, bb, u, y, v + 1, stair(Blocks.BIRCH_STAIRS, Direction.SOUTH));
                }
            put(l, bb, u0 + 1, y, v0 + 1, b(Blocks.POTTED_FERN));
            put(l, bb, u1 - 1, y, v1 - 1, b(Blocks.POTTED_AZALEA));
            for (int u = u0 + 4; u <= u1 - 4; u += 7) put(l, bb, u, y + 3, (v0 + v1) / 2, b(Blocks.SEA_LANTERN));
        }
        box(l, bb, u1 - 1, 1, v1, u1 - 1, 19, v1, frame);                                  // a column for the ladder to hang on
        ladder(l, bb, u1 - 1, 1, 20, v1 - 1);
    }

    /**
     * The library (true) or the dining hall (false): a Gothic hall of honey stone with buttresses,
     * pinnacles, two-light lancets and a steep slate roof, a porch on the street.
     */
    private void gothicHall(WorldGenLevel l, BoundingBox bb, boolean library) {
        int u0 = 1, u1 = 38, v0 = 3, v1 = 21, top = 13, c = 19;
        BlockState honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE), chis = b(Blocks.CHISELED_SANDSTONE);
        walls(l, bb, u0, 1, v0, u1, top, v1, honey);
        walls(l, bb, u0, 1, v0, u1, 1, v1, cut);
        box(l, bb, u0 + 1, 0, v0 + 1, u1 - 1, 0, v1 - 1, b(Blocks.DARK_OAK_PLANKS));
        // buttresses with pinnacles down the front and back, a parapet between them
        for (int u = u0; u <= u1; u += 4)
            for (int v : new int[]{v0 - 1, v1 + 1}) {
                box(l, bb, u, 1, v, u, top - 1, v, cut);
                box(l, bb, u, top, v, u, top + 2, v, b(Blocks.SANDSTONE_WALL));
            }
        for (int u = u0; u <= u1; u += 2) {
            put(l, bb, u, top + 1, v0, cut);
            put(l, bb, u, top + 1, v1, cut);
        }
        roofAcross(l, bb, u0, u1, v0 + 1, v1 - 1, top + 1, honey, Blocks.DEEPSLATE_TILE_STAIRS);
        // two-light lancets between the buttresses, a mullion between the lights, a hood over each
        for (int u = u0 + 2; u <= u1 - 2; u += 4)
            for (int v : new int[]{v0, v1}) {
                if (v == v0 && Math.abs(u - c) <= 2) continue;
                box(l, bb, u - 1, 3, v, u - 1, 10, v, pane(Blocks.GLASS_PANE, false));
                box(l, bb, u + 1, 3, v, u + 1, 10, v, pane(Blocks.GLASS_PANE, false));
                box(l, bb, u, 3, v, u, 10, v, cut);
                put(l, bb, u, 11, v, chis);
            }
        for (int v = v0 + 3; v <= v1 - 3; v += 4)                                                 // tall windows in the gable ends
            for (int u : new int[]{u0, u1}) box(l, bb, u, 3, v, u, 12, v, pane(Blocks.GLASS_PANE, true));
        // the porch: a pointed arch between pinnacled piers, a door
        box(l, bb, c - 2, 1, v0 - 2, c + 2, 7, v0 - 1, honey);
        box(l, bb, c - 1, 1, v0 - 2, c + 1, 4, v0, b(Blocks.AIR));
        put(l, bb, c, 5, v0 - 2, b(Blocks.AIR));
        put(l, bb, c - 1, 5, v0 - 2, upsideDown(Blocks.SANDSTONE_STAIRS, Direction.WEST));
        put(l, bb, c + 1, 5, v0 - 2, upsideDown(Blocks.SANDSTONE_STAIRS, Direction.EAST));
        for (int u : new int[]{c - 2, c + 2}) box(l, bb, u, 8, v0 - 2, u, 10, v0 - 2, b(Blocks.SANDSTONE_WALL));
        box(l, bb, c - 2, 8, v0 - 1, c + 2, 8, v0 - 1, chis);
        if (library) library(l, bb, u0, u1, v0, v1, c);
        else dining(l, bb, u0, u1, v0, v1, c);
    }

    /** The reading room: stacks along the walls, a gallery with more above, reading tables down the middle, the librarian's desk. */
    private void library(WorldGenLevel l, BoundingBox bb, int u0, int u1, int v0, int v1, int c) {
        for (int u = u0 + 1; u <= u1 - 1; u++) {
            if (Math.abs(u - c) <= 1) continue;
            box(l, bb, u, 1, v0 + 1, u, 5, v0 + 1, b(Blocks.BOOKSHELF));
            box(l, bb, u, 1, v1 - 1, u, 5, v1 - 1, b(Blocks.BOOKSHELF));
            box(l, bb, u, 7, v1 - 1, u, 11, v1 - 1, b(Blocks.BOOKSHELF));
        }
        // the gallery round three sides, railed
        box(l, bb, u0 + 1, 6, v1 - 3, u1 - 1, 6, v1 - 2, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        box(l, bb, u0 + 1, 7, v1 - 3, u1 - 1, 7, v1 - 3, b(Blocks.DARK_OAK_FENCE));
        box(l, bb, u0 + 1, 6, v0 + 2, u0 + 2, 6, v1 - 2, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        box(l, bb, u1 - 2, 6, v0 + 2, u1 - 1, 6, v1 - 2, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        for (int v = v0 + 2; v <= v1 - 2; v++) {
            box(l, bb, u0 + 1, 7, v, u0 + 1, 11, v, b(Blocks.BOOKSHELF));
            box(l, bb, u1 - 1, 7, v, u1 - 1, 11, v, b(Blocks.BOOKSHELF));
        }
        ladder(l, bb, u0 + 3, 1, 6, v1 - 2);
        // free-standing stacks either side of the reading tables
        for (int u = u0 + 4; u <= u1 - 4; u += 4) {
            if (Math.abs(u - c) <= 2) continue;
            box(l, bb, u, 1, v0 + 3, u, 4, v0 + 6, b(Blocks.BOOKSHELF));
        }
        for (int u = u0 + 4; u <= u1 - 4; u++) {
            if (Math.abs(u - c) <= 1) continue;
            put(l, bb, u, 1, v1 - 6, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
            if (u % 2 == 0) {
                put(l, bb, u, 1, v1 - 7, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
                put(l, bb, u, 1, v1 - 5, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
            }
        }
        for (int u = u0 + 5; u <= u1 - 5; u += 6) {
            box(l, bb, u, 9, (v0 + v1) / 2, u, top() - 1, (v0 + v1) / 2, b(Blocks.IRON_CHAIN));
            put(l, bb, u, 8, (v0 + v1) / 2, hanging());
        }
        // the librarian at the desk inside the door
        box(l, bb, c - 1, 1, v0 + 4, c + 1, 1, v0 + 4, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        clerk(l, bb, c, 1, v0 + 5);
    }

    private static int top() { return 13; }

    /**
     * The dining hall: three long tables with benches, the high table on a dais at the far end,
     * a hearth, the twelve Departments' banners down the walls; the common room at the near end.
     */
    private void dining(WorldGenLevel l, BoundingBox bb, int u0, int u1, int v0, int v1, int c) {
        int common = u0 + 8;
        // the common room behind a screen: armchairs round a hearth, shelves, a rug
        box(l, bb, common, 1, v0 + 1, common, 5, v1 - 1, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, common, 1, (v0 + v1) / 2 - 1, common, 2, (v0 + v1) / 2 + 1, b(Blocks.AIR));
        box(l, bb, u0 + 2, 0, v0 + 4, common - 2, 0, v1 - 4, b(Blocks.CARPET.pick(DyeColor.RED)));
        put(l, bb, u0 + 1, 1, (v0 + v1) / 2, b(Blocks.CAMPFIRE));
        box(l, bb, u0 + 1, 2, (v0 + v1) / 2 - 1, u0 + 1, 2, (v0 + v1) / 2 + 1, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.WEST));
        for (int v : new int[]{(v0 + v1) / 2 - 2, (v0 + v1) / 2 + 2}) put(l, bb, u0 + 3, 1, v, stair(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.EAST));
        put(l, bb, u0 + 5, 1, (v0 + v1) / 2, stair(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.EAST));
        box(l, bb, u0 + 2, 1, v1 - 1, common - 1, 3, v1 - 1, b(Blocks.BOOKSHELF));
        // the long tables and their benches
        for (int v : new int[]{v0 + 5, (v0 + v1) / 2, v1 - 5})
            for (int u = common + 3; u <= u1 - 7; u++) {
                put(l, bb, u, 1, v, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
                put(l, bb, u, 1, v - 1, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH));
                put(l, bb, u, 1, v + 1, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
                if (u % 4 == 0) put(l, bb, u, 2, v, b(Blocks.CANDLE).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            }
        // the high table on its dais, chairs facing down the hall
        box(l, bb, u1 - 4, 0, v0 + 1, u1 - 1, 0, v1 - 1, b(Blocks.POLISHED_ANDESITE));
        box(l, bb, u1 - 4, 1, v0 + 2, u1 - 4, 1, v1 - 2, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
        box(l, bb, u1 - 3, 1, v0 + 3, u1 - 3, 1, v1 - 3, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        for (int v = v0 + 3; v <= v1 - 3; v += 2) put(l, bb, u1 - 2, 1, v, stair(Blocks.DARK_OAK_STAIRS, Direction.EAST));
        // the twelve Departments' banners down both long walls (their colours are a gap-fill)
        DyeColor[] colours = {DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.YELLOW, DyeColor.PURPLE, DyeColor.CYAN,
                DyeColor.ORANGE, DyeColor.MAGENTA, DyeColor.LIGHT_BLUE, DyeColor.LIME, DyeColor.BROWN, DyeColor.BLACK};
        for (int i = 0; i < 6; i++) {
            int u = common + 4 + 4 * i;
            put(l, bb, u, 6, v0 + 1, b(Blocks.WALL_BANNER.pick(colours[i])).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            put(l, bb, u, 6, v1 - 1, b(Blocks.WALL_BANNER.pick(colours[i + 6])).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        }
        for (int u = common + 4; u <= u1 - 6; u += 8) {
            box(l, bb, u, 9, (v0 + v1) / 2, u, top() - 1, (v0 + v1) / 2, b(Blocks.IRON_CHAIN));
            put(l, bb, u, 8, (v0 + v1) / 2, hanging());
        }
    }

    /** A college house: three storeys of rooms in honey stone, dormers in the slate roof, an oriel over the door, a garden behind. */
    private void college(WorldGenLevel l, BoundingBox bb) {
        int u0 = 1, u1 = 23, v0 = 3, v1 = 14, c = 12;
        BlockState honey = b(Blocks.SMOOTH_SANDSTONE), cut = b(Blocks.CUT_SANDSTONE), floor = b(Blocks.DARK_OAK_PLANKS);
        walls(l, bb, u0, 1, v0, u1, 12, v1, honey);
        walls(l, bb, u0, 1, v0, u1, 1, v1, cut);
        for (int y : new int[]{0, 5, 9}) box(l, bb, u0 + 1, y, v0 + 1, u1 - 1, y, v1 - 1, floor);
        walls(l, bb, u0, 5, v0, u1, 5, v1, cut);
        walls(l, bb, u0, 12, v0, u1, 12, v1, cut);
        roofAcross(l, bb, u0, u1, v0, v1, 13, honey, Blocks.DEEPSLATE_TILE_STAIRS);
        // dormers in the front slope
        for (int u = u0 + 3; u <= u1 - 5; u += 6) {
            box(l, bb, u, 13, v0 + 1, u + 2, 14, v0 + 1, honey);
            box(l, bb, u + 1, 13, v0 + 1, u + 1, 14, v0 + 1, pane(Blocks.GLASS_PANE, false));
            box(l, bb, u, 13, v0 + 2, u + 2, 14, v0 + 2, honey);
            put(l, bb, u, 15, v0 + 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
            put(l, bb, u + 1, 15, v0 + 1, b(Blocks.DEEPSLATE_TILES));
            put(l, bb, u + 2, 15, v0 + 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
        }
        for (int u : new int[]{u0 + 2, u1 - 2}) box(l, bb, u, 13, v1 - 2, u, 18, v1 - 2, b(Blocks.BRICKS));
        // windows on all floors, front and back; the door under an oriel
        for (int y : new int[]{2, 6, 10})
            for (int u = u0 + 2; u <= u1 - 2; u += 3) {
                if (y == 2 && Math.abs(u - c) <= 1) continue;
                for (int v : new int[]{v0, v1}) box(l, bb, u, y, v, u, y + 1, v, pane(Blocks.GLASS_PANE, false));
            }
        door(l, bb, c, 1, v0, Direction.NORTH);
        box(l, bb, c - 1, 5, v0 - 1, c + 1, 5, v0 - 1, upsideDown(Blocks.SANDSTONE_STAIRS, Direction.SOUTH));
        box(l, bb, c - 1, 6, v0 - 1, c + 1, 7, v0 - 1, pane(Blocks.GLASS_PANE, false));
        box(l, bb, c - 1, 8, v0 - 1, c + 1, 8, v0 - 1, slab(Blocks.SANDSTONE_SLAB, SlabType.BOTTOM));
        box(l, bb, c - 1, 6, v0, c + 1, 7, v0, b(Blocks.AIR));
        // inside: rooms of beds and desks on the two upper floors, a hall below, a ladder up
        for (int y : new int[]{6, 10})
            for (int u = u0 + 2; u <= u1 - 3; u += 4) {
                bed(l, bb, u, y, v1 - 3, DyeColor.values()[(u + y) % 16]);
                put(l, bb, u + 2, y, v0 + 2, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
                put(l, bb, u + 2, y, v0 + 3, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
            }
        for (int y : new int[]{4, 8, 11}) for (int u = u0 + 4; u <= u1 - 4; u += 7) put(l, bb, u, y, (v0 + v1) / 2, hanging());
        box(l, bb, u0 + 2, 1, v1 - 1, u1 - 2, 2, v1 - 1, b(Blocks.BOOKSHELF));
        ladder(l, bb, u1 - 1, 1, 9, v1 - 1);
        // the garden behind: a lawn, a box hedge, a tree
        BlockState hedge = b(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
        box(l, bb, u0, 1, kind.depth - 1, u1, 1, kind.depth - 1, hedge);
        box(l, bb, c, 1, v1 + 3, c, 4, v1 + 3, b(Blocks.OAK_LOG));
        box(l, bb, c - 1, 4, v1 + 2, c + 1, 5, v1 + 4, hedge);
    }

    private void clerk(WorldGenLevel l, BoundingBox bb, int u, int y, int v) {
        BlockPos pos = getWorldPos(px(u, v), y, pz(u, v));
        if (!bb.isInside(pos)) return;
        var clerk = ModEntities.ASSOCIATION_CLERK.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (clerk == null) return;
        clerk.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        l.addFreshEntity(clerk);
    }
}
