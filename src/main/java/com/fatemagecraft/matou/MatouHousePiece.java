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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Matou residence. Canon (TYPE-MOON wiki, "Matou"): the family's house in Fuyuki, with the
 * worm storage pit beneath it where Sakura and Kariya were implanted and where Giant Worms are
 * cocooned. Its look is a gap-fill: a gloomy two-storey Western mansion of dark stone and dark oak
 * under a stepped slate roof, a library of the family's books on the ground floor (the Matou crafts
 * and the alchemy notes; see {@link #LIBRARY}), and a ladder down to the pit: a cellar floored with
 * Worm Pits full of worms, Giant Worm cocoons in its corners.
 */
public class MatouHousePiece extends ScatteredFeaturePiece {
    public static final int WIDTH = 15, HEIGHT = 14, LENGTH = 13, DEPTH = 8;
    /** Worms each pit block of the cellar starts with: enough for the pit's implantation. */
    public static final int PIT_WORMS = 20;
    public static final ResourceKey<LootTable> LIBRARY = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "chests/matou_library"));
    private static final int MID = WIDTH / 2;

    public MatouHousePiece(RandomSource random, int west, int north) {
        super(ModStructures.MATOU_HOUSE_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public MatouHousePiece(CompoundTag tag) {
        super(ModStructures.MATOU_HOUSE_PIECE.get(), tag);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), trim = Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
                plank = Blocks.DARK_OAK_PLANKS.defaultBlockState(), log = Blocks.DARK_OAK_LOG.defaultBlockState(),
                air = Blocks.AIR.defaultBlockState(), roof = Blocks.DEEPSLATE_TILES.defaultBlockState(),
                glass = Blocks.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.GRAY).defaultBlockState(), shelf = Blocks.BOOKSHELF.defaultBlockState(),
                lamp = Blocks.SOUL_LANTERN.defaultBlockState(), web = Blocks.COBWEB.defaultBlockState();

        // Footing, the ground floor and an emptied shell.
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                fillColumnDown(l, wall, x, -1, z, bb);
                placeBlock(l, plank, x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }
        // Two storeys of dark stone, dark oak corners and a blackstone band between them.
        generateBox(l, bb, 0, 1, 0, WIDTH - 1, 9, LENGTH - 1, wall, air, false);
        generateBox(l, bb, 0, 5, 0, WIDTH - 1, 5, LENGTH - 1, trim, trim, false);
        generateBox(l, bb, 1, 5, 1, WIDTH - 2, 5, LENGTH - 2, plank, plank, false);
        for (int[] c : new int[][]{{0, 0}, {WIDTH - 1, 0}, {0, LENGTH - 1}, {WIDTH - 1, LENGTH - 1}})
            generateBox(l, bb, c[0], 1, c[1], c[0], 9, c[1], log, log, false);
        // A stepped slate roof.
        for (int k = 0; k <= 3; k++) generateBox(l, bb, k, 10 + k, k, WIDTH - 1 - k, 10 + k, LENGTH - 1 - k, roof, roof, false);
        // Tall, grey windows on both storeys, and the front door.
        for (int y : new int[]{2, 7}) {
            for (int x = 2; x < WIDTH - 2; x += 3) {
                if (y == 2 && x == MID) continue;
                generateBox(l, bb, x, y, 0, x, y + 1, 0, glass, glass, false);
                generateBox(l, bb, x, y, LENGTH - 1, x, y + 1, LENGTH - 1, glass, glass, false);
            }
            for (int z = 3; z < LENGTH - 2; z += 3) {
                generateBox(l, bb, 0, y, z, 0, y + 1, z, glass, glass, false);
                generateBox(l, bb, WIDTH - 1, y, z, WIDTH - 1, y + 1, z, glass, glass, false);
            }
        }
        BlockState door = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), MID, 1, 0, bb);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), MID, 2, 0, bb);

        // The library: shelves along the west wall and the back, a lectern and the chest of books.
        for (int z = 1; z < LENGTH - 1; z++)
            for (int y = 1; y <= 3; y++) if (z % 3 != 0 || y == 1) placeBlock(l, shelf, 1, y, z, bb);
        for (int x = 2; x < MID - 1; x++) generateBox(l, bb, x, 1, LENGTH - 2, x, 3, LENGTH - 2, shelf, shelf, false);
        placeBlock(l, Blocks.LECTERN.defaultBlockState(), 3, 1, LENGTH - 4, bb);
        createChest(l, bb, random, 2, 1, LENGTH - 3, LIBRARY);
        for (int[] p : new int[][]{{MID, 4, 3}, {MID, 4, LENGTH - 4}, {MID, 8, MID}}) placeBlock(l, lamp.setValue(
                net.minecraft.world.level.block.LanternBlock.HANGING, true), p[0], p[1], p[2], bb);
        for (int[] p : new int[][]{{1, 4, 1}, {WIDTH - 2, 4, 1}, {1, 9, LENGTH - 2}, {WIDTH - 2, 9, 1}}) placeBlock(l, web, p[0], p[1], p[2], bb);

        // The worm pit beneath: a stone cellar floored with Worm Pits, a cocoon in each corner.
        int lx = WIDTH - 3, lz = LENGTH - 3;
        generateBox(l, bb, 1, -DEPTH, 1, WIDTH - 2, -1, LENGTH - 2, wall, air, false);
        for (int x = 3; x <= WIDTH - 4; x++)
            for (int z = 3; z <= LENGTH - 4; z++) {
                placeBlock(l, ModBlocks.WORM_PIT.get().defaultBlockState(), x, -DEPTH, z, bb);
                if (l.getBlockEntity(getWorldPos(x, -DEPTH, z)) instanceof WormNestBlockEntity pit)
                    for (int i = 0; i < PIT_WORMS; i++) pit.addWorm();
            }
        for (int[] c : new int[][]{{2, 2}, {WIDTH - 3, 2}, {2, LENGTH - 3}})
            placeBlock(l, ModBlocks.GIANT_WORM_COCOON.get().defaultBlockState(), c[0], -DEPTH + 1, c[1], bb);
        placeBlock(l, lamp, MID, -DEPTH + 1, 2, bb);
        // The way down: a ladder in the back corner, through the floor.
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        for (int y = -DEPTH + 1; y <= 0; y++) placeBlock(l, ladder, lx, y, lz, bb);
        placeBlock(l, wall, lx + 1, 0, lz, bb);
    }
}
