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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import com.fatemagecraft.util.GroundedPiece;

/**
 * An External Branch Chapter of the Mage's Association. Canon (TYPE-MOON wiki, "Clock Tower":
 * External Branch Chapters): "The Clock Tower has other branches outside the United Kingdom across
 * the globe ... so they can help enforce magecraft copyright", each "fitted with their own limited
 * Mystic Codes connected to major Ley Lines"; the Singapore branch's is the "Limited Mystic Code
 * Observational Sphere Luxcarta", pictured as a great dark sphere on a mast, cables running from it.
 * So: a grey stone Association office in the Clock Tower's manner (a columned porch under a
 * pediment, two storeys of tall windows, a hipped slate roof), the clerk's desk under a bell in its
 * reception hall, the manager's office and the patent registry upstairs, and behind it a tower
 * carrying a dark observation sphere after Luxcarta, chains running down from it.
 * Gap-fills: the whole building and its rooms, and the sphere (a block stand-in for Luxcarta).
 * Local axes: x across (0..14), z from the steps (0) to the tower (19), y up from the floor.
 */
public class BranchChapterPiece extends GroundedPiece {
    public static final int WIDTH = 15, HEIGHT = 27, LENGTH = 20;
    private static final int MID = WIDTH / 2, PORCH = 1, FRONT = 4, BACK = 13, UPPER = 5, EAVES = 10;
    /** The observatory tower behind the office, and the sphere's centre above it. */
    private static final int TOWER0 = 14, TOWER1 = 18, TOWER_TOP = 15, SPHERE_Y = 22, SPHERE_Z = 16, SPHERE_R = 3;

    public BranchChapterPiece(RandomSource random, int west, int north) {
        super(ModStructures.BRANCH_CHAPTER_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public BranchChapterPiece(CompoundTag tag) {
        super(ModStructures.BRANCH_CHAPTER_PIECE.get(), tag);
    }

    /**
     * Three offices, picked from the position: the plan's grey stone, London red brick with stone
     * dressings, and sandstone. The two others are gap-fills.
     */
    private static final java.util.List<java.util.Map<Block, Block>> FRONTS = java.util.List.of(java.util.Map.of(),
            java.util.Map.of(Blocks.STONE_BRICKS, Blocks.BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.BRICK_STAIRS),
            java.util.Map.of(Blocks.STONE_BRICKS, Blocks.CUT_SANDSTONE, Blocks.STONE_BRICK_STAIRS, Blocks.SANDSTONE_STAIRS,
                    Blocks.CHISELED_STONE_BRICKS, Blocks.CHISELED_SANDSTONE, Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_SANDSTONE));

    @Override
    protected BlockState swap(BlockState s, int x, int y, int z) {
        return swap(s, FRONTS.get(variant(FRONTS.size())));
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

    private static BlockState slab(Block block, SlabType type) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private static BlockState pane(boolean alongZ) {
        BlockState p = b(Blocks.GLASS_PANE);
        return alongZ ? p.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true)
                : p.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
    }

    private static BlockState hanging() {
        return b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState stone = b(Blocks.STONE_BRICKS), trim = b(Blocks.POLISHED_ANDESITE), air = b(Blocks.AIR);
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                fillColumnDown(l, stone, x, -1, z, bb);
                placeBlock(l, z <= PORCH + 2 && x >= 3 && x <= WIDTH - 4 ? trim : b(Blocks.GRASS_BLOCK), x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        office(l, bb);
        porch(l, bb);
        tower(l, bb);
        rooms(l, bb);

        BlockPos post = getWorldPos(MID, 1, BACK - 3);
        if (bb.isInside(post)) {
            var clerk = ModEntities.ASSOCIATION_CLERK.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
            if (clerk != null) {
                clerk.snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0, 0);
                l.addFreshEntity(clerk);
            }
        }
    }

    /** The office: two storeys of stone over a base course, string course and cornice, tall windows, a hipped slate roof. */
    private void office(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.STONE_BRICKS), trim = b(Blocks.POLISHED_ANDESITE), floor = b(Blocks.DARK_OAK_PLANKS);
        int x0 = 1, x1 = WIDTH - 2;
        walls(l, bb, x0, 1, FRONT, x1, EAVES, BACK, stone);
        walls(l, bb, x0, 1, FRONT, x1, 1, BACK, trim);
        walls(l, bb, x0, UPPER, FRONT, x1, UPPER, BACK, trim);
        walls(l, bb, x0, EAVES, FRONT, x1, EAVES, BACK, b(Blocks.CHISELED_STONE_BRICKS));
        box(l, bb, x0 + 1, 0, FRONT + 1, x1 - 1, 0, BACK - 1, floor);
        box(l, bb, x0 + 1, UPPER, FRONT + 1, x1 - 1, UPPER, BACK - 1, floor);
        // tall windows, a sill under each and a lintel over it, on both storeys and every side
        for (int y : new int[]{2, UPPER + 2}) {
            for (int x = x0 + 2; x <= x1 - 2; x += 3) {
                if (y == 2 && Math.abs(x - MID) <= 1) continue;
                for (int z : new int[]{FRONT, BACK}) {
                    box(l, bb, x, y, z, x, y + 1, z, pane(false));
                    placeBlock(l, trim, x, y + 2, z, bb);
                }
                placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH), x, y - 1, FRONT - 1, bb);
            }
            for (int z = FRONT + 2; z <= BACK - 2; z += 3)
                for (int x : new int[]{x0, x1}) {
                    box(l, bb, x, y, z, x, y + 1, z, pane(true));
                    placeBlock(l, trim, x, y + 2, z, bb);
                    placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, x == x0 ? Direction.EAST : Direction.WEST), x == x0 ? x - 1 : x + 1, y - 1, z, bb);
                }
        }
        // the hipped roof, its ridge and a chimney
        for (int i = 0; i < 4; i++) {
            int y = EAVES + 1 + i;
            box(l, bb, x0 + i, y, FRONT + i, x1 - i, y, FRONT + i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
            box(l, bb, x0 + i, y, BACK - i, x1 - i, y, BACK - i, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
            box(l, bb, x0 + i, y, FRONT + i + 1, x0 + i, y, BACK - i - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
            box(l, bb, x1 - i, y, FRONT + i + 1, x1 - i, y, BACK - i - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
        }
        box(l, bb, x0 + 4, EAVES + 4, FRONT + 4, x1 - 4, EAVES + 4, BACK - 4, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, x1 - 2, EAVES + 1, BACK - 3, x1 - 2, EAVES + 6, BACK - 3, b(Blocks.BRICKS));
        // the door, its transom light
        BlockState door = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, Direction.NORTH);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), MID, 1, FRONT, bb);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), MID, 2, FRONT, bb);
        placeBlock(l, pane(false), MID, 3, FRONT, bb);
    }

    /** The porch: four columns on the steps under a pediment. */
    private void porch(WorldGenLevel l, BoundingBox bb) {
        BlockState trim = b(Blocks.POLISHED_ANDESITE), stone = b(Blocks.STONE_BRICKS);
        for (int x = MID - 3; x <= MID + 3; x++) placeBlock(l, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH), x, 0, 0, bb);
        for (int x : new int[]{MID - 3, MID - 1, MID + 1, MID + 3}) box(l, bb, x, 1, PORCH, x, 5, PORCH, b(Blocks.QUARTZ_PILLAR));
        box(l, bb, MID - 4, 6, PORCH, MID + 4, 6, FRONT - 1, trim);                                // the entablature
        for (int i = 0; i <= 3; i++) {                                                            // the pediment
            placeBlock(l, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST), MID - 4 + i, 7 + i, PORCH, bb);
            placeBlock(l, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST), MID + 4 - i, 7 + i, PORCH, bb);
            if (MID - 3 + i <= MID + 3 - i) box(l, bb, MID - 3 + i, 7 + i, PORCH, MID + 3 - i, 7 + i, PORCH, stone);
            box(l, bb, MID - 4 + i, 7 + i, PORCH + 1, MID - 4 + i, 7 + i, FRONT - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
            box(l, bb, MID + 4 - i, 7 + i, PORCH + 1, MID + 4 - i, 7 + i, FRONT - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
        }
        placeBlock(l, b(Blocks.CHISELED_STONE_BRICKS), MID, 8, PORCH, bb);                         // the Association's roundel
        placeBlock(l, hanging(), MID, 5, PORCH + 1, bb);
    }

    /** The observatory tower behind the office, and on it the dark sphere after Luxcarta, chains running down. */
    private void tower(WorldGenLevel l, BoundingBox bb) {
        BlockState stone = b(Blocks.STONE_BRICKS), trim = b(Blocks.POLISHED_ANDESITE), dark = b(Blocks.POLISHED_BLACKSTONE);
        int x0 = MID - 2, x1 = MID + 2;
        walls(l, bb, x0, 1, TOWER0, x1, TOWER_TOP - 1, TOWER1, stone);
        walls(l, bb, x0, 1, TOWER0, x1, 1, TOWER1, trim);
        box(l, bb, x0, TOWER_TOP, TOWER0, x1, TOWER_TOP, TOWER1, trim);
        box(l, bb, x0 + 1, 0, TOWER0 + 1, x1 - 1, 0, TOWER1 - 1, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, x0 + 1, 1, TOWER0, x1 - 1, 3, TOWER0, b(Blocks.AIR));                         // the way through from the office
        box(l, bb, x0 + 1, 1, BACK, x1 - 1, 3, BACK, b(Blocks.AIR));
        for (int y = 4; y <= TOWER_TOP - 3; y += 5)
            for (int x : new int[]{x0, x1}) box(l, bb, x, y, SPHERE_Z, x, y + 1, SPHERE_Z, pane(true));
        // the mast, then the sphere: polished blackstone with a lit band round its middle
        box(l, bb, MID, TOWER_TOP + 1, SPHERE_Z, MID, SPHERE_Y - SPHERE_R, SPHERE_Z, b(Blocks.POLISHED_BLACKSTONE_WALL));
        for (int dx = -SPHERE_R; dx <= SPHERE_R; dx++)
            for (int dy = -SPHERE_R; dy <= SPHERE_R; dy++)
                for (int dz = -SPHERE_R; dz <= SPHERE_R; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d > SPHERE_R + 0.45 || d < SPHERE_R - 0.8) continue;
                    placeBlock(l, dy == 0 ? b(Blocks.CRYING_OBSIDIAN) : dark, MID + dx, SPHERE_Y + dy, SPHERE_Z + dz, bb);
                }
        // the cables: chains from the sphere's underside down to the tower's corners
        for (int[] c : new int[][]{{x0, TOWER0}, {x1, TOWER0}, {x0, TOWER1}, {x1, TOWER1}})
            box(l, bb, c[0], TOWER_TOP + 1, c[1], c[0], SPHERE_Y - 2, c[1], b(Blocks.IRON_CHAIN));
        // inside: a ladder up to the observation room under the mast, a lectern for the watcher
        box(l, bb, x0 + 1, 1, TOWER1 - 1, x0 + 1, TOWER_TOP - 1, TOWER1 - 1, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.NORTH));
        box(l, bb, x0 + 2, TOWER_TOP - 4, TOWER0 + 1, x1 - 1, TOWER_TOP - 4, TOWER1 - 1, b(Blocks.DARK_OAK_PLANKS));
        placeBlock(l, b(Blocks.LECTERN), MID + 1, TOWER_TOP - 3, SPHERE_Z, bb);
        placeBlock(l, hanging(), MID, TOWER_TOP - 1, SPHERE_Z, bb);
    }

    /** Reception below (records, the clerk's desk under the bell, benches); the manager's office and the patent registry above. */
    private void rooms(WorldGenLevel l, BoundingBox bb) {
        int x0 = 2, x1 = WIDTH - 3;
        // reception: a blue runner to the desk, records along the walls, benches for the waiting
        box(l, bb, MID, 1, FRONT + 1, MID, 1, BACK - 4, b(Blocks.CARPET.pick(DyeColor.BLUE)));
        for (int z = FRONT + 1; z <= BACK - 1; z++)
            for (int y = 1; y <= 3; y++) {
                if ((z - FRONT - 2) % 3 == 0 && y > 1) continue;                                  // the windows stay clear
                placeBlock(l, b(Blocks.BOOKSHELF), x0, y, z, bb);
                placeBlock(l, b(Blocks.BOOKSHELF), x1, y, z, bb);
            }
        for (int z : new int[]{FRONT + 2, FRONT + 4}) {
            placeBlock(l, stair(Blocks.SPRUCE_STAIRS, Direction.WEST), MID - 2, 1, z, bb);
            placeBlock(l, stair(Blocks.SPRUCE_STAIRS, Direction.EAST), MID + 2, 1, z, bb);
        }
        box(l, bb, MID - 2, 1, BACK - 4, MID + 2, 1, BACK - 4, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        placeBlock(l, b(Blocks.LECTERN), MID - 3, 1, BACK - 3, bb);
        placeBlock(l, b(Blocks.BELL).setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), MID, UPPER - 1, BACK - 3, bb);
        placeBlock(l, b(Blocks.LANTERN), MID - 2, 2, BACK - 4, bb);
        placeBlock(l, b(Blocks.LANTERN), MID + 2, 2, BACK - 4, bb);
        placeBlock(l, hanging(), MID, UPPER - 1, FRONT + 3, bb);
        // a ladder up to the floor above
        box(l, bb, x1 - 1, 1, BACK - 1, x1 - 1, UPPER, BACK - 1, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.NORTH));
        // upstairs: the manager's desk and chair, the patent registry's cabinets, lamps
        int y = UPPER + 1;
        box(l, bb, MID - 1, y, FRONT + 3, MID + 1, y, FRONT + 3, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
        placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH), MID, y, FRONT + 4, bb);
        placeBlock(l, b(Blocks.POTTED_FERN), MID + 1, y + 1, FRONT + 3, bb);
        for (int z = FRONT + 6; z <= BACK - 2; z++) {
            box(l, bb, x0 + 1, y, z, x0 + 1, y + 2, z, b(Blocks.BOOKSHELF));
            placeBlock(l, b(Blocks.BARREL), MID + 2, y, z, bb);
        }
        placeBlock(l, b(Blocks.CARTOGRAPHY_TABLE), MID, y, BACK - 2, bb);
        for (int z : new int[]{FRONT + 3, BACK - 3}) placeBlock(l, hanging(), MID, EAVES - 1, z, bb);
    }
}
