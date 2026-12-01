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
 * within {@value #RADIUS} blocks of the test's origin and holds the test body back until all of them
 * tick entities. With the whole suite starting at once that takes anywhere from 1 to about 100
 * ticks, which is why every {@code test_instance} carries 160 spare ticks in {@code max_ticks}.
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
            for (int cx = (o.getX() - RADIUS) >> 4; cx <= (o.getX() + RADIUS) >> 4; cx++)
                for (int cz = (o.getZ() - RADIUS) >> 4; cz <= (o.getZ() + RADIUS) >> 4; cz++) {
                    level.setChunkForced(cx, cz, true);
                    chunks.add(new ChunkPos(cx, cz));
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
