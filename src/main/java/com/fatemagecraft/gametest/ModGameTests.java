package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.event.MagecraftEvents;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.craft.Gandr;
import com.fatemagecraft.magecraft.craft.Projected;
import com.fatemagecraft.magecraft.craft.Projection;
import com.fatemagecraft.magecraft.craft.Reinforcement;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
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
        TESTS.register("aria_chant", () -> ModGameTests::ariaChant);
        TESTS.register("reinforcement_overload", () -> ModGameTests::reinforcementOverload);
        TESTS.register("projection_tracing", () -> ModGameTests::projectionTracing);
        TESTS.register("gandr_curse", () -> ModGameTests::gandrCurse);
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

    // =====================================================================================
    // Phase 3: Aria and chanted Magecraft
    // =====================================================================================

    private static void tickChant(ServerPlayer p, MagusData d, int ticks) {
        for (int i = 0; i < ticks; i++) { p.tickCount++; AriaChant.tick(p, d); }
    }

    private static CastContext castAt(ServerPlayer p, float mystery) {
        return new CastContext(p, p.level(), ModAttachments.get(p), AriaTier.SINGLE_ACTION, mystery, 0);
    }

    /** Full Aria takes 10 segments, a crest shortens it, the cast is paid on completion, a hit breaks it. */
    private static void ariaChant(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var craft = ModMagecraft.REINFORCEMENT.get();
        d.learn(craft.id());

        float od0 = d.od();
        h.assertTrue(AriaChant.start(p, craft, AriaTier.FULL_ARIA), "chant should start with circuits open");
        h.assertTrue(d.ariaRequired() == 10, "full aria without crest needs 10, got " + d.ariaRequired());
        tickChant(p, d, 10 * AriaChant.SEGMENT_TICKS - 1);
        h.assertTrue(d.isChanting() && d.ariaProgress() == 9, "still chanting at 9/10, progress " + d.ariaProgress());
        tickChant(p, d, 1);
        h.assertTrue(!d.isChanting(), "chant completes on the 10th segment");
        h.assertTrue(p.hasEffect(MobEffects.STRENGTH), "empty-handed Reinforcement buffs the body");
        h.assertTrue(Math.abs((od0 - d.od()) - 15f * AriaTier.FULL_ARIA.costMultiplier()) < 1e-3,
                "cost = 15 × 1.8 at q1.0, paid " + (od0 - d.od()));

        d.setCrest(new MagicCrest(3, "Test", List.of()));
        AriaChant.start(p, craft, AriaTier.FULL_ARIA);
        h.assertTrue(d.ariaRequired() == 9, "tier-3 crest shaves one segment, got " + d.ariaRequired());
        d.clearAria();
        d.setCrest(new MagicCrest(10, "Test", List.of(craft.id())));
        AriaChant.start(p, craft, AriaTier.FULL_ARIA);
        h.assertTrue(d.ariaRequired() == 1, "a tier-10 crest storing the craft sings a Full Aria in one count, got " + d.ariaRequired());

        float heat = d.circuitHeat();
        AriaChant.onHurt(p, 2f);
        h.assertTrue(!d.isChanting(), "a hit breaks the chant");
        h.assertTrue(Math.abs(d.circuitHeat() - heat - AriaChant.BREAK_HEAT) < 1e-3, "a broken chant burns the circuits");

        d.setCircuitsActive(false);
        h.assertTrue(!AriaChant.start(p, craft, AriaTier.SINGLE_ACTION), "no chanting with closed circuits");
        h.succeed();
    }

    /** Reinforcement stacks on the held weapon; going past the safe level shatters it. */
    private static void reinforcementOverload(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        h.assertTrue(Reinforcement.safeLevel(d) == 3, "safe level at q1.0 is 3");

        ModMagecraft.REINFORCEMENT.get().cast(castAt(p, 3f));
        h.assertTrue(Reinforcement.activeLevel(p.getMainHandItem(), h.getLevel().getGameTime()) == 3, "mystery 3 adds 3 levels");
        h.assertTrue(Math.abs(Reinforcement.outgoingMultiplier(p) - 1.6f) < 1e-4, "+20% melee damage per level");

        ModMagecraft.REINFORCEMENT.get().cast(castAt(p, 3f));
        h.assertTrue(p.getMainHandItem().isEmpty(), "three levels over the safe limit always shatters the blade");
        h.succeed();
    }

    /** Tracing keeps enchantments at full durability; plain Projection is hollow; both fade. */
    private static void projectionTracing(GameTestHelper h) {
        var sharpness = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack original = new ItemStack(Items.DIAMOND_SWORD);
        original.enchant(sharpness, 3);
        original.setDamageValue(500);

        ServerPlayer tracer = magus(h);
        MagusData td = ModAttachments.get(tracer);
        td.addElement(Element.SWORD);
        tracer.setItemInHand(InteractionHand.OFF_HAND, original.copy());
        Projection.project(tracer, td, 1f);
        ItemStack traced = tracer.getMainHandItem();
        h.assertTrue(traced.is(Items.DIAMOND_SWORD), "traced the off-hand blade, got " + traced);
        h.assertTrue(traced.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(sharpness) == 3, "Tracing keeps Sharpness III");
        h.assertTrue(traced.getDamageValue() == 0, "Tracing reproduces it undamaged");
        Projected tag = traced.get(ModDataComponents.PROJECTED.get());
        h.assertTrue(tag != null && tag.traced(), "marked as traced");

        ServerPlayer plain = magus(h);
        MagusData pd = ModAttachments.get(plain);
        plain.setItemInHand(InteractionHand.OFF_HAND, original.copy());
        Projection.project(plain, pd, 1f);
        ItemStack hollow = plain.getMainHandItem();
        h.assertTrue(hollow.is(Items.DIAMOND_SWORD) && !hollow.isEnchanted(), "plain Projection drops enchantments");
        h.assertTrue(hollow.getDamageValue() == hollow.getMaxDamage() * 3 / 4, "plain Projection is hollow");

        hollow.set(ModDataComponents.PROJECTED.get(), new Projected(h.getLevel().getGameTime() - 1, false));
        MagecraftEvents.maintainInventory(plain);
        h.assertTrue(plain.getMainHandItem().isEmpty(), "an expired projection fades");
        h.succeed();
    }

    /** Gandr curses what it hits; 40+ circuits turn it into a machine gun. */
    private static void gandrCurse(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        h.assertTrue(Gandr.shots(d) == 1, "30 circuits fire a single Gandr");
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 4));
        p.lookAt(EntityAnchorArgument.Anchor.EYES, pig.position().add(0, 0.4, 0));
        ModMagecraft.GANDR.get().cast(castAt(p, 1.6f));
        h.assertTrue(d.gandrShots() == 0, "no burst below 40 circuits");

        d.setCircuitQuantity(60);
        h.assertTrue(Gandr.shots(d) == 6, "60 circuits: 4 + 2 = 6 bolts");
        ModMagecraft.GANDR.get().cast(castAt(p, 1f));
        h.assertTrue(d.gandrShots() == 5, "five bolts queued after the first, got " + d.gandrShots());
        d.queueGandr(0, 0);

        h.succeedWhen(() -> h.assertTrue(pig.hasEffect(MobEffects.WEAKNESS), "the curse should weaken the pig"));
    }
}
