package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.emiya.Avalon;
import com.fatemagecraft.magic.MagicService;
import com.fatemagecraft.magic.Magicians;
import com.fatemagecraft.magic.TrueMagic;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;
import java.util.function.Consumer;

/** In-game tests for the True Magics, each bound to a test_instance JSON. */
public final class MagicGameTests {
    private MagicGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("magic_rules", () -> TestArena.arena(MagicGameTests::rules));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** One Magician to a Magic; the Counter Force strikes once; Avalon turns Magic away; heirs inherit. */
    private static void rules(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer aoko = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer heir = MysticCodeGameTests.magus(h, 3.5, 1.5);
        ServerPlayer shirou = MysticCodeGameTests.magus(h, 5.5, 1.5);

        h.assertTrue(MagicService.grant(aoko, TrueMagic.FIFTH), "Aoko becomes the Fifth's Magician");
        h.assertFalse(MagicService.grant(heir, TrueMagic.FIFTH), "one Magician to a Magic");
        h.assertFalse(MagicService.grant(aoko, TrueMagic.SECOND), "one Magic to a Magician");
        h.assertFalse(MagicService.use(heir, TrueMagic.FIFTH, null), "only the Magician can use it");

        float hp = aoko.getHealth();
        h.assertTrue(MagicService.use(aoko, TrueMagic.FIFTH, null), "first use");
        h.assertTrue(aoko.isAlive() && aoko.getHealth() >= 1f && aoko.getHealth() < hp, "the Counter Force strikes but does not kill: " + aoko.getHealth());
        aoko.setHealth(aoko.getMaxHealth());
        h.assertTrue(MagicService.use(aoko, TrueMagic.FIFTH, null) && aoko.getHealth() == aoko.getMaxHealth(), "it strikes only the first time");

        Avalon.seal(shirou);
        h.assertFalse(MagicService.use(aoko, TrueMagic.FIFTH, shirou), "Avalon blocks Magic");

        h.assertTrue(MagicService.nameHeir(aoko, heir), "names an heir");
        MagicService.pass(aoko);
        h.assertTrue(MagicService.magicOf(heir).equals(Optional.of(TrueMagic.FIFTH)), "the heir inherits");
        h.assertTrue(MagicService.magicOf(aoko).isEmpty(), "the dead Magician no longer holds it");
        h.assertFalse(MagicService.magicians(server).of(TrueMagic.FIFTH).orElseThrow().answered(), "the Counter Force will answer the heir too");

        MagicService.pass(heir);
        h.assertTrue(MagicService.magicians(server).of(TrueMagic.FIFTH).isEmpty(), "with no heir it goes back to the Root");
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }
}
