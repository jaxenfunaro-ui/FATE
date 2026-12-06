package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.necromancy.DeathGround;
import com.fatemagecraft.necromancy.RaisedDead;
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
        TESTS.register("necromancy_raise_corpse", () -> TestArena.arena(NecromancyGameTests::raiseCorpse));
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

        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(2, 1, 2));   // same block: a neighbour may lie over a chunk border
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

    private static void raiseCorpse(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var d = com.fatemagecraft.registry.ModAttachments.get(p);
        var level = h.getLevel();
        var craft = com.fatemagecraft.registry.ModMagecraft.RAISE_CORPSE.get();
        var skeleton = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(8, 1, 8));
        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 1, 6));

        craft.perform(p, level, d, 2f);
        h.assertTrue(RaisedDead.raisedBy(p).isEmpty(), "no body, nothing rises");
        h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(4, 1, 2)).kill(level);
        craft.perform(p, level, d, 2f);
        var raised = RaisedDead.raisedBy(p);
        h.assertTrue(raised.size() == 1, "the fresh body rises and serves its master");
        var z = raised.get(0);
        h.assertTrue(z.isPersistenceRequired(), "the raised dead stay for good");
        h.assertTrue(z.getMaxHealth() >= 40f, "as strong as the Mystery that raised them");
        craft.perform(p, level, d, 2f);
        h.assertTrue(RaisedDead.raisedBy(p).size() == 1, "a body rises only once");

        h.assertFalse(RaisedDead.mayTarget(z, p), "it never turns on its master");
        h.assertFalse(RaisedDead.mayTarget(z, villager), "nor on a passer-by");
        h.assertTrue(RaisedDead.mayTarget(z, skeleton), "but fights monsters");
        p.setLastHurtByMob(skeleton);
        RaisedDead.serve(level);
        h.assertTrue(z.getTarget() == skeleton, "and whoever fights its master");

        var rampant = RaisedDead.raise(level, new RaisedDead.Corpse(p.position(), level.getGameTime(), false,
                net.minecraft.network.chat.Component.literal("x")), p, 1f, true);
        h.assertTrue(rampant != null && RaisedDead.owner(rampant) == null, "a rampaging corpse answers to no one");
        h.assertTrue(RaisedDead.rampageChance(2f) == 0f && RaisedDead.rampageChance(0.5f) > 0.25f, "weak castings rampage");
        h.succeed();
    }
}
