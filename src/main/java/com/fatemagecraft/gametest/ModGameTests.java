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
import com.fatemagecraft.field.FieldAnchor;
import com.fatemagecraft.field.WorkshopBlockEntity;
import com.fatemagecraft.field.WorkshopService;
import com.fatemagecraft.magecraft.craft.OriginBullet;
import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.familiar.FamiliarService;
import com.fatemagecraft.familiar.FamiliarTypes;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.event.OriginEvents;
import net.minecraft.world.effect.MobEffectInstance;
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
        TESTS.register("jewel_discharge", () -> arena(ModGameTests::jewelDischarge));
        TESTS.register("od_infusion", () -> arena(ModGameTests::odInfusion));
        TESTS.register("table_inscription", () -> arena(ModGameTests::tableInscription));
        TESTS.register("volumen_guard", () -> arena(ModGameTests::volumenGuard));
        TESTS.register("azoth_offhand", () -> arena(ModGameTests::azothOffhand));
        TESTS.register("zelretch_beam", () -> arena(ModGameTests::zelretchBeam));
        TESTS.register("audit_regressions", () -> arena(ModGameTests::auditRegressions));
        TESTS.register("aria_chant", () -> arena(ModGameTests::ariaChant));
        TESTS.register("reinforcement_overload", () -> arena(ModGameTests::reinforcementOverload));
        TESTS.register("projection_tracing", () -> arena(ModGameTests::projectionTracing));
        TESTS.register("gandr_curse", () -> arena(ModGameTests::gandrCurse));
        // Behaviour that only shows up through the real event wiring (found by play-testing).
        TESTS.register("volumen_guard_contact", () -> arena(ModGameTests::volumenGuardContact));
        TESTS.register("chant_broken_by_damage", () -> arena(ModGameTests::chantBrokenByDamage));
        TESTS.register("chant_fizzles_without_prana", () -> arena(ModGameTests::chantFizzles));
        TESTS.register("reinforced_combat", () -> arena(ModGameTests::reinforcedCombat));
        TESTS.register("gandr_machine_gun", () -> arena(ModGameTests::gandrMachineGun));
        TESTS.register("projection_dropped_fades", () -> arena(ModGameTests::projectionDroppedFades));
        TESTS.register("inscribed_starter_crafts", () -> arena(ModGameTests::inscribedStarterCrafts));
        // Phase 4: lineage and learning.
        TESTS.register("grimoire_study", () -> arena(ModGameTests::grimoireStudy));
        TESTS.register("grimoire_write", () -> arena(ModGameTests::grimoireWrite));
        TESTS.register("lineage_found_engrave", () -> arena(ModGameTests::lineageFoundEngrave));
        TESTS.register("crest_craft_castable", () -> arena(ModGameTests::crestCraftCastable));
        TESTS.register("crest_refine_split", () -> arena(ModGameTests::crestRefineSplit));
        TESTS.register("crest_preservation", () -> arena(ModGameTests::crestPreservation));
        TESTS.register("graft_rejection", () -> arena(ModGameTests::graftRejection));
        // Phase 5: Bounded Fields and Workshops.
        TESTS.register("field_alarm", () -> arena(ModGameTests::fieldAlarm));
        TESTS.register("field_repel", () -> arena(ModGameTests::fieldRepel));
        TESTS.register("field_conceal", () -> arena(ModGameTests::fieldConceal));
        TESTS.register("field_upkeep", () -> arena(ModGameTests::fieldUpkeep));
        TESTS.register("field_anchors", () -> arena(ModGameTests::fieldAnchors));
        TESTS.register("workshop_bonus", () -> arena(ModGameTests::workshopBonus));
        TESTS.register("workshop_intruder", () -> arena(ModGameTests::workshopIntruder));
        TESTS.register("workshop_age", () -> arena(ModGameTests::workshopAge));
        TESTS.register("workshop_cut_off", () -> arena(ModGameTests::workshopCutOff));
        TESTS.register("workshop_inheritance", () -> arena(ModGameTests::workshopInheritance));
        TESTS.register("workshop_earth_heavens", () -> arena(ModGameTests::workshopEarthHeavens));
        TESTS.register("workshop_theft", () -> arena(ModGameTests::workshopTheft));
        TESTS.register("workshop_fortified", () -> arena(ModGameTests::workshopFortified));
        TESTS.register("workshop_wilderness", () -> arena(ModGameTests::workshopWilderness));
        TESTS.register("workshop_guards", () -> arena(ModGameTests::workshopGuards));
        // Phase 6: Origins awakened and elemental crafts.
        TESTS.register("origin_bullet", () -> arena(ModGameTests::originBullet));
        TESTS.register("origin_craft_gate", () -> arena(ModGameTests::originCraftGate));
        TESTS.register("origin_awakening", () -> arena(ModGameTests::originAwakening));
        TESTS.register("devour_and_consumption", () -> arena(ModGameTests::devourAndConsumption));
        TESTS.register("stillness_and_nothing", () -> arena(ModGameTests::stillnessAndNothing));
        TESTS.register("taboo_forbids", () -> arena(ModGameTests::tabooForbids));
        TESTS.register("origin_passives", () -> arena(ModGameTests::originPassives));
        TESTS.register("elemental_crafts", () -> arena(ModGameTests::elementalCrafts));
        // Phase 7: familiars.
        TESTS.register("familiar_upkeep", () -> arena(ModGameTests::familiarUpkeep));
        TESTS.register("familiar_orders_and_senses", () -> arena(ModGameTests::familiarOrdersAndSenses));
        TESTS.register("jewel_familiars", () -> arena(ModGameTests::jewelFamiliars));
        TESTS.register("engel_lied_and_degen", () -> arena(ModGameTests::engelLiedAndDegen));
        TESTS.register("familiars_defend", () -> arena(ModGameTests::familiarsDefend));
        TESTS.register("crest_worms_absorb", () -> arena(ModGameTests::crestWormsAbsorb));
        TESTS.register("familiar_binding", () -> arena(ModGameTests::familiarBinding));
        TESTS.register("trimmau", () -> arena(ModGameTests::trimmauTest));
        TESTS.register("shape_ist_leben", () -> arena(ModGameTests::shapeIstLeben));
        TESTS.register("circuit_pattern", () -> ModGameTests::circuitPattern);
        // Phase 8: Mystic Eyes.
        TESTS.register("eye_slot_toggle", () -> arena(ModGameTests::eyeSlotToggle));
        TESTS.register("eye_gaze", () -> arena(ModGameTests::eyeGaze));
        TESTS.register("eye_death_perception", () -> arena(ModGameTests::eyeDeathPerception));
        TESTS.register("eye_ritual", () -> arena(ModGameTests::eyeRitual));
        TESTS.register("eye_lehrman_and_rejection", () -> arena(ModGameTests::eyeLehrmanAndRejection));
        TESTS.register("eye_merchant", () -> arena(ModGameTests::eyeMerchant));
        TESTS.register("eye_inborn", () -> arena(ModGameTests::eyeInborn));
        TESTS.register("rail_zeppelin_structure", () -> arena(ModGameTests::railZeppelin));
        TESTS.register("mystic_eye_projector", () -> arena(ModGameTests::mysticEyeProjector));
        TESTS.register("spawn_eggs", () -> arena(ModGameTests::spawnEggs));
    }

    /** Every test runs in a ticking arena (see {@link TestArena}). */
    private static Consumer<GameTestHelper> arena(Consumer<GameTestHelper> test) {
        return TestArena.arena(test);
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
        // A random awakening may have granted extra starter crafts and an Origin (a Sword Origin can
        // Trace); tests choose their own.
        List.copyOf(d.knownCrafts()).forEach(d::forget);
        d.setOrigin(Origin.UNAWAKENED);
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

    /** A runestone at (2,1,2) owned by {@code owner}, raised in {@code mode} with 100 prana. */
    private static BoundedFieldBlockEntity field(GameTestHelper h, ServerPlayer owner, BoundedFieldMode mode) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ModBlocks.BOUNDED_FIELD_STONE.get().defaultBlockState().setValue(BoundedFieldBlock.MODE, mode));
        var be = (BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        be.claim(owner);
        be.setPrana(100);
        return be;
    }

    /** One second of ambient income for the test field at (2,1,2): rich biomes feed it more. */
    private static float fieldIncome(GameTestHelper h) {
        return com.fatemagecraft.magus.energy.ManaDensity.sample(h.getLevel(), h.absolutePos(new BlockPos(2, 1, 2)))
                * BoundedFieldBlockEntity.INCOME;
    }

    /** Alarm: a zombie crossing in is marked with Glowing; the field pays its upkeep. */
    private static void fieldAlarm(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var be = field(h, p, BoundedFieldMode.ALARM);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(6, 1, 2));
        float income = fieldIncome(h);
        be.second(h.getLevel());
        h.assertTrue(zombie.hasEffect(MobEffects.GLOWING), "an intruder is marked");
        h.assertTrue(!p.hasEffect(MobEffects.GLOWING), "the owner is not an intruder");
        float expected = 100f + income - BoundedFieldMode.ALARM.upkeep;
        h.assertTrue(Math.abs(be.prana() - expected) < 1e-3f, "upkeep paid, prana " + be.prana() + ", expected " + expected);
        h.succeed();
    }

    /** Repel: a zombie inside is thrust outward and slowed, paying prana per push. */
    private static void fieldRepel(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var be = field(h, p, BoundedFieldMode.REPEL);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(5, 1, 2));
        float income = fieldIncome(h);
        be.second(h.getLevel());
        var away = zombie.position().subtract(be.center());
        h.assertTrue(zombie.getDeltaMovement().x * away.x + zombie.getDeltaMovement().z * away.z > 0, "pushed outward, motion " + zombie.getDeltaMovement());
        h.assertTrue(zombie.hasEffect(MobEffects.SLOWNESS), "and slowed");
        h.assertTrue(be.prana() <= 100f + income - BoundedFieldMode.REPEL.upkeep - BoundedFieldBlockEntity.REPEL_COST + 1e-3f, "a push costs prana, have " + be.prana());
        h.succeed();
    }

    /** People-Clearing: a mob outside cannot take anyone inside as its target; once lowered it can. */
    private static void fieldConceal(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var be = field(h, p, BoundedFieldMode.CONCEAL);
        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(3, 1, 2));
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2 + FieldAnchor.RUNESTONE.radius + 4));
        h.startSequence()
                .thenWaitUntil(() -> { // the stone joins the field registry on its first tick
                    zombie.setTarget(villager);
                    h.assertTrue(zombie.getTarget() == null, "someone inside cannot be targeted from outside");
                })
                .thenExecute(() -> {
                    h.setBlock(new BlockPos(2, 1, 2), be.getBlockState().setValue(BoundedFieldBlock.MODE, BoundedFieldMode.OFF));
                    zombie.setTarget(villager);
                    h.assertTrue(zombie.getTarget() == villager, "a lowered field hides nothing");
                })
                .thenSucceed();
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

    /**
     * The three anchors: a Jewel Barrier holds the most and takes a jewel's Od at 1.5x but draws no
     * Mana; a ritual circle stays inert until its owner works it for 10 s, then reaches furthest.
     */
    private static void fieldAnchors(GameTestHelper h) {
        ServerPlayer p = magus(h);
        BlockPos jewelAt = new BlockPos(3, 1, 3);
        h.setBlock(jewelAt, ModBlocks.JEWEL_BARRIER.get().defaultBlockState().setValue(BoundedFieldBlock.MODE, BoundedFieldMode.ALARM));
        var jewel = (BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(jewelAt));
        jewel.claim(p);
        h.assertTrue(jewel.capacity() == 1200f && jewel.radius() == 12, "a Jewel Barrier holds 1200 and reaches 12");
        jewel.second(h.getLevel());
        h.assertTrue(jewel.prana() == 0f, "jewels draw nothing from the land, have " + jewel.prana());
        ItemStack ruby = new ItemStack(ModItems.RUBY.get());
        ModItems.RUBY.get().setStoredOd(ruby, 100);
        p.setItemInHand(InteractionHand.MAIN_HAND, ruby);
        var hit = new net.minecraft.world.phys.BlockHitResult(jewel.center(), net.minecraft.core.Direction.UP, jewel.getBlockPos(), false);
        jewel.getBlockState().useItemOn(ruby, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(Math.abs(jewel.prana() - 150f) < 1e-3f && ModItems.RUBY.get().storedOd(ruby) < 1e-3f,
                "a poured jewel gives 1.5x its Od, have " + jewel.prana());

        BlockPos circleAt = new BlockPos(0, 1, 0);   // where the magus stands
        h.setBlock(circleAt, ModBlocks.RITUAL_CIRCLE.get().defaultBlockState().setValue(BoundedFieldBlock.MODE, BoundedFieldMode.ALARM));
        var circle = (BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(circleAt));
        circle.claim(p);
        circle.setPrana(100);
        h.assertTrue(!circle.isPowered() && !circle.consecrated(), "an unworked circle is inert");
        for (int i = 0; i < FieldAnchor.RITUAL_SECONDS; i++) circle.second(h.getLevel());
        h.assertTrue(circle.consecrated() && circle.isPowered(), "ten seconds of ritual and it holds");
        h.assertTrue(circle.radius() == 16, "a ritual circle reaches 16");
        float before = circle.prana();
        circle.second(h.getLevel());
        float income = com.fatemagecraft.magus.energy.ManaDensity.sample(h.getLevel(), circle.getBlockPos()) * BoundedFieldBlockEntity.INCOME * 2f;
        float expected = Math.min(400f, before + income) - BoundedFieldMode.ALARM.upkeep * 0.75f;
        h.assertTrue(Math.abs(circle.prana() - expected) < 1e-3f, "twice the income, 3/4 the upkeep: " + circle.prana() + " vs " + expected);
        h.assertTrue(FieldAnchor.RUNESTONE.capacity == 200f && FieldAnchor.RUNESTONE.radius == 10, "a runestone holds 200 and reaches 10");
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
        // Steps in a sequence, not a delayed step that schedules another: the runner iterates its
        // delayed steps while they run, so adding one from inside is not safe.
        WorkshopBlockEntity[] second = new WorkshopBlockEntity[1];
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(p, ws);
            h.assertTrue(d.workshop().isPresent() && d.workshop().get().pos().equals(ws.getBlockPos()), "the claim is remembered");
            h.assertTrue(WorkshopService.inside(p) == ws, "standing in my Workshop");
            h.assertTrue(Math.abs(PranaService.costMultiplier(p) - WorkshopService.COST) < 1e-4, "casting is cheaper at home");
            h.assertTrue(WorkshopService.densityBonus(p) >= WorkshopService.DENSITY_BONUS, "more Mana at home");
            h.assertTrue(be.radius() == FieldAnchor.RUNESTONE.radius + FieldAnchor.WORKSHOP_BONUS, "my fields reach further in my Workshop");

            BlockPos rel2 = new BlockPos(4, 1, 0);
            h.setBlock(rel2, ModBlocks.WORKSHOP_CORE.get());
            second[0] = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel2));
        }).thenExecuteAfter(2, () -> {
            WorkshopService.claim(p, second[0]);
            h.assertTrue(ws.owner() == null, "claiming a new Workshop abandons the old one");
            h.assertTrue(WorkshopService.inside(p) == second[0], "now standing in the new one");
        }).thenSucceed();
    }

    /** Workshop: an uninvited magus inside casts dearer and weaker; owner and invited guest do not. */
    private static void workshopIntruder(GameTestHelper h) {
        ServerPlayer owner = magus(h), intruder = magus(h), guest = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            WorkshopService.refresh(intruder);
            WorkshopService.refresh(guest);
            h.assertTrue(Math.abs(PranaService.costMultiplier(intruder) - WorkshopService.INTRUDER_COST) < 1e-4, "the intruder pays more");
            h.assertTrue(WorkshopService.mysteryFactor(intruder) < 1f, "and casts weaker");
            h.assertTrue(PranaService.costMultiplier(owner) < 1f && WorkshopService.mysteryFactor(owner) == 1f, "the owner is at their strongest");

            h.assertTrue(WorkshopService.invite(owner, guest, true), "the owner invites a guest");
            h.assertTrue(PranaService.costMultiplier(guest) == 1f && WorkshopService.mysteryFactor(guest) == 1f, "the guest is not weakened");
            h.assertTrue(ws.saveWithoutMetadata(h.getLevel().registryAccess()).contains("invited"), "the invitation is saved");

            WorkshopService.invite(owner, guest, false);
            h.assertTrue(WorkshopService.mysteryFactor(guest) < 1f, "uninvited, the land turns on them too");
        }).thenSucceed();
    }

    /** Workshop age: an old Workshop gives its owner more and weighs harder on intruders; abandoning loses it. */
    private static void workshopAge(GameTestHelper h) {
        ServerPlayer owner = magus(h), intruder = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            WorkshopService.refresh(intruder);
            h.assertTrue(ws.tier() == 0 && !ws.isHistorical(), "a new Workshop");
            float cost = PranaService.costMultiplier(owner), od = WorkshopService.odRegenMultiplier(owner), dens = WorkshopService.densityBonus(owner);
            float iCost = PranaService.costMultiplier(intruder), iMys = WorkshopService.mysteryFactor(intruder);
            ws.setAge(WorkshopBlockEntity.TIER_DAYS[3] * WorkshopBlockEntity.DAY);
            h.assertTrue(ws.isHistorical(), "thirty days on, a historical Workshop");
            h.assertTrue(PranaService.costMultiplier(owner) < cost && WorkshopService.odRegenMultiplier(owner) > od
                    && WorkshopService.densityBonus(owner) > dens, "its owner draws on more");
            h.assertTrue(PranaService.costMultiplier(intruder) > iCost && WorkshopService.mysteryFactor(intruder) < iMys, "it weighs harder on intruders");
            h.assertTrue(ws.saveWithoutMetadata(h.getLevel().registryAccess()).contains("claimed_at"), "its age is saved");
            ws.abandon();
            h.assertTrue(ws.age() == 0, "abandoned, the age is lost");
        }).thenSucceed();
    }

    /** Magical messages cannot cross a historical Workshop's walls; a young one's, or its owner's and guests', get through. */
    private static void workshopCutOff(GameTestHelper h) {
        ServerPlayer owner = magus(h), stranger = magus(h), outside = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        BlockPos in = ws.getBlockPos().above(), out = in.east(WorkshopBlockEntity.RADIUS + 4);
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            stranger.snapTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 0, 0);
            outside.snapTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 0, 0);
            new com.fatemagecraft.witchcraft.GoblinNest.Ward().perform(stranger, h.getLevel(), ModAttachments.get(stranger), 1f);
            h.assertTrue(!WorkshopService.cutOff(h.getLevel(), in, out, stranger.getUUID()), "a young Workshop cuts nothing off");
            h.assertTrue(com.fatemagecraft.witchcraft.GoblinNest.send(stranger, outside, "hello"), "the goblin gets out of a young Workshop");
            ws.setAge(WorkshopBlockEntity.TIER_DAYS[3] * WorkshopBlockEntity.DAY);
            h.assertTrue(WorkshopService.cutOff(h.getLevel(), in, out, stranger.getUUID())
                    && WorkshopService.cutOff(h.getLevel(), out, in, stranger.getUUID()), "a historical Workshop cuts it off, both ways");
            h.assertTrue(!WorkshopService.cutOff(h.getLevel(), in, in.east(3), stranger.getUUID()), "within the walls it gets through");
            h.assertTrue(!com.fatemagecraft.witchcraft.GoblinNest.send(stranger, outside, "hello"), "the goblin is stopped at the walls");
            h.assertTrue(!WorkshopService.cutOff(h.getLevel(), in, out, owner.getUUID()), "its owner's own get through");
            WorkshopService.invite(owner, stranger, true);
            h.assertTrue(com.fatemagecraft.witchcraft.GoblinNest.send(stranger, outside, "hello"), "and an invited guest's");
        }).thenSucceed();
    }

    /** A buried Workshop draws on the Earth, a high open-sky one on the Heavens, a surface one on neither. */
    private static void workshopEarthHeavens(GameTestHelper h) {
        ServerPlayer owner = magus(h), intruder = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        BlockPos high = new BlockPos(ws.getBlockPos().getX(), WorkshopBlockEntity.HEAVENS_Y + 20, ws.getBlockPos().getZ());
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            WorkshopService.refresh(intruder);
            h.assertTrue(ws.kind() == WorkshopBlockEntity.Kind.NEITHER, "a surface Workshop is neither: " + ws.kind());
            float od = WorkshopService.odRegenMultiplier(owner);
            float iCost = PranaService.costMultiplier(intruder), iMys = WorkshopService.mysteryFactor(intruder);
            h.assertTrue(WorkshopService.astromancyFactor(owner) == 1f, "no star bonus on the surface");
            // bury it: a pillar of stone over the core puts it well under the surface
            for (int y = 1; y <= WorkshopBlockEntity.EARTH_DEPTH + 2; y++) h.setBlock(rel.above(y), net.minecraft.world.level.block.Blocks.STONE);
            ws.classify();
            h.assertTrue(ws.kind() == WorkshopBlockEntity.Kind.EARTH, "a buried Workshop draws on the Earth: " + ws.kind());
            h.assertTrue(WorkshopService.odRegenMultiplier(owner) > od, "Od regenerates faster");
            h.assertTrue(PranaService.costMultiplier(intruder) > iCost && WorkshopService.mysteryFactor(intruder) < iMys, "the land weighs harder on intruders");
            for (int y = 1; y <= WorkshopBlockEntity.EARTH_DEPTH + 2; y++) h.setBlock(rel.above(y), net.minecraft.world.level.block.Blocks.AIR);
            h.getLevel().setBlockAndUpdate(high, ModBlocks.WORKSHOP_CORE.get().defaultBlockState());
        }).thenExecuteAfter(2, () -> {
            var top = (WorkshopBlockEntity) h.getLevel().getBlockEntity(high);
            WorkshopService.claim(owner, top);
            owner.snapTo(high.getX() + 0.5, high.getY() + 1, high.getZ() + 0.5, 0, 0);
            WorkshopService.refresh(owner);
            h.assertTrue(top.kind() == WorkshopBlockEntity.Kind.HEAVENS, "a high open-sky Workshop draws on the Heavens: " + top.kind());
            h.assertTrue(WorkshopService.densityBonus(owner) >= WorkshopService.DENSITY_BONUS + WorkshopService.HEAVENS_DENSITY, "more ambient Mana");
            h.assertTrue(WorkshopService.astromancyFactor(owner) > 1f, "the stars answer more strongly");
            h.getLevel().removeBlock(high, false);
        }).thenSucceed();
    }

    /** Theft: with the owner away and their Bounded Field broken, a seizure rite takes the Workshop, age kept, guests out. */
    private static void workshopTheft(GameTestHelper h) {
        ServerPlayer owner = magus(h), thief = magus(h), guest = magus(h);
        field(h, owner, BoundedFieldMode.ALARM);   // at (2,1,2), inside the Workshop
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        MagusData td = ModAttachments.get(thief);
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            WorkshopService.invite(owner, guest, true);
            ws.setAge(WorkshopBlockEntity.TIER_DAYS[2] * WorkshopBlockEntity.DAY);
            td.setCircuitsActive(true);
            BlockPos core = ws.getBlockPos(), far = core.east(WorkshopBlockEntity.RADIUS + 8);
            thief.snapTo(core.getX() + 1.5, core.getY(), core.getZ() + 0.5, 0, 0);
            owner.snapTo(core.getX() + 0.5, core.getY(), core.getZ() + 2.5, 0, 0);
            h.assertTrue(!WorkshopService.beginSeizure(thief, ws), "not from under its owner");
            owner.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0, 0);
            h.assertTrue(!WorkshopService.beginSeizure(thief, ws), "not while the owner's Bounded Field stands");
            h.destroyBlock(new BlockPos(2, 1, 2));
        }).thenExecuteAfter(1, () -> {
            h.assertTrue(WorkshopService.beginSeizure(thief, ws), "the field broken, the rite begins");
            for (int i = 0; i < WorkshopService.SEIZE_SECONDS; i++) {
                h.assertTrue(owner.getUUID().equals(ws.owner()), "not before the rite ends");
                td.setOd(td.odMax());
                WorkshopService.tickSeizure(thief);
            }
            h.assertTrue(thief.getUUID().equals(ws.owner()), "the thief owns the Workshop");
            h.assertTrue(ws.tier() == 2, "its age kept, tier " + ws.tier());
            h.assertTrue(!ws.invited(guest.getUUID()), "its guests turned out");
            h.assertTrue(td.workshop().map(g -> g.pos().equals(ws.getBlockPos())).orElse(false), "the thief remembers it");
            h.assertTrue(ModAttachments.get(owner).workshop().isEmpty(), "the former owner's claim is gone");
        }).thenSucceed();
    }

    /** Fortified: each of the owner's powered Bounded Fields inside weighs on an intruder, up to the cap. */
    private static void workshopFortified(GameTestHelper h) {
        ServerPlayer owner = magus(h), intruder = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        // fields register with the world a tick after they are set down
        java.util.function.IntConsumer fields = n -> {
            for (int i = 0; i < n; i++) {
                BlockPos f = new BlockPos(3 + i % 6, 1, 1 + i / 6);
                h.setBlock(f, ModBlocks.BOUNDED_FIELD_STONE.get().defaultBlockState().setValue(BoundedFieldBlock.MODE, BoundedFieldMode.ALARM));
                var be = (BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(f));
                be.claim(owner);
                be.setPrana(100);
            }
        };
        float[] base = new float[2];
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            WorkshopService.refresh(intruder);
            base[0] = PranaService.costMultiplier(intruder);
            base[1] = WorkshopService.mysteryFactor(intruder);
            h.assertTrue(WorkshopService.layers(ws) == 0, "no fields, no layers");
            fields.accept(2);
        }).thenExecuteAfter(2, () -> {
            h.assertTrue(WorkshopService.layers(ws) == 2, "two fields, two layers: " + WorkshopService.layers(ws));
            h.assertTrue(PranaService.costMultiplier(intruder) > base[0] && WorkshopService.mysteryFactor(intruder) < base[1], "each layer weighs on the intruder");
            fields.accept(WorkshopService.MAX_LAYERS + 2);
        }).thenExecuteAfter(2, () -> {
            h.assertTrue(WorkshopService.layers(ws) == WorkshopService.MAX_LAYERS, "capped at " + WorkshopService.MAX_LAYERS + ": " + WorkshopService.layers(ws));
            float expected = WorkshopService.INTRUDER_COST + WorkshopService.LAYER_COST * WorkshopService.MAX_LAYERS;
            h.assertTrue(Math.abs(PranaService.costMultiplier(intruder) - expected) < 1e-4, "capped cost " + PranaService.costMultiplier(intruder));
            h.assertTrue(WorkshopService.mysteryFactor(intruder) > 0f, "Mystery stays above nothing");
            h.assertTrue(PranaService.costMultiplier(owner) < 1f, "the owner is not weighed on");
        }).thenSucceed();
    }

    /** Wilderness: only on wild ground; then the core reaches far further, its bonuses thinner. */
    private static void workshopWilderness(GameTestHelper h) {
        ServerPlayer owner = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        var level = h.getLevel();
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            BlockPos core = ws.getBlockPos(), far = core.east(WorkshopBlockEntity.WILD_RADIUS - 2);
            h.assertTrue(!ws.contains(far), "an ordinary core does not reach " + (WorkshopBlockEntity.WILD_RADIUS - 2) + " out");
            // natural ground on every sample point
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) {
                int x = core.getX() + dx * WorkshopBlockEntity.WILD_SAMPLE, z = core.getZ() + dz * WorkshopBlockEntity.WILD_SAMPLE;
                level.setBlockAndUpdate(new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
            h.assertTrue(ws.wildGround(), "untouched ground is wild");
            float density = WorkshopService.densityBonus(owner);
            WorkshopService.toggleWilderness(owner, ws);
            h.assertTrue(ws.wilderness() && ws.contains(far), "a wilderness core reaches far");
            h.assertTrue(WorkshopService.densityBonus(owner) < density && WorkshopService.densityBonus(owner) > 0f, "its bonuses are thinner");
            h.assertTrue(ws.saveWithoutMetadata(level.registryAccess()).getBooleanOr("wilderness", false), "and saved");
            WorkshopService.toggleWilderness(owner, ws);
            h.assertTrue(!ws.wilderness() && !ws.contains(far), "drawn back");
            int x = core.getX() + WorkshopBlockEntity.WILD_SAMPLE, z = core.getZ();
            level.setBlockAndUpdate(new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z),
                    net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
            h.assertTrue(!ws.wildGround(), "built-on ground is not wild");
            WorkshopService.toggleWilderness(owner, ws);
            h.assertTrue(!ws.wilderness(), "so it stays a close Workshop");
        }).thenSucceed();
    }

    /** A guard familiar told to stay in its master's Workshop goes for an intruder, not an invited guest. */
    private static void workshopGuards(GameTestHelper h) {
        ServerPlayer owner = magus(h), intruder = magus(h), guest = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(owner, ws);
            WorkshopService.invite(owner, guest, true);
            WorkshopService.refresh(intruder);
            Vec3 at = h.absoluteVec(new Vec3(2.5, 1, 2.5));
            var guard = com.fatemagecraft.familiar.FamiliarEntity.spawn(h.getLevel(),
                    com.fatemagecraft.familiar.FamiliarTypes.of(com.fatemagecraft.familiar.FamiliarKind.COMBAT_PUPPET), owner, at);
            guard.setOrder(com.fatemagecraft.familiar.FamiliarEntity.Order.STAY, at);
            h.assertTrue(guard.pickPrey(h.getLevel(), owner) == intruder, "the guard goes for the intruder");
            // the mock players are creative, whom vanilla mobs never target: check the gate the raised dead use
            var dead = com.fatemagecraft.necromancy.RaisedDead.rise(h.getLevel(), at, owner, false, 20, 3, null);
            h.assertTrue(com.fatemagecraft.necromancy.RaisedDead.mayTarget(dead, intruder), "and so may the owner's raised dead");
            h.assertTrue(!com.fatemagecraft.necromancy.RaisedDead.mayTarget(dead, guest), "but not the guest");
            dead.discard();
            WorkshopService.invite(owner, intruder, true);
            h.assertTrue(guard.pickPrey(h.getLevel(), owner) == null, "not for an invited guest");
            guard.setOrder(com.fatemagecraft.familiar.FamiliarEntity.Order.FOLLOW, at);
            WorkshopService.invite(owner, intruder, false);
            h.assertTrue(guard.pickPrey(h.getLevel(), owner) == null, "only guards told to stay keep the Workshop");
            guard.discard();
        }).thenSucceed();
    }

    /** A Workshop goes with its family's Magic Crest: the heir who grafts it owns it, age and guests kept. */
    private static void workshopInheritance(GameTestHelper h) {
        ServerPlayer elder = magus(h), heir = magus(h), guest = magus(h);
        BlockPos rel = new BlockPos(1, 1, 3);
        h.setBlock(rel, ModBlocks.WORKSHOP_CORE.get());
        var ws = (WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        h.startSequence().thenExecuteAfter(2, () -> {
            WorkshopService.claim(elder, ws);
            WorkshopService.invite(elder, guest, true);
            ws.setAge(WorkshopBlockEntity.TIER_DAYS[2] * WorkshopBlockEntity.DAY);
            ItemStack crest = com.fatemagecraft.item.MagicCrestItem.of(new MagicCrest(2, "Archibald", List.of()), elder);
            h.assertTrue(crest.get(ModDataComponents.CREST_WORKSHOP.get()) != null, "the crest carries the Workshop");
            heir.setItemInHand(InteractionHand.MAIN_HAND, crest);
            ModItems.MAGIC_CREST.get().use(h.getLevel(), heir, InteractionHand.MAIN_HAND);
            h.assertTrue(heir.getUUID().equals(ws.owner()), "the heir owns the Workshop");
            h.assertTrue(ws.tier() == 2, "its age kept, tier " + ws.tier());
            h.assertTrue(ws.invited(guest.getUUID()), "and its guests");
            h.assertTrue(ModAttachments.get(heir).workshop().map(g -> g.pos().equals(ws.getBlockPos())).orElse(false), "the heir remembers it");
        }).thenSucceed();
    }

    // =====================================================================================
    // Phase 6: Origins awakened and elemental crafts
    // =====================================================================================

    private static void aimAt(ServerPlayer p, net.minecraft.world.entity.Entity e) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
        // ServerPlayer.lookAt only tells the client; turn the mock player on the server too.
        Vec3 d = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    /** Origin Bullet: a magus defending with open circuits is short-circuited; anything else is Severed. */
    private static void originBullet(GameTestHelper h) {
        ServerPlayer caster = magus(h);
        ServerPlayer victim = mortalMagus(h);
        MagusData vd = ModAttachments.get(victim);
        vd.setOd(40);
        vd.setMana(0);
        OriginBullet.hit(caster, h.getLevel(), victim, 1f);
        h.assertTrue(!vd.circuitsActive(), "the victim's circuits are slammed shut");
        h.assertTrue(vd.circuitHeat() >= MagusBalance.HEAT_BACKLASH, "and left burning, heat " + vd.circuitHeat());
        float expected = OriginBullet.baseDamage(1f) + 0.15f * 40f;
        h.assertTrue(20f - victim.getHealth() >= expected - 0.5f, "prana in the circuits turns on its owner: expected ~" + expected + ", took " + (20f - victim.getHealth()));

        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 4));
        OriginBullet.hit(caster, h.getLevel(), pig, 0.5f);
        h.assertTrue(pig.hasEffect(ModEffects.SEVERED), "a non-magus is Severed");
        float hp = pig.getHealth();
        pig.heal(4f);
        h.assertTrue(pig.getHealth() == hp, "a Severed wound does not heal");
        h.succeed();
    }

    /** Origin crafts answer only to their Origin; awakening grants them; they cannot be written. */
    private static void originCraftGate(GameTestHelper h) {
        ServerPlayer p = atTable(h, 10);
        MagusData d = ModAttachments.get(p);
        var bullet = ModMagecraft.ORIGIN_BULLET.get();
        d.setOrigin(Origin.UNAWAKENED);
        d.learn(bullet.id());
        h.assertTrue(!AriaChant.start(p, bullet, AriaTier.SINGLE_LINE), "only Severing and Binding can fire it");
        d.setOrigin(Origin.SEVERING_AND_BINDING);
        h.assertTrue(AriaChant.start(p, bullet, AriaTier.SINGLE_LINE), "its Origin can");
        d.clearAria();
        p.getInventory().add(new ItemStack(ModItems.GRIMOIRE.get()));
        h.assertTrue(!LineageService.act(p, LineageService.Action.WRITE, bullet.id()), "an Origin craft cannot be written down");

        List.copyOf(d.knownCrafts()).forEach(d::forget);
        d.setOrigin(Origin.STAGNATION);
        d.setElements(EnumSet.of(Element.WIND, Element.HOLLOW));
        com.fatemagecraft.magus.MagusAwakening.grantStarterCrafts(d);
        h.assertTrue(d.knows(ModMagecraft.STILLNESS.getId()), "Stagnation learns Stillness");
        h.assertTrue(d.knows(ModMagecraft.GALE_STEP.getId()) && d.knows(ModMagecraft.IMAGINARY_SHADOW.getId()), "each element its own craft");
        h.assertTrue(!d.knows(ModMagecraft.FLAME_LANCE.getId()), "but not other elements'");
        h.succeed();
    }

    /** The table's Origin Awakening costs 30 levels and wakes one of the six. */
    private static void originAwakening(GameTestHelper h) {
        ServerPlayer p = atTable(h, 30);
        MagusData d = ModAttachments.get(p);
        d.setOrigin(Origin.UNAWAKENED);
        h.assertTrue(LineageService.act(p, LineageService.Action.AWAKEN_ORIGIN, null), "the ritual succeeds");
        h.assertTrue(d.origin().isAwakened() && p.experienceLevel == 0, "an Origin wakes; 30 levels spent");
        var craft = ModMagecraft.originCrafts().get(d.origin());
        h.assertTrue(craft == null || d.knows(craft.getId()), "and its craft comes with it");
        p.giveExperienceLevels(30);
        h.assertTrue(!LineageService.act(p, LineageService.Action.AWAKEN_ORIGIN, null), "an awake Origin cannot be rerolled");
        h.succeed();
    }

    /** Devour drains Od back from what it hits; a Consumption magus's melee feeds their Od. */
    private static void devourAndConsumption(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        d.setOrigin(Origin.CONSUMPTION);
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 3));
        aimAt(p, pig);
        d.setOd(50);
        ModMagecraft.DEVOUR.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(pig.getHealth() < 10f, "Devour bites, pig at " + pig.getHealth());
        h.assertTrue(d.od() > 50f, "and feeds Od back, " + d.od());
        float od = d.od();
        pig.damageCooldownTime = 0;
        p.attack(pig);
        h.assertTrue(d.od() > od, "Consumption's melee hits feed Od too");
        h.succeed();
    }

    /** Stillness holds what is near; Return to Nothing strips effects and erases projectiles. */
    private static void stillnessAndNothing(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2));
        ModMagecraft.STILLNESS.get().perform(p, h.getLevel(), d, 1f);
        var slow = zombie.getEffect(MobEffects.SLOWNESS);
        h.assertTrue(slow != null && slow.getAmplifier() == 4, "held still (Slowness V)");

        zombie.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 1));
        p.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 0));
        p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 0));
        var bolt = new com.fatemagecraft.magecraft.craft.GandrEntity(h.getLevel(), zombie, 1f);
        bolt.setPos(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        h.getLevel().addFreshEntity(bolt);
        ModMagecraft.RETURN_TO_NOTHING.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(zombie.getActiveEffects().isEmpty(), "others are stripped of every effect");
        h.assertTrue(!p.hasEffect(MobEffects.POISON) && p.hasEffect(MobEffects.STRENGTH), "the caster sheds only harm");
        h.assertTrue(bolt.isRemoved(), "magecraft in flight is returned to nothing");
        h.succeed();
    }

    /** Taboo: the bearer's attacks do nothing, and a tabooed magus cannot open circuits or chant. */
    private static void tabooForbids(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(0, 1, 3));
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 3));
        aimAt(p, zombie);
        ModMagecraft.TABOO.get().perform(p, h.getLevel(), ModAttachments.get(p), 1f);
        h.assertTrue(zombie.hasEffect(ModEffects.TABOO), "the target is tabooed");
        pig.hurtServer(h.getLevel(), h.getLevel().damageSources().mobAttack(zombie), 5f);
        h.assertTrue(pig.getHealth() == 10f, "its blows do nothing");

        ServerPlayer m = mortalMagus(h);
        MagusData md = ModAttachments.get(m);
        com.fatemagecraft.magus.circuit.CircuitController.setActive(m, md, false);
        m.addEffect(new MobEffectInstance(ModEffects.TABOO, 200, 0));
        com.fatemagecraft.magus.circuit.CircuitController.setActive(m, md, true);
        h.assertTrue(!md.circuitsActive(), "a tabooed magus cannot open their circuits");
        h.succeed();
    }

    /** Severing and Binding knits a heavy wound; Prohibition reads grimoires faster. */
    private static void originPassives(GameTestHelper h) {
        ServerPlayer m = mortalMagus(h);
        MagusData md = ModAttachments.get(m);
        md.setOrigin(Origin.SEVERING_AND_BINDING);
        m.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 5f);
        h.assertTrue(m.hasEffect(MobEffects.REGENERATION), "a heavy wound knits itself");

        var craft = ModMagecraft.REINFORCEMENT.get();
        md.setOrigin(Origin.UNAWAKENED);
        int plain = GrimoireItem.rate(md, craft, false);
        md.setOrigin(Origin.PROHIBITION);
        h.assertTrue(GrimoireItem.rate(md, craft, false) > plain, "Prohibition deciphers faster");
        h.assertTrue(OriginEvents.isMagic(h.getLevel().damageSources().magic()), "Nothingness recognises magic damage");
        h.succeed();
    }

    /** Each elemental craft does its thing. */
    private static void elementalCrafts(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();
        Pig a = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 3));
        Pig b = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 6));
        aimAt(p, a);
        ModMagecraft.FLAME_LANCE.get().perform(p, level, d, 1f);
        h.assertTrue(a.getHealth() < 10f && a.isOnFire(), "the lance burns the first pig");
        h.assertTrue(b.getHealth() < 10f, "and pierces to the second");

        Pig c = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 1, 2));
        c.addEffect(new MobEffectInstance(MobEffects.SPEED, 10, 0));
        ModMagecraft.EARTHEN_BIND.get().perform(p, level, d, 1f);
        h.assertTrue(c.hasEffect(MobEffects.SLOWNESS) && p.hasEffect(MobEffects.RESISTANCE), "Earth binds them and steadies me");

        aimAt(p, a);
        a.setDeltaMovement(Vec3.ZERO);
        ModMagecraft.TORRENT.get().perform(p, level, d, 1f);
        h.assertTrue(a.getDeltaMovement().horizontalDistanceSqr() > 0.1 && a.hasEffect(MobEffects.SLOWNESS), "the Torrent throws back");

        ModMagecraft.SPIRIT_LANTERN.get().perform(p, level, d, 1f);
        h.assertTrue(c.hasEffect(MobEffects.GLOWING) && p.hasEffect(MobEffects.NIGHT_VISION), "the Lantern shows everything");

        var z = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(-3, 1, 2));
        aimAt(p, z);
        ModMagecraft.IMAGINARY_SHADOW.get().perform(p, level, d, 1f);
        h.assertTrue(z.hasEffect(MobEffects.WITHER) && z.hasEffect(MobEffects.BLINDNESS), "the shadow binds");

        p.setXRot(0);
        p.setDeltaMovement(Vec3.ZERO);
        ModMagecraft.GALE_STEP.get().perform(p, level, d, 1f);
        h.assertTrue(p.getDeltaMovement().horizontalDistance() > 1.5 && p.hasEffect(MobEffects.SLOW_FALLING), "the gale carries me");
        h.succeed();
    }

    // =====================================================================================
    // Phase 7: familiars
    // =====================================================================================

    /** A magus who pays for things (mock players are creative). */
    private static ServerPlayer payingMagus(GameTestHelper h) {
        ServerPlayer p = magus(h);
        p.getAbilities().instabuild = false;
        return p;
    }

    private static FamiliarEntity summon(GameTestHelper h, ServerPlayer owner, FamiliarKind kind, BlockPos rel) {
        return FamiliarEntity.spawn(h.getLevel(), FamiliarTypes.of(kind), owner, h.absoluteVec(Vec3.atCenterOf(rel)));
    }

    /** A familiar lives on its master's Od, and comes apart when there is none. */
    private static void familiarUpkeep(GameTestHelper h) {
        ServerPlayer p = payingMagus(h);
        MagusData d = ModAttachments.get(p);
        var owl = summon(h, p, FamiliarKind.AMETHYST_OWL, new BlockPos(1, 2, 1));
        d.setOd(100);
        h.assertTrue(FamiliarService.feed(p, owl) && Math.abs(d.od() - (100 - FamiliarKind.AMETHYST_OWL.upkeep)) < 1e-4,
                "a second of the owl costs its upkeep, Od " + d.od());
        // Starve the master: no Od, no Mana, and no food to make more.
        d.setOd(0);
        d.setMana(0);
        p.getFoodData().setFoodLevel(0);
        // keep them starved and paying every tick. A familiar whose master cannot be resolved that
        // tick takes the "master gone" path instead (11 s), so allow for both.
        for (int t = 1; t < 290; t++) {
            h.runAfterDelay(t, () -> {
                p.getAbilities().instabuild = false; // mock players are creative and can get it back
                d.setOd(0); d.setMana(0); p.getFoodData().setFoodLevel(0);
            });
        }
        h.succeedWhen(() -> h.assertTrue(owl.isRemoved(), "unfed, it comes apart"));
    }

    /** Orders cycle follow, stay, scout; senses can be shared with scouts and Trimmau, not Zähre. */
    private static void familiarOrdersAndSenses(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var owl = summon(h, p, FamiliarKind.AMETHYST_OWL, new BlockPos(1, 2, 1));
        var zahre = summon(h, p, FamiliarKind.ZAHRE, new BlockPos(2, 2, 1));
        h.assertTrue(FamiliarService.cycleOrders(p) == FamiliarEntity.Order.STAY && owl.order() == FamiliarEntity.Order.STAY, "follow -> stay");
        h.assertTrue(FamiliarService.cycleOrders(p) == FamiliarEntity.Order.SCOUT && owl.order() == FamiliarEntity.Order.SCOUT, "stay -> scout");
        h.assertTrue(zahre.order() == FamiliarEntity.Order.FOLLOW, "a gunner does not scout, it guards");
        h.assertTrue(FamiliarService.cycleOrders(p) == FamiliarEntity.Order.FOLLOW, "scout -> follow");
        var first = FamiliarService.nextSenses(p, -1);
        h.assertTrue(first == owl, "share the owl's senses");
        h.assertTrue(FamiliarService.nextSenses(p, owl.getId()) == null, "then back to my own eyes (Zähre has none to share)");
        h.succeed();
    }

    /** A cut amethyst becomes an owl, a jade a bird; two jewel familiars at most. */
    private static void jewelFamiliars(GameTestHelper h) {
        ServerPlayer p = payingMagus(h);
        MagusData d = ModAttachments.get(p);
        var craft = ModMagecraft.JEWEL_FAMILIAR.get();
        craft.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p).isEmpty(), "no jewel, no familiar");
        p.getInventory().add(new ItemStack(ModItems.CUT_AMETHYST.get()));
        p.getInventory().add(new ItemStack(ModItems.JADE.get(), 2));
        craft.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p, FamiliarKind.JADE_BIRD).size() == 1, "jade makes a bird");
        p.getInventory().removeItem(p.getInventory().findSlotMatchingItem(new ItemStack(ModItems.JADE.get())), 1);
        craft.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p, FamiliarKind.AMETHYST_OWL).size() == 1, "amethyst makes an owl");
        p.getInventory().add(new ItemStack(ModItems.CUT_AMETHYST.get()));
        craft.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p).size() == 2, "no more than two jewel familiars");
        h.succeed();
    }

    /** Engel Lied makes two Storch Ritter and a Zähre; Zähre can be taken up as the Degen and let fly again. */
    private static void engelLiedAndDegen(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        ModMagecraft.ENGEL_LIED.get().perform(p, h.getLevel(), d, 1f);
        ModMagecraft.ENGEL_LIED.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p, FamiliarKind.STORCH_RITTER).size() == 2
                && FamiliarService.familiars(p, FamiliarKind.ZAHRE).size() == 1, "recasting replaces, never doubles");
        var zahre = FamiliarService.familiars(p, FamiliarKind.ZAHRE).getFirst();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        zahre.interact(p, InteractionHand.MAIN_HAND, zahre.position());
        h.assertTrue(p.getMainHandItem().is(ModItems.DEGEN.get()) && zahre.isRemoved(), "Zähre becomes the Degen");
        p.setShiftKeyDown(true);
        p.getMainHandItem().getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.getMainHandItem().isEmpty() && FamiliarService.familiars(p, FamiliarKind.ZAHRE).size() == 1, "and flies again");
        h.succeed();
    }

    /** Guards go for what threatens their master: Storch Ritter restrain, Zähre shoots. */
    private static void familiarsDefend(GameTestHelper h) {
        ServerPlayer p = magus(h);
        ModMagecraft.ENGEL_LIED.get().perform(p, h.getLevel(), ModAttachments.get(p), 1f);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(4, 1, 4));
        h.succeedWhen(() -> {
            h.assertTrue(zombie.getHealth() < zombie.getMaxHealth() || !zombie.isAlive(), "the zombie is attacked");
            h.assertTrue(zombie.hasEffect(MobEffects.SLOWNESS) || !zombie.isAlive(), "and restrained");
        });
    }

    /** Crest worms bite, and their master absorbs what they take. */
    private static void crestWormsAbsorb(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        // A floor: the plot floats `padding` blocks up, so the zombie used to fall and its fall damage passed for a bite.
        for (int x = -2; x <= 5; x++) for (int z = -2; z <= 4; z++) h.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 1, 1));
        // Shade it: a zombie burning in the sun lost health without any bite, and could die before the worms arrived.
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
        ModMagecraft.CREST_WORMS.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p, FamiliarKind.CREST_WORM).size() == 4, "3 + Mystery worms");
        d.setOd(10);
        h.succeedWhen(() -> {
            h.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the worms bite");
            h.assertTrue(d.od() > 10, "and feed their master Od");
        });
    }

    /** Binding a living animal makes it a familiar that costs a little Od and can lend its senses. */
    private static void familiarBinding(GameTestHelper h) {
        ServerPlayer p = payingMagus(h);
        MagusData d = ModAttachments.get(p);
        var bat = h.spawnWithNoFreeWill(EntityTypes.BAT, new BlockPos(0, 2, 3));
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 3));
        h.assertTrue(!FamiliarService.bind(p, zombie), "a monster cannot be bound");
        h.assertTrue(FamiliarService.bind(p, bat), "Maiya's bat");
        h.assertTrue(FamiliarService.bond(bat).owner().equals(p.getUUID()), "bound to me");
        float od = d.od();
        FamiliarService.tickBound(h.getLevel(), bat, FamiliarService.bond(bat));
        h.assertTrue(d.od() < od, "it costs Od");
        h.assertTrue(FamiliarService.nextSenses(p, -1) == bat, "and I can see through it");
        FamiliarService.dismissAll(p);
        h.assertTrue(!FamiliarService.bond(bat).bound(), "released");
        h.succeed();
    }

    /** The Volumen Hydrargyrum reprogrammed at a table becomes Trimmau; worn as armour; dismissed, the Volumen returns. */
    private static void trimmauTest(GameTestHelper h) {
        ServerPlayer p = magus(h);
        BlockPos rel = new BlockPos(1, 1, 1);
        h.setBlock(rel, ModBlocks.MAGECRAFT_TABLE.get());
        BlockPos abs = h.absolutePos(rel);
        ItemStack vol = new ItemStack(ModItems.VOLUMEN_HYDRARGYRUM.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, vol);
        p.gameMode.useItemOn(p, h.getLevel(), vol, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        var maids = FamiliarService.familiars(p, FamiliarKind.TRIMMAU);
        h.assertTrue(maids.size() == 1 && p.getMainHandItem().isEmpty(), "reprogrammed into Trimmau");
        var t = maids.getFirst();
        t.wear(p);
        h.assertTrue(t.isWorn() && t.isInvisible(), "worn as armour");
        h.runAfterDelay(25, () -> {
            h.assertTrue(p.hasEffect(MobEffects.RESISTANCE), "worn Trimmau shields her master");
            FamiliarService.cycleOrders(p);
            h.assertTrue(!t.isWorn(), "the order key takes her off");
            FamiliarService.dismissAll(p);
            h.assertTrue(t.isRemoved() && p.getInventory().countItem(ModItems.VOLUMEN_HYDRARGYRUM.get()) == 1, "dismissed, the Volumen returns");
            h.succeed();
        });
    }

    /** Shape ist Leben turns four gold nuggets of wire into the eagle. */
    private static void shapeIstLeben(GameTestHelper h) {
        ServerPlayer p = payingMagus(h);
        MagusData d = ModAttachments.get(p);
        ModMagecraft.SHAPE_IST_LEBEN.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p, FamiliarKind.WIRE_EAGLE).isEmpty(), "no wire, no eagle");
        p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET, 4));
        ModMagecraft.SHAPE_IST_LEBEN.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(FamiliarService.familiars(p, FamiliarKind.WIRE_EAGLE).size() == 1, "the eagle takes shape");
        h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.GOLD_NUGGET) == 0, "the wire is spent");
        h.succeed();
    }

    /** Seeded circuit traces: stable per magus, unique between magi, denser with more circuits, arm-only. */
    private static void circuitPattern(GameTestHelper h) {
        int[] a = com.fatemagecraft.magus.circuit.CircuitPattern.paint(42L, 27, 1.2f, false);
        h.assertTrue(java.util.Arrays.equals(a, com.fatemagecraft.magus.circuit.CircuitPattern.paint(42L, 27, 1.2f, false)), "same magus, same circuits");
        h.assertTrue(!java.util.Arrays.equals(a, com.fatemagecraft.magus.circuit.CircuitPattern.paint(43L, 27, 1.2f, false)), "another magus, other circuits");
        int few = lit(com.fatemagecraft.magus.circuit.CircuitPattern.paint(42L, 1, 1.2f, false));
        int many = lit(com.fatemagecraft.magus.circuit.CircuitPattern.paint(42L, 100, 1.2f, false));
        h.assertTrue(few > 0 && many > few, "more circuits light more of the arm: " + few + " vs " + many);
        // Where circuits run differs between people, always somewhere, and more circuits reach further.
        java.util.Set<String> layouts = new java.util.HashSet<>();
        int fewRegions = 0, manyRegions = 0;
        for (long s = 0; s < 64; s++) {
            boolean[] lit = com.fatemagecraft.magus.circuit.CircuitPattern.regions(s, 24);
            h.assertTrue(java.util.Arrays.equals(lit, com.fatemagecraft.magus.circuit.CircuitPattern.regions(s, 24)), "same magus, same regions");
            int n = 0;
            for (boolean b : lit) if (b) n++;
            h.assertTrue(n >= 1, "every magus has circuits somewhere");
            layouts.add(java.util.Arrays.toString(lit));
            fewRegions += n;
            for (boolean b : com.fatemagecraft.magus.circuit.CircuitPattern.regions(s, 90)) if (b) manyRegions++;
        }
        h.assertTrue(layouts.size() > 10, "regions vary between magi: " + layouts.size() + " layouts in 64");
        h.assertTrue(manyRegions > fewRegions, "more circuits reach more of the body");
        // A chest-only torso starts its trunks on the front face.
        int tw = 8 * com.fatemagecraft.magus.circuit.CircuitPattern.RES, d = com.fatemagecraft.magus.circuit.CircuitPattern.DEPTH;
        h.assertTrue(lit(com.fatemagecraft.magus.circuit.CircuitPattern.paint(5L, 24, 1.2f, tw, d, d + tw)) > 0, "chest-only torso has traces");
        // Every magus's circuits form one network on each part, whatever the stats.
        for (long s = 0; s < 40; s++) {
            int w = (s % 3 == 0 ? 8 : s % 3 == 1 ? 4 : 3) * com.fatemagecraft.magus.circuit.CircuitPattern.RES;
            int[] core = com.fatemagecraft.magus.circuit.CircuitPattern.paint(s, 1 + (int) (s * 7 % 100), 0.5f + (s % 6) * 0.5f, w);
            h.assertTrue(com.fatemagecraft.magus.circuit.CircuitPattern.connected(core, w), "circuits connect (seed " + s + ", width " + w + ")");
        }
        int chestW = 8 * com.fatemagecraft.magus.circuit.CircuitPattern.RES, dd = com.fatemagecraft.magus.circuit.CircuitPattern.DEPTH;
        h.assertTrue(com.fatemagecraft.magus.circuit.CircuitPattern.connected(
                com.fatemagecraft.magus.circuit.CircuitPattern.paint(9L, 90, 2f, chestW, dd, dd + chestW), chestW), "chest-only circuits connect");
        // At the hips, every torso trace that lands on a leg carries on down it.
        for (long s = 0; s < 12; s++) {
            int hipTw = com.fatemagecraft.magus.circuit.CircuitPattern.TORSO_W, hipLw = com.fatemagecraft.magus.circuit.CircuitPattern.LEG_W;
            int[] torso = com.fatemagecraft.magus.circuit.CircuitPattern.paint(s, 60, 2f, hipTw);
            int top = com.fatemagecraft.magus.circuit.CircuitPattern.DEPTH;
            for (boolean leftLeg : new boolean[]{false, true}) {
                int[] starts = com.fatemagecraft.magus.circuit.CircuitPattern.legStarts(torso, leftLeg);
                int[] leg = com.fatemagecraft.magus.circuit.CircuitPattern.paint(s + 100, 60, 2f, hipLw, starts);
                for (int c : starts)
                    h.assertTrue(leg[top * com.fatemagecraft.magus.circuit.CircuitPattern.texWidth(hipLw) + c] != 0,
                            "leg trace starts under the torso trace at column " + c);
                for (int u = 0; u < com.fatemagecraft.magus.circuit.CircuitPattern.around(hipTw); u++) {
                    int c = com.fatemagecraft.magus.circuit.CircuitPattern.legColumn(u, leftLeg);
                    if (c < 0) continue;
                    h.assertTrue(c >= 0 && c < com.fatemagecraft.magus.circuit.CircuitPattern.around(hipLw), "hip column in range: " + u + " -> " + c);
                }
                h.assertTrue(com.fatemagecraft.magus.circuit.CircuitPattern.connected(leg, hipLw), "leg circuits connect");
            }
        }
        // At the shoulders, the torso's and the arm's links sit on the same row, reach the shared edge,
        // and keep each part one network.
        for (long s = 0; s < 12; s++) {
            int sw = com.fatemagecraft.magus.circuit.CircuitPattern.TORSO_W, aw = com.fatemagecraft.magus.circuit.CircuitPattern.width(s % 2 == 0);
            int stop = com.fatemagecraft.magus.circuit.CircuitPattern.DEPTH;
            for (boolean leftArm : new boolean[]{false, true}) {
                for (boolean back : new boolean[]{false, true}) {
                    int row = com.fatemagecraft.magus.circuit.CircuitPattern.shoulderRow(s, leftArm, back);
                    var tp = com.fatemagecraft.magus.circuit.CircuitPattern.torsoPort(row, leftArm, back);
                    var ap = com.fatemagecraft.magus.circuit.CircuitPattern.armPort(row, leftArm, back, aw);
                    int[] torso = com.fatemagecraft.magus.circuit.CircuitPattern.paint(s, 50, 2f, sw, 0,
                            com.fatemagecraft.magus.circuit.CircuitPattern.around(sw), null, java.util.List.of(tp));
                    int[] arm = com.fatemagecraft.magus.circuit.CircuitPattern.paint(s + 7, 50, 2f, aw, 0,
                            com.fatemagecraft.magus.circuit.CircuitPattern.around(aw), null, java.util.List.of(ap));
                    h.assertTrue(torso[(stop + row) * com.fatemagecraft.magus.circuit.CircuitPattern.texWidth(sw) + tp.edge()] != 0, "torso shoulder line reaches its edge");
                    h.assertTrue(arm[(stop + row) * com.fatemagecraft.magus.circuit.CircuitPattern.texWidth(aw) + ap.edge()] != 0, "arm shoulder line reaches its edge");
                    h.assertTrue(com.fatemagecraft.magus.circuit.CircuitPattern.connected(torso, sw), "torso with shoulder link connects");
                    h.assertTrue(com.fatemagecraft.magus.circuit.CircuitPattern.connected(arm, aw), "arm with shoulder link connects");
                }
            }
        }
        // Prana flow: each frame lights only circuit texels, and over the loop every one gets a turn.
        for (long s = 0; s < 6; s++) {
            int fw = com.fatemagecraft.magus.circuit.CircuitPattern.TORSO_W;
            int[] core = com.fatemagecraft.magus.circuit.CircuitPattern.paint(s, 40, 2f, fw);
            boolean[] lit = new boolean[core.length];
            for (int f = 0; f < com.fatemagecraft.magus.circuit.CircuitPattern.FLOW_FRAMES; f++) {
                int[] frame = com.fatemagecraft.magus.circuit.CircuitPattern.flow(core, fw, f);
                for (int i = 0; i < core.length; i++) {
                    h.assertTrue(frame[i] == 0 || core[i] != 0, "flow stays on the traces");
                    lit[i] |= frame[i] != 0;
                }
            }
            for (int i = 0; i < core.length; i++) h.assertTrue(lit[i] == (core[i] != 0), "the flow passes through every trace texel");
        }
        // Slim arm, wide arm or leg, torso.
        for (int w : new int[]{3 * com.fatemagecraft.magus.circuit.CircuitPattern.RES, 4 * com.fatemagecraft.magus.circuit.CircuitPattern.RES,
                8 * com.fatemagecraft.magus.circuit.CircuitPattern.RES}) {
            boolean slim = w < 4 * com.fatemagecraft.magus.circuit.CircuitPattern.RES;
            int[] px = com.fatemagecraft.magus.circuit.CircuitPattern.glow(com.fatemagecraft.magus.circuit.CircuitPattern.paint(7L, 100, 3f, w), w);
            int around = com.fatemagecraft.magus.circuit.CircuitPattern.around(w);
            int top = com.fatemagecraft.magus.circuit.CircuitPattern.DEPTH;
            int bottom = top + com.fatemagecraft.magus.circuit.CircuitPattern.LENGTH;
            int size = com.fatemagecraft.magus.circuit.CircuitPattern.texWidth(w);
            h.assertTrue(px.length == size * com.fatemagecraft.magus.circuit.CircuitPattern.SIZE, "texture size for width " + w);
            for (int i = 0; i < px.length; i++) {
                if (px[i] == 0) continue;
                int x = i % size, y = i / size;
                h.assertTrue(x < around && y >= top && y < bottom, "trace off the arm sides at " + x + "," + y + (slim ? " (slim)" : ""));
            }
        }
        h.succeed();
    }

    private static int lit(int[] px) {
        int n = 0;
        for (int p : px) if (p != 0) n++;
        return n;
    }

    // =====================================================================================
    // Phase 8: Mystic Eyes
    // =====================================================================================

    private static ItemStack eye(ServerPlayer p, com.fatemagecraft.eye.MysticEyeType t) {
        return com.fatemagecraft.eye.EyeService.eyeItem(t, com.fatemagecraft.eye.EyeBond.NONE.attunedTo(p.getUUID()));
    }

    private static void runEyes(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) com.fatemagecraft.eye.EyeService.tick(p);
    }

    /** Eyes open only when attuned and unguarded, and cost their rank's Od each second. */
    private static void eyeSlotToggle(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        com.fatemagecraft.eye.EyeService.setEye(p, com.fatemagecraft.eye.EyeService.eyeItem(
                com.fatemagecraft.eye.MysticEyeType.BINDING, com.fatemagecraft.eye.EyeBond.NONE));
        com.fatemagecraft.eye.EyeService.toggle(p);
        h.assertTrue(!com.fatemagecraft.eye.EyeService.state(p).active(), "an unattuned eye stays shut");
        com.fatemagecraft.eye.EyeService.setEye(p, eye(p, com.fatemagecraft.eye.MysticEyeType.BINDING));
        com.fatemagecraft.eye.EyeService.toggle(p);
        h.assertTrue(com.fatemagecraft.eye.EyeService.open(p) == com.fatemagecraft.eye.MysticEyeType.BINDING, "an attuned eye opens");
        float od = d.od();
        runEyes(p, 20);
        h.assertTrue(Math.abs(od - d.od() - 2f) < 1e-3f, "Noble Color costs 2 Od a second, spent " + (od - d.od()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(ModItems.MYSTIC_EYE_KILLERS.get()));
        runEyes(p, 1);
        h.assertTrue(!com.fatemagecraft.eye.EyeService.state(p).active(), "Mystic Eye Killers hold them shut");
        com.fatemagecraft.eye.EyeService.toggle(p);
        h.assertTrue(!com.fatemagecraft.eye.EyeService.state(p).active(), "and they cannot be opened");
        h.succeed();
    }

    /** Binding, Flame, Charm, Jinx and Petrification act on the creature in view. */
    private static void eyeGaze(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(0, 1, 4));
        aimAt(p, zombie);
        java.util.function.Consumer<com.fatemagecraft.eye.MysticEyeType> open = t -> {
            com.fatemagecraft.eye.EyeService.close(p, null);
            com.fatemagecraft.eye.EyeService.setEye(p, eye(p, t));
            ModAttachments.get(p).setOd(ModAttachments.get(p).odMax());
            com.fatemagecraft.eye.EyeService.toggle(p);
        };
        open.accept(com.fatemagecraft.eye.MysticEyeType.BINDING);
        runEyes(p, 2);
        h.assertTrue(zombie.hasEffect(ModEffects.BOUND) && zombie.hasEffect(MobEffects.SLOWNESS), "Binding cripples");
        open.accept(com.fatemagecraft.eye.MysticEyeType.CHARM);
        runEyes(p, 2);
        h.assertTrue(zombie.hasEffect(ModEffects.BEGUILED), "Charm beguiles");
        open.accept(com.fatemagecraft.eye.MysticEyeType.JINX);
        runEyes(p, 2);
        h.assertTrue(zombie.hasEffect(ModEffects.MISFORTUNE), "Jinx brings misfortune");
        open.accept(com.fatemagecraft.eye.MysticEyeType.FLAME);
        runEyes(p, 21);
        h.assertTrue(zombie.isOnFire(), "Flame ignites what is held in the gaze");
        zombie.clearFire();
        open.accept(com.fatemagecraft.eye.MysticEyeType.PETRIFICATION);
        runEyes(p, 40);
        h.assertTrue(zombie.hasEffect(ModEffects.PETRIFYING), "Petrification stones by stages");
        runEyes(p, 80);
        h.assertTrue(!zombie.isAlive(), "and the fifth stage turns it to stone");
        h.succeed();
    }

    /** Death Perception: a blow along the lines of death does triple damage. */
    private static void eyeDeathPerception(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 4));
        aimAt(p, pig);
        com.fatemagecraft.eye.EyeService.setEye(p, eye(p, com.fatemagecraft.eye.MysticEyeType.DEATH_PERCEPTION));
        com.fatemagecraft.eye.EyeService.toggle(p);
        h.assertTrue(com.fatemagecraft.eye.EyeService.open(p) == com.fatemagecraft.eye.MysticEyeType.DEATH_PERCEPTION, "the eyes are open");
        var tr = com.fatemagecraft.util.Aim.trace(p, 16);
        h.assertTrue(tr.entity() == pig, "and see the pig, hit " + tr.location());
        float hp = pig.getHealth();
        pig.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 2f);
        h.assertTrue(Math.abs(hp - pig.getHealth() - 6f) < 1e-3f, "x3 damage, took " + (hp - pig.getHealth()));
        h.succeed();
    }

    /** The ritual: a Ritual Circle ringed by four reagent pedestals roots the held eye in 10 s. */
    private static void eyeRitual(GameTestHelper h) {
        ServerPlayer p = magus(h);
        BlockPos c = new BlockPos(0, 1, 0);
        h.setBlock(c, ModBlocks.RITUAL_CIRCLE.get().defaultBlockState());
        for (BlockPos ped : com.fatemagecraft.eye.EyeRitual.pedestals(c)) {
            h.setBlock(ped, ModBlocks.RITUAL_PEDESTAL.get().defaultBlockState());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ped)))
                    .setItem(new ItemStack(ModItems.CUT_QUARTZ.get()));
        }
        ItemStack binding = com.fatemagecraft.eye.EyeService.eyeItem(com.fatemagecraft.eye.MysticEyeType.BINDING, com.fatemagecraft.eye.EyeBond.NONE);
        p.setItemInHand(InteractionHand.MAIN_HAND, binding);
        h.assertTrue(!com.fatemagecraft.eye.EyeRitual.begin(p, binding), "a Noble Color needs rubies or sapphires, not quartz");
        for (BlockPos ped : com.fatemagecraft.eye.EyeRitual.pedestals(c))
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ped)))
                    .setItem(new ItemStack(ModItems.RUBY.get()));
        h.assertTrue(com.fatemagecraft.eye.EyeRitual.begin(p, binding), "the ritual begins");
        for (int i = 0; i < com.fatemagecraft.eye.EyeRitual.SECONDS * 20; i++) com.fatemagecraft.eye.EyeRitual.tick(p);
        h.assertTrue(com.fatemagecraft.eye.MysticEyeItem.bond(p.getMainHandItem()).isAttunedTo(p.getUUID()), "the eye is attuned");
        var first = (com.fatemagecraft.eye.RitualPedestalBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(c.north(2)));
        h.assertTrue(first.item().isEmpty(), "the reagents are spent");
        h.succeed();
    }

    /** Lehrman jewel eyes are cut from ruby, gold and malachite; artificial eyes are rejected at first. */
    private static void eyeLehrmanAndRejection(GameTestHelper h) {
        ServerPlayer p = magus(h);
        h.assertTrue(com.fatemagecraft.lineage.LineageService.lehrmanCut(new ItemStack(ModItems.MALACHITE.get()))
                == com.fatemagecraft.eye.MysticEyeType.SEEING_EMOTIONS, "malachite: Seeing Emotions");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RUBY.get()));
        h.assertTrue(com.fatemagecraft.lineage.LineageService.cutEye(p), "the ruby is cut");
        ItemStack flame = ItemStack.EMPTY;
        for (ItemStack s : p.getInventory()) if (s.is(ModItems.MYSTIC_EYES.get(com.fatemagecraft.eye.MysticEyeType.FLAME).get())) flame = s;
        h.assertTrue(!flame.isEmpty() && com.fatemagecraft.eye.MysticEyeItem.bond(flame).artificial(), "into an artificial Flame eye");
        com.fatemagecraft.eye.EyeRitual.attune(p, flame);
        h.assertTrue(p.hasEffect(ModEffects.EYE_REJECTION), "the body rejects an artificial eye");
        h.succeed();
    }

    /** Rodin sells eyes, buys them, and transplants with no ritual and no rejection. */
    private static void eyeMerchant(GameTestHelper h) {
        ServerPlayer p = magus(h);
        var rodin = h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.EYE_MERCHANT.get(), new BlockPos(2, 1, 2));
        h.assertTrue(rodin.getOffers().size() >= 8, "five lots and three buys, have " + rodin.getOffers().size());
        ItemStack flame = com.fatemagecraft.eye.EyeService.eyeItem(com.fatemagecraft.eye.MysticEyeType.FLAME, com.fatemagecraft.eye.EyeBond.ARTIFICIAL);
        rodin.transplant(p, flame);
        h.assertTrue(com.fatemagecraft.eye.MysticEyeItem.bond(flame).isAttunedTo(p.getUUID()) && !p.hasEffect(ModEffects.EYE_REJECTION),
                "transplanted, and not rejected");
        h.succeed();
    }

    /** The Rail Zeppelin, built chunk by chunk: Rodin aboard, the freight chest, the Pandemonium Room's eyes. */
    private static void railZeppelin(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        var piece = new com.fatemagecraft.eye.zeppelin.RailZeppelinPiece(level.getRandom(), o.getX(), o.getZ());
        var bb = piece.getBoundingBox();
        for (int cx = bb.minX() >> 4; cx <= bb.maxX() >> 4; cx++)
            for (int cz = bb.minZ() >> 4; cz <= bb.maxZ() >> 4; cz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(cx, cz);
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                        new net.minecraft.world.level.levelgen.structure.BoundingBox(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(),
                                chunk.getMaxBlockX(), level.getMaxY(), chunk.getMaxBlockZ()), chunk, o);
            }
        bb = piece.getBoundingBox();
        var box = net.minecraft.world.phys.AABB.of(bb);
        h.assertTrue(level.getEntitiesOfClass(com.fatemagecraft.eye.zeppelin.EyeMerchant.class, box).size() == 1, "Rodin keeps the lobby car");
        int frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.GlowItemFrame.class, box).size();
        h.assertTrue(frames == 36, "the Pandemonium Room's cylinders are full of eyes: " + frames);
        int guards = level.getEntitiesOfClass(com.fatemagecraft.eye.zeppelin.ZeppelinGuard.class, box).size();
        h.assertTrue(guards == 4, "guards keep Rircapello, a guest car and the hold: " + guards);
        int chests = 0, panes = 0, lanterns = 0, projectors = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var b = level.getBlockState(pos);
            if (b.is(com.fatemagecraft.registry.ModBlocks.MYSTIC_EYE_PROJECTOR.get())) projectors++;
            if (b.is(net.minecraft.world.level.block.Blocks.GLASS_PANE)) panes++;
            if (b.is(net.minecraft.world.level.block.Blocks.LANTERN)) lanterns++;
            if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c
                    && com.fatemagecraft.eye.zeppelin.RailZeppelinPiece.FREIGHT.equals(c.getLootTable())) chests++;
        }
        h.assertTrue(chests == 1, "the freight car's chest keeps its loot table");
        h.assertTrue(projectors == 1, "Rircapello carries the Mystic Eye Projector: " + projectors);
        h.assertTrue(bb.getZSpan() == com.fatemagecraft.eye.zeppelin.RailZeppelinPiece.LENGTH || bb.getXSpan() == com.fatemagecraft.eye.zeppelin.RailZeppelinPiece.LENGTH,
                "all twelve cars stand");
        h.assertTrue(panes > 60 && lanterns > 30, "windowed, lit carriages: " + panes + "/" + lanterns);
        h.succeed();
    }

    /** The Projector burns an eye and lays its power on everything down the beam, nothing beside it. */
    private static void mysticEyeProjector(GameTestHelper h) {
        ServerPlayer p = magus(h);
        Pig ahead = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 6));
        Pig beside = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(5, 1, 6));
        p.lookAt(EntityAnchorArgument.Anchor.EYES, ahead.position().add(0, 0.4, 0));
        var hit = com.fatemagecraft.eye.zeppelin.MysticEyeProjectorBlock.project(p, h.getLevel(), com.fatemagecraft.eye.MysticEyeType.DEATH_PERCEPTION);
        h.assertTrue(hit.contains(ahead) && !hit.contains(beside), "the beam strikes what stands in it: " + hit.size());
        h.assertTrue(ahead.isDeadOrDying() && beside.isAlive(), "a burnt Death Perception eye kills what it sees");
        h.succeed();
    }

    /** Inborn eyes are never the Lehrman or Rail Zeppelin ones. */
    private static void eyeInborn(GameTestHelper h) {
        var r = net.minecraft.util.RandomSource.create(1);
        for (int i = 0; i < 2000; i++) {
            var t = com.fatemagecraft.eye.EyeService.weighted(r);
            h.assertTrue(t.inbornWeight() > 0, "never born with " + t);
        }
        h.succeed();
    }

    /** Regressions for the December 2026 audit: each assertion is one bug that was fixed. */
    private static void auditRegressions(GameTestHelper h) {
        ServerPlayer p = magus(h);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();

        // A stack of gems shares one charge component: infusing it charged all 16 for the Od of one.
        ItemStack stack = new ItemStack(ModItems.CUT_QUARTZ.get(), 16);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.setShiftKeyDown(true);
        float od = d.od();
        for (int i = 0; i < 40; i++) { p.tickCount = i; OdInfusion.tick(p, d); }
        h.assertTrue(ModItems.CUT_QUARTZ.get().storedOd(p.getMainHandItem()) == 0 && d.od() == od, "a stack of gems is not infused");
        p.setShiftKeyDown(false);

        // Blood only from a bite that lands: not from an armour stand, not from an untouchable target.
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // a creative attacker hurts even invulnerable things
        com.fatemagecraft.vampire.Vampirism.turn(p, com.fatemagecraft.vampire.Vampirism.UNDEAD, null);
        float blood = com.fatemagecraft.vampire.Vampirism.state(p).blood();
        var stand = h.spawn(EntityTypes.ARMOR_STAND, new BlockPos(1, 1, 0));
        h.assertTrue(!com.fatemagecraft.vampire.Vampirism.drink(p, stand), "an armour stand has no blood");
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(-1, 1, 0));
        pig.setPermanentlyInvulnerable(true);
        h.assertTrue(!com.fatemagecraft.vampire.Vampirism.drink(p, pig), "no blood when the bite is refused");
        h.assertTrue(com.fatemagecraft.vampire.Vampirism.state(p).blood() == blood, "and no blood gained");
        pig.setPermanentlyInvulnerable(false);
        h.assertTrue(com.fatemagecraft.vampire.Vampirism.drink(p, pig), "a landed bite drinks");
        h.assertTrue(!com.fatemagecraft.vampire.Vampirism.drink(p, pig), "a second bite inside the pig's invulnerability frames does not");

        // The Volumen stops blows and projectiles only, not spells.
        ItemStack vol = new ItemStack(ModItems.VOLUMEN_HYDRARGYRUM.get());
        ModItems.VOLUMEN_HYDRARGYRUM.get().setStoredOd(vol, 100);
        MysticCodeItem.setState(vol, MysticCodeItem.state(vol).withMode(VolumenHydrargyrumItem.AUTO_GUARD).withActive(true));
        p.getInventory().setItem(9, vol);
        Pig attacker = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 3));
        h.assertTrue(!VolumenHydrargyrumItem.tryGuard(p, level.damageSources().indirectMagic(attacker, attacker), 5), "a spell gets through the mercury");
        h.assertTrue(VolumenHydrargyrumItem.tryGuard(p, level.damageSources().mobAttack(attacker), 5), "a blow does not");

        // Overedge lasts only while the blades are reinforced.
        ItemStack kanshou = new ItemStack(com.fatemagecraft.projection.ProjectionRegistry.KANSHOU.get());
        kanshou.set(com.fatemagecraft.projection.ProjectionRegistry.OVEREDGE.get(), net.minecraft.util.Unit.INSTANCE);
        double plain = kanshou.getAttributeModifiers().compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 1.0, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        double withEvent = net.neoforged.neoforge.common.CommonHooks.computeModifiedAttributes(kanshou, kanshou.getAttributeModifiers())
                .compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 1.0, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        h.assertTrue(withEvent == plain, "an unreinforced Overedge blade gets no bonus (" + plain + " vs " + withEvent + ")");

        // A projected copy is not a crest Core.
        p.getInventory().clearContent();
        ItemStack copy = new ItemStack(ModItems.AZOTH_DAGGER.get());
        copy.set(ModDataComponents.PROJECTED.get(), new com.fatemagecraft.magecraft.craft.Projected(Long.MAX_VALUE / 8, false));
        p.getInventory().setItem(0, copy);
        p.experienceLevel = 30;
        d.setCrest(null);
        h.assertTrue(!com.fatemagecraft.lineage.LineageService.found(p, d) && d.crest().isEmpty(), "a projected dagger cannot found a lineage");
        h.succeed();
    }

    /** Every mob has a spawn egg, and each egg brings out its own mob. */
    private static void spawnEggs(net.minecraft.gametest.framework.GameTestHelper h) {
        var level = h.getLevel();
        h.assertTrue(com.fatemagecraft.registry.ModItems.SPAWN_EGGS.size() == 22, "22 spawn eggs");
        int x = 0;
        for (var e : com.fatemagecraft.registry.ModItems.SPAWN_EGGS.entrySet()) {
            var stack = new net.minecraft.world.item.ItemStack(e.getValue().get());
            var type = net.minecraft.world.item.SpawnEggItem.getType(stack);
            h.assertTrue(type != null && type.builtInRegistryHolder().key().identifier().getPath().equals(e.getKey()),
                    "the " + e.getKey() + " egg holds its own mob");
            var mob = type.spawn(level, stack, null, h.absolutePos(new net.minecraft.core.BlockPos(x++ % 8 - 4, 1, x / 8 * 3 - 3)),
                    net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE, true, false);
            h.assertTrue(mob instanceof net.minecraft.world.entity.Mob, "and spawns it: " + e.getKey());
        }
        h.succeed();
    }
}
