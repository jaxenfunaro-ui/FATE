package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.grail.CommandSpells;
import com.fatemagecraft.grail.GrailSpells;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for the Holy Grail War, each bound to a test_instance JSON. */
public final class GrailGameTests {
    private GrailGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("grail_command_spells", () -> TestArena.arena(GrailGameTests::commandSpells));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** Three seals from the Grail, one burnt as energy, the rest reclaimed when the Master falls, then the Overseer's. */
    private static void commandSpells(GameTestHelper h) {
        var overworld = h.getLevel().getServer().overworld();
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        ServerPlayer rin = MysticCodeGameTests.magus(h, 1.5, 1.5);
        h.assertFalse(CommandSpells.spend(rin, CommandSpells.Order.PRANA), "no seals, no order");

        CommandSpells.grant(rin);
        h.assertTrue(CommandSpells.strokes(rin) == CommandSpells.MAX, "the Grail grants three");
        MagusData d = ModAttachments.get(rin);
        d.setOd(0);
        d.setMana(0);
        h.assertTrue(CommandSpells.spend(rin, CommandSpells.Order.PRANA), "a seal burnt");
        h.assertTrue(CommandSpells.strokes(rin) == 2, "one stroke fades");
        h.assertTrue(d.od() == d.odMax() && d.mana() == d.manaCapacity(), "a vast store of magical energy");

        CommandSpells.lose(rin);
        h.assertTrue(CommandSpells.strokes(rin) == 0 && CommandSpells.pool(rin).reclaimed() == 2, "the Grail takes back what is left");
        CommandSpells.toOverseer(rin);
        h.assertTrue(CommandSpells.pool(rin).reclaimed() == 0 && CommandSpells.pool(rin).overseer() == 2, "and after the War the Overseer keeps them");
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        h.succeed();
    }
}
