package com.fatemagecraft.church;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;

/**
 * A chapel of the Holy Church, after the Kotomine Church of Fuyuki (TYPE-MOON wiki, "Kotomine
 * Church"): a pale Western chapel with a dark pitched roof, a square bell tower over the door
 * topped with a cross, a nave of pews down a carpeted aisle, and an altar under a round window.
 * A {@link Priest} keeps the altar and an {@link Executor} is stationed inside the door.
 * Block choices and proportions are a gap-fill.
 */
public class ChurchPiece extends ScatteredFeaturePiece {
    public static final int WIDTH = 11, HEIGHT = 22, LENGTH = 19;
    /** Local z where the tower ends and the nave begins. */
    private static final int NAVE = 4, MID = WIDTH / 2;
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> VESTRY =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(com.fatemagecraft.FateMagecraft.MOD_ID, "chests/church_vestry"));

    public ChurchPiece(RandomSource random, int west, int north) {
        super(ModStructures.CHURCH_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public ChurchPiece(CompoundTag tag) {
        super(ModStructures.CHURCH_PIECE.get(), tag);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState wall = Blocks.CALCITE.defaultBlockState(), base = Blocks.STONE_BRICKS.defaultBlockState(),
                floor = Blocks.POLISHED_ANDESITE.defaultBlockState(), air = Blocks.AIR.defaultBlockState(),
                tile = Blocks.DEEPSLATE_TILES.defaultBlockState(), glass = Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.BLUE).defaultBlockState();

        // Footing and floor, then the nave and the tower as hollow shells.
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                boolean inside = z >= NAVE || (x >= MID - 2 && x <= MID + 2);
                if (!inside) continue;
                fillColumnDown(l, base, x, -1, z, bb);
                placeBlock(l, floor, x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        generateBox(l, bb, 0, 1, NAVE, WIDTH - 1, 5, LENGTH - 1, wall, air, false);
        generateBox(l, bb, 0, 1, NAVE, WIDTH - 1, 1, LENGTH - 1, base, air, false);
        generateBox(l, bb, MID - 2, 1, 0, MID + 2, 13, NAVE, wall, air, false);
        generateBox(l, bb, MID - 2, 1, 0, MID + 2, 1, NAVE, base, air, false);
        generateBox(l, bb, 1, 1, NAVE + 1, WIDTH - 2, 1, LENGTH - 2, air, air, false);
        generateBox(l, bb, MID - 1, 1, 1, MID + 1, 1, NAVE - 1, air, air, false);
        // No flat ceiling: the nave is open to the rafters, so the round window shows from inside.
        generateBox(l, bb, 1, 5, NAVE + 1, WIDTH - 2, 5, LENGTH - 2, air, air, false);
        // The door, and the arch from the tower into the nave.
        generateBox(l, bb, MID, 1, 0, MID, 3, 0, air, air, false);
        generateBox(l, bb, MID - 1, 1, NAVE, MID + 1, 3, NAVE, air, air, false);
        // Belfry openings.
        generateBox(l, bb, MID - 1, 10, 0, MID + 1, 11, 0, air, air, false);
        generateBox(l, bb, MID - 2, 10, 1, MID - 2, 11, NAVE - 1, air, air, false);
        generateBox(l, bb, MID + 2, 10, 1, MID + 2, 11, NAVE - 1, air, air, false);

        // The pitched roof over the nave, and its gable ends.
        BlockState west = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST),
                east = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        for (int i = 0; i < MID; i++) {
            for (int z = NAVE; z < LENGTH; z++) {
                // the tower stands through the roof's front edge
                if (z == NAVE && i >= MID - 2) continue;
                placeBlock(l, west, i, 6 + i, z, bb);
                placeBlock(l, east, WIDTH - 1 - i, 6 + i, z, bb);
            }
            for (int x = i + 1; x < WIDTH - 1 - i; x++) {
                if (x < MID - 2 || x > MID + 2) placeBlock(l, wall, x, 6 + i, NAVE, bb);
                placeBlock(l, wall, x, 6 + i, LENGTH - 1, bb);
            }
        }
        for (int z = NAVE + 1; z < LENGTH; z++) placeBlock(l, tile, MID, 6 + MID, z, bb);

        // The tower's cap and the cross.
        for (int i = 0; i < 3; i++) generateBox(l, bb, MID - 2 + i, 14 + i, i, MID + 2 - i, 14 + i, NAVE - i, tile, tile, false);
        generateBox(l, bb, MID, 17, 2, MID, 20, 2, Blocks.IRON_BLOCK.defaultBlockState(), air, false);
        placeBlock(l, Blocks.IRON_BLOCK.defaultBlockState(), MID - 1, 19, 2, bb);
        placeBlock(l, Blocks.IRON_BLOCK.defaultBlockState(), MID + 1, 19, 2, bb);

        // Windows down both sides, and the round window over the altar.
        for (int z = NAVE + 3; z < LENGTH - 2; z += 3) {
            generateBox(l, bb, 0, 2, z, 0, 4, z, glass, glass, false);
            generateBox(l, bb, WIDTH - 1, 2, z, WIDTH - 1, 4, z, glass, glass, false);
        }
        BlockState rose = Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState();
        generateBox(l, bb, MID - 1, 5, LENGTH - 1, MID + 1, 7, LENGTH - 1, rose, rose, false);
        placeBlock(l, Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.YELLOW).defaultBlockState(), MID, 6, LENGTH - 1, bb);

        // The aisle, the pews facing the altar, the altar and its lights.
        BlockState pew = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        for (int z = 1; z < LENGTH - 3; z++) placeBlock(l, Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState(), MID, 1, z, bb);
        for (int z = NAVE + 3; z < LENGTH - 5; z += 2)
            for (int x = 1; x < WIDTH - 1; x++)
                if (Math.abs(x - MID) > 1) placeBlock(l, pew, x, 1, z, bb);
        generateBox(l, bb, MID - 1, 1, LENGTH - 3, MID + 1, 1, LENGTH - 3, Blocks.SMOOTH_QUARTZ.defaultBlockState(), air, false);
        placeBlock(l, Blocks.LANTERN.defaultBlockState(), MID - 1, 2, LENGTH - 3, bb);
        placeBlock(l, Blocks.LANTERN.defaultBlockState(), MID + 1, 2, LENGTH - 3, bb);
        placeBlock(l, Blocks.LANTERN.defaultBlockState(), 1, 1, NAVE + 1, bb);
        placeBlock(l, Blocks.LANTERN.defaultBlockState(), WIDTH - 2, 1, NAVE + 1, bb);
        // the vestry chest behind the altar: spare Keys, candles, and sometimes a Sacrament's scripture
        createChest(l, bb, random, MID, 1, LENGTH - 2, VESTRY);

        station(l, bb, ModEntities.PRIEST.get(), MID, LENGTH - 5);
        station(l, bb, ModEntities.EXECUTOR.get(), MID - 1, NAVE + 1);
    }

    /** Each of the clergy is placed by the one chunk that holds their post. */
    private <T extends Mob> void station(WorldGenLevel l, BoundingBox bb, EntityType<T> type, int x, int z) {
        BlockPos pos = getWorldPos(x, 1, z);
        if (!bb.isInside(pos)) return;
        T mob = type.create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null) return;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        l.addFreshEntity(mob);
    }
}
