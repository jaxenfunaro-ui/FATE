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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Einzbern Castle (アインツベルン城), Holy Grail War step 16. Canon (TYPE-MOON wiki, "Einzbern Castle"): "a Magical
 * Workshop created by the Einzbern family as a base of operations during the Fuyuki Holy Grail War", "the
 * castle-villa found at the forest in the outskirts of Fuyuki City ... brought from the Einzbern homeland"; "the
 * workshop of Illyasviel von Einzbern"; "build to look like a 'コ' when viewed from above"; "a spiritual defensive
 * wall activates itself by Illyasviel's order whenever intruders approach"; "the interior decoration is outrageously
 * luxurious"; "a wine cellar that can be accessed from a passage at left area from the lobby"; "the courtyard ... is
 * the coldest area inside the castle and, as per Illya's desires, it has a flowerbed installed"; three floors (Rin
 * turned "the third floor upside down"). Illya and her Berserker live here in the War ({@code grail.HolyGrailWar}).
 * <p>Gap-fills: the winter forest (the homeland castle's snow; it generates in snowy taiga and groves), every
 * proportion and block, the two round towers at the wings' ends, the gable roofs, the lobby's grand stair and
 * gallery, the cellar's size, the homunculus tanks and the Workshop Core in the east wing's ground floor (Illya's
 * workshop, the Einzbern craft), the defensive wall as an alarm Runestone at the court's gate.
 */
public class EinzbernCastlePiece extends PlacePiece {
    public static final int WIDTH = 41, HEIGHT = 34, LENGTH = 38, FLOOR = 6, FLOORS = 3, ROOF = FLOOR * FLOORS;
    /** The back wing (the コ's spine) and the two side wings; the lobby in the spine's middle. */
    private static final int BZ0 = 26, BZ1 = 35, WX0 = 3, WX1 = 12, EX0 = 28, EX1 = 37, FZ = 5, LX0 = 15, LX1 = 25;
    /** The alarm Runestone at the court's gate. */
    public static final BlockPos ALARM = new BlockPos(17, 1, FZ - 1);

    public EinzbernCastlePiece(RandomSource random, int west, int north) {
        super(ModStructures.EINZBERN_CASTLE_PIECE.get(), random, west, north, WIDTH, HEIGHT, LENGTH);
    }

    public EinzbernCastlePiece(CompoundTag tag) {
        super(ModStructures.EINZBERN_CASTLE_PIECE.get(), tag);
    }

    @Override
    protected BlockPos coreAt() {
        return new BlockPos(32, 1, 15);
    }

    @Override
    protected void build(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        ground(l, bb, b(Blocks.STONE), b(Blocks.SNOW_BLOCK), HEIGHT);
        wing(l, bb, WX0, 1, WX1, BZ1, false);
        wing(l, bb, EX0, 1, EX1, BZ1, false);
        wing(l, bb, WX0, BZ0, EX1, BZ1, true);
        doors(l, bb);
        lobby(l, bb);
        cellar(l, bb);
        workshop(l, bb);
        court(l, bb);
        for (int x : new int[]{WX0 + 4, EX0 + 5}) tower(l, bb, x, FZ - 1);
        roofs(l, bb);
        for (int x : new int[]{WX0 + 1, EX1 - 1}) tower(l, bb, x, BZ1 - 1);   // the back corners, after the roofs they rise through
        for (int x = WX0 + 6; x <= EX1 - 6; x += 6) box(l, bb, x, 1, BZ1 + 1, x, ROOF, BZ1 + 1, b(Blocks.POLISHED_DEEPSLATE));   // buttresses on the back
    }

    /** One wing: three floors of pale stone over a dark base, tall windows, floors of dark oak. */
    private void wing(WorldGenLevel l, BoundingBox bb, int x0, int z0, int x1, int z1, boolean spine) {
        if (!spine) z0 = FZ;
        BlockState wall = b(Blocks.STONE_BRICKS), base = b(Blocks.POLISHED_DEEPSLATE), floor = b(Blocks.DARK_OAK_PLANKS);
        box(l, bb, x0 + 1, 1, z0 + 1, x1 - 1, ROOF, z1 - 1, b(Blocks.AIR));
        walls(l, bb, x0, 1, z0, x1, ROOF, z1, wall);
        walls(l, bb, x0, 1, z0, x1, 1, z1, base);
        for (int f = 1; f <= FLOORS; f++) walls(l, bb, x0, f * FLOOR, z0, x1, f * FLOOR, z1, base);   // a dark string course at each floor, the cornice on top
        for (int f = 0; f <= FLOORS; f++) box(l, bb, x0 + 1, f * FLOOR, z0 + 1, x1 - 1, f * FLOOR, z1 - 1, f == FLOORS ? wall : floor);
        for (int f = 0; f < FLOORS; f++) {
            int y = f * FLOOR + 2;
            for (int x = x0 + 2; x <= x1 - 2; x += 3) for (int z : new int[]{z0, z1}) box(l, bb, x, y, z, x, y + 2, z, pane(Blocks.GLASS_PANE, false));
            for (int z = z0 + 2; z <= z1 - 2; z += 3) for (int x : new int[]{x0, x1}) box(l, bb, x, y, z, x, y + 2, z, pane(Blocks.GLASS_PANE, true));
            for (int x = x0 + 3; x <= x1 - 3; x += 6)   // chandeliers
                for (int z = z0 + 3; z <= z1 - 3; z += 6) placeBlock(l, b(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), x, (f + 1) * FLOOR - 1, z, bb);
        }
    }

    /** Doors from the court into each wing, and a stair up each side wing. */
    private void doors(WorldGenLevel l, BoundingBox bb) {
        box(l, bb, 19, 1, BZ0, 21, 4, BZ0, b(Blocks.AIR));   // the great door into the lobby
        for (int x : new int[]{WX1, EX0}) box(l, bb, x, 1, 15, x, 3, 16, b(Blocks.AIR));
        for (int[] w : new int[][]{{WX0 + 2, 0}, {EX1 - 2, 1}})
            for (int f = 0; f < FLOORS - 1; f++)
                for (int k = 0; k < FLOOR; k++) {
                    int z = FZ + 2 + k, y = f * FLOOR + 1 + k;
                    placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH), w[0], y, z + (f % 2) * 8, bb);
                    if (k >= 4) placeBlock(l, b(Blocks.AIR), w[0], (f + 1) * FLOOR, z + (f % 2) * 8, bb);
                }
    }

    /** The lobby: open through two floors, a red carpet to a grand stair rising to the gallery round it. */
    private void lobby(WorldGenLevel l, BoundingBox bb) {
        box(l, bb, LX0, FLOOR, BZ0 + 3, LX1, FLOOR, BZ1 - 1, b(Blocks.AIR));   // open to the second floor, the gallery left in front
        box(l, bb, LX0 - 1, 1, BZ0 + 1, LX0 - 1, FLOOR * 2 - 1, BZ1 - 1, b(Blocks.STONE_BRICKS));
        box(l, bb, LX1 + 1, 1, BZ0 + 1, LX1 + 1, FLOOR * 2 - 1, BZ1 - 1, b(Blocks.STONE_BRICKS));
        box(l, bb, LX0 - 1, 1, 30, LX0 - 1, 3, 30, b(Blocks.AIR));   // the passage at the lobby's left, to the cellar
        box(l, bb, 19, 0, BZ0 + 1, 21, 0, BZ1 - 1, b(Blocks.WOOL.pick(DyeColor.RED)));
        for (int k = 0; k < FLOOR; k++) {   // the grand stair against the back wall, up to the gallery, built solid
            box(l, bb, 18, 1, BZ1 - 1 - k, 22, k, BZ1 - 1 - k, b(Blocks.DARK_OAK_PLANKS));
            box(l, bb, 18, 1 + k, BZ1 - 1 - k, 22, 1 + k, BZ1 - 1 - k, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
        }
        for (int x = LX0; x <= LX1; x++) placeBlock(l, b(Blocks.DARK_OAK_FENCE), x, FLOOR + 1, BZ0 + 2, bb);   // the gallery's rail
        placeBlock(l, b(Blocks.IRON_CHAIN), 20, FLOOR * 2 - 1, 31, bb);   // the great chandelier
        placeBlock(l, b(Blocks.GOLD_BLOCK), 20, FLOOR * 2 - 2, 31, bb);
        placeBlock(l, b(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), 20, FLOOR * 2 - 3, 31, bb);
    }

    /** The wine cellar, down a stair from the passage at the lobby's left. */
    private void cellar(WorldGenLevel l, BoundingBox bb) {
        box(l, bb, WX0, -6, BZ0, LX0 - 2, -1, BZ1, b(Blocks.STONE_BRICKS));
        box(l, bb, WX0 + 1, -5, BZ0 + 1, LX0 - 3, -2, BZ1 - 1, b(Blocks.AIR));
        for (int k = 0; k < 6; k++) {   // down westward from the passage
            int x = LX0 - 2 - k, y = -k;
            box(l, bb, x, y + 1, 29, x, y + 3, 31, b(Blocks.AIR));
            box(l, bb, x, y, 29, x, y, 31, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
        }
        for (int x = WX0 + 1; x <= LX0 - 8; x++)
            for (int z : new int[]{BZ0 + 1, BZ1 - 1}) box(l, bb, x, -5, z, x, -4, z, b(Blocks.BARREL));
        placeBlock(l, b(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), WX0 + 4, -2, 30, bb);
    }

    /** Illya's workshop on the east wing's ground floor: homunculus tanks along the wall, the core between them. */
    private void workshop(WorldGenLevel l, BoundingBox bb) {
        box(l, bb, EX0 + 1, 0, 9, EX1 - 1, 0, 21, b(Blocks.POLISHED_DIORITE));
        for (int z = 10; z <= 20; z += 5) placeBlock(l, ModBlocks.HOMUNCULUS_TANK.get().defaultBlockState(), EX1 - 1, 1, z, bb);
        placeBlock(l, ModBlocks.DOLL_BENCH.get().defaultBlockState(), EX0 + 2, 1, 12, bb);
        placeBlock(l, ModBlocks.RITUAL_PEDESTAL.get().defaultBlockState(), EX0 + 2, 1, 18, bb);
    }

    /** The courtyard, the coldest place, with Illya's flowerbed; a low wall and gate across the コ's open side. */
    private void court(WorldGenLevel l, BoundingBox bb) {
        int x0 = WX1 + 1, x1 = EX0 - 1;
        box(l, bb, x0, 1, FZ - 1, x1, 1, FZ - 1, b(Blocks.STONE_BRICK_WALL));
        box(l, bb, 19, 1, FZ - 1, 21, 1, FZ - 1, b(Blocks.AIR));
        for (int x : new int[]{18, 22}) box(l, bb, x, 1, FZ - 1, x, 3, FZ - 1, b(Blocks.STONE_BRICKS));
        field(l, bb, ModBlocks.BOUNDED_FIELD_STONE.get(), BoundedFieldMode.ALARM, ALARM.getX(), ALARM.getY(), ALARM.getZ());
        box(l, bb, 19, 0, FZ, 21, 0, BZ0 - 1, b(Blocks.STONE_BRICKS));   // the path
        Block[] flowers = {Blocks.LILY_OF_THE_VALLEY, Blocks.WHITE_TULIP, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY};
        for (int x = 15; x <= 25; x++)
            for (int z = 12; z <= 18; z++) {
                if (x >= 19 && x <= 21) continue;
                boolean rim = x == 15 || x == 25 || z == 12 || z == 18 || x == 18 || x == 22;
                placeBlock(l, b(rim ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK), x, 0, z, bb);
                if (!rim) placeBlock(l, b(flowers[Math.floorMod(x * 3 + z, flowers.length)]), x, 1, z, bb);
            }
        for (int x = x0; x <= x1; x++)
            for (int z = FZ; z < BZ0; z++)
                if (getBlock(l, x, 1, z, bb).isAir() && getBlock(l, x, 0, z, bb).is(Blocks.SNOW_BLOCK)) placeBlock(l, b(Blocks.SNOW), x, 1, z, bb);
    }

    /** A round tower at a wing's front end, a storey above the roofs, under a cone of slate. */
    private void tower(WorldGenLevel l, BoundingBox bb, int cx, int cz) {
        int top = ROOF + FLOOR;
        for (int x = cx - 4; x <= cx + 4; x++)
            for (int z = cz - 4; z <= cz + 4; z++) {
                double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                if (d > 3.5) continue;
                for (int y = 1; y <= top; y++) {
                    boolean shell = d > 2.5, window = shell && y % FLOOR == 3 && (x == cx || z == cz);
                    placeBlock(l, shell ? b(window ? Blocks.GLASS : Blocks.STONE_BRICKS) : y % FLOOR == 0 ? b(Blocks.DARK_OAK_PLANKS) : b(Blocks.AIR), x, y, z, bb);
                }
                for (int y = top + 1; y <= top + 8; y++) {   // the cone
                    double r = 3.5 * (1 - (y - top - 1) / 8.0);
                    if (d <= r && d > r - 1.2) placeBlock(l, b(Blocks.DEEPSLATE_TILES), x, y, z, bb);
                }
            }
        placeBlock(l, b(Blocks.END_ROD), cx, top + 9, cz, bb);   // the spire's finial
    }

    /** Steep gable roofs of slate on the three wings. */
    private void roofs(WorldGenLevel l, BoundingBox bb) {
        for (int i = 0; i <= 5; i++) {
            int y = ROOF + 1 + i;
            box(l, bb, WX0 - 1, y, BZ0 - 1 + i, EX1 + 1, y, BZ0 - 1 + i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
            box(l, bb, WX0 - 1, y, BZ1 + 1 - i, EX1 + 1, y, BZ1 + 1 - i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
            for (int x : new int[]{WX0, EX1}) box(l, bb, x, y, BZ0 + i, x, y, BZ1 - i, b(Blocks.STONE_BRICKS));
            for (int[] w : new int[][]{{WX0, WX1}, {EX0, EX1}}) {
                box(l, bb, w[0] - 1 + i, y, FZ - 1, w[0] - 1 + i, y, BZ0 - 2 + i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
                box(l, bb, w[1] + 1 - i, y, FZ - 1, w[1] + 1 - i, y, BZ0 - 2 + i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
                box(l, bb, w[0] + i, y, FZ, w[1] - i, y, FZ, b(Blocks.STONE_BRICKS));
            }
        }
        box(l, bb, WX0, ROOF + 6, 30, EX1, ROOF + 6, 31, b(Blocks.DEEPSLATE_TILE_SLAB));
    }
}
