package com.fatemagecraft.magus.energy;

import com.fatemagecraft.registry.ModTags;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.HashMap;
import java.util.Map;

/**
 * Ambient Mana (大源 / Greater Source) density at a position, in [0, 1].
 *
 * <pre>
 * density = dimensionBase + leyline(x, z) − civilization(chunk)
 * </pre>
 * <ul>
 *   <li><b>Leylines / Spiritual Grounds (霊地)</b>: deterministic per world seed — one possible
 *       ley node per {@value #REGION_SIZE}-block region, strongest at its heart.</li>
 *   <li><b>Civilization</b>: Mystery is weakened by modernity. Blocks in
 *       {@link ModTags#MANA_SUPPRESSING} in the 3×3 chunks around the player thin the Mana.</li>
 * </ul>
 * Chunk scans are cached for {@value #CACHE_TTL} ticks and skip sections whose palette cannot contain
 * a suppressing block, so the cost is negligible.
 */
public final class ManaDensity {
    private ManaDensity() {}

    static final int REGION_SIZE = 384;
    private static final float LEY_NODE_CHANCE = 0.55f;
    private static final float LEY_RADIUS = 72f;
    private static final float LEY_STRENGTH = 0.55f;
    private static final float CIV_PENALTY_PER_BLOCK = 0.006f;
    private static final float CIV_PENALTY_MAX = 0.45f;
    private static final long CACHE_TTL = 1200; // 1 minute

    private record CivEntry(int count, long expiresAt) {}

    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<CivEntry>> CIV_CACHE = new HashMap<>();

    public static float sample(ServerLevel level, BlockPos pos) {
        float base = dimensionBase(level);
        float ley = leyline(level.getSeed(), pos.getX(), pos.getZ());
        float civ = civilizationPenalty(level, ChunkPos.containing(pos));
        return Mth.clamp(base + ley - civ, 0.02f, 1.0f);
    }

    /** Older, emptier places hold more Mystery. */
    private static float dimensionBase(ServerLevel level) {
        if (level.dimension() == Level.END) return 0.65f;
        if (level.dimension() == Level.NETHER) return 0.40f;
        if (level.dimension() == com.fatemagecraft.association.AlbionTomb.LEVEL) return 0.80f;   // Od Vena, Britain's leyline cavern
        return 0.35f;
    }

    /** 0..{@link #LEY_STRENGTH}: proximity to the nearest ley node (Spiritual Ground). */
    public static float leyline(long seed, int x, int z) {
        int rx = Math.floorDiv(x, REGION_SIZE);
        int rz = Math.floorDiv(z, REGION_SIZE);
        float best = 0;
        // A node may sit near a region border, so check neighbouring regions too.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                long h = hash(seed, rx + dx, rz + dz);
                if ((h & 0xFFFF) / 65535f > LEY_NODE_CHANCE) continue;
                int nx = (rx + dx) * REGION_SIZE + (int) ((h >>> 16) & 0xFFFF) % REGION_SIZE;
                int nz = (rz + dz) * REGION_SIZE + (int) ((h >>> 32) & 0xFFFF) % REGION_SIZE;
                float dist = Mth.sqrt((float) ((x - nx) * (x - nx) + (z - nz) * (z - nz)));
                float s = 1f - dist / LEY_RADIUS;
                if (s > best) best = s;
            }
        }
        return best <= 0 ? 0 : LEY_STRENGTH * best * best * (3 - 2 * best); // smoothstep
    }

    private static long hash(long seed, int rx, int rz) {
        long h = seed ^ 0x9E3779B97F4A7C15L;
        h ^= rx * 0xC2B2AE3D27D4EB4FL;
        h = Long.rotateLeft(h, 31) * 0x165667B19E3779F9L;
        h ^= rz * 0x27D4EB2F165667C5L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 32);
    }

    private static float civilizationPenalty(ServerLevel level, ChunkPos center) {
        float weighted = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int count = civilizationCount(level, center.x() + dx, center.z() + dz);
                weighted += (dx == 0 && dz == 0) ? count : count * 0.35f;
            }
        }
        return Math.min(CIV_PENALTY_MAX, weighted * CIV_PENALTY_PER_BLOCK);
    }

    private static int civilizationCount(ServerLevel level, int cx, int cz) {
        long key = ChunkPos.pack(cx, cz);
        long now = level.getGameTime();
        var cache = CIV_CACHE.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>());
        CivEntry entry = cache.get(key);
        if (entry != null && entry.expiresAt() > now) return entry.count();

        LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (chunk == null) return entry == null ? 0 : entry.count();

        int count = 0;
        for (LevelChunkSection section : chunk.getSections()) {
            if (section.hasOnlyAir() || !section.maybeHas(ManaDensity::suppresses)) continue;
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        if (suppresses(section.getBlockState(x, y, z))) count++;
        }
        cache.put(key, new CivEntry(count, now + CACHE_TTL));
        return count;
    }

    private static boolean suppresses(BlockState state) {
        return state.is(ModTags.MANA_SUPPRESSING);
    }

    public static void clearCache() {
        CIV_CACHE.clear();
    }
}
