package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.matou.Matou;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumSet;
import java.util.function.Consumer;

/** In-game tests for Phase 12 (the Matou), each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class MatouGameTests {
    private MatouGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("matou_shadow_tendril", () -> TestArena.arena(MatouGameTests::shadowTendril));
        TESTS.register("matou_absorption", () -> TestArena.arena(MatouGameTests::absorption));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** An awakened magus at {@code (x, 1, z)} facing +Z, circuits open, full of prana. */
    private static ServerPlayer magus(GameTestHelper h, double x, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(x, 1, z));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        MagusData d = ModAttachments.get(p);
        d.setAwakened(true);
        d.setCircuitQuantity(20);
        d.setCircuitQuality(1.0f);
        d.setCrest(null);
        d.setCircuitsActive(true);
        d.setMana(d.manaCapacity());
        d.setOd(d.odMax());
        return p;
    }

    private static void shadowTendril(GameTestHelper h) {
        var level = h.getLevel();
        var tendril = ModMagecraft.SHADOW_TENDRIL.get();
        ServerPlayer caster = magus(h, 0.5, 0.5);
        ServerPlayer victim = magus(h, 0.5, 6.5);
        victim.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // mock players start in creative, where nothing hurts
        victim.connection.markClientLoaded();   // otherwise a not-yet-loaded client is invulnerable
        MagusData cd = ModAttachments.get(caster), vd = ModAttachments.get(victim);
        cd.setMana(0);
        float victimPrana = vd.mana() + vd.od(), victimHealth = victim.getHealth();
        tendril.perform(caster, level, cd, 1f);
        h.assertTrue(victim.getHealth() < victimHealth, "the spear stabs");
        h.assertTrue(victim.hasEffect(MobEffects.SLOWNESS), "the tendril entangles");
        float taken = victimPrana - (vd.mana() + vd.od());
        h.assertTrue(taken > 0 && cd.mana() > 0, "it drains the magus's prana into the caster");

        LivingEntity pig = h.spawn(EntityTypes.PIG, new Vec3(0.5, 1, 6.5));
        cd.setMana(0);
        victim.discard();
        caster.setXRot(11f);   // look down at the pig, which is shorter than the eye line
        tendril.perform(caster, level, cd, 1f);
        h.assertTrue(pig.hasEffect(MobEffects.SLOWNESS) && cd.mana() > 0, "a beast is held and its life drained too");
        h.succeed();
    }

    private static void absorption(GameTestHelper h) {
        ServerPlayer p = magus(h, 0.5, 0.5);
        MagusData d = ModAttachments.get(p);
        d.learn(ModMagecraft.GANDR.get().id());
        d.setElements(EnumSet.of(Element.FIRE, Element.WIND));
        h.assertTrue(AriaChant.start(p, ModMagecraft.GANDR.get(), AriaTier.SINGLE_ACTION), "an ordinary magus chants Gandr");
        d.clearAria();

        Matou.implant(p, 12, 3);
        h.assertTrue(Matou.state(p).crestWorms() == 12 && Matou.state(p).nerveWorms() == 3, "the worms are counted");
        h.assertTrue(d.elements().equals(EnumSet.of(Element.WATER)), "implantation turns the element to Water");
        h.assertTrue(!AriaChant.start(p, ModMagecraft.GANDR.get(), AriaTier.SINGLE_ACTION) && !d.isChanting(), "a worm carrier cannot chant a Curse");
        d.learn(ModMagecraft.SHADOW_TENDRIL.get().id());
        h.assertTrue(AriaChant.start(p, ModMagecraft.SHADOW_TENDRIL.get(), AriaTier.SINGLE_ACTION), "but the Matou crafts still come");
        h.succeed();
    }
}
