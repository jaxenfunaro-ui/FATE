package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vampire.Ghoul;
import com.fatemagecraft.vampire.TheDead;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for Phase 10 (the Holy Church and Dead Apostles), each bound to a test_instance JSON. */
public final class VampireGameTests {
    private VampireGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("the_dead_and_ghoul", () -> VampireGameTests::theDeadAndGhoul);
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void theDeadAndGhoul(GameTestHelper h) {
        Pig sire = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 0));
        TheDead dead = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(2, 1, 0));
        Ghoul ghoul = h.spawnWithNoFreeWill(ModEntities.GHOUL.get(), new BlockPos(0, 1, 2));
        TheDead stray = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(2, 1, 2));
        dead.setSire(sire.getUUID());
        ghoul.setSire(sire.getUUID());

        for (TheDead d : new TheDead[]{dead, ghoul}) {
            h.assertTrue(d.is(ModTags.VAMPIRIC), "vampiric, so Black Keys bite");
            h.assertTrue(d.is(EntityTypeTags.UNDEAD) && d.is(EntityTypeTags.BURN_IN_DAYLIGHT), "undead and burnt by the sun");
            h.assertTrue(!d.canAttack(sire), "never turns on its sire");
            h.assertTrue(!d.isBaby(), "no child corpses");
        }
        h.assertTrue(!dead.canAttack(ghoul), "nor on the sire's other dead");
        h.assertTrue(stray.canAttack(sire), "a stray has no such bond");

        Pig prey = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 1));
        ghoul.setHealth(10);
        ghoul.killedEntity(h.getLevel(), prey, h.getLevel().damageSources().generic());
        h.assertTrue(ghoul.getHealth() == 10 + Ghoul.DEVOUR_HEAL, "a Ghoul mends itself on what it kills");

        sire.kill(h.getLevel());
        h.assertTrue(dead.isDeadOrDying() && ghoul.isDeadOrDying(), "the sire's dead crumble with it");
        h.assertTrue(stray.isAlive(), "a stray does not");
        h.succeed();
    }
}
