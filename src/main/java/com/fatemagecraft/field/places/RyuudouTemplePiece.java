package com.fatemagecraft.field.places;

import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Ryuudou Temple (柳洞寺) on Mount Enzou, and the Great Cavern under it (Holy Grail War step 16). Canon (TYPE-MOON
 * wiki, "Ryuudou Temple", "Greater Grail", and the Fate/stay night stills): "a mountain temple located on Mount
 * Enzou on the outskirts of the Miyama Town of Fuyuki"; "the keystone of the Fuyuki leylines ... the heart of the
 * Fuyuki spiritual grounds"; "a mountainside lake that is one of the four possible places for the Holy Grail to
 * manifest"; "the Greater Grail resides within an enormous cavern beneath the temple". A long stone stairway climbs
 * the mountain to the mountain gate (where Caster set Assassin as its guardian), white walls under tiled caps close
 * the grounds, and the main hall stands beyond; Souichirou Kuzuki lived there among the monks, and Caster used the
 * temple as her Workshop. Under it all, the Greater Grail: the great ritual circle Justeaze's body became.
 * <p>Gap-fills: the mountain as a stepped summit terrace nine blocks up, every proportion and block, the bell tower,
 * the stone lanterns, the lake's place on the summit, the cave's mouth on the mountainside and its stair down, the
 * cavern's size, the Greater Grail as a ring of gold round a stepped black dais with a Summoning Circle at its heart,
 * and the Workshop Core in the main hall (Caster's Temple). Left out: the natural barrier that keeps spirits out
 * except through the gate.
 */
public class RyuudouTemplePiece extends PlacePiece {
    public static final int WIDTH = 34, HEIGHT = 30, LENGTH = 60, SUMMIT = 9;
    /** The summit terrace, and the cavern's centre and radii (local, y below the ground). */
    private static final int SX0 = 3, SX1 = 29, SZ0 = 26, SZ1 = 57;
    public static final int CX = 16, CY = -9, CZ = 43, RX = 12, RY = 8, RZ = 12, CAVE_FLOOR = -15;
    /** The Greater Grail's Summoning Circle at the heart of the cavern. */
    public static final BlockPos GRAIL = new BlockPos(CX, CAVE_FLOOR + 4, CZ);

    public RyuudouTemplePiece(RandomSource random, int west, int north) {
        super(ModStructures.RYUUDOU_TEMPLE_PIECE.get(), random, west, north, WIDTH, HEIGHT, LENGTH);
    }

    public RyuudouTemplePiece(CompoundTag tag) {
        super(ModStructures.RYUUDOU_TEMPLE_PIECE.get(), tag);
    }

    @Override
    protected BlockPos coreAt() {
        return new BlockPos(16, SUMMIT + 2, CZ);
    }

    /** A spot on the cavern floor looking at the Greater Grail, clear of the stair (for the tour). */
    public BlockPos lookout() {
        return getWorldPos(CX, CAVE_FLOOR + 1, CZ - 6);
    }

    /** Where the Greater Grail's circle lies in the world. */
    public BlockPos grail() {
        return getWorldPos(GRAIL.getX(), GRAIL.getY(), GRAIL.getZ());
    }

    @Override
    protected void build(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        ground(l, bb, b(Blocks.STONE), b(Blocks.GRASS_BLOCK), HEIGHT);
        mountain(l, bb);
        lake(l, bb);
        stairway(l, bb);
        walls(l, bb);
        gate(l, bb);
        hall(l, bb);
        grounds(l, bb);
        cavern(l, bb);
    }

    /** Mount Enzou's summit: a terrace {@value #SUMMIT} up, its flanks stepping down two at a time, its front a long slope. */
    private void mountain(WorldGenLevel l, BoundingBox bb) {
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                int dx = Math.max(0, Math.max(SX0 - x, x - SX1)), dz = Math.max(0, z - SZ1);
                int top = Math.min(front(z), SUMMIT - 2 * Math.max(dx, dz));
                if (top <= 0) continue;
                box(l, bb, x, 0, z, x, top - 2, z, b(Blocks.STONE));
                placeBlock(l, b(Blocks.DIRT), x, top - 1, z, bb);
                placeBlock(l, b(top < SUMMIT && worn(x, top, z, 4) ? Blocks.MOSSY_COBBLESTONE : Blocks.GRASS_BLOCK), x, top, z, bb);
            }
    }

    /** The mountain's height at {@code z} along its front: a long slope up to the landing before the gate. */
    private static int front(int z) {
        return z >= SZ0 - 3 ? SUMMIT : SUMMIT - (int) Math.ceil((SZ0 - 3 - z) * SUMMIT / (double) (SZ0 - 3));
    }

    /** The mountainside lake, at the back of the summit. */
    private void lake(WorldGenLevel l, BoundingBox bb) {
        for (int x = SX0 + 1; x <= SX0 + 10; x++)
            for (int z = SZ1 - 9; z <= SZ1 - 1; z++) {
                double ex = (x - (SX0 + 5.5)) / 5.0, ez = (z - (SZ1 - 5)) / 4.2;
                if (ex * ex + ez * ez < 1) box(l, bb, x, SUMMIT - 2, z, x, SUMMIT, z, b(Blocks.WATER));
                else if (ex * ex + ez * ez < 1.4) placeBlock(l, b(Blocks.MOSS_BLOCK), x, SUMMIT, z, bb);
            }
    }

    /** The long stone stairway up the mountain's front to the gate, walled, lanterns along it. */
    private void stairway(WorldGenLevel l, BoundingBox bb) {
        for (int z = 0; z < SZ0; z++) {
            int h = front(z), prev = z == 0 ? 0 : front(z - 1);
            if (h <= 0) continue;
            for (int x = 14; x <= 18; x++) {
                box(l, bb, x, 0, z, x, h - 1, z, b(Blocks.STONE_BRICKS));
                placeBlock(l, h > prev ? stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH) : b(Blocks.STONE_BRICKS), x, h, z, bb);
                box(l, bb, x, h + 1, z, x, h + 4, z, b(Blocks.AIR));
            }
            if (z >= SZ0 - 2) continue;
            for (int x : new int[]{13, 19}) {
                box(l, bb, x, 0, z, x, h, z, b(Blocks.STONE_BRICKS));
                placeBlock(l, b(Blocks.STONE_BRICK_WALL), x, h + 1, z, bb);
                placeBlock(l, z % 6 == 3 ? b(Blocks.LANTERN) : b(Blocks.AIR), x, h + 2, z, bb);
            }
        }
    }

    /** White walls under tiled caps round the grounds, open at the gate. */
    private void walls(WorldGenLevel l, BoundingBox bb) {
        int y = SUMMIT + 1;
        walls(l, bb, SX0, y, SZ0, SX1, y + 1, SZ1, b(Blocks.CALCITE));
        box(l, bb, SX0, y + 2, SZ0, SX1, y + 2, SZ0, b(Blocks.DEEPSLATE_TILE_SLAB));
        box(l, bb, SX0, y + 2, SZ1, SX1, y + 2, SZ1, b(Blocks.DEEPSLATE_TILE_SLAB));
        box(l, bb, SX0, y + 2, SZ0, SX0, y + 2, SZ1, b(Blocks.DEEPSLATE_TILE_SLAB));
        box(l, bb, SX1, y + 2, SZ0, SX1, y + 2, SZ1, b(Blocks.DEEPSLATE_TILE_SLAB));
        box(l, bb, 13, y, SZ0, 19, y + 2, SZ0, b(Blocks.AIR));
    }

    /** The mountain gate (山門): dark posts, a tiled roof with a ridge. */
    private void gate(WorldGenLevel l, BoundingBox bb) {
        int y = SUMMIT + 1;
        for (int x : new int[]{12, 14, 18, 20}) for (int z : new int[]{SZ0 - 1, SZ0 + 1}) box(l, bb, x, y, z, x, y + 4, z, b(Blocks.DARK_OAK_LOG));
        box(l, bb, 12, y + 5, SZ0 - 1, 20, y + 5, SZ0 + 1, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, 11, y + 6, SZ0 - 2, 21, y + 6, SZ0 - 2, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
        box(l, bb, 11, y + 6, SZ0 + 2, 21, y + 6, SZ0 + 2, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
        box(l, bb, 11, y + 6, SZ0 - 1, 21, y + 6, SZ0 + 1, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, 11, y + 7, SZ0, 21, y + 7, SZ0, b(Blocks.DEEPSLATE_TILE_SLAB));
        for (int x : new int[]{12, 20}) placeBlock(l, b(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), x + (x == 12 ? 1 : -1), y + 4, SZ0, bb);
    }

    /** The main hall: a raised floor, dark pillars and plank walls, open at the front, under a stepped hipped roof. */
    private void hall(WorldGenLevel l, BoundingBox bb) {
        int x0 = 9, x1 = 23, z0 = SZ0 + 12, z1 = SZ0 + 23, y = SUMMIT + 1;
        box(l, bb, x0, y, z0, x1, y, z1, b(Blocks.STONE_BRICKS));
        box(l, bb, x0 + 1, y + 1, z0, x1 - 1, y + 1, z1 - 1, b(Blocks.DARK_OAK_PLANKS));
        walls(l, bb, x0 + 1, y + 2, z0 + 1, x1 - 1, y + 5, z1 - 1, b(Blocks.SPRUCE_PLANKS));
        for (int x = x0 + 1; x <= x1 - 1; x += 3) for (int z : new int[]{z0 + 1, z1 - 1}) box(l, bb, x, y + 2, z, x, y + 5, z, b(Blocks.DARK_OAK_LOG));
        for (int z = z0 + 1; z <= z1 - 1; z += 3) for (int x : new int[]{x0 + 1, x1 - 1}) box(l, bb, x, y + 2, z, x, y + 5, z, b(Blocks.DARK_OAK_LOG));
        box(l, bb, x0 + 2, y + 2, z0 + 1, x1 - 2, y + 4, z0 + 1, b(Blocks.AIR));   // the open front, sliding doors drawn back
        box(l, bb, 14, y + 1, z0 - 1, 18, y + 1, z0 - 1, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
        box(l, bb, x0 + 2, y + 6, z0 + 2, x1 - 2, y + 6, z1 - 2, b(Blocks.DARK_OAK_PLANKS));   // the ceiling
        // the altar at the back: a gilded image on a dais, candles either side
        box(l, bb, 14, y + 2, z1 - 3, 18, y + 2, z1 - 2, b(Blocks.DARK_OAK_PLANKS));
        placeBlock(l, b(Blocks.GOLD_BLOCK), 16, y + 3, z1 - 2, bb);
        for (int x : new int[]{14, 18}) placeBlock(l, b(Blocks.CANDLE).setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3)
                .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true), x, y + 3, z1 - 3, bb);
        // the roof, stepping in from an eave one block out
        for (int i = 0; i <= 5; i++) {
            int ax = x0 - 1 + i, bx = x1 + 1 - i, az = z0 - 1 + i, bz = z1 + 1 - i, ry = y + 6 + i;
            if (ax > bx || az > bz) break;
            box(l, bb, ax, ry, az, bx, ry, az, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
            box(l, bb, ax, ry, bz, bx, ry, bz, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
            box(l, bb, ax, ry, az + 1, ax, ry, bz - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
            box(l, bb, bx, ry, az + 1, bx, ry, bz - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
            if (i == 5) box(l, bb, ax + 1, ry, az + 1, bx - 1, ry, bz - 1, b(Blocks.DEEPSLATE_TILES));
        }
        box(l, bb, x0 + 5, y + 12, z0 + 5, x1 - 5, y + 12, z1 - 5, b(Blocks.DEEPSLATE_TILE_SLAB));   // the ridge
    }

    /** The path to the hall between stone lanterns, and the bell tower. */
    private void grounds(WorldGenLevel l, BoundingBox bb) {
        int y = SUMMIT;
        box(l, bb, 15, y, SZ0 + 1, 17, y, SZ0 + 11, b(Blocks.GRAVEL));
        for (int z = SZ0 + 3; z <= SZ0 + 9; z += 5)
            for (int x : new int[]{13, 19}) {
                placeBlock(l, b(Blocks.STONE_BRICK_WALL), x, y + 1, z, bb);
                placeBlock(l, b(Blocks.LANTERN), x, y + 2, z, bb);
            }
        int bx = 24, bz = SZ0 + 4;   // the bell tower: four posts, a roof, the bell
        for (int x : new int[]{bx, bx + 3}) for (int z : new int[]{bz, bz + 3}) box(l, bb, x, y + 1, z, x, y + 4, z, b(Blocks.DARK_OAK_LOG));
        box(l, bb, bx - 1, y + 5, bz - 1, bx + 4, y + 5, bz + 4, b(Blocks.DEEPSLATE_TILE_SLAB));
        box(l, bb, bx, y + 5, bz, bx + 3, y + 5, bz + 3, b(Blocks.DARK_OAK_PLANKS));
        placeBlock(l, b(Blocks.BELL).setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), bx + 1, y + 4, bz + 1, bb);
    }

    /**
     * The Great Cavern under the mountain: its mouth on the east flank, a stair down along its wall, and on its floor
     * the Greater Grail, a ring of gold round a stepped black dais with the Summoning Circle at its heart.
     */
    private void cavern(WorldGenLevel l, BoundingBox bb) {
        for (int x = CX - RX - 2; x <= CX + RX + 2; x++)
            for (int y = CY - RY - 2; y <= CY + RY + 2; y++)
                for (int z = CZ - RZ - 2; z <= CZ + RZ + 2; z++) {
                    double ex = (x - CX) / (double) RX, ey = (y - CY) / (double) RY, ez = (z - CZ) / (double) RZ, e = ex * ex + ey * ey + ez * ez;
                    if (y <= CAVE_FLOOR) { if (e < 1.5) placeBlock(l, b(y == CAVE_FLOOR ? Blocks.TUFF : Blocks.STONE), x, y, z, bb); }
                    else if (e < 1) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
                    else if (e < 1.5) placeBlock(l, b(worn(x, y, z, 5) ? Blocks.TUFF : Blocks.STONE), x, y, z, bb);
                }
        for (int x = CX - RX + 2; x <= CX + RX - 2; x += 4)   // glowing stones set in the vault
            for (int z = CZ - RZ + 2; z <= CZ + RZ - 2; z += 4) {
                double ex = (x - CX) / (double) RX, ez = (z - CZ) / (double) RZ, h = 1 - ex * ex - ez * ez;
                if (h > 0.05) placeBlock(l, b(Blocks.SHROOMLIGHT), x, CY + (int) Math.ceil(RY * Math.sqrt(h)), z, bb);
            }
        // the mouth on the east flank and the stair down along the cavern wall
        int z0 = CZ - 1, z1 = CZ + 1;
        for (int k = 0; k <= 1 - CAVE_FLOOR; k++) {
            int x = WIDTH - 1 - k, y = 1 - k;
            if (x < CX - 2) break;
            box(l, bb, x, y, z0, x, y + 3, z1, b(Blocks.AIR));
            box(l, bb, x, y - 1, z0, x, y - 1, z1, b(Blocks.STONE));   // a bridge of rock under each step
            box(l, bb, x, y, z0, x, y, z1, y == CAVE_FLOOR + 1 ? b(Blocks.TUFF) : stair(Blocks.TUFF_STAIRS, Direction.EAST));
        }
        // the Greater Grail: a ring of gold, eight spokes, a stepped black dais, the circle at its heart
        int fy = CAVE_FLOOR;
        for (int x = CX - 8; x <= CX + 8; x++)
            for (int z = CZ - 8; z <= CZ + 8; z++) {
                double r = Math.sqrt((x - CX) * (x - CX) + (z - CZ) * (z - CZ));
                if (Math.abs(r - 7) < 0.5) placeBlock(l, b(Blocks.GOLD_BLOCK), x, fy, z, bb);
                else if (r < 7 && (x == CX || z == CZ || Math.abs(x - CX) == Math.abs(z - CZ)) && r > 3.5) placeBlock(l, b(Blocks.CRYING_OBSIDIAN), x, fy, z, bb);
            }
        for (int t = 0; t < 3; t++) {
            int r = 3 - t;
            box(l, bb, CX - r, fy + 1 + t, CZ - r, CX + r, fy + 1 + t, CZ + r, b(t == 2 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE));
        }
        placeBlock(l, ModBlocks.SUMMONING_CIRCLE.get().defaultBlockState(), GRAIL.getX(), GRAIL.getY(), GRAIL.getZ(), bb);
    }
}
