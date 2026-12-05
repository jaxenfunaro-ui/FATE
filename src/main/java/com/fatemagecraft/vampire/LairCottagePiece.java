package com.fatemagecraft.vampire;

import com.fatemagecraft.registry.ModStructures;
import com.fatemagecraft.util.GroundedPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A cottage of the hamlet round a Dead Apostle's lair (see {@link LairStructure}), with its villager
 * at home: the Apostle's "farm", which it keeps looking "not out of the ordinary" (TYPE-MOON wiki,
 * "Dead Apostle"). Canon shows no such hamlet: the plain timber cottage is a gap-fill.
 * Local axes: x and z 0..6, the floor at y -1 (on the ground), the door on the z = 0 side, a gable
 * roof whose ridge runs along z at y 6.
 */
public class LairCottagePiece extends GroundedPiece {
    public static final int SIZE = 7, HEIGHT = 7;
    private static final int MID = SIZE / 2, HI = SIZE - 1;

    public LairCottagePiece(RandomSource random, int west, int north) {
        super(ModStructures.LAIR_COTTAGE_PIECE.get(), west, 64, north, SIZE, HEIGHT, SIZE, getRandomHorizontalDirection(random));
    }

    public LairCottagePiece(CompoundTag tag) {
        super(ModStructures.LAIR_COTTAGE_PIECE.get(), tag);
    }

    private static BlockState b(Block block) { return block.defaultBlockState(); }

    private void box(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, s, s, false);
    }

    private static BlockState stair(Direction up) {
        return b(Blocks.SPRUCE_STAIRS).setValue(StairBlock.FACING, up);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                boolean wall = x == 0 || x == HI || z == 0 || z == HI;
                fillColumnDown(l, b(wall ? Blocks.COBBLESTONE : Blocks.SPRUCE_PLANKS), x, -1, z, bb);
                for (int y = 0; y < HEIGHT; y++) placeBlock(l, b(Blocks.AIR), x, y, z, bb);
            }
        // the walls: spruce planks between log corners, a pane in each side and the back
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++)
                if (x == 0 || x == HI || z == 0 || z == HI) box(l, bb, x, 0, z, x, 2, z, b(Blocks.SPRUCE_PLANKS));
        for (int x : new int[]{0, HI})
            for (int z : new int[]{0, HI}) box(l, bb, x, 0, z, x, 2, z, b(Blocks.SPRUCE_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        BlockState alongZ = b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
        placeBlock(l, alongZ, 0, 1, MID, bb);
        placeBlock(l, alongZ, HI, 1, MID, bb);
        placeBlock(l, b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true), MID, 1, HI, bb);
        // the roof: spruce stairs rising from both eaves to a plank ridge, the gables filled with planks
        for (int i = 0; i < MID; i++) {
            box(l, bb, i, 3 + i, 0, i, 3 + i, HI, stair(Direction.EAST));
            box(l, bb, HI - i, 3 + i, 0, HI - i, 3 + i, HI, stair(Direction.WEST));
            for (int z : new int[]{0, HI}) box(l, bb, i + 1, 3 + i, z, HI - i - 1, 3 + i, z, b(Blocks.SPRUCE_PLANKS));
        }
        box(l, bb, MID, 3 + MID, 0, MID, 3 + MID, HI, b(Blocks.SPRUCE_PLANKS));
        // the door
        BlockState door = b(Blocks.SPRUCE_DOOR).setValue(DoorBlock.FACING, Direction.SOUTH);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), MID, 0, 0, bb);
        placeBlock(l, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), MID, 1, 0, bb);
        // inside: a bed, a table, a workbench with a lantern on it
        BlockState bed = b(Blocks.BED.pick(net.minecraft.world.item.DyeColor.BROWN)).setValue(BedBlock.FACING, Direction.SOUTH);
        placeBlock(l, bed.setValue(BedBlock.PART, BedPart.FOOT), 1, 0, HI - 2, bb);
        placeBlock(l, bed.setValue(BedBlock.PART, BedPart.HEAD), 1, 0, HI - 1, bb);
        placeBlock(l, b(Blocks.SPRUCE_FENCE), HI - 1, 0, 2, bb);
        placeBlock(l, b(Blocks.SPRUCE_PRESSURE_PLATE), HI - 1, 1, 2, bb);
        placeBlock(l, b(Blocks.CRAFTING_TABLE), HI - 1, 0, HI - 1, bb);
        placeBlock(l, b(Blocks.LANTERN), HI - 1, 1, HI - 1, bb);

        BlockPos home = getWorldPos(MID, 0, MID);
        if (!bb.isInside(home)) return;
        Villager villager = EntityTypes.VILLAGER.create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (villager == null) return;
        villager.setPersistenceRequired();
        villager.snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
        l.addFreshEntity(villager);
    }
}
