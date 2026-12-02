package com.fatemagecraft.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Makes the ground around a game test tick before the test runs.
 *
 * <p>The runner force-loads only the chunks under a test's structure, and ours is the one-block
 * {@code minecraft:empty}. Tests place mobs, projectiles and items several blocks away from it, and
 * mock players do not load chunks the way real ones do. The test grid starts at a random position
 * on every run, so whenever a test sat near a chunk border, whatever landed in the neighbouring
 * chunk never ticked and the test failed (or, for a "nothing happens" assertion, passed for the
 * wrong reason).
 *
 * <p>Every test function in the mod is registered through {@link #arena}: it force-loads the chunks
 * within {@value #RADIUS} blocks of the test's origin, plus one ring more (a forced chunk only ticks
 * entities once its neighbours are loaded), and holds the test body back until they tick entities. Loading takes a moment of real time, and the test server runs ticks as fast as it
 * can meanwhile, so a lone test can burn hundreds of ticks waiting. Every {@code test_instance} therefore carries 400 spare
 * ticks in {@code max_ticks}.
 * The runner unforces every forced chunk when the batch ends.
 */
final class TestArena {
    private TestArena() {}

    /** Blocks around a test's origin that must tick (a Bounded Field's radius plus a margin). */
    static final int RADIUS = 24;

    static Consumer<GameTestHelper> arena(Consumer<GameTestHelper> test) {
        return h -> {
            ServerLevel level = h.getLevel();
            BlockPos o = h.absolutePos(BlockPos.ZERO);
            List<ChunkPos> chunks = new ArrayList<>();
            int x0 = (o.getX() - RADIUS) >> 4, x1 = (o.getX() + RADIUS) >> 4;
            int z0 = (o.getZ() - RADIUS) >> 4, z1 = (o.getZ() + RADIUS) >> 4;
            // A forced chunk only ticks entities once its neighbours are loaded too, so force one
            // ring more than the arena and wait for the arena itself.
            for (int cx = x0 - 1; cx <= x1 + 1; cx++)
                for (int cz = z0 - 1; cz <= z1 + 1; cz++) {
                    level.setChunkForced(cx, cz, true);
                    level.getChunk(cx, cz);   // load it now, on this thread: the runner ticks faster than chunks load
                    if (cx >= x0 && cx <= x1 && cz >= z0 && cz <= z1) chunks.add(new ChunkPos(cx, cz));
                }
            // Forcing a chunk is not instant, so poll. A sequence is the safe way to wait: the test
            // body may schedule freely from inside it, whereas a delayed step (runAfterDelay) that
            // schedules another one changes the runner's map while the runner iterates it.
            h.startSequence()
                    .thenWaitUntil(() -> h.assertTrue(chunks.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
                            "the chunks around the test tick"))
                    .thenExecute(() -> test.accept(h));
        };
    }
}
