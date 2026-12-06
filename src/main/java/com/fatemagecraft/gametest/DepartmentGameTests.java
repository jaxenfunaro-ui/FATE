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
        TESTS.register("departments_astromancy", () -> TestArena.arena(DepartmentGameTests::astromancy));
        TESTS.register("departments_modern_theory", () -> TestArena.arena(DepartmentGameTests::modernTheory));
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

    private static void astromancy(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 4.5, 4.5);
        var d = ModAttachments.get(p);
        var level = h.getLevel();
        p.getInventory().clearContent();
        var skeleton = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.SKELETON, new net.minecraft.core.BlockPos(8, 1, 4));
        var blow = level.damageSources().mobAttack(skeleton);

        ModMagecraft.FORTUNE.get().perform(p, level, d, 1f);
        h.assertFalse(skeleton.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "fortunes are told on the knives");
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.ZODIAC_KNIVES.get()));
        ModMagecraft.FORTUNE.get().perform(p, level, d, 1f);
        h.assertTrue(skeleton.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "the knives show who means harm");

        h.assertFalse(com.fatemagecraft.astromancy.Astromancy.misses(p, blow), "fate unturned, the blow lands");
        ModMagecraft.TURN_OF_FATE.get().perform(p, level, d, 1f);
        h.assertTrue(com.fatemagecraft.astromancy.Astromancy.misses(p, blow), "a future where the attack does not hit");
        h.assertFalse(com.fatemagecraft.astromancy.Astromancy.misses(p, blow), "for one blow");

        var helper = MysticCodeGameTests.magus(h, 5.5, 5.5);
        ModAttachments.get(helper).setCircuitsActive(false);
        float alone = com.fatemagecraft.astromancy.Astromancy.strength(p, level, 1f);
        ModAttachments.get(helper).setCircuitsActive(true);
        h.assertTrue(com.fatemagecraft.astromancy.Astromancy.strength(p, level, 1f) > alone, "other magi lend their circuits");

        int before = com.fatemagecraft.astromancy.Astromancy.falling(level);
        ModMagecraft.METEOR_SHOWER.get().perform(p, level, d, 1f);
        h.assertTrue(com.fatemagecraft.astromancy.Astromancy.falling(level) == before, "no zodiac stones, no shower");
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.ZODIAC_STONE.get(), 3));
        ModMagecraft.METEOR_SHOWER.get().perform(p, level, d, 1f);
        h.assertTrue(com.fatemagecraft.astromancy.Astromancy.falling(level) == before + 3
                && p.getInventory().countItem(com.fatemagecraft.registry.ModItems.ZODIAC_STONE.get()) == 0, "a meteor for each stone carried");
        com.fatemagecraft.astromancy.Astromancy.call(p, level, skeleton.position(), 3, 1f);
        float hp = skeleton.getHealth();
        h.runAfterDelay(60, () -> {
            h.assertTrue(skeleton.isDeadOrDying() || skeleton.getHealth() < hp, "the meteors strike round the mark");
            h.succeed();
        });
    }

    private static void modernTheory(GameTestHelper h) {
        var level = h.getLevel();
        var reader = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var luvia = MysticCodeGameTests.magus(h, 2.5, 6.5);
        var stranger = MysticCodeGameTests.magus(h, 6.5, 2.5);
        var gandr = ModMagecraft.GANDR.get();
        ModAttachments.get(reader).forget(gandr.id());

        h.assertTrue(com.fatemagecraft.association.ModernTheory.decipher(reader, luvia) == null, "nothing seen, nothing to decipher");
        com.fatemagecraft.association.ModernTheory.witness(luvia, gandr.id());
        h.assertTrue(com.fatemagecraft.association.ModernTheory.decipher(reader, luvia) == gandr
                && ModAttachments.get(reader).knows(gandr.id()), "seen once, Gandr is deciphered and learnt");
        h.assertTrue(com.fatemagecraft.association.ModernTheory.dismantleFactor(reader, level.damageSources().indirectMagic(luvia, luvia)) < 1f,
                "understood, her magic is undone against him");
        h.assertTrue(com.fatemagecraft.association.ModernTheory.dismantleFactor(reader, level.damageSources().playerAttack(luvia)) == 1f, "but not her fists");
        h.assertTrue(com.fatemagecraft.association.ModernTheory.dismantleFactor(reader, level.damageSources().indirectMagic(stranger, stranger)) == 1f,
                "nor a stranger's magic");
        com.fatemagecraft.association.ModernTheory.witness(stranger, ModMagecraft.BULLET_SNAP.getId());
        h.assertTrue(com.fatemagecraft.association.ModernTheory.decipher(reader, stranger) == null, "a Magic is no craft to copy");

        float alone = Department.studyFactor(stranger, false);
        reader.setData(ModAttachments.ASSOCIATION, Admission.state(reader).withRank(MagusRank.COUNT).withDepartment(Department.MODERN_MAGECRAFT_THEORY));
        h.assertTrue(Department.studyFactor(stranger, false) > alone, "a student near El-Melloi II's classroom learns faster");
        h.succeed();
    }
}
