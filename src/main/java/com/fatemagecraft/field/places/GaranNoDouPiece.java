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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Garan no Dou (伽藍の堂), Touko Aozaki's office in Mifune City. Canon (TYPE-MOON wiki, "Mifune City",
 * and its stills): "a building which was abandoned mid-construction" that Touko bought and made her
 * Magical Workshop; "the first floor is just ruins. The second and third floors are where Touko works.
 * The fourth floor was the office"; round it a Bounded Field "supposed to make it undetectable via
 * hypnotic suggestions" that "repels unwanted visitors" while mail, water and electricity still reach it.
 * The look used: a cream concrete block of four floors, rows of windows between bare columns, the
 * unfinished frame of a floor more on its roof with rebar sticking up; a cluttered workshop of puppet
 * parts with a glass floor, and the office lined with shelves round Touko's desk.
 * Gap-fills: proportions and blocks, the stairs and furniture, the Doll Bench standing for the puppet
 * work, two Runestones (Touko works runes) as the Bounded Field, one concealing and one repelling, and
 * the Workshop Core on the second floor.
 */
public class GaranNoDouPiece extends PlacePiece {
    public static final int WIDTH = 17, HEIGHT = 27, LENGTH = 15, FLOOR = 5, FLOORS = 4;
    private static final int X0 = 2, X1 = 14, Z0 = 2, Z1 = 12, ROOF = FLOOR * FLOORS;
    /** The two Runestones on the ruined first floor: concealment and repelling. */
    public static final int[][] STONES = {{4, 4}, {9, 10}};

    public GaranNoDouPiece(RandomSource random, int west, int north) {
        super(ModStructures.GARAN_NO_DOU_PIECE.get(), random, west, north, WIDTH, HEIGHT, LENGTH);
    }

    public GaranNoDouPiece(CompoundTag tag) {
        super(ModStructures.GARAN_NO_DOU_PIECE.get(), tag);
    }

    @Override
    protected BlockPos coreAt() {
        return new BlockPos(7, FLOOR + 1, 7);
    }

    @Override
    protected void build(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        ground(l, bb, b(Blocks.STONE), b(Blocks.COARSE_DIRT), HEIGHT);
        shell(l, bb);
        stairs(l, bb);
        ruins(l, bb);
        workshop(l, bb);
        office(l, bb);
        frame(l, bb);
    }

    /** Four floors of cream concrete between bare grey columns, slab bands at each floor, rows of windows. */
    private void shell(WorldGenLevel l, BoundingBox bb) {
        BlockState cream = b(Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE)), grey = b(Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY));
        walls(l, bb, X0, 1, Z0, X1, ROOF, Z1, cream);
        for (int f = 0; f <= FLOORS; f++) box(l, bb, X0, f * FLOOR, Z0, X1, f * FLOOR, Z1, grey);
        for (int x = X0; x <= X1; x += 4) for (int z : new int[]{Z0, Z1}) box(l, bb, x, 1, z, x, ROOF, z, grey);
        for (int z = Z0; z <= Z1; z += 5) for (int x : new int[]{X0, X1}) box(l, bb, x, 1, z, x, ROOF, z, grey);
        // windows: glazed from the second floor up, bare holes on the ruined first
        for (int f = 0; f < FLOORS; f++) {
            BlockState glassX = f == 0 ? b(Blocks.AIR) : pane(Blocks.GLASS_PANE, false), glassZ = f == 0 ? b(Blocks.AIR) : pane(Blocks.GLASS_PANE, true);
            int y = f * FLOOR + 2;
            for (int c = X0; c < X1; c += 4) for (int z : new int[]{Z0, Z1}) box(l, bb, c + 1, y, z, c + 3, y + 1, z, glassX);
            for (int c = Z0; c < Z1; c += 5) for (int x : new int[]{X0, X1}) box(l, bb, x, y, c + 2, x, y + 1, c + 3, glassZ);
        }
        box(l, bb, 7, 1, Z0, 9, 3, Z0, b(Blocks.AIR));   // the doorway, doorless
    }

    /**
     * A stair up each floor in the back corner, the flights turning: even ones along x {@code X1-1} toward
     * the back, odd ones along x {@code X1-2} toward the front, each five steps with its last in the slab above.
     */
    private void stairs(WorldGenLevel l, BoundingBox bb) {
        for (int f = 0; f < FLOORS; f++) {
            boolean even = f % 2 == 0;
            int x = even ? X1 - 1 : X1 - 2, base = f * FLOOR;
            for (int k = 0; k < FLOOR; k++) {
                int z = even ? Z0 + 2 + k : Z0 + 8 - k;
                placeBlock(l, stair(Blocks.STONE_STAIRS, even ? Direction.SOUTH : Direction.NORTH), x, base + 1 + k, z, bb);
                if (k == 2 || k == 3) placeBlock(l, b(Blocks.AIR), x, base + FLOOR, z, bb);
            }
        }
    }

    /** The first floor, "just ruins": walls broken through, rubble and cobwebs; the Runestones keep the building. */
    private void ruins(WorldGenLevel l, BoundingBox bb) {
        for (int x = X0 + 1; x < X1; x++)
            for (int y = 1; y < FLOOR; y++)
                for (int z : new int[]{Z0, Z1}) if (worn(x, y, z, 5)) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
        for (int x = X0 + 1; x < X1 - 2; x++)
            for (int z = Z0 + 1; z < Z1; z++) {
                if (worn(x, 0, z, 4)) placeBlock(l, b(Blocks.COBBLESTONE), x, 1, z, bb);
                else if (worn(x, 1, z, 6)) placeBlock(l, b(Blocks.GRAVEL), x, 1, z, bb);
            }
        for (int[] p : new int[][]{{X0 + 1, Z0 + 1}, {X1 - 3, Z1 - 1}, {X0 + 1, Z1 - 1}}) placeBlock(l, b(Blocks.COBWEB), p[0], FLOOR - 1, p[1], bb);
        field(l, bb, ModBlocks.BOUNDED_FIELD_STONE.get(), BoundedFieldMode.CONCEAL, STONES[0][0], 1, STONES[0][1]);
        field(l, bb, ModBlocks.BOUNDED_FIELD_STONE.get(), BoundedFieldMode.REPEL, STONES[1][0], 1, STONES[1][1]);
    }

    /** The second and third floors, Touko's workshop: puppet work at the Doll Benches, shelves, a floor of glass lit from below. */
    private void workshop(WorldGenLevel l, BoundingBox bb) {
        for (int f = 1; f <= 2; f++) {
            int y = f * FLOOR + 1;
            for (int z = Z0 + 1; z < Z1; z++) {
                placeBlock(l, z % 3 == 0 ? b(Blocks.BARREL) : b(Blocks.BOOKSHELF), X0 + 1, y, z, bb);
                placeBlock(l, b(Blocks.BOOKSHELF), X0 + 1, y + 1, z, bb);
            }
            placeBlock(l, b(ModBlocks.DOLL_BENCH.get()), 5, y, Z1 - 2, bb);
            placeBlock(l, b(Blocks.CRAFTING_TABLE), 7, y, Z1 - 1, bb);
            box(l, bb, 4, y, Z0 + 1, 7, y, Z0 + 1, b(Blocks.SPRUCE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
            placeBlock(l, b(Blocks.CHEST), 9, y, Z1 - 1, bb);
            placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), 6, y + FLOOR - 2, 7, bb);
        }
        // the glass floor between them, lit purple from beneath
        int y = 2 * FLOOR;
        box(l, bb, 4, y, 4, 8, y, 5, b(Blocks.STAINED_GLASS.pick(DyeColor.MAGENTA)));
        box(l, bb, 4, y, 6, 8, y, 6, b(Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY)));
        box(l, bb, 4, y, 7, 8, y, 8, b(Blocks.STAINED_GLASS.pick(DyeColor.PURPLE)));
        placeBlock(l, b(ModBlocks.DOLL_BENCH.get()), 10, 2 * FLOOR + 1, 9, bb);
        placeBlock(l, b(Blocks.CAULDRON), 4, 2 * FLOOR + 1, 10, bb);
    }

    /** The fourth floor, the office: shelves in an L round Touko's desk, a sofa for visitors. */
    private void office(WorldGenLevel l, BoundingBox bb) {
        int y = 3 * FLOOR + 1;
        for (int z = Z0 + 1; z < Z1; z++) box(l, bb, X0 + 1, y, z, X0 + 1, y + 2, z, b(Blocks.BOOKSHELF));
        for (int x = X0 + 2; x <= 9; x++) box(l, bb, x, y, Z1 - 1, x, y + 2, Z1 - 1, b(Blocks.BOOKSHELF));
        box(l, bb, 5, y, 5, 7, y, 5, b(Blocks.DARK_OAK_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
        placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH), 6, y, 4, bb);
        placeBlock(l, b(Blocks.LANTERN), 5, y + 1, 5, bb);
        for (int x = 5; x <= 8; x++) placeBlock(l, stair(Blocks.WOOL_STAIRS.pick(DyeColor.BLACK), Direction.SOUTH), x, y, 9, bb);
        box(l, bb, 5, y, 8, 8, y, 8, b(Blocks.CARPET.pick(DyeColor.GRAY)));
        placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), 7, y + FLOOR - 2, 7, bb);
    }

    /** On the roof, the bare frame of the floor never built: columns, a few beams, rebar sticking up. */
    private void frame(WorldGenLevel l, BoundingBox bb) {
        BlockState grey = b(Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY)), rebar = b(Blocks.IRON_BARS);
        int top = ROOF + 4;
        for (int x = X0; x <= X1; x += 4)
            for (int z = Z0; z <= Z1; z += 5) {
                if (z == Z0 + 5 && x > X0 && x < X1) continue;
                box(l, bb, x, ROOF + 1, z, x, top - (worn(x, 0, z, 3) ? 2 : 0), z, grey);
                box(l, bb, x, top + 1 - (worn(x, 0, z, 3) ? 2 : 0), z, x, top + 2, z, rebar);
            }
        box(l, bb, X0, top, Z0, X1, top, Z0, grey);
        box(l, bb, X0, top, Z0, X0, top, Z1, grey);
        box(l, bb, X0, ROOF + 1, Z0, X1, ROOF + 1, Z0, b(Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY)));
        for (int x = X0 + 2; x < X1; x += 2) placeBlock(l, rebar, x, ROOF + 1, Z1, bb);
    }
}
