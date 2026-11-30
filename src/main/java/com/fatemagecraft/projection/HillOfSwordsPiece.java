package com.fatemagecraft.projection;

import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The hill of swords (Phase 9, a gap-fill the user chose): a low barren mound of dry earth and
 * gravel with blades planted all over it "like grave markers", as in the wasteland of Unlimited
 * Blade Works. Most are ordinary blades; one or two are Archer's Noble Phantasms, which a Tracer
 * records by seeing them. Only {@value #PULLABLE} ordinary blades come free; the rest are held fast.
 */
public class HillOfSwordsPiece extends ScatteredFeaturePiece {
    public static final int SIZE = 23, HEIGHT = 8, RADIUS = 11, BLADES = 34, PULLABLE = 3;
    private static final List<Item> ORDINARY = List.of(Items.IRON_SWORD, Items.IRON_SWORD, Items.STONE_SWORD, Items.STONE_SWORD,
            Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.IRON_AXE, Items.STONE_AXE, Items.WOODEN_SWORD);

    public HillOfSwordsPiece(RandomSource random, int west, int north) {
        super(ModStructures.HILL_OF_SWORDS_PIECE.get(), west, 64, north, SIZE, HEIGHT, SIZE, getRandomHorizontalDirection(random));
    }

    public HillOfSwordsPiece(CompoundTag tag) {
        super(ModStructures.HILL_OF_SWORDS_PIECE.get(), tag);
    }

    /**
     * Blocks the mound rises above the ground at each local column (0 at the rim, flush with the
     * ground; -1 outside): a smooth swell roughened per column so it does not step like a cake.
     */
    private static int[][] rises(RandomSource r) {
        int[][] h = new int[SIZE][SIZE];
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                float d = Mth.length(x - RADIUS, z - RADIUS) / RADIUS;
                float swell = 4.2f * (0.5f + 0.5f * Mth.cos(Mth.PI * Math.min(d, 1f)));
                h[x][z] = d > 1 ? -1 : Math.max(0, Math.round(swell + (r.nextFloat() - 0.5f) * 1.1f));
            }
        return h;
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        // The same layout in every chunk this piece touches: seed from the piece, not the chunk.
        RandomSource r = RandomSource.create(Mth.getSeed(boundingBox.minX(), 0, boundingBox.minZ()));
        BlockState coarse = Blocks.COARSE_DIRT.defaultBlockState(), gravel = Blocks.GRAVEL.defaultBlockState();
        int[][] rise = rises(r);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int h = rise[x][z];
                BlockState top = r.nextFloat() < 0.3f ? gravel : coarse;
                boolean bush = r.nextFloat() < 0.03f;
                if (h < 0) continue;
                // local y 0 is the first air above the ground, so the top block sits at h - 1
                fillColumnDown(l, coarse, x, h - 2, z, bb);
                placeBlock(l, top, x, h - 1, z, bb);
                for (int y = h; y < HEIGHT; y++) placeBlock(l, Blocks.AIR.defaultBlockState(), x, y, z, bb);
                if (bush) placeBlock(l, Blocks.DEAD_BUSH.defaultBlockState(), x, h, z, bb);
            }
        }
        // The blades. Two of the slots carry Archer's Noble Phantasms.
        List<Item> named = List.of(ProjectionRegistry.KANSHOU.get(), ProjectionRegistry.BAKUYA.get(),
                ProjectionRegistry.CALADBOLG.get(), ProjectionRegistry.HRUNTING.get());
        int firstNamed = r.nextInt(BLADES), secondNamed = (firstNamed + 1 + r.nextInt(BLADES - 1)) % BLADES;
        int pulled = 0;
        for (int i = 0; i < BLADES; i++) {
            float ang = r.nextFloat() * Mth.TWO_PI, dist = Mth.sqrt(r.nextFloat()) * (RADIUS - 1.5f);
            int x = Mth.floor(RADIUS + 0.5f + Mth.cos(ang) * dist), z = Mth.floor(RADIUS + 0.5f + Mth.sin(ang) * dist);
            float yaw = r.nextFloat() * 360f, tilt = (r.nextFloat() - 0.5f) * 36f;
            boolean isNamed = i == firstNamed || i == secondNamed;
            Item blade = isNamed ? named.get(r.nextInt(named.size())) : ORDINARY.get(r.nextInt(ORDINARY.size()));
            boolean pullable = !isNamed && pulled < PULLABLE;   // the positions are random, so the first few will do
            if (pullable) pulled++;
            BlockPos pos = getWorldPos(x, Math.max(0, rise[x][z]), z);
            if (!bb.isInside(pos)) continue;   // each blade is planted by the one chunk that holds it
            l.addFreshEntity(EmbeddedBlade.plant(l.getLevel(), new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5),
                    new ItemStack(blade), yaw, tilt, pullable));
        }
    }
}
