package com.fatemagecraft.vampire;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;

import java.util.UUID;

/**
 * A Dead Apostle's lair (TYPE-MOON wiki, "Dead Apostle": Society): "most Dead Apostles choose their
 * hiding place close to or in a human city ... and built it into a strong castle. ... They also
 * prepare, deep within these castles, a coffin for themselves to sleep in." A windowless keep,
 * "enshrouded by darkness", with the Dead standing in its hall and, in the cellar, the coffin, the
 * lord who sleeps in it and its Ghouls. The lord is an unnamed Dead Apostle (the user's choice).
 * Block choices and layout are a gap-fill.
 */
public class LairPiece extends ScatteredFeaturePiece {
    public static final int SIZE = 13, HEIGHT = 8, CELLAR = 6;
    private static final int MID = SIZE / 2;

    public LairPiece(RandomSource random, int west, int north) {
        super(ModStructures.LAIR_PIECE.get(), west, 64, north, SIZE, HEIGHT, SIZE, getRandomHorizontalDirection(random));
    }

    public LairPiece(CompoundTag tag) {
        super(ModStructures.LAIR_PIECE.get(), tag);
    }

    /** The lord's identity, the same from whichever chunk of the lair is built first, so its Dead know their sire. */
    public UUID lordId() {
        return Mth.createInsecureUUID(RandomSource.create(Mth.getSeed(boundingBox.minX(), 0, boundingBox.minZ())));
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) fillColumnDown(l, wall, x, -CELLAR - 1, z, bb);
        // The cellar and, on its ceiling, the hall; then the battlements.
        generateBox(l, bb, 0, -CELLAR, 0, SIZE - 1, -1, SIZE - 1, wall, air, false);
        generateBox(l, bb, 0, 0, 0, SIZE - 1, HEIGHT - 2, SIZE - 1, wall, air, false);
        for (int i = 0; i < SIZE; i += 2) {
            placeBlock(l, wall, i, HEIGHT - 1, 0, bb);
            placeBlock(l, wall, i, HEIGHT - 1, SIZE - 1, bb);
            placeBlock(l, wall, 0, HEIGHT - 1, i, bb);
            placeBlock(l, wall, SIZE - 1, HEIGHT - 1, i, bb);
        }
        // The door, and the ladder down.
        generateBox(l, bb, MID, 0, 0, MID, 1, 0, air, air, false);
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        for (int y = -CELLAR + 1; y <= -1; y++) placeBlock(l, ladder, SIZE - 2, y, SIZE - 2, bb);
        // The hall: a carpet to nowhere and cobwebs.
        BlockState carpet = Blocks.CARPET.pick(DyeColor.RED).defaultBlockState();
        for (int z = 1; z < SIZE - 3; z++) placeBlock(l, carpet, MID, 0, z, bb);
        for (int[] c : new int[][]{{1, 1}, {SIZE - 2, 1}, {1, SIZE - 2}})
            placeBlock(l, Blocks.COBWEB.defaultBlockState(), c[0], HEIGHT - 3, c[1], bb);
        // The coffin, between two soul lanterns.
        int floor = -CELLAR + 1;
        generateBox(l, bb, MID - 1, floor, MID, MID + 1, floor, MID, Blocks.DARK_OAK_PLANKS.defaultBlockState(), air, false);
        generateBox(l, bb, MID - 1, floor + 1, MID, MID + 1, floor + 1, MID, Blocks.DARK_OAK_SLAB.defaultBlockState(), air, false);
        placeBlock(l, Blocks.SOUL_LANTERN.defaultBlockState(), MID - 2, floor, MID, bb);
        placeBlock(l, Blocks.SOUL_LANTERN.defaultBlockState(), MID + 2, floor, MID, bb);

        UUID lord = lordId();
        BlockPos seat = getWorldPos(MID, floor, MID - 2);
        if (bb.isInside(seat)) {
            DeadApostle apostle = ModEntities.DEAD_APOSTLE.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
            if (apostle != null) {
                apostle.setUUID(lord);
                apostle.makeLord();
                apostle.snapTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, 0, 0);
                l.addFreshEntity(apostle);
            }
        }
        for (int[] c : new int[][]{{2, 2}, {SIZE - 3, 2}, {2, SIZE - 3}, {SIZE - 4, SIZE - 4}}) minion(l, bb, ModEntities.THE_DEAD.get(), c[0], 0, c[1], lord);
        minion(l, bb, ModEntities.GHOUL.get(), SIZE - 4, floor, 3, lord);
        minion(l, bb, ModEntities.GHOUL.get(), 3, floor, SIZE - 4, lord);
    }

    private void minion(WorldGenLevel l, BoundingBox bb, EntityType<? extends TheDead> type, int x, int y, int z, UUID lord) {
        BlockPos pos = getWorldPos(x, y, z);
        if (!bb.isInside(pos)) return;
        TheDead dead = type.create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (dead == null) return;
        dead.setSire(lord);
        dead.setPersistenceRequired();
        dead.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        l.addFreshEntity(dead);
    }
}
