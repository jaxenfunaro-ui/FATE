package com.fatemagecraft.field.places;

import com.fatemagecraft.field.BoundedFieldMode;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The Tohsaka residence. Canon (TYPE-MOON wiki, "Tohsaka residence", and its anime stills): the Tohsaka
 * family's two-story Western mansion with a basement in Fuyuki's foreign-style houses district, "known
 * throughout the neighborhood for being a haunted house" and "protected by a strong Bounded Field";
 * Tokiomi's workshop is in the basement, where the Summoning Circle is drawn. The look used, from the
 * Fate/Zero and Unlimited Blade Works stills: dark walls with dark timber, a salmon-red hipped tile roof,
 * a tall brick chimney, an upper bay window with ivy over the front, old trees round it; the study lined
 * with shelves; the basement a stone barrel vault cluttered with shelves and tools, the circle on its floor.
 * Gap-fills: proportions and blocks, the rooms and furniture, Jewel Barriers (the Tohsaka are jewel
 * magi) set to repel as the strong Bounded Field, and the Workshop Core beside the circle.
 */
public class TohsakaResidencePiece extends PlacePiece {
    public static final int WIDTH = 23, HEIGHT = 22, LENGTH = 21, DEPTH = 6;
    private static final int X0 = 3, X1 = 19, Z0 = 4, Z1 = 16, UPPER = 5, EAVES = 10;
    /** The cellar's inside, and the stair lane down into it. */
    private static final int CX0 = 5, CX1 = 17, CZ0 = 6, CZ1 = 14, STAIR_Z = 10;
    /** The Jewel Barriers at the garden's corners. */
    public static final int[][] BARRIERS = {{1, 1}, {WIDTH - 2, 1}, {1, LENGTH - 2}, {WIDTH - 2, LENGTH - 2}};

    public TohsakaResidencePiece(RandomSource random, int west, int north) {
        super(ModStructures.TOHSAKA_RESIDENCE_PIECE.get(), random, west, north, WIDTH, HEIGHT, LENGTH);
    }

    public TohsakaResidencePiece(CompoundTag tag) {
        super(ModStructures.TOHSAKA_RESIDENCE_PIECE.get(), tag);
    }

    @Override
    protected BlockPos coreAt() {
        return new BlockPos(CX0 + 1, -DEPTH + 1, CZ0 + 2);
    }

    @Override
    protected void build(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        ground(l, bb, b(Blocks.STONE_BRICKS), b(Blocks.GRASS_BLOCK), HEIGHT);
        cellar(l, bb);
        house(l, bb);
        roof(l, bb);
        rooms(l, bb);
        garden(l, bb);
    }

    /** Tokiomi's workshop: a stone barrel vault, shelves of tools and jewels, the Summoning Circle on its floor. */
    private void cellar(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.STONE_BRICKS);
        box(l, bb, CX0 - 1, -DEPTH - 1, CZ0 - 1, CX1 + 1, -1, CZ1 + 1, stone);
        box(l, bb, CX0, -DEPTH + 1, CZ0, CX1, -1, CZ1, b(Blocks.AIR));
        box(l, bb, CX0, -DEPTH, CZ0, CX1, -DEPTH, CZ1, b(Blocks.POLISHED_ANDESITE));
        // the vault: its springing along both long walls
        box(l, bb, CX0, -1, CZ0, CX1, -1, CZ0, stone);
        box(l, bb, CX0, -1, CZ1, CX1, -1, CZ1, stone);
        box(l, bb, CX0, -2, CZ0, CX1, -2, CZ0, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
        box(l, bb, CX0, -1, CZ0 + 1, CX1, -1, CZ0 + 1, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
        box(l, bb, CX0, -2, CZ1, CX1, -2, CZ1, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
        box(l, bb, CX0, -1, CZ1 - 1, CX1, -1, CZ1 - 1, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
        // cluttered shelves along the north wall: books, barrels, jewels, a cauldron and a brewing stand
        int y = -DEPTH + 1;
        for (int x = CX0; x <= CX1 - 7; x++) {
            placeBlock(l, x % 3 == 0 ? b(Blocks.BARREL) : b(Blocks.BOOKSHELF), x, y, CZ0, bb);
            placeBlock(l, b(Blocks.BOOKSHELF), x, y + 1, CZ0, bb);
            if (x % 2 == 0) placeBlock(l, b(Blocks.AMETHYST_CLUSTER), x, y + 2, CZ0, bb);
        }
        placeBlock(l, b(Blocks.CAULDRON), CX1 - 6, y, CZ0, bb);
        placeBlock(l, b(Blocks.BREWING_STAND), CX1 - 5, y, CZ0, bb);
        // along the south wall: a work table, chests, a mirror's frame of iron
        box(l, bb, CX0 + 2, y, CZ1, CX0 + 5, y, CZ1, b(Blocks.DARK_OAK_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
        placeBlock(l, b(Blocks.CHEST), CX0, y, CZ1, bb);
        placeBlock(l, b(Blocks.CHEST), CX0 + 1, y, CZ1, bb);
        placeBlock(l, b(Blocks.LECTERN), CX0 + 6, y, CZ1, bb);
        box(l, bb, CX0 + 8, y, CZ1, CX0 + 9, y + 1, CZ1, b(Blocks.IRON_BARS));
        // the Summoning Circle, drawn three blocks across in the middle of the floor
        placeBlock(l, b(ModBlocks.SUMMONING_CIRCLE.get()), CX0 + 4, -DEPTH + 1, STAIR_Z, bb);
        for (int x : new int[]{CX0 + 1, CX0 + 7, CX1 - 1})
            placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), x, -1, STAIR_Z - 1, bb);
        // the stair down from the hall: a straight stone flight along the vault's middle
        for (int k = 0; k <= DEPTH; k++) placeBlock(l, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST), CX1 - k, -k, STAIR_Z, bb);
        box(l, bb, CX1 - 2, 0, STAIR_Z, CX1 - 1, 0, STAIR_Z, b(Blocks.AIR));
    }

    /** Two storeys of dark walls framed in dark timber on a stone base, an upper bay window, ivy over the front. */
    private void house(WorldGenLevel l, BoundingBox bb) {
        BlockState wall = b(Blocks.DARK_OAK_PLANKS), post = b(Blocks.STRIPPED_DARK_OAK_LOG), floor = b(Blocks.SPRUCE_PLANKS);
        walls(l, bb, X0, 1, Z0, X1, EAVES - 1, Z1, wall);
        walls(l, bb, X0, 1, Z0, X1, 1, Z1, b(Blocks.STONE_BRICKS));
        walls(l, bb, X0, UPPER, Z0, X1, UPPER, Z1, b(Blocks.DARK_OAK_LOG).setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
        for (int x = X0; x <= X1; x += 4) for (int z : new int[]{Z0, Z1}) box(l, bb, x, 2, z, x, EAVES - 1, z, post);
        for (int z = Z0; z <= Z1; z += 4) for (int x : new int[]{X0, X1}) box(l, bb, x, 2, z, x, EAVES - 1, z, post);
        box(l, bb, X0 + 1, 0, Z0 + 1, X1 - 1, 0, Z1 - 1, floor);
        box(l, bb, X0 + 1, UPPER, Z0 + 1, X1 - 1, UPPER, Z1 - 1, floor);
        // tall windows, two panes high, on both storeys
        for (int y : new int[]{2, UPPER + 2}) {
            for (int x = X0 + 2; x <= X1 - 2; x += 4) {
                if (y == 2 && Math.abs(x - 11) <= 1 || y > 2 && x >= 8 && x <= 14) continue;
                for (int z : new int[]{Z0, Z1}) box(l, bb, x, y, z, x, y + 1, z, pane(Blocks.GLASS_PANE, false));
            }
            for (int z = Z0 + 2; z <= Z1 - 2; z += 4)
                for (int x : new int[]{X0, X1}) box(l, bb, x, y, z, x, y + 1, z, pane(Blocks.GLASS_PANE, true));
        }
        // the front door under a porch, its steps
        BlockState door = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, Direction.NORTH);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 11, 1, Z0, bb);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 11, 2, Z0, bb);
        box(l, bb, 10, 0, Z0 - 2, 12, 0, Z0 - 1, b(Blocks.POLISHED_ANDESITE));
        for (int x : new int[]{9, 13}) box(l, bb, x, 1, Z0 - 2, x, 3, Z0 - 2, b(Blocks.DARK_OAK_FENCE));
        box(l, bb, 9, 4, Z0 - 2, 13, 4, Z0 - 1, b(Blocks.POLISHED_GRANITE_SLAB));
        // the upper bay window, glazed on three sides, opening into the hall behind it
        int y0 = UPPER + 1;
        box(l, bb, 8, UPPER, Z0 - 1, 14, UPPER, Z0 - 1, wall);
        box(l, bb, 9, y0, Z0 - 1, 13, y0 + 2, Z0 - 1, pane(Blocks.GLASS_PANE, false));
        for (int x : new int[]{8, 14}) box(l, bb, x, y0, Z0 - 1, x, y0 + 2, Z0 - 1, post);
        box(l, bb, 8, y0 + 3, Z0 - 1, 14, y0 + 3, Z0 - 1, b(Blocks.POLISHED_GRANITE_SLAB));
        box(l, bb, 9, y0, Z0, 13, y0 + 2, Z0, b(Blocks.AIR));
        // ivy over the front, thick about the bay
        for (int x = X0 + 1; x < X1; x++) {
            if (Math.abs(x - 11) <= 2 || !worn(x, 1, Z0, 2) && (x < 7 || x > 15)) continue;
            int top = x >= 7 && x <= 15 ? UPPER : 2 + Math.floorMod(x * 7, 6);
            box(l, bb, x, 1, Z0 - 1, x, top - 1, Z0 - 1, b(Blocks.VINE).setValue(VineBlock.SOUTH, true));
        }
    }

    /** A hipped roof of salmon-red tiles, two brick chimneys, the taller at the back. */
    private void roof(WorldGenLevel l, BoundingBox bb) {
        net.minecraft.world.level.block.Block tile = Blocks.POLISHED_GRANITE_STAIRS;
        for (int i = 0; i <= 6; i++) {
            int y = EAVES + i;
            box(l, bb, X0 - 1 + i, y, Z0 - 1 + i, X1 + 1 - i, y, Z0 - 1 + i, stair(tile, Direction.SOUTH));
            box(l, bb, X0 - 1 + i, y, Z1 + 1 - i, X1 + 1 - i, y, Z1 + 1 - i, stair(tile, Direction.NORTH));
            box(l, bb, X0 - 1 + i, y, Z0 + i, X0 - 1 + i, y, Z1 - i, stair(tile, Direction.EAST));
            box(l, bb, X1 + 1 - i, y, Z0 + i, X1 + 1 - i, y, Z1 - i, stair(tile, Direction.WEST));
        }
        box(l, bb, X0 + 6, EAVES + 6, Z0 + 6, X1 - 6, EAVES + 6, Z1 - 6, b(Blocks.POLISHED_GRANITE));
        box(l, bb, 15, EAVES + 1, Z1 - 3, 15, EAVES + 10, Z1 - 3, b(Blocks.BRICKS));
        box(l, bb, 6, EAVES + 1, Z0 + 4, 6, EAVES + 7, Z0 + 4, b(Blocks.BRICKS));
    }

    /** The hall and living room below; Tokiomi's study and Rin's bedroom above. */
    private void rooms(WorldGenLevel l, BoundingBox bb) {
        BlockState plank = b(Blocks.DARK_OAK_PLANKS), shelf = b(Blocks.BOOKSHELF);
        // the hall down the middle, a red carpet to the stair up at its back
        for (int x : new int[]{8, 14}) {
            box(l, bb, x, 1, Z0 + 1, x, UPPER - 1, Z1 - 1, plank);
            box(l, bb, x, 1, 6, x, 2, 6, b(Blocks.AIR));
        }
        box(l, bb, 10, 1, Z0 + 1, 12, 1, Z1 - 6, b(Blocks.CARPET.pick(DyeColor.RED)));
        for (int k = 0; k <= 4; k++) placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH), 11, 1 + k, Z1 - 5 + k, bb);
        box(l, bb, 11, UPPER, Z1 - 3, 11, UPPER, Z1 - 2, b(Blocks.AIR));
        // the living room (west): red sofas round a low table, a tall clock in the corner
        box(l, bb, X0 + 1, 1, Z0 + 1, 7, 1, Z1 - 1, b(Blocks.CARPET.pick(DyeColor.RED)));
        for (int z = 8; z <= 11; z++) placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.WEST), X0 + 1, 1, z, bb);
        placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.NORTH), 5, 1, 7, bb);
        placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.SOUTH), 5, 1, 12, bb);
        box(l, bb, 5, 1, 9, 6, 1, 10, b(Blocks.DARK_OAK_SLAB));
        box(l, bb, 7, 1, Z0 + 1, 7, 3, Z0 + 1, b(Blocks.DARK_OAK_LOG));
        // the east room holds the stair down to the workshop, a railing round its opening
        box(l, bb, CX1 - 2, 1, STAIR_Z - 1, CX1, 1, STAIR_Z - 1, b(Blocks.DARK_OAK_FENCE));
        box(l, bb, CX1 - 2, 1, STAIR_Z + 1, CX1, 1, STAIR_Z + 1, b(Blocks.DARK_OAK_FENCE));
        for (int[] p : new int[][]{{5, 9}, {11, 8}, {17, 13}}) placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), p[0], UPPER - 1, p[1], bb);
        // upstairs: Tokiomi's study west, lined with shelves round a desk; Rin's bedroom east
        int y = UPPER + 1;
        for (int x : new int[]{8, 14}) {
            box(l, bb, x, y, Z0 + 1, x, EAVES - 2, Z1 - 1, plank);
            box(l, bb, x, y, 10, x, y + 1, 10, b(Blocks.AIR));
        }
        for (int z = Z0 + 1; z <= Z1 - 1; z++) box(l, bb, X0 + 1, y, z, X0 + 1, y + 2, z, shelf);
        for (int x = X0 + 2; x <= 7; x++) box(l, bb, x, y, Z1 - 1, x, y + 2, Z1 - 1, shelf);
        box(l, bb, 5, y, 8, 6, y, 8, b(Blocks.DARK_OAK_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
        placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH), 5, y, 9, bb);
        placeBlock(l, b(Blocks.LECTERN), 6, y, 12, bb);
        BlockState bed = b(Blocks.BED.pick(DyeColor.RED)).setValue(HorizontalDirectionalBlock.FACING, Direction.EAST);
        placeBlock(l, bed.setValue(BedBlock.PART, BedPart.FOOT), 17, y, 13, bb);
        placeBlock(l, bed.setValue(BedBlock.PART, BedPart.HEAD), 18, y, 13, bb);
        box(l, bb, 15, y, Z1 - 1, 18, y, Z1 - 1, b(Blocks.CARPET.pick(DyeColor.RED)));
        box(l, bb, X1 - 1, y, Z0 + 1, X1 - 1, y + 2, Z0 + 2, b(Blocks.DARK_OAK_PLANKS));
        for (int[] p : new int[][]{{5, 10}, {11, 8}, {16, 9}}) placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), p[0], EAVES - 2, p[1], bb);
    }

    /** Old trees round the house, a low wall and railing along the street, the Jewel Barriers at the corners. */
    private void garden(WorldGenLevel l, BoundingBox bb) {
        box(l, bb, 0, 1, 0, WIDTH - 1, 1, 0, b(Blocks.STONE_BRICKS));
        box(l, bb, 0, 2, 0, WIDTH - 1, 2, 0, pane(Blocks.IRON_BARS, false));
        box(l, bb, 10, 1, 0, 12, 2, 0, b(Blocks.AIR));
        box(l, bb, 10, 0, 0, 12, 0, Z0 - 3, b(Blocks.POLISHED_ANDESITE));
        for (int[] t : new int[][]{{1, 7}, {1, 15}, {21, 6}, {21, 17}}) tree(l, bb, t[0], t[1]);
        for (int[] c : BARRIERS) field(l, bb, ModBlocks.JEWEL_BARRIER.get(), BoundedFieldMode.REPEL, c[0], 1, c[1]);
    }

    /** A dark old tree: a trunk and a round crown, its leaves only where nothing else stands. */
    private void tree(WorldGenLevel l, BoundingBox bb, int x, int z) {
        BlockState leaves = b(Blocks.DARK_OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -2; dx <= 2; dx++)
            for (int dy = 5; dy <= 10; dy++)
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + (dy - 7) * (dy - 7) + dz * dz > 7 || x + dx < 0 || x + dx >= WIDTH || z + dz < 0 || z + dz >= LENGTH) continue;
                    if (getBlock(l, x + dx, dy, z + dz, bb).isAir()) placeBlock(l, leaves, x + dx, dy, z + dz, bb);
                }
        box(l, bb, x, 1, z, x, 8, z, b(Blocks.DARK_OAK_LOG));
    }
}
