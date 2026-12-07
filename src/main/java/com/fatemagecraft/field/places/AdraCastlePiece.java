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
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Adra Castle (剥離城アドラ), the Ashborn family's Magical Workshop in the West of England. Canon (TYPE-MOON
 * wiki, "Adra Castle", its floor plan from the novel and the Case Files manga): "a two floor structure, a
 * giant grey castle with curving spires and warped ramparts in the middle of a forest", "built in somewhat
 * of a C-shape" like a magatama or a curled fetus seen from above, "with arm-like walls stretched out
 * around it and a tranquil lake expanding behind it"; "its great leaning spire", "the crumbling castle
 * gate", "the main building on the other side"; "a rugged draw bridge led to the castle gate, behind which
 * was some rose bushes" and an English garden. The plan: an arc of rooms curling round a court, a round
 * hall at one end, the main block with the stairs at the other. Inside everything is angels: "rows upon
 * rows of Angel statues ... some wood, some iron, some even sculpted from what appeared to be crystal",
 * stained glass of cupids, a chandelier of wings and halo, the second-story balcony adorned with sculpted
 * angels, and "the massive statue of Archangel Michael" with "in one hand a sword, and in the other a pair
 * of scales". "At the end of descending stairs hidden behind a Bounded Field was Geryon Ashborn's private
 * room ... a simple windowless room containing a bed, a desk", magecraft tools and torture devices, and
 * on the desk "the Castle's foundational formula".
 * Gap-fills: proportions and blocks, the room count, the statues' shapes, which end holds the round hall,
 * the moat under the drawbridge, a Ritual Circle set to conceal as that Bounded Field, and the Workshop
 * Core at the foundational formula in Geryon's room. The core is underground, so it cannot be a
 * wilderness Workshop (that rule wants open sky).
 */
public class AdraCastlePiece extends PlacePiece {
    public static final int WIDTH = 48, HEIGHT = 36, LENGTH = 52, FLOOR = 6, ROOF = 2 * FLOOR, DEPTH = 6;
    /** The arc of rooms: its centre, outer and inner radius (the corridor runs the inner 2 blocks). */
    private static final int CX = 22, CZ = 24, R = 16, RI = 10;
    /** The round hall (west end) and the main building (east end). */
    private static final int AX = 9, AZ = 28, AR = 6, MX0 = 29, MX1 = 41, MZ0 = 20, MZ1 = 32;
    /** Where the concealing Ritual Circle stands, beside the stair down. */
    public static final BlockPos CIRCLE = new BlockPos(MX0 + 2, 1, MZ1 - 1);

    public AdraCastlePiece(RandomSource random, int west, int north) {
        super(ModStructures.ADRA_CASTLE_PIECE.get(), random, west, north, WIDTH, HEIGHT, LENGTH);
    }

    public AdraCastlePiece(CompoundTag tag) {
        super(ModStructures.ADRA_CASTLE_PIECE.get(), tag);
    }

    @Override
    protected BlockPos coreAt() {
        return new BlockPos(MX0 + 4, -DEPTH + 1, MZ0 + 6);
    }

    /** Where the concealing Ritual Circle stands in the world. */
    public BlockPos circle() {
        return getWorldPos(CIRCLE.getX(), CIRCLE.getY(), CIRCLE.getZ());
    }

    @Override
    protected BlockState swap(BlockState s, int x, int y, int z) {
        // the marble piled to unsettle: grey brick, cracked here and there
        return s.is(Blocks.STONE_BRICKS) && worn(x, y, z, 6) ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : s;
    }

    @Override
    protected void build(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        ground(l, bb, b(Blocks.STONE), b(Blocks.GRASS_BLOCK), HEIGHT);
        water(l, bb);
        ring(l, bb);
        hall(l, bb);
        main(l, bb);
        geryon(l, bb);
        ramparts(l, bb);
        garden(l, bb);
    }

    /** The lake behind the castle, and the moat under the drawbridge in front. */
    private void water(WorldGenLevel l, BoundingBox bb) {
        for (int x = 1; x < WIDTH - 1; x++)
            for (int z = 1; z <= 7; z++) {
                double ex = (x - 24) / 19.0, ez = (z - 4) / 3.6;
                if (ex * ex + ez * ez < 1) box(l, bb, x, -3, z, x, 0, z, b(Blocks.WATER));
            }
        box(l, bb, 2, -3, 46, WIDTH - 3, -3, 49, b(Blocks.GRAVEL));
        box(l, bb, 2, -2, 46, WIDTH - 3, 0, 49, b(Blocks.WATER));
    }

    /** The C of rooms: twelve to a floor along the arc, a corridor on the court side, cupids in the court windows. */
    private void ring(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.STONE_BRICKS), floor = b(Blocks.POLISHED_ANDESITE);
        DyeColor[] cupids = {DyeColor.PINK, DyeColor.MAGENTA, DyeColor.YELLOW};
        for (int x = CX - R - 1; x <= CX + R + 1; x++)
            for (int z = CZ - R - 1; z <= CZ; z++) {
                double dx = x - CX, dz = CZ - z, d = Math.sqrt(dx * dx + dz * dz);
                if (d > R + 0.5 || d < RI - 0.5) continue;
                double th = Math.toDegrees(Math.atan2(dz, dx)), off = th % 15;
                boolean outer = d > R - 0.5, inner = d < RI + 0.5, corridor = Math.abs(d - (RI + 3)) < 0.5, end = z == CZ;
                boolean radial = d > RI + 3 && Math.min(off, 15 - off) * Math.PI / 180 * d < 0.6;
                boolean mid = Math.abs(off - 7.5) * Math.PI / 180 * d < 0.8;
                for (int y = 0; y <= ROOF + 1; y++) {
                    int iy = y % FLOOR;
                    BlockState s;
                    if (y == ROOF + 1) s = outer && Math.floorMod((int) Math.round(th / 3), 2) == 0 ? stone : b(Blocks.AIR);
                    else if (iy == 0) s = floor;
                    else if (outer) s = mid && (iy == 2 || iy == 3) ? b(Blocks.GLASS) : stone;
                    else if (inner) s = iy >= 2 && iy <= 4 && Math.floorMod((int) Math.round(th), 6) < 3
                            ? b(Blocks.STAINED_GLASS.pick(cupids[Math.floorMod((int) th / 6, 3)])) : stone;
                    else if (corridor) s = mid && (iy == 1 || iy == 2) ? b(Blocks.AIR) : stone;
                    else if (radial || end) s = stone;
                    else s = b(Blocks.AIR);
                    placeBlock(l, s, x, y, z, bb);
                }
            }
        // an angel in each room, on both floors, of wood, iron or crystal by turns
        for (int k = 0; k < 12; k++) {
            double phi = Math.toRadians(15 * k + 7.5), rr = (RI + 3 + R) / 2.0;
            int x = CX + (int) Math.round(rr * Math.cos(phi)), z = CZ - (int) Math.round(rr * Math.sin(phi));
            for (int f = 0; f < 2; f++) angel(l, bb, x, f * FLOOR + 1, z, k % 3);
        }
    }

    /**
     * An angel statue on a plinth: body and head of wood, iron or crystal, a wing either side. Placed only
     * into air, so a statue near a wall loses a wing rather than breaking it.
     */
    private void angel(WorldGenLevel l, BoundingBox bb, int x, int y, int z, int kind) {
        BlockState body = switch (kind) {
            case 0 -> b(Blocks.STRIPPED_BIRCH_LOG);
            case 1 -> b(Blocks.IRON_BLOCK);
            default -> b(Blocks.STAINED_GLASS.pick(DyeColor.WHITE));
        };
        BlockState wing = kind == 2 ? pane(Blocks.STAINED_GLASS_PANE.pick(DyeColor.WHITE), false)
                : b(kind == 0 ? Blocks.BIRCH_TRAPDOOR : Blocks.IRON_TRAPDOOR).setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.SOUTH);
        put(l, bb, b(Blocks.POLISHED_ANDESITE), x, y, z);
        for (int dy = 1; dy <= 3; dy++) put(l, bb, body, x, y + dy, z);
        for (int dx : new int[]{-1, 1}) for (int dy = 2; dy <= 3; dy++) put(l, bb, wing, x + dx, y + dy, z);
    }

    private void put(WorldGenLevel l, BoundingBox bb, BlockState s, int x, int y, int z) {
        if (getBlock(l, x, y, z, bb).isAir()) placeBlock(l, s, x, y, z, bb);
    }

    /**
     * The round hall at the west end, open through both floors: Archangel Michael in its middle with sword and
     * scales, the balcony round it with angels, the chandelier of wings and halo; the great leaning spire above.
     */
    private void hall(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.STONE_BRICKS);
        for (int x = AX - AR; x <= AX + AR; x++)
            for (int z = AZ - AR; z <= AZ + AR; z++) {
                double d = Math.sqrt((x - AX) * (x - AX) + (z - AZ) * (z - AZ));
                if (d > AR + 0.5) continue;
                boolean wall = d > AR - 0.5;
                for (int y = 0; y <= ROOF + 1; y++) {
                    BlockState s;
                    if (y == ROOF + 1) s = wall && Math.floorMod(x + z, 2) == 0 ? stone : b(Blocks.AIR);
                    else if (y == 0) s = b(Blocks.POLISHED_DIORITE);
                    else if (y == ROOF) s = stone;
                    else if (wall) s = (y % FLOOR == 3 || y % FLOOR == 4) && Math.floorMod(x + z, 3) == 0
                            ? b(Blocks.STAINED_GLASS.pick(DyeColor.PINK)) : stone;
                    else if (y == FLOOR && d >= 4) s = b(Blocks.POLISHED_ANDESITE);
                    else if (y == FLOOR + 1 && d >= 3.4 && d < 4) s = b(Blocks.IRON_BARS);
                    else s = b(Blocks.AIR);
                    placeBlock(l, s, x, y, z, bb);
                }
            }
        // ways through: to the court, and into the arc's corridor on both floors
        box(l, bb, AX - 1, 1, AZ + AR, AX + 1, 3, AZ + AR, b(Blocks.AIR));
        for (int y : new int[]{1, FLOOR + 1}) box(l, bb, AX + 1, y, AZ - AR - 1, AX + 3, y + 1, AZ - AR + 1, b(Blocks.AIR));
        // Michael: on a plinth, white, wings spread; a sword raised in one hand, scales hanging from the other
        BlockState white = b(Blocks.CALCITE);
        box(l, bb, AX - 1, 1, AZ - 1, AX + 1, 1, AZ + 1, b(Blocks.POLISHED_ANDESITE));
        box(l, bb, AX, 2, AZ, AX, 5, AZ, white);
        placeBlock(l, b(Blocks.CHISELED_QUARTZ_BLOCK), AX, 6, AZ, bb);
        for (int s : new int[]{-1, 1}) {
            box(l, bb, AX + s, 4, AZ, AX + s, 6, AZ, white);
            box(l, bb, AX + 2 * s, 5, AZ, AX + 2 * s, 7, AZ, white);
            placeBlock(l, white, AX + 3 * s, 7, AZ, bb);
        }
        for (int s : new int[]{-1, 1}) placeBlock(l, b(Blocks.QUARTZ_SLAB), AX + s, 4, AZ - 1, bb);
        box(l, bb, AX + 1, 5, AZ - 1, AX + 1, 6, AZ - 1, b(Blocks.END_ROD));
        placeBlock(l, b(Blocks.IRON_CHAIN), AX - 1, 3, AZ - 1, bb);
        placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), AX - 1, 2, AZ - 1, bb);
        // the balcony's angels, the chandelier
        for (int a = 30; a < 360; a += 60) {
            double rad = Math.toRadians(a);
            angel(l, bb, AX + (int) Math.round(4.8 * Math.cos(rad)), FLOOR + 1, AZ + (int) Math.round(4.8 * Math.sin(rad)), a / 60 % 3);
        }
        chandelier(l, bb, AX, ROOF - 1, AZ);
        // the great leaning spire, twisted off true as it climbs
        for (int h = 0; h <= 20; h++) {
            double rs = 3.2 * (1 - h / 21.0);
            int c = AX + h / 5;
            for (int x = c - 4; x <= c + 4; x++)
                for (int z = AZ - 4; z <= AZ + 4; z++)
                    if ((x - c) * (x - c) + (z - AZ) * (z - AZ) <= rs * rs + 0.3)
                        placeBlock(l, h % 5 == 4 ? b(Blocks.CHISELED_STONE_BRICKS) : stone, x, ROOF + 1 + h, z, bb);
        }
    }

    /** A chandelier on a chain from {@code y}: wings of end rods round a lantern, a halo above. */
    private void chandelier(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        box(l, bb, x, y - 1, z, x, y, z, b(Blocks.IRON_CHAIN));
        placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), x, y - 2, z, bb);
        for (int[] o : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) placeBlock(l, b(Blocks.END_ROD), x + o[0], y - 1, z + o[1], bb);
    }

    /** The main building at the east end: the lobby with its angels, the stair up, and the hidden stair down. */
    private void main(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.STONE_BRICKS), floor = b(Blocks.POLISHED_ANDESITE);
        box(l, bb, MX0, 1, MZ0, MX1, ROOF + 1, MZ1, b(Blocks.AIR));
        walls(l, bb, MX0, 1, MZ0, MX1, ROOF, MZ1, stone);
        for (int y : new int[]{0, FLOOR, ROOF}) box(l, bb, MX0, y, MZ0, MX1, y, MZ1, floor);
        for (int x = MX0; x <= MX1; x += 2) for (int z : new int[]{MZ0, MZ1}) placeBlock(l, stone, x, ROOF + 1, z, bb);
        for (int z = MZ0; z <= MZ1; z += 2) for (int x : new int[]{MX0, MX1}) placeBlock(l, stone, x, ROOF + 1, z, bb);
        // tall windows, the court side in cupid glass
        for (int f = 0; f < 2; f++) {
            int y = f * FLOOR + 2;
            for (int x = MX0 + 2; x <= MX1 - 2; x += 3) {
                if (f == 0 && x >= 33 && x <= 36) continue;
                box(l, bb, x, y, MZ1, x, y + 2, MZ1, b(Blocks.STAINED_GLASS.pick(f == 0 ? DyeColor.PINK : DyeColor.MAGENTA)));
            }
            for (int z = MZ0 + 2; z <= MZ1 - 2; z += 3) box(l, bb, MX1, y, z, MX1, y + 2, z, b(Blocks.GLASS));
        }
        // the doors: to the court, and through to the arc's corridor on both floors
        box(l, bb, 34, 1, MZ1, 35, 3, MZ1, b(Blocks.AIR));
        for (int y : new int[]{1, FLOOR + 1}) box(l, bb, 32, y, MZ0, 34, y + 1, MZ0, b(Blocks.AIR));
        // the stair up along the east wall, its last step in the floor above
        for (int k = 0; k < FLOOR; k++) placeBlock(l, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH), MX1 - 1, 1 + k, MZ0 + 3 + k, bb);
        box(l, bb, MX1 - 1, FLOOR, MZ0 + 6, MX1 - 1, FLOOR, MZ0 + 7, b(Blocks.AIR));
        // angels in rows down the lobby and the hall above, chandeliers over both
        for (int f = 0; f < 2; f++)
            for (int z : new int[]{MZ0 + 5, MZ0 + 8})
                for (int x : new int[]{MX0 + 4, MX0 + 8}) angel(l, bb, x, f * FLOOR + 1, z, (x + z + f) % 3);
        chandelier(l, bb, 35, FLOOR - 1, MZ0 + 10);
        chandelier(l, bb, 35, ROOF - 1, MZ0 + 10);
    }

    /**
     * Geryon Ashborn's private room, down a stair hidden behind a Bounded Field: windowless, a bed, a desk
     * with the foundational formula (the Workshop Core beside it), shelves of tools, the torture devices.
     */
    private void geryon(WorldGenLevel l, BoundingBox bb) {
        int x0 = MX0 + 1, x1 = MX0 + 8, z0 = MZ0 + 2, z1 = MZ1 - 2, y = -DEPTH + 1;
        box(l, bb, x0 - 1, -DEPTH - 1, z0 - 1, x1 + 1, -1, z1 + 1, b(Blocks.STONE_BRICKS));
        box(l, bb, x0, y, z0, x1, -1, z1, b(Blocks.AIR));
        box(l, bb, x0, -DEPTH, z0, x1, -DEPTH, z1, b(Blocks.POLISHED_DEEPSLATE));
        for (int k = 0; k <= DEPTH; k++) placeBlock(l, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH), x0, -k, z1 - k, bb);
        box(l, bb, x0, 0, z1 - 2, x0, 0, z1 - 1, b(Blocks.AIR));
        field(l, bb, ModBlocks.RITUAL_CIRCLE.get(), BoundedFieldMode.CONCEAL, CIRCLE.getX(), CIRCLE.getY(), CIRCLE.getZ());
        BlockState bed = b(Blocks.BED.pick(DyeColor.GRAY)).setValue(HorizontalDirectionalBlock.FACING, Direction.EAST);
        placeBlock(l, bed.setValue(BedBlock.PART, BedPart.FOOT), x1 - 1, y, z0, bb);
        placeBlock(l, bed.setValue(BedBlock.PART, BedPart.HEAD), x1, y, z0, bb);
        box(l, bb, x0 + 2, y, z0, x0 + 4, y, z0, b(Blocks.DARK_OAK_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
        placeBlock(l, b(Blocks.CANDLE), x0 + 3, y + 1, z0, bb);
        placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH), x0 + 3, y, z0 + 1, bb);
        placeBlock(l, b(Blocks.LECTERN), x0 + 5, y, z0, bb);
        for (int z = z0 + 3; z <= z1 - 1; z++) {
            placeBlock(l, z % 2 == 0 ? b(Blocks.BARREL) : b(Blocks.BOOKSHELF), x1, y, z, bb);
            placeBlock(l, b(Blocks.BOOKSHELF), x1, y + 1, z, bb);
        }
        placeBlock(l, b(Blocks.ANVIL), x0 + 3, y, z1, bb);
        placeBlock(l, b(Blocks.GRINDSTONE), x0 + 4, y, z1, bb);
        box(l, bb, x0 + 5, y, z1, x0 + 6, y + 1, z1, b(Blocks.IRON_BARS));
        box(l, bb, x0 + 2, -2, z1 - 2, x0 + 2, -1, z1 - 2, b(Blocks.IRON_CHAIN));
        placeBlock(l, b(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, true), x0 + 5, -1, z0 + 3, bb);
    }

    /** The arm-like walls embracing the court, round towers at their elbows, the crumbling gate, the drawbridge. */
    private void ramparts(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.STONE_BRICKS);
        int gz = 44;
        box(l, bb, 5, 1, AZ + AR, 5, 6, gz, stone);
        box(l, bb, 5, 1, gz, 19, 6, gz, stone);
        box(l, bb, 39, 1, MZ1 + 1, 39, 6, gz, stone);
        box(l, bb, 27, 1, gz, 39, 6, gz, stone);
        for (int z = AZ + AR; z <= gz; z += 2) for (int x : new int[]{5, 39}) placeBlock(l, stone, x, 7, z, bb);
        for (int x = 5; x <= 39; x += 2) if (x < 19 || x > 27) placeBlock(l, stone, x, 7, gz, bb);
        for (int cx : new int[]{5, 39})
            for (int x = cx - 2; x <= cx + 2; x++)
                for (int z = gz - 2; z <= gz + 2; z++) {
                    int d2 = (x - cx) * (x - cx) + (z - gz) * (z - gz);
                    if (d2 > 5) continue;
                    box(l, bb, x, 1, z, x, 9, z, d2 > 2 ? stone : b(Blocks.AIR));
                    if (d2 > 2 && Math.floorMod(x + z, 2) == 0) placeBlock(l, stone, x, 10, z, bb);
                }
        // the gatehouse, its top fallen in places
        box(l, bb, 19, 1, gz - 1, 27, 9, gz + 1, stone);
        box(l, bb, 21, 1, gz - 1, 25, 4, gz + 1, b(Blocks.AIR));
        box(l, bb, 21, 4, gz - 1, 21, 4, gz + 1, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.WEST));
        box(l, bb, 25, 4, gz - 1, 25, 4, gz + 1, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
        for (int x = 19; x <= 27; x++)
            for (int z = gz - 1; z <= gz + 1; z++)
                for (int y = 8; y <= 9; y++) if (worn(x, y, z, 3)) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
        // the drawbridge across the moat, rough planks, chains up to the gate
        for (int x = 21; x <= 25; x++)
            for (int z = gz + 2; z <= gz + 5; z++)
                placeBlock(l, worn(x, 0, z, 4) ? b(Blocks.SPRUCE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP) : b(Blocks.SPRUCE_PLANKS), x, 0, z, bb);
        for (int x : new int[]{20, 26}) box(l, bb, x, 1, gz + 2, x, 6, gz + 2, b(Blocks.IRON_CHAIN));
    }

    /** The front garden: kept to the bare minimum of an English garden, paths, rose bushes along the walls. */
    private void garden(WorldGenLevel l, BoundingBox bb) {
        box(l, bb, 22, 0, AZ + AR + 1, 24, 0, 43, b(Blocks.GRAVEL));
        box(l, bb, 22, 0, 37, 35, 0, 39, b(Blocks.GRAVEL));
        box(l, bb, 33, 0, MZ1 + 1, 35, 0, 39, b(Blocks.GRAVEL));
        BlockState rose = b(Blocks.ROSE_BUSH);
        for (int z : new int[]{35, 42})
            for (int x = 7; x <= 37; x += 2) {
                if (x >= 21 && x <= 25 || z == 35 && x >= 31) continue;
                placeBlock(l, rose.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), x, 1, z, bb);
                placeBlock(l, rose.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), x, 2, z, bb);
            }
    }
}
