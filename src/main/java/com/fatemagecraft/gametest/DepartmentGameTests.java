package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.association.Admission;
import com.fatemagecraft.association.Department;
import com.fatemagecraft.association.MagusRank;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for the departments' crafts, each bound to a test_instance JSON. */
public final class DepartmentGameTests {
    private DepartmentGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("departments_crafts", () -> TestArena.arena(DepartmentGameTests::crafts));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void crafts(GameTestHelper h) {
        for (Department d : Department.values())
            for (var id : d.crafts())
                h.assertTrue(ModMagecraft.get(id) != null, d.id() + " teaches " + id + ", which must exist");

        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        p.setData(ModAttachments.ASSOCIATION, Admission.state(p).withRank(MagusRank.COUNT).withDepartment(Department.CURSES));
        var raise = ModMagecraft.RAISE_CORPSE.get();
        var raven = ModMagecraft.QUOTH_THE_RAVEN.get();
        h.assertTrue(Department.costFactor(p, raise) < 1f, "Necromancy falls under Curses");
        h.assertTrue(Department.costFactor(p, raven) == 1f, "but the raven is Spiritual Evocation's");
        p.setData(ModAttachments.ASSOCIATION, Admission.state(p).withDepartment(Department.SPIRITUAL_EVOCATION));
        h.assertTrue(Department.costFactor(p, raise) < 1f && Department.costFactor(p, raven) < 1f, "and under Spiritual Evocation, with the raven");
        h.succeed();
    }
}
