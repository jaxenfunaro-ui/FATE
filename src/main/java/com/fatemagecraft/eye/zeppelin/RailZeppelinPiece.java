package com.fatemagecraft.eye.zeppelin;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The halted Rail Zeppelin, after the Lord El-Melloi II Case Files anime (TYPE-MOON wiki, "Rail
 * Zeppelin entire train.jpg", "Rail Zeppelin anime (version 1).jpg"): a black streamlined
 * locomotive whose nose carries a Y-shaped ridge between two blue light strips under a single
 * headlight, drawing dark-grey carriages with long rows of windows. Canon's twelve cars are cut
 * to three: the Pandemonium Room, "its inner walls crammed with glass cylinders containing more
 * than ten thousand eyeballs"; the lobby car, where the conductor Rodin keeps the trade; and a
 * freight car. Local axes: x across (0..8), z along (0 at the nose end of the track).
 */
public class RailZeppelinPiece extends ScatteredFeaturePiece {
    public static final int WIDTH = 9, HEIGHT = 9, LENGTH = 58;
    public static final ResourceKey<LootTable> FREIGHT = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "chests/rail_zeppelin"));
    /** First z of each carriage (11 long). */
    private static final int[] CARS = {19, 31, 43};

    private boolean spawnedConductor;

    public RailZeppelinPiece(RandomSource random, int west, int north) {
        super(ModStructures.RAIL_ZEPPELIN_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public RailZeppelinPiece(CompoundTag tag) {
        super(ModStructures.RAIL_ZEPPELIN_PIECE.get(), tag);
        spawnedConductor = tag.getBooleanOr("Conductor", false);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putBoolean("Conductor", spawnedConductor);
    }

    private void box(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, s, s, false);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState gravel = Blocks.GRAVEL.defaultBlockState();
        // the bed, banked down to the ground, and the cleared line
        box(l, bb, 0, 1, 0, WIDTH - 1, HEIGHT - 1, LENGTH - 1, air);
        for (int x = 1; x < WIDTH - 1; x++)
            for (int z = 0; z < LENGTH; z++) fillColumnDown(l, gravel, x, 0, z, bb);
        for (int z = 0; z < LENGTH; z += 2) box(l, bb, 2, 0, z, 6, 0, z, Blocks.SPRUCE_PLANKS.defaultBlockState()); // sleepers
        BlockState rail = Blocks.RAIL.defaultBlockState();
        box(l, bb, 4, 1, 0, 4, 1, 3, rail);
        box(l, bb, 4, 1, LENGTH - 4, 4, 1, LENGTH - 1, rail);

        locomotive(l, bb);
        for (int c = 0; c < CARS.length; c++) carriage(l, bb, CARS[c], c, random);
        // couplings between the cars
        for (int z : new int[]{18, 30, 42}) placeBlock(l, Blocks.IRON_CHAIN.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ChainBlock.AXIS, Direction.Axis.Z), 4, 2, z, bb);

        if (!spawnedConductor) {
            BlockPos pos = getWorldPos(4, 2, CARS[1] + 5);
            if (bb.isInside(pos)) {
                spawnedConductor = true;
                EyeMerchant rodin = ModEntities.EYE_MERCHANT.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
                if (rodin != null) {
                    rodin.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
                    rodin.finalizeSpawn(l, l.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                    l.addFreshEntityWithPassengers(rodin);
                }
            }
        }
    }

    /** The black locomotive, nose toward z = 4. */
    private void locomotive(WorldGenLevel l, BoundingBox bb) {
        BlockState black = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState plate = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState tiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState ridge = Blocks.POLISHED_BASALT.defaultBlockState();
        BlockState light = Blocks.SEA_LANTERN.defaultBlockState();
        box(l, bb, 2, 1, 5, 6, 5, 17, black);                     // boiler and cab
        box(l, bb, 3, 6, 6, 5, 6, 17, black);                     // rounded roof
        box(l, bb, 2, 1, 5, 2, 1, 17, plate);                     // running gear
        box(l, bb, 6, 1, 5, 6, 1, 17, plate);
        for (int z = 6; z <= 16; z += 3) {                        // wheels
            placeBlock(l, Blocks.SMOOTH_BASALT.defaultBlockState(), 2, 1, z, bb);
            placeBlock(l, Blocks.SMOOTH_BASALT.defaultBlockState(), 6, 1, z, bb);
        }
        // the nose: dark tiles, a Y-shaped ridge between two blue light strips, the headlight above
        box(l, bb, 2, 1, 4, 6, 5, 4, tiles);
        box(l, bb, 4, 1, 4, 4, 4, 4, ridge);
        placeBlock(l, ridge, 3, 5, 4, bb);
        placeBlock(l, ridge, 5, 5, 4, bb);
        box(l, bb, 3, 2, 4, 3, 4, 4, light);
        box(l, bb, 5, 2, 4, 5, 4, 4, light);
        placeBlock(l, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), 4, 6, 5, bb);
        // cab windows
        box(l, bb, 2, 3, 14, 2, 4, 16, Blocks.TINTED_GLASS.defaultBlockState());
        box(l, bb, 6, 3, 14, 6, 4, 16, Blocks.TINTED_GLASS.defaultBlockState());
    }

    /** A dark-grey carriage 11 long from {@code z0}: 0 the Pandemonium Room, 1 the lobby, 2 freight. */
    private void carriage(WorldGenLevel l, BoundingBox bb, int z0, int kind, RandomSource random) {
        int z1 = z0 + 10;
        BlockState wall = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState roof = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        box(l, bb, 2, 1, z0, 6, 5, z1, wall);
        box(l, bb, 3, 6, z0, 5, 6, z1, roof);
        box(l, bb, 3, 2, z0 + 1, 5, 4, z1 - 1, air);              // the inside
        box(l, bb, 3, 1, z0 + 1, 5, 1, z1 - 1, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int z = z0 + 1; z < z1; z += 2) {                    // the long row of windows
            placeBlock(l, Blocks.STAINED_GLASS.gray().defaultBlockState(), 2, 3, z, bb);
            placeBlock(l, Blocks.STAINED_GLASS.gray().defaultBlockState(), 6, 3, z, bb);
        }
        box(l, bb, 2, 2, z0 + 5, 2, 3, z0 + 5, air);              // side door
        box(l, bb, 4, 2, z0, 4, 3, z0, air);                      // end doors
        box(l, bb, 4, 2, z1, 4, 3, z1, air);
        placeBlock(l, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 4, z0 + 3, bb);
        placeBlock(l, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 4, z1 - 3, bb);
        switch (kind) {
            case 0 -> {   // Pandemonium Room: walls of glass cylinders, a red aisle to the auction lectern
                for (int z = z0 + 1; z < z1; z++) {
                    if (z == z0 + 5) continue;
                    box(l, bb, 3, 2, z, 3, 4, z, Blocks.GLASS.defaultBlockState());
                    box(l, bb, 5, 2, z, 5, 4, z, Blocks.GLASS.defaultBlockState());
                }
                box(l, bb, 4, 2, z0 + 1, 4, 2, z1 - 2, Blocks.CARPET.red().defaultBlockState());
                placeBlock(l, Blocks.LECTERN.defaultBlockState(), 4, 2, z1 - 1, bb);
            }
            case 1 -> {   // lobby: red carpet and benches facing the aisle
                box(l, bb, 3, 2, z0 + 1, 5, 2, z1 - 1, Blocks.CARPET.red().defaultBlockState());
                for (int z = z0 + 2; z < z1 - 1; z += 3) {
                    placeBlock(l, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST), 5, 2, z, bb);
                }
            }
            default -> {  // freight: barrels and the cargo chest
                for (int z = z0 + 1; z < z1; z++) if (z != z0 + 5) placeBlock(l, Blocks.BARREL.defaultBlockState(), 5, 2, z, bb);
                createChest(l, bb, random, 3, 2, z0 + 8, FREIGHT);
            }
        }
    }
}
