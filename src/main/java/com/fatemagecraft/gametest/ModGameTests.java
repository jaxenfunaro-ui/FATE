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
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.lineage.GrimoireItem;
import com.fatemagecraft.lineage.LineageService;
import com.fatemagecraft.field.BoundedFieldBlock;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.BoundedFieldMode;
import com.fatemagecraft.field.WorkshopBlockEntity;
import com.fatemagecraft.field.WorkshopService;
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
        // Behaviour that only shows up through the real event wiring (found by play-testing).
        TESTS.register("volumen_guard_contact", () -> ModGameTests::volumenGuardContact);
        TESTS.register("chant_broken_by_damage", () -> ModGameTests::chantBrokenByDamage);
        TESTS.register("chant_fizzles_without_prana", () -> ModGameTests::chantFizzles);
        TESTS.register("reinforced_combat", () -> ModGameTests::reinforcedCombat);
        TESTS.register("gandr_machine_gun", () -> ModGameTests::gandrMachineGun);
        TESTS.register("projection_dropped_fades", () -> ModGameTests::projectionDroppedFades);
        TESTS.register("inscribed_starter_crafts", () -> ModGameTests::inscribedStarterCrafts);
        // Phase 4: lineage and learning.
        TESTS.register("grimoire_study", () -> ModGameTests::grimoireStudy);
        TESTS.register("grimoire_write", () -> ModGameTests::grimoireWrite);
        TESTS.register("lineage_found_engrave", () -> ModGameTests::lineageFoundEngrave);
        TESTS.register("crest_craft_castable", () -> ModGameTests::crestCraftCastable);
        TESTS.register("crest_refine_split", () -> ModGameTests::crestRefineSplit);
        TESTS.register("crest_preservation", () -> ModGameTests::crestPreservation);
        TESTS.register("graft_rejection", () -> ModGameTests::graftRejection);
        // Phase 5: Bounded Fields and Workshops.
        TESTS.register("field_alarm", () -> ModGameTests::fieldAlarm);
        TESTS.register("field_repel", () -> ModGameTests::fieldRepel);
        TESTS.register("field_conceal", () -> ModGameTests::fieldConceal);
        TESTS.register("field_upkeep", () -> ModGameTests::fieldUpkeep);
        TESTS.register("workshop_bonus", () -> ModGameTests::workshopBonus);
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

    // =====================================================================================
    // Event-wired behaviour: these go through hurtServer / entity spawning, not helper calls
    // =====================================================================================

    /** Mock players are creative; damage tests need a mortal magus. */
    private static ServerPlayer mortalMagus(GameTestHelper h) {
        ServerPlayer p = magus(h);
        p.getAbilities().invulnerable = false;
        p.getAbilities().instabuild = false;
        p.connection.markClientLoaded(); // otherwise a not-yet-loaded client is invulnerable
        return p;
    }

    /** Contact damage every tick must be paid for once per guard window, not once per tick. */
    private static void volumenGuardContact(GameTestHelper h) {
        ServerPlayer p = mortalMagus(h);
        Pig attacker = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 2));
        ItemStack vol = new ItemStack(ModItems.VOLUMEN_HYDRARGYRUM.get());
        var item = ModItems.VOLUMEN_HYDRARGYRUM.get();
        item.setStoredOd(vol, 100);
        MysticCodeItem.setState(vol, MysticCodeItem.state(vol).withMode(VolumenHydrargyrumItem.AUTO_GUARD).withActive(true));
        p.getInventory().setItem(9, vol);
        float hp = p.getHealth();
        var source = h.getLevel().damageSources().mobAttack(attacker);
        for (int i = 0; i < 5; i++) p.hurtServer(h.getLevel(), source, 4f);
        ItemStack inInv = p.getInventory().getItem(9);
        h.assertTrue(p.getHealth() == hp, "mercury should stop every hit, health " + p.getHealth());
        h.assertTrue(Math.abs(item.storedOd(inInv) - 88) < 1e-3, "five hits in one window cost one block (12 Od), left " + item.storedOd(inInv));
        h.succeed();
    }

    /** A real hit (through LivingDamageEvent) breaks the chant and heats the circuits. */
    private static void chantBrokenByDamage(GameTestHelper h) {
        ServerPlayer p = mortalMagus(h);
        MagusData d = ModAttachments.get(p);
        var craft = ModMagecraft.REINFORCEMENT.get();
        d.learn(craft.id());
        AriaChant.start(p, craft, AriaTier.FULL_ARIA);
        tickChant(p, d, 25);
        float heat = d.circuitHeat();
        p.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 2f);
        h.assertTrue(!d.isChanting(), "taking damage should break the chant");
        h.assertTrue(d.circuitHeat() >= heat + AriaChant.BREAK_HEAT - 1e-3, "a broken chant heats the circuits");
        h.succeed();
    }

    /** Completing a chant with no prana left casts nothing. */
    private static void chantFizzles(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var craft = ModMagecraft.REINFORCEMENT.get();
        d.learn(craft.id());
        d.setOd(0);
        d.setMana(0);
        AriaChant.start(p, craft, AriaTier.SINGLE_ACTION);
        tickChant(p, d, AriaChant.SEGMENT_TICKS);
        h.assertTrue(!d.isChanting(), "the chant still ends");
        h.assertTrue(!p.hasEffect(MobEffects.STRENGTH), "but nothing is cast without prana");
        h.succeed();
    }

    /** Reinforced weapons hit harder and reinforced armour softens hits, through the damage event. */
    private static void reinforcedCombat(GameTestHelper h) {
        ServerPlayer p = magus(h);
        long now = h.getLevel().getGameTime();
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.REINFORCED.get(), new com.fatemagecraft.magecraft.craft.Reinforced(3, now + 1000));
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 2));
        pig.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 4f);
        h.assertTrue(Math.abs((10f - pig.getHealth()) - 6.4f) < 1e-3, "+60% melee at level 3: 4 → 6.4, dealt " + (10f - pig.getHealth()));

        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2));
        ItemStack plate = new ItemStack(Items.LEATHER_CHESTPLATE);
        plate.set(ModDataComponents.REINFORCED.get(), new com.fatemagecraft.magecraft.craft.Reinforced(4, now + 1000));
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, plate);
        h.assertTrue(Math.abs(Reinforcement.incomingMultiplier(zombie) - 0.8f) < 1e-4, "level 4 armour takes 20% less");
        h.succeed();
    }

    /** 60 circuits fire six bolts, one every two ticks, all from one cast. */
    private static void gandrMachineGun(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        d.setCircuitQuantity(60);
        p.setXRot(-30f); // aim up and away so bolts don't hit the floor at once
        ModMagecraft.GANDR.get().cast(castAt(p, 1f));
        for (int i = 0; i < 20; i++) { p.tickCount++; Gandr.tickBurst(p, d); }
        var bolts = h.getLevel().getEntities(com.fatemagecraft.registry.ModEntities.GANDR.get(), p.getBoundingBox().inflate(16), e -> true);
        h.assertTrue(bolts.size() == 6, "expected 6 Gandr bolts, found " + bolts.size());
        h.assertTrue(d.gandrShots() == 0, "burst queue drained");
        h.succeed();
    }

    /** A dropped Projection disappears when it runs out; an already-expired one never lands. */
    private static void projectionDroppedFades(GameTestHelper h) {
        long now = h.getLevel().getGameTime();
        ItemStack fading = new ItemStack(Items.IRON_SWORD);
        fading.set(ModDataComponents.PROJECTED.get(), new Projected(now + 10, false));
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        var item = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), at.x, at.y, at.z, fading);
        h.getLevel().addFreshEntity(item);
        h.assertTrue(item.lifespan <= item.getAge() + 10, "lifespan capped to the time left, got " + item.lifespan);

        ItemStack expired = new ItemStack(Items.IRON_SWORD);
        expired.set(ModDataComponents.PROJECTED.get(), new Projected(now - 1, false));
        var gone = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), item.getX(), item.getY(), item.getZ(), expired);
        h.assertTrue(!h.getLevel().addFreshEntity(gone), "an expired projection never lands");

        h.succeedWhen(() -> h.assertTrue(item.isRemoved(), "the dropped projection should fade"));
    }

    /** The new crafts work when inscribed into a gem and discharged. */
    private static void inscribedStarterCrafts(GameTestHelper h) {
        ServerPlayer p = magus(h);
        // Gandr from a gem: one bolt flies.
        ItemStack ruby = new ItemStack(ModItems.RUBY.get());
        ModItems.RUBY.get().setStoredOd(ruby, 400);
        ruby.set(ModDataComponents.JEWEL_CHARGE.get(), GemItem.charge(ruby).withInscription(java.util.Optional.of(ModMagecraft.GANDR.getId())));
        p.setItemInHand(InteractionHand.MAIN_HAND, ruby);
        p.setXRot(-30f);
        ruby.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var bolts = h.getLevel().getEntities(com.fatemagecraft.registry.ModEntities.GANDR.get(), p.getBoundingBox().inflate(8), e -> true);
        h.assertTrue(bolts.size() == 1 && p.getMainHandItem().isEmpty(), "inscribed Gandr fires one bolt and the gem breaks");

        // Reinforcement from a gem: reinforces the off-hand item.
        ItemStack sapphire = new ItemStack(ModItems.SAPPHIRE.get());
        ModItems.SAPPHIRE.get().setStoredOd(sapphire, 400);
        sapphire.set(ModDataComponents.JEWEL_CHARGE.get(), GemItem.charge(sapphire).withInscription(java.util.Optional.of(ModMagecraft.REINFORCEMENT.getId())));
        p.setItemInHand(InteractionHand.MAIN_HAND, sapphire);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_SWORD));
        sapphire.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(Reinforcement.activeLevel(p.getOffhandItem(), h.getLevel().getGameTime()) == 3, "400 prana → Mystery 3 → +3 on the off-hand sword");
        h.succeed();
    }

    // =====================================================================================
    // Phase 4: lineage and learning
    // =====================================================================================

    /** A survival magus standing next to a Magecraft Table that the server knows they opened. */
    private static ServerPlayer atTable(GameTestHelper h, int levels) {
        ServerPlayer p = magus(h);
        p.getAbilities().instabuild = false; // pay levels like a survival player
        p.giveExperienceLevels(levels);
        BlockPos rel = new BlockPos(1, 1, 1);
        h.setBlock(rel, ModBlocks.MAGECRAFT_TABLE.get());
        LineageService.openedTable(p, h.absolutePos(rel));
        return p;
    }

    private static int count(ServerPlayer p, java.util.function.Predicate<ItemStack> test) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (test.test(p.getInventory().getItem(i))) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    /** Holding use on a grimoire deciphers it over time; progress survives stopping, then the craft is learnt. */
    private static void grimoireStudy(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var craft = ModMagecraft.PROJECTION.get();
        ItemStack tome = GrimoireItem.written(craft.id(), "Test", false);
        var item = (GrimoireItem) tome.getItem();
        for (int i = 1; i <= 100; i++) item.onUseTick(h.getLevel(), p, tome, 72000 - i);
        int partial = d.studyProgress(craft.id());
        h.assertTrue(partial > 0 && !d.knows(craft.id()), "100 ticks of study leave partial progress, got " + partial);
        h.assertTrue(d.odFraction() < 1f, "reading costs Od");
        // a later sitting continues where the last one stopped
        d.setOd(d.odMax());
        for (int i = 1; i <= 4000 && !d.knows(craft.id()); i++) {
            if (i % 400 == 0) d.setOd(d.odMax());
            item.onUseTick(h.getLevel(), p, tome, 72000 - i);
        }
        h.assertTrue(d.knows(craft.id()), "finished study teaches the craft");
        h.assertTrue(d.studyProgress(craft.id()) == 0, "progress is cleared once learnt");
        h.assertTrue(GrimoireItem.rate(d, ModMagecraft.JEWEL_BURST.get(), true) < GrimoireItem.rate(d, ModMagecraft.JEWEL_BURST.get(), false),
                "ancient tomes are slower to decipher");
        h.succeed();
    }

    /** Writing a known craft onto a blank grimoire at the table costs a level and yields the written tome. */
    private static void grimoireWrite(GameTestHelper h) {
        ServerPlayer p = atTable(h, 5);
        MagusData d = ModAttachments.get(p);
        var craft = ModMagecraft.REINFORCEMENT.get();
        p.getInventory().add(new ItemStack(ModItems.GRIMOIRE.get()));
        h.assertTrue(!LineageService.act(p, LineageService.Action.WRITE, craft.id()), "cannot write a craft you do not know");
        d.learn(craft.id());
        h.assertTrue(LineageService.act(p, LineageService.Action.WRITE, craft.id()), "writing should succeed");
        h.assertTrue(p.experienceLevel == 4, "writing costs one level, have " + p.experienceLevel);
        h.assertTrue(count(p, s -> GrimoireItem.content(s) != null && GrimoireItem.content(s).craft().equals(craft.id())) == 1, "written grimoire in inventory");
        h.assertTrue(count(p, s -> s.is(ModItems.GRIMOIRE.get()) && GrimoireItem.content(s) == null) == 0, "the blank one was used");
        h.succeed();
    }

    /** Founding consumes a Core and 10 levels; engraving fills the crest up to its capacity. */
    private static void lineageFoundEngrave(GameTestHelper h) {
        ServerPlayer p = atTable(h, 30);
        MagusData d = ModAttachments.get(p);
        h.assertTrue(!LineageService.act(p, LineageService.Action.FOUND, null), "founding needs a Core");
        p.getInventory().add(new ItemStack(Items.NETHER_STAR));
        h.assertTrue(LineageService.act(p, LineageService.Action.FOUND, null), "founding with a nether star");
        MagicCrest crest = d.crest().orElseThrow();
        h.assertTrue(crest.tier() == 1 && crest.lineage().equals(p.getName().getString()), "tier-1 crest of your own lineage");
        h.assertTrue(d.bloodline().equals(crest.lineage()), "founder is the heir");
        h.assertTrue(p.hasEffect(ModEffects.CREST_REJECTION), "a new Core is rejected");
        h.assertTrue(count(p, s -> s.is(Items.NETHER_STAR)) == 0 && p.experienceLevel == 20, "Core and 10 levels consumed");

        var crafts = List.of(ModMagecraft.REINFORCEMENT.get(), ModMagecraft.PROJECTION.get(), ModMagecraft.GANDR.get(), ModMagecraft.JEWEL_BURST.get());
        crafts.forEach(c -> d.learn(c.id()));
        for (int i = 0; i < 3; i++) {
            d.setOd(d.odMax());
            h.assertTrue(LineageService.act(p, LineageService.Action.ENGRAVE, crafts.get(i).id()), "engrave #" + i);
        }
        d.setOd(d.odMax());
        h.assertTrue(!LineageService.act(p, LineageService.Action.ENGRAVE, crafts.get(3).id()), "a tier-1 crest holds 3 formulae");
        h.assertTrue(d.crest().orElseThrow().storedCrafts().size() == 3 && p.experienceLevel == 11, "3 engravings × 3 levels, have " + p.experienceLevel);
        h.succeed();
    }

    /** A craft stored only in the crest can be chanted, and casting it refines the crest. */
    private static void crestCraftCastable(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var craft = ModMagecraft.REINFORCEMENT.get();
        h.assertTrue(!AriaChant.start(p, craft, AriaTier.SINGLE_LINE), "unknown craft cannot be sung");
        d.setCrest(new MagicCrest(1, "Test", List.of(craft.id())));
        h.assertTrue(!d.knows(craft.id()) && d.canCast(craft.id()), "crest-only craft is castable but not known");
        h.assertTrue(AriaChant.chantableKnown(d).contains(craft), "crest crafts are offered for chanting");
        h.assertTrue(AriaChant.start(p, craft, AriaTier.SINGLE_LINE), "crest-only craft can be sung");
        tickChant(p, d, d.ariaRequired() * AriaChant.SEGMENT_TICKS);
        h.assertTrue(!d.isChanting(), "chant completed");
        h.assertTrue(d.crest().orElseThrow().refinement() == LineageService.REFINE_ON_CAST, "casting a crest craft refines it");
        h.succeed();
    }

    /** Refining rolls tiers over; splitting a tier-4 crest gives a tier-2 branch with half the formulae. */
    private static void crestRefineSplit(GameTestHelper h) {
        ServerPlayer p = atTable(h, 100);
        MagusData d = ModAttachments.get(p);
        d.setCrest(new MagicCrest(1, "Tohsaka", List.of()));
        h.assertTrue(!LineageService.act(p, LineageService.Action.SPLIT, null), "a tier-1 crest cannot be split");
        LineageService.act(p, LineageService.Action.REFINE, null);
        h.assertTrue(d.crest().orElseThrow().tier() == 1 && d.crest().orElseThrow().refinement() == 50, "5 levels → 50 refinement");
        LineageService.act(p, LineageService.Action.REFINE, null);
        h.assertTrue(d.crest().orElseThrow().tier() == 2 && d.crest().orElseThrow().refinement() == 0, "100 refinement → tier 2");
        h.assertTrue(p.experienceLevel == 90, "10 levels spent");
        h.assertTrue(new MagicCrest(9, "X", List.of(), 850).refined(500).tier() == MagicCrest.MAX_TIER, "tiers cap at 10");

        var ids = List.of(ModMagecraft.REINFORCEMENT.getId(), ModMagecraft.PROJECTION.getId(), ModMagecraft.GANDR.getId(), ModMagecraft.JEWEL_BURST.getId());
        d.setCrest(new MagicCrest(4, "Tohsaka", ids, 120));
        h.assertTrue(LineageService.act(p, LineageService.Action.SPLIT, null), "tier-4 crest splits");
        MagicCrest source = d.crest().orElseThrow();
        h.assertTrue(source.tier() == 3 && source.refinement() == 0 && source.storedCrafts().size() == 4, "source loses a tier, keeps its formulae");
        MagicCrest branch = null;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            MagicCrest c = p.getInventory().getItem(i).get(ModDataComponents.MAGIC_CREST.get());
            if (c != null) branch = c;
        }
        h.assertTrue(branch != null && branch.tier() == 2 && branch.storedCrafts().size() == 2
                && branch.lineage().startsWith("Tohsaka"), "branch crest: half tier, half formulae, same lineage");
        h.succeed();
    }

    /** The crest keeps a dying bearer alive once, paying Od; then not again until its cooldown passes. */
    private static void crestPreservation(GameTestHelper h) {
        ServerPlayer p = mortalMagus(h);
        p.getAbilities().instabuild = false; // pay levels like a survival player
        MagusData d = ModAttachments.get(p);
        d.setCrest(new MagicCrest(1, "Test", List.of()));
        float od0 = d.od();
        p.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 1000f);
        h.assertTrue(p.isAlive() && p.getHealth() > 0, "crest preserves its bearer, health " + p.getHealth());
        h.assertTrue(od0 - d.od() > d.odMax() * 0.39f, "preservation burns ~40% Od at tier 1, paid " + (od0 - d.od()));
        h.assertTrue(d.lastPreservation() == h.getLevel().getGameTime(), "preservation time recorded");
        d.setOd(d.odMax());
        h.assertTrue(!LineageService.tryPreserve(p), "not again within the cooldown");
        h.assertTrue(LineageService.preservationCooldown(new MagicCrest(10, "X", List.of())) == 6000, "tier 10 waits 5 minutes");
        h.succeed();
    }

    /** Grafting: rejection grows with stored magecraft, is a quarter for your own bloodline, none for an empty crest. */
    private static void graftRejection(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var two = List.of(ModMagecraft.REINFORCEMENT.getId(), ModMagecraft.PROJECTION.getId());
        ItemStack stack = com.fatemagecraft.item.MagicCrestItem.of(new MagicCrest(2, "Archibald", two));
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var effect = p.getEffect(ModEffects.CREST_REJECTION);
        h.assertTrue(effect != null && effect.getDuration() == 3 * 2 * 600, "(1+2 formulae) × tier 2 × 30 s, got " + (effect == null ? 0 : effect.getDuration()));
        h.assertTrue(d.bloodline().equals("Archibald") && d.crest().isPresent(), "graft makes you the Archibald heir");
        h.assertTrue(LineageService.rejectionTicks(new MagicCrest(2, "Archibald", two), "Archibald") == 900, "own bloodline: a quarter");
        h.assertTrue(LineageService.rejectionTicks(new MagicCrest(5, "Blackmore", List.of()), "") == 0, "an empty crest is hardly rejected");
        d.setOd(d.odMax() * 0.5f);
        float before = d.od();
        com.fatemagecraft.magus.circuit.CircuitController.tick(p, d);
        h.assertTrue(d.od() > before, "Od still regenerates under rejection (slowed)");
        h.succeed();
    }

    // =====================================================================================
    // Phase 5: Bounded Fields and Workshops
    // =====================================================================================

    /** A boundary stone at (2,1,2) owned by {@code owner}, raised in {@code mode} with 100 prana. */
    private static BoundedFieldBlockEntity field(GameTestHelper h, ServerPlayer owner, BoundedFieldMode mode) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ModBlocks.BOUNDED_FIELD_STONE.get().defaultBlockState().setValue(BoundedFieldBlock.MODE, mode));
        var be = (BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        be.claim(owner);
        be.setPrana(100);
        return be;
    }

    /** Alarm: a zombie crossing in is marked with Glowing; the field pays its upkeep. */
    private static void fieldAlarm(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var be = field(h, p, BoundedFieldMode.ALARM);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(6, 1, 2));
        be.second(h.getLevel());
        h.assertTrue(zombie.hasEffect(MobEffects.GLOWING), "an intruder is marked");
        h.assertTrue(!p.hasEffect(MobEffects.GLOWING), "the owner is not an intruder");
        h.assertTrue(be.prana() < 100f, "upkeep paid, prana " + be.prana());
        h.succeed();
    }

    /** Repel: a zombie inside is thrust outward and slowed, paying prana per push. */
    private static void fieldRepel(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var be = field(h, p, BoundedFieldMode.REPEL);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(5, 1, 2));
        be.second(h.getLevel());
        var away = zombie.position().subtract(be.center());
        h.assertTrue(zombie.getDeltaMovement().x * away.x + zombie.getDeltaMovement().z * away.z > 0, "pushed outward, motion " + zombie.getDeltaMovement());
        h.assertTrue(zombie.hasEffect(MobEffects.SLOWNESS), "and slowed");
        h.assertTrue(be.prana() <= 100f - BoundedFieldBlockEntity.REPEL_COST, "a push costs prana, have " + be.prana());
        h.succeed();
    }

    /** People-Clearing: a mob outside cannot take anyone inside as its target; once lowered it can. */
    private static void fieldConceal(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var be = field(h, p, BoundedFieldMode.CONCEAL);
        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(3, 1, 2));
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2 + BoundedFieldBlockEntity.RADIUS + 4));
        h.runAfterDelay(2, () -> { // block entities join the registry on their first tick
            zombie.setTarget(villager);
            h.assertTrue(zombie.getTarget() == null, "someone inside cannot be targeted from outside");
            h.setBlock(new BlockPos(2, 1, 2), be.getBlockState().setValue(BoundedFieldBlock.MODE, BoundedFieldMode.OFF));
            zombie.setTarget(villager);
            h.assertTrue(zombie.getTarget() == villager, "a lowered field hides nothing");
            h.succeed();
        });
    }

    /** Upkeep: an empty field falls dormant; ambient Mana slowly refills it. */
    private static void fieldUpkeep(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var be = field(h, p, BoundedFieldMode.REPEL);
        be.setPrana(0);
        be.second(h.getLevel());
        h.assertTrue(!be.isPowered(), "no prana, no field");
        h.assertTrue(be.prana() > 0, "the stone drew ambient Mana, " + be.prana());
        be.setPrana(50);
        be.second(h.getLevel());
        h.assertTrue(be.isPowered(), "fed again, the field rises");
        h.succeed();
    }

    /** Workshop: its owner draws more Mana and casts for less inside; fields reach further; one per magus. */
    private static void workshopBonus(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        var be = field(h, p, BoundedFieldMode.ALARM);
        h.runAfterDelay(2, () -> {
            WorkshopService.claim(p, ws);
            h.assertTrue(d.workshop().isPresent() && d.workshop().get().pos().equals(ws.getBlockPos()), "the claim is remembered");
            h.assertTrue(WorkshopService.inside(p) == ws, "standing in my Workshop");
            h.assertTrue(Math.abs(PranaService.costMultiplier(p) - WorkshopService.COST) < 1e-4, "casting is cheaper at home");
            h.assertTrue(WorkshopService.densityBonus(p) >= WorkshopService.DENSITY_BONUS, "more Mana at home");
            h.assertTrue(be.radius() == BoundedFieldBlockEntity.WORKSHOP_RADIUS, "my fields reach further in my Workshop");

            BlockPos rel2 = new BlockPos(4, 1, 0);
            h.setBlock(rel2, ModBlocks.WORKSHOP_CORE.get());
            var ws2 = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel2));
            h.runAfterDelay(2, () -> {
                WorkshopService.claim(p, ws2);
                h.assertTrue(ws.owner() == null, "claiming a new Workshop abandons the old one");
                h.assertTrue(WorkshopService.inside(p) == ws2, "now standing in the new one");
                h.succeed();
            });
        });
    }
}
