package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.jewel.GemItem;
import com.fatemagecraft.jewel.OdInfusion;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.mysticcode.MysticCodeItem;
import com.fatemagecraft.mysticcode.VolumenHydrargyrumItem;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;

/**
 * In-game tests for Phase 2, run with {@code ./gradlew runGameTestServer}. Each test is bound to a
 * {@code data/fatemagecraft/test_instance/*.json} entry.
 */
@SuppressWarnings("removal")
public final class ModGameTests {
    private ModGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("jewel_discharge", () -> ModGameTests::jewelDischarge);
        TESTS.register("od_infusion", () -> ModGameTests::odInfusion);
        TESTS.register("table_inscription", () -> ModGameTests::tableInscription);
        TESTS.register("volumen_guard", () -> ModGameTests::volumenGuard);
        TESTS.register("azoth_offhand", () -> ModGameTests::azothOffhand);
        TESTS.register("zelretch_beam", () -> ModGameTests::zelretchBeam);
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static ServerPlayer magus(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        MagusData d = ModAttachments.get(p);
        d.setAwakened(true);
        d.setCircuitQuantity(30);
        d.setCircuitQuality(1.0f);
        d.setElements(EnumSet.of(Element.FIRE));
        // A random awakening may have granted extra starter crafts; tests choose their own.
        List.copyOf(d.knownCrafts()).forEach(d::forget);
        d.setOd(d.odMax());
        d.setCircuitsActive(true);
        return p;
    }

    /** A charged, resonant Ruby is thrown at a pig: the pig dies and the gem is gone. */
    private static void jewelDischarge(GameTestHelper h) {
        ServerPlayer p = magus(h);
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 4));
        ItemStack ruby = new ItemStack(ModItems.RUBY.get());
        ModItems.RUBY.get().setStoredOd(ruby, 400);
        p.setItemInHand(InteractionHand.MAIN_HAND, ruby);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, pig.position().add(0, 0.4, 0));

        ruby.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);

        h.assertTrue(p.getMainHandItem().isEmpty(), "gem should shatter on discharge");
        h.assertTrue(!pig.isAlive(), "400 resonant prana should kill a pig (dealt " + (10 - pig.getHealth()) + ")");
        h.succeed();
    }

    /** Sneaking with circuits open moves Od from the player into the held gem, 1:1. */
    private static void odInfusion(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        ItemStack quartz = new ItemStack(ModItems.CUT_QUARTZ.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, quartz);
        p.setShiftKeyDown(true);
        float before = d.od();
        for (int i = 0; i < 100; i++) { p.tickCount = i; OdInfusion.tick(p, d); }
        GemItem gem = ModItems.CUT_QUARTZ.get();
        float stored = gem.storedOd(p.getMainHandItem());
        h.assertTrue(Math.abs(stored - 2.5f) < 1e-3, "10 pulses × 0.25 prana at q1.0 should store 2.5, got " + stored);
        h.assertTrue(Math.abs((before - d.od()) - stored) < 1e-4, "Od spent must equal Od stored");

        p.setShiftKeyDown(false);
        OdInfusion.tick(p, d);
        h.assertTrue(gem.storedOd(p.getMainHandItem()) == stored, "no infusion without sneaking");
        h.succeed();
    }

    /** Using a charged gem on the table cycles through known crafts and pays the inscription cost. */
    private static void tableInscription(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        d.learn(ModMagecraft.JEWEL_BURST.getId());
        d.learn(ModMagecraft.JEWEL_HEALING.getId());
        BlockPos rel = new BlockPos(1, 1, 1);
        h.setBlock(rel, ModBlocks.MAGECRAFT_TABLE.get());
        BlockPos abs = h.absolutePos(rel);
        ItemStack gem = new ItemStack(ModItems.SAPPHIRE.get());
        ModItems.SAPPHIRE.get().setStoredOd(gem, 100);
        p.setItemInHand(InteractionHand.MAIN_HAND, gem);
        var hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);

        float od0 = d.od();
        p.gameMode.useItemOn(p, h.getLevel(), gem, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(GemItem.charge(gem).inscribed().orElseThrow().equals(ModMagecraft.JEWEL_BURST.getId()), "first use inscribes first known craft");
        h.assertTrue(od0 - d.od() > 9.99f, "inscription cost paid from Od");
        p.gameMode.useItemOn(p, h.getLevel(), gem, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(GemItem.charge(gem).inscribed().orElseThrow().equals(ModMagecraft.JEWEL_HEALING.getId()), "second use cycles to next craft");
        p.setShiftKeyDown(true);
        p.gameMode.useItemOn(p, h.getLevel(), gem, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(p.getMainHandItem() == gem && !gem.isEmpty(), "sneak-use on the table must not shatter the gem");
        h.assertTrue(GemItem.charge(gem).inscribed().isEmpty(), "sneak-use erases inscription");
        h.succeed();
    }

    /** Auto-guard stops a melee hit and pays 3 Od per damage point; dormant mercury does nothing. */
    private static void volumenGuard(GameTestHelper h) {
        ServerPlayer p = magus(h);
        Pig attacker = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 2));
        ItemStack vol = new ItemStack(ModItems.VOLUMEN_HYDRARGYRUM.get());
        var item = ModItems.VOLUMEN_HYDRARGYRUM.get();
        item.setStoredOd(vol, 100);
        p.getInventory().setItem(9, vol);
        var source = h.getLevel().damageSources().mobAttack(attacker);

        h.assertTrue(!VolumenHydrargyrumItem.tryGuard(p, source, 5), "dormant mercury must not guard");
        ItemStack held = VolumenHydrargyrumItem.findGuard(p);
        h.assertTrue(held == null, "no guard stack while dormant");

        ItemStack inInv = p.getInventory().getItem(9);
        MysticCodeItem.setState(inInv, MysticCodeItem.state(inInv).withMode(VolumenHydrargyrumItem.AUTO_GUARD).withActive(true));
        h.assertTrue(VolumenHydrargyrumItem.tryGuard(p, source, 5), "guard should stop a 5-damage hit");
        h.assertTrue(Math.abs(item.storedOd(inInv) - 85) < 1e-3, "guard cost 15 Od, left " + item.storedOd(inInv));
        h.assertTrue(VolumenHydrargyrumItem.tryGuard(p, source, 5), "follow-up hit inside the guard window is stopped");
        h.assertTrue(Math.abs(item.storedOd(inInv) - 85) < 1e-3, "follow-up inside the window is free, left " + item.storedOd(inInv));
        h.assertTrue(!VolumenHydrargyrumItem.tryGuard(p, h.getLevel().damageSources().fall(), 5), "falling is not intercepted");
        p.damageCooldownTime = 0; // window over
        h.assertTrue(!VolumenHydrargyrumItem.tryGuard(p, source, 50), "can't stop a hit costing more than stored Od");
        h.succeed();
    }

    /** The Azoth Dagger in the off-hand cuts prana costs by 15%; in the main hand it does not. */
    private static void azothOffhand(GameTestHelper h) {
        ServerPlayer p = magus(h);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.AZOTH_DAGGER.get()));
        h.assertTrue(Math.abs(PranaService.costMultiplier(p) - 0.85f) < 1e-6, "off-hand multiplier 0.85");
        MagusData d = ModAttachments.get(p);
        float od0 = d.od();
        PranaService.channel(p, d, 20, null);
        h.assertTrue(Math.abs((od0 - d.od()) - 17f) < 1e-3, "20 base cost at q1.0 → 17 paid, got " + (od0 - d.od()));
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.AZOTH_DAGGER.get()));
        h.assertTrue(PranaService.costMultiplier(p) == 1f, "main-hand gives no reduction");
        h.succeed();
    }

    /** Holding use on the Jeweled Sword fires a beam that damages what the wielder looks at. */
    private static void zelretchBeam(GameTestHelper h) {
        ServerPlayer p = magus(h);
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 5));
        ItemStack sword = new ItemStack(ModItems.JEWELED_SWORD_ZELRETCH.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, pig.position().add(0, 0.4, 0));
        sword.getItem().onUseTick(h.getLevel(), p, sword, 72000);
        h.assertTrue(pig.getHealth() < pig.getMaxHealth(), "beam pulse should hurt the pig, health " + pig.getHealth());
        // Pulses every 3 ticks must not be swallowed by invulnerability ticks.
        sword.getItem().onUseTick(h.getLevel(), p, sword, 71997);
        sword.getItem().onUseTick(h.getLevel(), p, sword, 71994);
        h.assertTrue(!pig.isAlive(), "three ~5-damage pulses should kill a 10 HP pig, health " + pig.getHealth());
        h.succeed();
    }
}
