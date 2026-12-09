package com.fatemagecraft.matou;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.LanternBlock;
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
import com.fatemagecraft.util.GroundedPiece;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Matou residence. Canon (TYPE-MOON wiki, "Matou residence", its anime stills and the worm pit's
 * concept art): the family's Western mansion in Miyama, Fuyuki, with the worm storage pit beneath it
 * where Sakura and Kariya were implanted and where Giant Worms are cocooned. Canon look used: a dark
 * slate-blue stone mansion with a round corner tower under a conical roof, tall chimneys, dormers,
 * ivy and a glass conservatory with a many-sided glass roof; the pit a tall square chamber, its walls
 * a grid of small square niches, a skylight above, a straight stone stair running down one wall to a
 * floor of worms.
 * Gap-fills: the proportions and blocks, the rooms and their furniture (the library of the family's
 * books, see {@link #LIBRARY}, the drawing room, the bedrooms, Zouken's study), what fills the
 * niches, and the Worm Pits and Giant Worm cocoons standing for the worms on the pit's floor.
 * Local axes: x across the front (0..24), z back from the terrace (0..20), y up from the ground floor;
 * the pit runs down {@link #DEPTH} blocks below it.
 */
public class MatouHousePiece extends GroundedPiece {
    public static final int WIDTH = 25, HEIGHT = 24, LENGTH = 21, DEPTH = 14;
    /** Worms each pit block of the cellar starts with: enough for the pit's implantation. */
    public static final int PIT_WORMS = 20;
    public static final ResourceKey<LootTable> LIBRARY = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "chests/matou_library"));
    /** The house's walls, and the pit's inside beneath it (its niche walls one block out, solid rock behind). */
    private static final int X0 = 3, X1 = 19, Z0 = 3, Z1 = 17, PX0 = 5, PX1 = 18, PZ0 = 6, PZ1 = 14, UPPER = 5, EAVES = 10;
    /** The z of the staircase down the pit's north wall. */
    private static final int STAIR_Z = PZ0;

    public MatouHousePiece(RandomSource random, int west, int north) {
        super(ModStructures.MATOU_HOUSE_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public MatouHousePiece(CompoundTag tag) {
        super(ModStructures.MATOU_HOUSE_PIECE.get(), tag);
    }

    /** One house in two states, picked from its position: as the plan keeps it, or overgrown (a gap-fill). */
    private boolean overgrown() {
        return variant(2) == 1;
    }

    @Override
    protected BlockState swap(BlockState s, int x, int y, int z) {
        // overgrown: the dark stone cracked here and there
        return overgrown() && s.is(Blocks.DEEPSLATE_BRICKS) && worn(x, y, z, 4) ? Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState() : s;
    }

    // ---- helpers (local facings; placeBlock mirrors and rotates them) ----

    private void box(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, s, s, false);
    }

    private void walls(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        box(l, bb, x0, y0, z0, x1, y1, z0, s);
        box(l, bb, x0, y0, z1, x1, y1, z1, s);
        box(l, bb, x0, y0, z0, x0, y1, z1, s);
        box(l, bb, x1, y0, z0, x1, y1, z1, s);
    }

    private static BlockState b(Block block) { return block.defaultBlockState(); }

    private static BlockState stair(Block block, Direction back) {
        return block.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    private static BlockState upsideDown(Block block, Direction back) {
        return stair(block, back).setValue(StairBlock.HALF, Half.TOP);
    }

    private static BlockState pane(boolean alongZ) {
        BlockState p = b(Blocks.STAINED_GLASS_PANE.pick(DyeColor.GRAY));
        return alongZ ? p.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true)
                : p.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
    }

    private static BlockState soulLamp() {
        return b(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, true);
    }

    /** A fixed one-in-n scatter, the same in every chunk that builds the block. */
    private static boolean worn(int x, int y, int z, int n) {
        return Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, n) == 0;
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                fillColumnDown(l, b(Blocks.DEEPSLATE_BRICKS), x, -1, z, bb);
                placeBlock(l, z <= 2 && x >= 7 && x <= 15 ? b(Blocks.POLISHED_ANDESITE) : b(Blocks.GRASS_BLOCK), x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
            }
        pit(l, bb);
        house(l, bb);
        tower(l, bb);
        conservatory(l, bb);
        rooms(l, bb, random);
        stairDown(l, bb);
        garden(l, bb);
        worms(l, bb);
    }

    /** The pit worms' spots on its floor: three Crest Worms and a Blade Wing Worm (aloft over the middle). */
    public static final int[][] WORMS = {{PX0 + 3, PZ0 + 3}, {PX1 - 3, PZ1 - 2}, {PX0 + 6, PZ1 - 1}, {(PX0 + PX1) / 2, (PZ0 + PZ1) / 2}};

    /** A few of the pit's worms living on its floor, masterless (see {@link com.fatemagecraft.familiar.FamiliarEntity#makeNest}). */
    private void worms(WorldGenLevel l, BoundingBox bb) {
        for (int i = 0; i < WORMS.length; i++) {
            boolean wing = i == WORMS.length - 1;
            BlockPos at = getWorldPos(WORMS[i][0], -DEPTH + (wing ? 4 : 1), WORMS[i][1]);
            if (!bb.isInside(at)) continue;
            var type = wing ? com.fatemagecraft.familiar.FamiliarTypes.BLADE_WING_WORM.get() : com.fatemagecraft.familiar.FamiliarTypes.CREST_WORM.get();
            var worm = type.create(l.getLevel(), net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
            if (worm == null) continue;
            var home = net.minecraft.world.phys.Vec3.atBottomCenterOf(at);
            worm.snapTo(home.x, home.y, home.z, 0, 0);
            worm.makeNest(home);
            l.addFreshEntity(worm);
        }
    }

    /**
     * The garden, after the anime still of the house ("Matou Mansion.png"): golden-leaved trees and
     * yellowed hedges against the dark walls, a pale lawn strewn with leaves, a paved terrace before
     * the steps. Gap-fills: where the trees stand and their shapes.
     */
    private void garden(WorldGenLevel l, BoundingBox bb) {
        // the terrace: grey flags across the front, the path to the steps
        for (int x = 7; x <= X1; x++)
            for (int z = 0; z <= 1; z++) placeBlock(l, b((x + z) % 2 == 0 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE), x, 0, z, bb);
        box(l, bb, 9, 0, 2, 13, 0, 2, b(Blocks.STONE_BRICKS));
        // yellowed hedges along the front wall either side of the porch
        BlockState hedge = b(Blocks.ORANGE_POPLAR_LEAVES).setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        box(l, bb, 7, 1, 2, 8, 1, 2, hedge);
        box(l, bb, 14, 1, 2, X1, 1, 2, hedge);
        // golden trees at the corners and down the west side
        for (int[] t : new int[][]{{22, 2}, {22, 18}, {1, 18}, {1, 10}}) tree(l, bb, t[0], t[1]);
        // the pale lawn, strewn with fallen leaves
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++)
                if (worn(x, 1, z, 3) && getBlock(l, x, 0, z, bb).is(Blocks.GRASS_BLOCK) && getBlock(l, x, 1, z, bb).isAir())
                    placeBlock(l, b(Blocks.LEAF_LITTER), x, 1, z, bb);
    }

    /** A poplar in its autumn gold: a trunk and a round crown, the leaves only where nothing else stands. */
    private void tree(WorldGenLevel l, BoundingBox bb, int x, int z) {
        BlockState leaves = b(Blocks.YELLOW_POPLAR_LEAVES).setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (int dx = -2; dx <= 2; dx++)
            for (int dy = 3; dy <= 7; dy++)
                for (int dz = -2; dz <= 2; dz++) {
                    int r = dx * dx + (dy - 5) * (dy - 5) + dz * dz;
                    if (r > 6 || x + dx < 0 || x + dx >= WIDTH || z + dz < 0 || z + dz >= LENGTH) continue;
                    if (getBlock(l, x + dx, dy, z + dz, bb).isAir()) placeBlock(l, leaves, x + dx, dy, z + dz, bb);
                }
        box(l, bb, x, 1, z, x, 5, z, b(Blocks.POPLAR_LOG));
    }

    /** The mansion: two storeys of dark stone, banded, under a hipped slate roof with dormers and chimneys; ivy on the front. */
    private void house(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.DEEPSLATE_BRICKS), base = b(Blocks.POLISHED_BLACKSTONE), floor = b(Blocks.DARK_OAK_PLANKS);
        walls(l, bb, X0, 1, Z0, X1, EAVES - 1, Z1, stone);
        walls(l, bb, X0, 1, Z0, X1, 1, Z1, base);
        walls(l, bb, X0, UPPER, Z0, X1, UPPER, Z1, base);
        walls(l, bb, X0, EAVES - 1, Z0, X1, EAVES - 1, Z1, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
        for (int x = X0; x <= X1; x++)
            for (int z = Z0; z <= Z1; z++)
                if ((x == X0 || x == X1 || z == Z0 || z == Z1) && worn(x, 3, z, 7)) placeBlock(l, b(Blocks.CRACKED_DEEPSLATE_BRICKS), x, 3, z, bb);
        box(l, bb, X0 + 1, 0, Z0 + 1, X1 - 1, 0, Z1 - 1, floor);
        box(l, bb, X0 + 1, UPPER, Z0 + 1, X1 - 1, UPPER, Z1 - 1, floor);
        // tall grey windows with sills on both storeys, all round
        for (int y : new int[]{2, UPPER + 2}) {
            for (int x = X0 + 2; x <= X1 - 2; x += 3) {
                if (y == 2 && Math.abs(x - 11) <= 1) continue;
                for (int z : new int[]{Z0, Z1}) box(l, bb, x, y, z, x, y + 1, z, pane(false));
                placeBlock(l, upsideDown(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH), x, y - 1, Z0 - 1, bb);
            }
            for (int z = Z0 + 3; z <= Z1 - 2; z += 3) {
                box(l, bb, X0, y, z, X0, y + 1, z, pane(true));
                if (z >= 6 && z <= 14) continue;   // the conservatory stands against the east wall there
                box(l, bb, X1, y, z, X1, y + 1, z, pane(true));
            }
        }
        // the front door under a little porch, its steps
        BlockState door = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, Direction.NORTH);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 11, 1, Z0, bb);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 11, 2, Z0, bb);
        for (int x : new int[]{9, 13}) box(l, bb, x, 1, 1, x, 3, 1, b(Blocks.DARK_OAK_LOG));
        box(l, bb, 9, 4, 1, 13, 4, 2, b(Blocks.POLISHED_BLACKSTONE_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        box(l, bb, 10, 0, 1, 12, 0, 2, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
        // the hipped slate roof, dormers on the front slope, two chimneys
        for (int i = 0; i < 6; i++) {
            int y = EAVES + i;
            box(l, bb, X0 - 1 + i, y, Z0 - 1 + i, X1 + 1 - i, y, Z0 - 1 + i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
            box(l, bb, X0 - 1 + i, y, Z1 + 1 - i, X1 + 1 - i, y, Z1 + 1 - i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
            box(l, bb, X0 - 1 + i, y, Z0 + i, X0 - 1 + i, y, Z1 - i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
            box(l, bb, X1 + 1 - i, y, Z0 + i, X1 + 1 - i, y, Z1 - i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
        }
        box(l, bb, X0 + 5, EAVES + 5, Z0 + 5, X1 - 5, EAVES + 5, Z1 - 5, b(Blocks.DEEPSLATE_TILES));
        for (int x : new int[]{8, 14}) {
            box(l, bb, x - 1, EAVES, Z0, x + 1, EAVES + 1, Z0 + 1, b(Blocks.DEEPSLATE_BRICKS));
            placeBlock(l, pane(false), x, EAVES, Z0, bb);
            placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST), x - 1, EAVES + 2, Z0, bb);
            placeBlock(l, b(Blocks.DEEPSLATE_TILES), x, EAVES + 2, Z0, bb);
            placeBlock(l, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST), x + 1, EAVES + 2, Z0, bb);
        }
        for (int[] c : new int[][]{{7, Z1 - 2}, {16, Z1 - 3}}) box(l, bb, c[0], EAVES + 2, c[1], c[0] + 1, EAVES + 7, c[1], b(Blocks.BRICKS));
        // ivy over the front; overgrown, over all of it and higher
        for (int x = X0 + 1; x < X1; x++)
            if ((overgrown() || worn(x, 1, Z0, 3)) && Math.abs(x - 11) > 2)
                box(l, bb, x, 1, Z0 - 1, x, 2 + Math.floorMod(x * 7, 6) + (overgrown() ? 3 : 0), Z0 - 1, b(Blocks.VINE).setValue(VineBlock.SOUTH, true));
    }

    /** The round tower at the front corner, under a conical slate roof. */
    private void tower(WorldGenLevel l, BoundingBox bb) {
        int cx = 3, cz = 3, top = 15;   // it stands a storey above the roof's eaves, as in the stills
        for (int x = cx - 3; x <= cx + 3; x++)
            for (int z = cz - 3; z <= cz + 3; z++) {
                double r = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                if (r > 3.4) continue;
                boolean wall = r > 2.3;
                for (int y = 1; y <= top; y++)
                    placeBlock(l, wall ? (y == 1 || y == UPPER ? b(Blocks.POLISHED_BLACKSTONE) : b(Blocks.DEEPSLATE_BRICKS)) : b(Blocks.AIR), x, y, z, bb);
                placeBlock(l, b(Blocks.DARK_OAK_PLANKS), x, 0, z, bb);
                if (!wall) placeBlock(l, b(Blocks.DARK_OAK_PLANKS), x, UPPER, z, bb);
            }
        for (int y : new int[]{2, UPPER + 2, UPPER + 5}) {
            placeBlock(l, pane(false), cx, y, cz - 3, bb);
            placeBlock(l, pane(true), cx - 3, y, cz, bb);
            placeBlock(l, pane(false), cx, y + 1, cz - 3, bb);
            placeBlock(l, pane(true), cx - 3, y + 1, cz, bb);
        }
        // the cone
        for (int i = 0; i <= 4; i++) {
            double rr = 3.6 - i * 0.85;
            for (int x = cx - 4; x <= cx + 4; x++)
                for (int z = cz - 4; z <= cz + 4; z++) {
                    double r = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                    if (r <= rr) placeBlock(l, b(Blocks.DEEPSLATE_TILES), x, top + 1 + i, z, bb);
                }
        }
        box(l, bb, cx, top + 6, cz, cx, top + 7, cz, b(Blocks.POLISHED_BLACKSTONE_WALL));
        placeBlock(l, soulLamp(), cx, top, cz, bb);
    }

    /** The conservatory against the east wall: glass walls on a stone base, a stepped glass roof. */
    private void conservatory(WorldGenLevel l, BoundingBox bb) {
        int x0 = X1 + 1, x1 = WIDTH - 1, z0 = 6, z1 = 14;
        box(l, bb, x0, 0, z0, x1, 0, z1, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
        walls(l, bb, x0, 1, z0, x1, 1, z1, b(Blocks.POLISHED_BLACKSTONE));
        for (int y = 2; y <= 5; y++) {
            box(l, bb, x1, y, z0, x1, y, z1, b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true));
            box(l, bb, x0, y, z0, x1, y, z0, b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
            box(l, bb, x0, y, z1, x1, y, z1, b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
        }
        for (int[] p : new int[][]{{x1, z0}, {x1, z1}, {x1, (z0 + z1) / 2}, {x0, z0}, {x0, z1}}) box(l, bb, p[0], 1, p[1], p[0], 5, p[1], b(Blocks.DARK_OAK_LOG));
        for (int i = 0; i < 3; i++) box(l, bb, x0, 6 + i, z0 + i, x1 - i, 6 + i, z1 - i, b(Blocks.GLASS));
        box(l, bb, x0, 9, z0 + 3, x1 - 3, 9, z1 - 3, b(Blocks.GLASS));
        // a door from the house, plants on the base course and the floor, a small table
        box(l, bb, X1, 1, 10, X1, 2, 10, b(Blocks.AIR));
        for (int z = z0 + 1; z <= z1 - 1; z += 2) placeBlock(l, b(Blocks.POTTED_FERN), x1 - 1, 1, z, bb);
        placeBlock(l, b(Blocks.POTTED_AZALEA), x0 + 1, 1, z0 + 1, bb);
        placeBlock(l, b(Blocks.POTTED_AZALEA), x0 + 1, 1, z1 - 1, bb);
        placeBlock(l, b(Blocks.DARK_OAK_FENCE), x0 + 2, 1, 10, bb);
        placeBlock(l, b(Blocks.CARPET.pick(DyeColor.WHITE)), x0 + 2, 2, 10, bb);
    }

    /** The rooms: hall, library, drawing room below; bedrooms and Zouken's study above. */
    private void rooms(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        BlockState plank = b(Blocks.DARK_OAK_PLANKS), shelf = b(Blocks.BOOKSHELF);
        // partitions with doorways: the hall down the middle, the library west, the drawing room east
        for (int x : new int[]{8, 14}) {
            box(l, bb, x, 1, Z0 + 1, x, UPPER - 1, Z1 - 1, plank);
            box(l, bb, x, 1, 9, x, 2, 10, b(Blocks.AIR));
        }
        box(l, bb, 9, 1, Z0 + 1, 13, 1, 12, b(Blocks.CARPET.pick(DyeColor.RED)));
        // the library: shelves round the walls, the lectern, the chest of the family's books
        for (int z = Z0 + 1; z <= Z1 - 1; z++)
            for (int y = 1; y <= 3; y++) if ((z - Z0) % 3 != 0 || y == 1) placeBlock(l, shelf, X0 + 1, y, z, bb);
        for (int x = X0 + 2; x <= 7; x++) box(l, bb, x, 1, Z1 - 1, x, 3, Z1 - 1, shelf);
        placeBlock(l, b(Blocks.LECTERN), 6, 1, 8, bb);
        createChest(l, bb, random, 5, 1, Z1 - 2, LIBRARY);
        placeBlock(l, soulLamp(), 6, UPPER - 1, 10, bb);
        // the drawing room (its front holds the way down to the pit): a hearth in the east wall at the back,
        // armchairs on a rug, a low table
        placeBlock(l, b(Blocks.SOUL_CAMPFIRE), X1 - 1, 1, 12, bb);
        box(l, bb, X1 - 1, 1, 11, X1 - 1, 2, 11, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
        box(l, bb, X1 - 1, 1, 13, X1 - 1, 2, 13, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
        box(l, bb, X1 - 1, 3, 11, X1 - 1, 3, 13, upsideDown(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.EAST));
        box(l, bb, 15, 1, 10, 17, 1, 14, b(Blocks.CARPET.pick(DyeColor.PURPLE)));
        placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.PURPLE), Direction.WEST), 15, 1, 12, bb);
        placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.PURPLE), Direction.SOUTH), 16, 1, 10, bb);
        placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.PURPLE), Direction.NORTH), 16, 1, 14, bb);
        placeBlock(l, b(Blocks.DARK_OAK_SLAB), 16, 1, 12, bb);
        placeBlock(l, soulLamp(), 16, UPPER - 1, 10, bb);
        // a stair up from the hall's back to the floor above
        for (int i = 0; i < 4; i++) placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH), 12, 1 + i, Z1 - 5 + i, bb);
        box(l, bb, 12, UPPER, Z1 - 4, 12, UPPER, Z1 - 1, b(Blocks.AIR));
        placeBlock(l, soulLamp(), 11, UPPER - 1, 6, bb);
        // upstairs: two bedrooms west, Zouken's study east; cobwebs in the corners
        int y = UPPER + 1;
        box(l, bb, 10, y, Z0 + 1, 10, EAVES - 2, Z1 - 1, plank);
        box(l, bb, 10, y, 9, 10, y + 1, 9, b(Blocks.AIR));
        box(l, bb, X0 + 1, y, 10, 9, EAVES - 2, 10, plank);
        box(l, bb, 7, y, 10, 7, y + 1, 10, b(Blocks.AIR));
        for (int[] bdz : new int[][]{{5, Z0 + 2}, {5, Z1 - 3}}) {
            BlockState bed = b(Blocks.BED.pick(DyeColor.PURPLE)).setValue(HorizontalDirectionalBlock.FACING, Direction.WEST);
            placeBlock(l, bed.setValue(BedBlock.PART, BedPart.FOOT), bdz[0], y, bdz[1], bb);
            placeBlock(l, bed.setValue(BedBlock.PART, BedPart.HEAD), bdz[0] - 1, y, bdz[1], bb);
        }
        for (int z = Z0 + 1; z <= Z1 - 1; z++) box(l, bb, X1 - 1, y, z, X1 - 1, y + 2, z, shelf);
        placeBlock(l, b(Blocks.LECTERN), 15, y, 9, bb);
        box(l, bb, 13, y, 12, 15, y, 12, b(Blocks.DARK_OAK_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
        placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH), 14, y, 13, bb);
        placeBlock(l, b(ModBlocks.WORM_JAR.get()), 13, y + 1, 12, bb);
        for (int[] p : new int[][]{{6, EAVES - 2, 6}, {15, EAVES - 2, 9}, {11, EAVES - 2, 13}}) placeBlock(l, soulLamp(), p[0], p[1], p[2], bb);
        for (int[] p : new int[][]{{X0 + 1, 4, Z0 + 1}, {X1 - 1, 4, Z0 + 1}, {X0 + 1, EAVES - 2, Z1 - 1}, {X1 - 2, EAVES - 2, Z0 + 1}, {9, EAVES - 2, Z1 - 1}})
            placeBlock(l, b(Blocks.COBWEB), p[0], p[1], p[2], bb);
    }

    /**
     * The worm pit beneath: a tall square chamber, its walls a grid of small square niches (some
     * holding worm jars or soul lamps), a skylight above, the floor Worm Pits full of worms, Giant
     * Worm cocoons by the walls.
     */
    private void pit(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.DEEPSLATE_BRICKS), dark = b(Blocks.POLISHED_DEEPSLATE);
        // the chamber, walled two deep: solid rock behind, the niche wall in front
        box(l, bb, PX0 - 2, -DEPTH, PZ0 - 2, PX1 + 2, -1, PZ1 + 2, stone);
        box(l, bb, PX0, -DEPTH + 1, PZ0, PX1, -1, PZ1, b(Blocks.AIR));
        for (int y = -DEPTH + 2; y <= -2; y++) {
            for (int x = PX0; x <= PX1; x++)
                for (int z : new int[]{PZ0 - 1, PZ1 + 1}) niche(l, bb, x, y, z, x, z);
            for (int z = PZ0; z <= PZ1; z++)
                for (int x : new int[]{PX0 - 1, PX1 + 1}) niche(l, bb, x, y, z, z, x);
        }
        // the floor: Worm Pits full of worms, a dark border round them
        box(l, bb, PX0, -DEPTH, PZ0, PX1, -DEPTH, PZ1, dark);
        for (int x = PX0 + 2; x <= PX1 - 1; x++)
            for (int z = PZ0 + 2; z <= PZ1 - 1; z++) {
                placeBlock(l, ModBlocks.WORM_PIT.get().defaultBlockState(), x, -DEPTH, z, bb);
                if (l.getBlockEntity(getWorldPos(x, -DEPTH, z)) instanceof WormNestBlockEntity pit)
                    for (int i = 0; i < PIT_WORMS; i++) pit.addWorm();
            }
        for (int[] c : new int[][]{{PX0, PZ1}, {PX1, PZ1}, {PX0 + 1, PZ0 + 1}, {PX1, PZ0 + 3}})
            placeBlock(l, ModBlocks.GIANT_WORM_COCOON.get().defaultBlockState(), c[0], -DEPTH + 1, c[1], bb);
        // the skylight: a square of glass in the ceiling, lit from above
        int sx = (PX0 + PX1) / 2, sz = (PZ0 + PZ1) / 2;
        box(l, bb, sx - 1, -1, sz - 1, sx + 1, -1, sz + 1, b(Blocks.STAINED_GLASS.pick(DyeColor.LIME)));
        box(l, bb, sx - 1, 0, sz - 1, sx + 1, 0, sz + 1, b(Blocks.OCHRE_FROGLIGHT));
    }

    /** One cell of the niche wall at (x, y, z): every other block a hollow, some with a worm jar or a lamp in it. */
    private void niche(WorldGenLevel l, BoundingBox bb, int x, int y, int z, int along, int across) {
        if (Math.floorMod(along, 2) == 0 && Math.floorMod(y, 2) == 0) {
            BlockState in = worn(x, y, z, 11) ? b(ModBlocks.WORM_JAR.get()) : worn(x, y, z, 13) ? b(Blocks.SOUL_LANTERN) : b(Blocks.AIR);
            placeBlock(l, in, x, y, z, bb);
        } else placeBlock(l, b(Blocks.DEEPSLATE_BRICKS), x, y, z, bb);
    }

    /** The stair down: from the hall floor, a straight flight of stone along the pit's north wall to the worms. */
    private void stairDown(WorldGenLevel l, BoundingBox bb) {
        BlockState step = stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST), stone = b(Blocks.DEEPSLATE_BRICKS);
        for (int k = 0; k < DEPTH - 1; k++) {
            int x = PX1 - k, y = -1 - k;
            placeBlock(l, step, x, y, STAIR_Z, bb);
            box(l, bb, x, -DEPTH + 1, STAIR_Z, x, y - 1, STAIR_Z, stone);   // the flight is solid beneath
            if (k <= 2) box(l, bb, x, 0, STAIR_Z, x, 0, STAIR_Z, b(Blocks.AIR));   // the opening in the hall floor
        }
        // a railing round the opening in the hall above
        box(l, bb, PX1 - 3, 1, STAIR_Z + 1, PX1, 1, STAIR_Z + 1, b(Blocks.DARK_OAK_FENCE));
        placeBlock(l, b(Blocks.DARK_OAK_FENCE), PX1 - 3, 1, STAIR_Z, bb);
    }
}
