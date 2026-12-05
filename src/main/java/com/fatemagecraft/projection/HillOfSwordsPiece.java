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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import com.fatemagecraft.util.GroundedPiece;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The hill of swords (Phase 9, a gap-fill the user chose). The TYPE-MOON wiki's "Unlimited Blade
 * Works": the marble's basis is "a hill of swords", "an open, barren desert", "a kingdom of
 * rubble littered with … swords anchored in the ground like grave markers"; the anime paints it
 * ochre dry earth. So: a barren swell of dry earth (coarse dirt, terracotta, packed mud, mud
 * brick slabs smoothing the steps), rubble lying about, and blades standing nearly upright,
 * thickest toward the summit. Most are ordinary blades; one or two are Archer's Noble Phantasms,
 * which a Tracer records by seeing them. Only {@value #PULLABLE} ordinary blades come free; the
 * rest are held fast. Gap-fills: its size, the exact palette and the rubble's blocks.
 */
public class HillOfSwordsPiece extends GroundedPiece {
    public static final int SIZE = 23, HEIGHT = 9, RADIUS = 11, BLADES = 72, PULLABLE = 3;
    /** Great swords ({@link HillSwordBlock}) planted on the slopes among the blades, two blocks tall. */
    public static final int GREAT_SWORDS = 8;
    private static final List<Item> ORDINARY = List.of(Items.IRON_SWORD, Items.IRON_SWORD, Items.STONE_SWORD, Items.STONE_SWORD,
            Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.IRON_AXE, Items.STONE_AXE, Items.WOODEN_SWORD);
    private static final List<Block> EARTH = List.of(Blocks.COARSE_DIRT, Blocks.COARSE_DIRT, Blocks.COARSE_DIRT,
            Blocks.TERRACOTTA, Blocks.DYED_TERRACOTTA.brown(), Blocks.PACKED_MUD, Blocks.GRAVEL);
    private static final List<Block> RUBBLE = List.of(Blocks.COBBLESTONE, Blocks.COBBLESTONE_SLAB, Blocks.ANDESITE, Blocks.TUFF);

    public HillOfSwordsPiece(RandomSource random, int west, int north) {
        super(ModStructures.HILL_OF_SWORDS_PIECE.get(), west, 64, north, SIZE, HEIGHT, SIZE, getRandomHorizontalDirection(random));
    }

    public HillOfSwordsPiece(CompoundTag tag) {
        super(ModStructures.HILL_OF_SWORDS_PIECE.get(), tag);
    }

    /**
     * The hill's three canon looks (TYPE-MOON wiki, "Unlimited Blade Works"), picked from its
     * position: Shirou's, "bathed in twilight" (the plan's ochre earth); EMIYA's, under "a thick haze
     * formed from embers and wisps of black smog" (soot-black earth, embers glowing in the rubble);
     * and the Shirou of Miyu's World's "dark winter scenery with blowing snow". The blocks of each
     * are gap-fills.
     */
    private static final List<java.util.Map<Block, Block>> LOOKS = List.of(java.util.Map.of(),
            java.util.Map.of(Blocks.COARSE_DIRT, Blocks.SOUL_SOIL, Blocks.TERRACOTTA, Blocks.BLACKSTONE, Blocks.DYED_TERRACOTTA.brown(), Blocks.BASALT,
                    Blocks.PACKED_MUD, Blocks.COBBLED_DEEPSLATE, Blocks.MUD_BRICK_SLAB, Blocks.BLACKSTONE_SLAB, Blocks.COBBLESTONE, Blocks.COBBLED_DEEPSLATE,
                    Blocks.COBBLESTONE_SLAB, Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.ANDESITE, Blocks.BLACKSTONE, Blocks.TUFF, Blocks.MAGMA_BLOCK),
            java.util.Map.of(Blocks.COARSE_DIRT, Blocks.SNOW_BLOCK, Blocks.TERRACOTTA, Blocks.SNOW_BLOCK, Blocks.DYED_TERRACOTTA.brown(), Blocks.STONE,
                    Blocks.PACKED_MUD, Blocks.SNOW_BLOCK, Blocks.MUD_BRICK_SLAB, Blocks.SNOW, Blocks.TUFF, Blocks.PACKED_ICE));

    @Override
    protected BlockState swap(BlockState s, int x, int y, int z) {
        BlockState t = swap(s, LOOKS.get(variant(LOOKS.size())));
        return t.is(Blocks.SNOW) ? t.setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 4) : t;   // a half-step of snow for the slab
    }

    /** The hill's main earth in this look (the plan's coarse dirt as placed). */
    public Block earth() {
        return swap(Blocks.COARSE_DIRT.defaultBlockState(), 0, 0, 0).getBlock();
    }

    /**
     * Half-blocks the mound rises above the ground at each local column (0 at the rim, flush with
     * the ground; -1 outside): a smooth swell roughened per column. Odd values end in a slab.
     */
    private static int[][] rises(RandomSource r) {
        int[][] h = new int[SIZE][SIZE];
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                float d = Mth.length(x - RADIUS, z - RADIUS) / RADIUS;
                float swell = 5.4f * (0.5f + 0.5f * Mth.cos(Mth.PI * Math.min(d, 1f)));
                h[x][z] = d > 1 ? -1 : Math.max(0, Math.round(2 * (swell + (r.nextFloat() - 0.5f) * 0.7f)));
            }
        return h;
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        // The same layout in every chunk this piece touches: seed from the piece, not the chunk.
        RandomSource r = RandomSource.create(Mth.getSeed(boundingBox.minX(), 0, boundingBox.minZ()));
        BlockState coarse = Blocks.COARSE_DIRT.defaultBlockState();
        BlockState slab = Blocks.MUD_BRICK_SLAB.defaultBlockState();
        int[][] rise = rises(r);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int h2 = rise[x][z];
                BlockState top = EARTH.get(r.nextInt(EARTH.size())).defaultBlockState();
                boolean rubble = r.nextFloat() < 0.04f;
                BlockState stone = RUBBLE.get(r.nextInt(RUBBLE.size())).defaultBlockState();
                if (h2 < 0) continue;
                int h = h2 / 2;   // whole blocks; local y 0 is the first air above the ground
                fillColumnDown(l, coarse, x, h - 2, z, bb);
                placeBlock(l, top, x, h - 1, z, bb);
                for (int y = h; y < HEIGHT; y++) placeBlock(l, Blocks.AIR.defaultBlockState(), x, y, z, bb);
                if (h2 % 2 == 1) placeBlock(l, slab, x, h, z, bb);
                else if (rubble) placeBlock(l, stone, x, h, z, bb);
            }
        }
        // The blades, thickest toward the summit. Two of the slots carry Archer's Noble Phantasms.
        List<Item> named = List.of(ProjectionRegistry.KANSHOU.get(), ProjectionRegistry.BAKUYA.get(),
                ProjectionRegistry.CALADBOLG.get(), ProjectionRegistry.HRUNTING.get());
        int firstNamed = r.nextInt(BLADES), secondNamed = (firstNamed + 1 + r.nextInt(BLADES - 1)) % BLADES;
        int pulled = 0;
        for (int i = 0; i < BLADES; i++) {
            float ang = r.nextFloat() * Mth.TWO_PI, dist = r.nextFloat() * (RADIUS - 1.5f);
            int x = Mth.floor(RADIUS + 0.5f + Mth.cos(ang) * dist), z = Mth.floor(RADIUS + 0.5f + Mth.sin(ang) * dist);
            // most stand like grave markers; one in six leans hard
            float yaw = r.nextFloat() * 360f, tilt = (r.nextFloat() - 0.5f) * (r.nextInt(6) == 0 ? 50f : 22f);
            boolean isNamed = i == firstNamed || i == secondNamed;
            Item blade = isNamed ? named.get(r.nextInt(named.size())) : ORDINARY.get(r.nextInt(ORDINARY.size()));
            boolean pullable = !isNamed && pulled < PULLABLE;   // the positions are random, so the first few will do
            if (pullable) pulled++;
            int h2 = Math.max(0, rise[x][z]);
            BlockPos pos = getWorldPos(x, h2 / 2, z);
            if (!bb.isInside(pos)) continue;   // each blade is planted by the one chunk that holds it
            l.addFreshEntity(EmbeddedBlade.plant(l.getLevel(), new Vec3(pos.getX() + 0.5, pos.getY() + (h2 % 2) * 0.5, pos.getZ() + 0.5),
                    new ItemStack(blade), yaw, tilt, pullable));
        }
        // the great swords, on the slopes in a ring round the summit, upright or leaning (gap-fills)
        net.minecraft.core.Direction[] faces = {net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST,
                net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST};
        for (int i = 0; i < GREAT_SWORDS; i++) {
            float ang = (i + r.nextFloat() * 0.6f) * Mth.TWO_PI / GREAT_SWORDS, dist = 3.5f + r.nextFloat() * (RADIUS - 6.5f);
            int x = Mth.floor(RADIUS + 0.5f + Mth.cos(ang) * dist), z = Mth.floor(RADIUS + 0.5f + Mth.sin(ang) * dist);
            BlockState sword = com.fatemagecraft.registry.ModBlocks.HILL_SWORD.get().defaultBlockState().setValue(HillSwordBlock.FACING, faces[r.nextInt(4)]).setValue(HillSwordBlock.LEANING, r.nextBoolean());
            placeBlock(l, sword, x, Math.max(0, rise[x][z]) / 2, z, bb);
        }
    }

}
