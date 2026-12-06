package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.necromancy.DeathGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for Necromancy, each bound to a test_instance JSON. */
public final class NecromancyGameTests {
    private NecromancyGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("necromancy_death_ground", () -> TestArena.arena(NecromancyGameTests::deathGround));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void deathGround(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos here = h.absolutePos(new BlockPos(2, 1, 2));
        float before = DeathGround.drench(level, here);

        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2));
        zombie.kill(level);
        h.assertTrue(Math.abs(DeathGround.drench(level, here) - before - 1f) < 1e-3, "a quiet death soaks in a little");

        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(2, 1, 3));
        var skeleton = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(3, 1, 3));
        villager.hurtServer(level, level.damageSources().mobAttack(skeleton), 1000f);
        h.assertTrue(Math.abs(DeathGround.drench(level, here) - before - 1f - DeathGround.HUMAN * DeathGround.VIOLENT) < 1e-3,
                "a human being's violent death drenches it");

        float d = DeathGround.drench(level, here);
        h.assertTrue(Math.abs(DeathGround.mysteryFactor(level, here) - (1f + Math.min(1f, d / DeathGround.FULL))) < 1e-4,
                "necromancy grows stronger on drenched ground");
        h.assertTrue(DeathGround.drench(level, here.offset(64, 0, 64)) == 0f, "ground elsewhere is untouched");
        h.assertTrue(Math.abs(new DeathGround.Soak(10f, 0).at(DeathGround.HALF_LIFE) - 5f) < 1e-4, "and the residual thoughts fade");
        h.succeed();
    }
}
