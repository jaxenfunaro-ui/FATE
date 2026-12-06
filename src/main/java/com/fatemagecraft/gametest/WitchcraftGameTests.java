package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.witchcraft.Sacrifice;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for witchcraft (Black Magic), each bound to a test_instance JSON. */
public final class WitchcraftGameTests {
    private WitchcraftGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("witchcraft_sacrifice", () -> TestArena.arena(WitchcraftGameTests::sacrifice));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void sacrifice(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var d = ModAttachments.get(p);
        var level = h.getLevel();
        var rite = ModMagecraft.SACRIFICE.get();
        p.setXRot(-90);   // looking at the sky: nothing aimed at, so the offering is one's own blood
        rite.perform(p, level, d, 1f);
        h.assertTrue(Sacrifice.power(p) == 0, "the sacrifice is made in the Workshop");

        BlockPos core = new BlockPos(6, 1, 6);
        h.setBlock(core, ModBlocks.WORKSHOP_CORE.get());
        var ws = (com.fatemagecraft.field.WorkshopBlockEntity) level.getBlockEntity(h.absolutePos(core));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(p, ws);
            float hp = p.getHealth();
            rite.perform(p, level, d, 1f);
            h.assertTrue(Sacrifice.power(p) == Sacrifice.BLOOD && p.getHealth() < hp, "Ayaka's substitute: her own blood");
            h.assertTrue(Sacrifice.thread(p) == 0, "own blood ties no knot");
            rite.perform(p, level, d, 1f);
            h.assertTrue(Sacrifice.power(p) == Sacrifice.BLOOD, "one rite a day gives power");

            var s = Sacrifice.state(p);
            p.setData(ModAttachments.WITCH, new Sacrifice.State(s.power(), -1, s.knots(), s.tiedOn()));   // the next morning
            var cow = h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 1));
            p.lookAt(EntityAnchorArgument.Anchor.EYES, cow.position().add(0, 0.6, 0));
            rite.perform(p, level, d, 1f);
            h.assertFalse(cow.isAlive(), "the animal is offered");
            h.assertTrue(Sacrifice.power(p) == Sacrifice.BLOOD + Sacrifice.ANIMAL, "and its life stored");
            h.assertTrue(Sacrifice.thread(p) == 1, "a life ties a knot");

            h.assertTrue(Sacrifice.spend(p, 5) && Sacrifice.power(p) == Sacrifice.BLOOD + Sacrifice.ANIMAL - 5, "witch crafts spend it");
            h.assertFalse(Sacrifice.spend(p, 999), "but not more than is stored");

            h.assertTrue(Sacrifice.mysteryFactor(p) == 1f, "a thin thread does no harm");
            long today = level.getGameTime() / 24000;
            p.setData(ModAttachments.WITCH, new Sacrifice.State(0, today, Sacrifice.THICK + 4, today));
            h.assertTrue(Sacrifice.mysteryFactor(p) < 1f, "too many sacrifices: the family declines");
            h.assertTrue(Sacrifice.state(p).knotsOn(today + 4L * Sacrifice.LOOSEN_DAYS) == Sacrifice.THICK, "the knots loosen with the days");
        }).thenSucceed();
    }
}
