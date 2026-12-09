package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.Projected;
import com.fatemagecraft.magecraft.craft.Projection;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magecraft.craft.Reinforced;
import com.fatemagecraft.projection.Armory;
import com.fatemagecraft.projection.ArsenalItems;
import com.fatemagecraft.projection.CaladbolgArrow;
import com.fatemagecraft.projection.EmbeddedBlade;
import com.fatemagecraft.projection.PhantasmEntity;
import com.fatemagecraft.projection.ProjectionRegistry;
import com.fatemagecraft.projection.RhoAias;
import com.fatemagecraft.projection.LaunchedBlade;
import com.fatemagecraft.projection.RealityMarbleEntity;
import com.fatemagecraft.projection.UnlimitedBladeWorks;
import com.fatemagecraft.magus.Origin;
import java.util.List;
import com.fatemagecraft.projection.RhoAiasEntity;
import com.fatemagecraft.projection.StructuralGrasp;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumSet;
import java.util.function.Consumer;

/** In-game tests for Phase 9 (Projection & Unlimited Blade Works), each bound to a test_instance JSON. */
public final class ProjectionGameTests {
    private ProjectionGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("armory_grasp_and_trace", () -> TestArena.arena(ProjectionGameTests::armoryGraspAndTrace));
        TESTS.register("broken_phantasm_burst", () -> TestArena.arena(ProjectionGameTests::brokenPhantasmBurst));
        TESTS.register("planted_blade_pull", () -> TestArena.arena(ProjectionGameTests::plantedBladePull));
        TESTS.register("traced_copy_dismissed", () -> TestArena.arena(ProjectionGameTests::tracedCopyDismissed));
        TESTS.register("married_blade_returns", () -> TestArena.arena(ProjectionGameTests::marriedBladeReturns));
        TESTS.register("married_blades_overedge", () -> TestArena.arena(ProjectionGameTests::marriedBladesOveredge));
        TESTS.register("caladbolg_pierces", () -> TestArena.arena(ProjectionGameTests::caladbolgPierces));
        TESTS.register("hrunting_charge", () -> TestArena.arena(ProjectionGameTests::hruntingCharge));
        TESTS.register("traced_phantasm_rank_lower", () -> TestArena.arena(ProjectionGameTests::tracedPhantasmRankLower));
        TESTS.register("rho_aias_stops_arrows", () -> TestArena.arena(ProjectionGameTests::rhoAiasStopsArrows));
        TESTS.register("rho_aias_petals_break", () -> TestArena.arena(ProjectionGameTests::rhoAiasPetalsBreak));
        TESTS.register("rho_aias_needs_open_hand", () -> TestArena.arena(ProjectionGameTests::rhoAiasNeedsOpenHand));
        TESTS.register("ubw_needs_origin_and_blades", () -> TestArena.arena(ProjectionGameTests::ubwNeedsOriginAndBlades));
        TESTS.register("ubw_aria_opens", () -> TestArena.arena(ProjectionGameTests::ubwAriaOpens));
        TESTS.register("ubw_inside", () -> TestArena.arena(ProjectionGameTests::ubwInside));
        TESTS.register("ubw_aria_wording", () -> TestArena.arena(ProjectionGameTests::ubwAriaWording));
        TESTS.register("origin_ritual", () -> TestArena.arena(ProjectionGameTests::originRitual));
        TESTS.register("element_ritual", () -> TestArena.arena(ProjectionGameTests::elementRitual));
        TESTS.register("archer_grimoires", () -> TestArena.arena(ProjectionGameTests::archerGrimoires));
        TESTS.register("hill_of_swords_structure", () -> TestArena.arena(ProjectionGameTests::hillOfSwords));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static ServerPlayer tracer(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.snapTo(at.x, at.y, at.z, 0, 90);   // looking at the floor: nothing in the crosshair to copy
        MagusData d = ModAttachments.get(p);
        d.setAwakened(true);
        d.setCircuitQuantity(30);
        d.setCircuitQuality(1.0f);
        d.setElements(EnumSet.of(Element.SWORD));
        d.setOrigin(Origin.UNAWAKENED);   // a random awakening may have given an Origin; the ritual tests expect none
        return p;
    }

    /**
     * An awakened magus who cannot Trace. A new player's awakening is random and may roll a Sword
     * element or Origin (about 1 in 60), so pin both.
     */
    @SuppressWarnings("removal")
    private static ServerPlayer nonTracer(GameTestHelper h) {
        ServerPlayer plain = h.makeMockServerPlayerInLevel();
        MagusData d = ModAttachments.get(plain);
        d.setAwakened(true);
        d.setElements(EnumSet.of(Element.FIRE));
        d.setOrigin(Origin.UNAWAKENED);
        return plain;
    }

    /** A blade seen once is recorded once, then traced from memory with nothing in hand; the copy never fades. */
    private static void armoryGraspAndTrace(GameTestHelper h) {
        var sharpness = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack blade = new ItemStack(Items.DIAMOND_SWORD);
        blade.enchant(sharpness, 2);
        blade.setDamageValue(300);
        ServerPlayer p = tracer(h);
        h.assertTrue(StructuralGrasp.grasp(p, blade), "a new blade is recorded");
        h.assertFalse(StructuralGrasp.grasp(p, blade.copy()), "the same blade is not recorded twice");
        Armory a = ProjectionRegistry.armory(p);
        h.assertTrue(a.size() == 1 && a.selectedBlade().getDamageValue() == 0, "recorded once, without its wear");

        ItemStack copy = Projection.project(p, ModAttachments.get(p), 1f);
        h.assertTrue(copy.is(Items.DIAMOND_SWORD), "traced the remembered blade, got " + copy);
        h.assertTrue(copy.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(sharpness) == 2, "its history (Sharpness II) comes with it");
        Projected tag = copy.get(ModDataComponents.PROJECTED.get());
        h.assertTrue(tag != null && tag.traced() && tag.expiresAt() == Projected.NEVER, "a traced copy does not fade");
        h.succeed();
    }

    /** The blast grows with the blade, and hurts what stands near. */
    private static void brokenPhantasmBurst(GameTestHelper h) {
        var sharpness = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack plain = new ItemStack(Items.IRON_SWORD);
        ItemStack strong = new ItemStack(Items.NETHERITE_SWORD);
        strong.enchant(sharpness, 5);
        h.assertTrue(PhantasmEntity.power(strong) > PhantasmEntity.power(plain), "a stronger blade bursts harder");

        Pig pig = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new net.minecraft.core.BlockPos(2, 1, 2));
        Vec3 at = pig.position();
        float before = pig.getHealth();
        PhantasmEntity.burst(h.getLevel(), at.add(0.5, 0.3, 0), PhantasmEntity.power(plain), null);
        h.assertTrue(pig.getHealth() < before, "the burst hurts what stands near");
        h.succeed();
    }

    /** A pullable planted blade comes free into the hand; one held fast stays. */
    private static void plantedBladePull(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        EmbeddedBlade free = EmbeddedBlade.plant(h.getLevel(), at, new ItemStack(Items.IRON_SWORD), 0, 8, true);
        EmbeddedBlade fast = EmbeddedBlade.plant(h.getLevel(), at.add(1, 0, 0), new ItemStack(Items.GOLDEN_SWORD), 0, -6, false);
        h.getLevel().addFreshEntity(free);
        h.getLevel().addFreshEntity(fast);
        free.interact(p, InteractionHand.MAIN_HAND, at);
        fast.interact(p, InteractionHand.MAIN_HAND, at);
        h.assertTrue(free.isRemoved() && p.getInventory().contains(new ItemStack(Items.IRON_SWORD)), "the free blade is pulled out");
        h.assertTrue(!fast.isRemoved() && !p.getInventory().contains(new ItemStack(Items.GOLDEN_SWORD)), "the other is held fast");
        h.succeed();
    }

    /** Throwing a traced copy away dismisses it: nothing lands. */
    private static void tracedCopyDismissed(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        ItemStack copy = new ItemStack(Items.IRON_SWORD);
        copy.set(ModDataComponents.PROJECTED.get(), new Projected(Projected.NEVER, true));
        var dropped = p.drop(copy, false, net.minecraft.util.Prediction.SERVER_ONLY);
        h.assertTrue(dropped == null || dropped.isRemoved(), "a traced copy thrown away is dismissed");
        h.succeed();
    }

    /** Thrown while its partner is held, a married blade flies out and comes back to the same hand. */
    private static void marriedBladeReturns(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ProjectionRegistry.KANSHOU.get()));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ProjectionRegistry.BAKUYA.get()));
        h.assertTrue(ArsenalItems.MarriedBlade.heldAsPair(p), "the pair is held");
        p.snapTo(p.getX(), p.getY(), p.getZ(), 0, -90);   // straight up: stays over the test's loaded chunk
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.getMainHandItem().isEmpty(), "Kanshou left the hand");
        h.succeedWhen(() -> h.assertTrue(p.getMainHandItem().is(ProjectionRegistry.KANSHOU.get()), "Kanshou flies back to the hand it left"));
    }

    /** Reinforcing one of a held pair makes both Overedge, and Overedge hits harder. */
    private static void marriedBladesOveredge(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        long now = h.getLevel().getGameTime();
        ItemStack k = new ItemStack(ProjectionRegistry.KANSHOU.get());
        double plain = attack(k);
        k.set(ModDataComponents.REINFORCED.get(), new Reinforced(1, now + 600));
        p.setItemInHand(InteractionHand.MAIN_HAND, k);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ProjectionRegistry.BAKUYA.get()));
        ArsenalItems.onReinforced(p, k);
        h.assertTrue(ArsenalItems.isOveredge(p.getMainHandItem(), now) && ArsenalItems.isOveredge(p.getOffhandItem(), now), "both blades are Overedge");
        h.assertTrue(attack(p.getMainHandItem()) > plain, "Overedge hits harder");
        h.succeed();
    }

    /** Caladbolg II passes through every creature in its path. */
    private static void caladbolgPierces(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        Pig a = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new net.minecraft.core.BlockPos(2, 1, 0));
        Pig b = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new net.minecraft.core.BlockPos(4, 1, 0));
        a.setNoGravity(true);
        b.setNoGravity(true);
        Vec3 from = h.absoluteVec(new Vec3(0.5, 1.4, 0.5));
        CaladbolgArrow arrow = new CaladbolgArrow(h.getLevel(), p, new ItemStack(ProjectionRegistry.CALADBOLG.get()));
        arrow.setPos(from.x, from.y, from.z);
        arrow.setDeltaMovement(1.5, 0, 0);
        h.getLevel().addFreshEntity(arrow);
        float max = a.getMaxHealth();
        h.succeedWhen(() -> h.assertTrue(a.getHealth() < max && b.getHealth() < max, "both creatures in the line are pierced"));
    }

    /** Loosing Hrunting sets its charge; the bow will not draw it until the charge is done. */
    private static void hruntingCharge(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        ItemStack bow = new ItemStack(ProjectionRegistry.ARCHERS_BOW.get());
        ItemStack hrunting = new ItemStack(ProjectionRegistry.HRUNTING.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().add(hrunting.copy());
        h.assertTrue(bow.use(h.getLevel(), p, InteractionHand.MAIN_HAND) != net.minecraft.world.InteractionResult.FAIL, "a charged Hrunting is drawn");
        p.stopUsingItem();
        ((ArsenalItems.Hrunting) ProjectionRegistry.HRUNTING.get()).onLoosed(p);
        h.assertTrue(p.getCooldowns().isOnCooldown(hrunting), "Hrunting charges after it is loosed");
        h.assertTrue(bow.use(h.getLevel(), p, InteractionHand.MAIN_HAND) == net.minecraft.world.InteractionResult.FAIL, "the bow will not draw it while it charges");
        h.succeed();
    }

    /** A traced Noble Phantasm comes out one rank lower than the original. */
    private static void tracedPhantasmRankLower(GameTestHelper h) {
        ItemStack original = new ItemStack(ProjectionRegistry.KANSHOU.get());
        ItemStack traced = original.copy();
        traced.set(ModDataComponents.PROJECTED.get(), new Projected(Projected.NEVER, true));
        h.assertTrue(attack(traced) < attack(original), "the traced copy is weaker");
        h.succeed();
    }

    /** Rho Aias raised toward an arrow stops it; the caster is untouched. Only a Tracer can raise it. */
    private static void rhoAiasStopsArrows(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        p.snapTo(p.getX(), p.getY(), p.getZ(), -90, 0);           // facing +X
        p.setYHeadRot(-90);                                       // a player looks where the head points, which snapTo leaves alone
        RhoAiasEntity shield = RhoAias.open(p, ModAttachments.get(p));
        h.assertTrue(shield != null && shield.petals() == 4, "four petals open outside the marble");
        Vec3 from = p.getEyePosition().add(6, -0.2, 0);
        var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(h.getLevel(), from.x, from.y, from.z,
                new ItemStack(Items.ARROW), null);
        arrow.setDeltaMovement(-2.5, 0, 0);
        h.getLevel().addFreshEntity(arrow);
        float hp = p.getHealth();

        ServerPlayer plain = nonTracer(h);
        h.assertTrue(RhoAias.open(plain, ModAttachments.get(plain)) == null, "a magus who cannot Trace cannot hold it");
        h.succeedWhen(() -> {
            h.assertTrue(arrow.isRemoved(), "the arrow is stopped");
            h.assertTrue(p.getHealth() >= hp && !shield.isRemoved(), "the caster is untouched and the shield holds");
        });
    }

    /** A blow past a petal's strength breaks it, carries over, and hurts the arm; the last petal takes the shield. */
    private static void rhoAiasPetalsBreak(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // mock players start in creative, where nothing hurts
        h.runAfterDelay(70, () -> {                                      // past a new player's spawn protection
            RhoAiasEntity shield = RhoAias.open(p, ModAttachments.get(p));
            float hp = p.getHealth();
            shield.absorb(h.getLevel(), p, new CaladbolgArrow(h.getLevel(), p, new ItemStack(ProjectionRegistry.CALADBOLG.get())), shield.position());
            h.assertTrue(shield.petals() == 3, "Caladbolg II breaks one petal, got " + shield.petals());
            h.assertTrue(p.getHealth() < hp, "the broken petal hurts the arm");
            for (int i = 0; i < 6 && !shield.isRemoved(); i++)
                shield.absorb(h.getLevel(), p, new CaladbolgArrow(h.getLevel(), p, new ItemStack(ProjectionRegistry.CALADBOLG.get())), shield.position());
            h.assertTrue(shield.isRemoved() && RhoAiasEntity.heldBy(p) == null, "with every petal gone the shield falls");
            h.succeed();
        });
    }

    /** Taking something in the hand that holds it lets the shield fall. */
    private static void rhoAiasNeedsOpenHand(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        RhoAiasEntity shield = RhoAias.open(p, ModAttachments.get(p));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        h.succeedWhen(() -> h.assertTrue(shield.isRemoved(), "the shield falls"));
    }

    /** Ten blades of different makes, recorded. */
    private static void fillArmory(ServerPlayer p) {
        for (var item : List.of(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD,
                Items.NETHERITE_SWORD, Items.IRON_AXE, Items.DIAMOND_AXE, Items.TRIDENT, Items.MACE))
            StructuralGrasp.grasp(p, new ItemStack(item));
    }

    /** Only a magus of the Sword Origin can open it, and only with enough blades recorded to fill it. */
    private static void ubwNeedsOriginAndBlades(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        h.assertTrue(ProjectionRegistry.UBW_CRAFT.get().origin() == Origin.SWORD, "it answers to the Sword Origin");
        h.assertTrue(UnlimitedBladeWorks.begin(p) == null, "an empty armory cannot fill a marble");
        fillArmory(p);
        h.assertTrue(ProjectionRegistry.armory(p).size() >= UnlimitedBladeWorks.MIN_BLADES, "ten blades recorded");
        RealityMarbleEntity m = UnlimitedBladeWorks.begin(p);
        h.assertTrue(m != null && m.phase() == RealityMarbleEntity.ARIA, "the aria begins");
        h.succeed();
    }

    /** A Ritual Circle with four pedestals, each holding the given reagent; the magus stands in it with the Azoth Dagger. */
    private static ServerPlayer ritual(GameTestHelper h, net.minecraft.world.item.Item... reagents) {
        net.minecraft.core.BlockPos c = new net.minecraft.core.BlockPos(0, 1, 0);
        h.setBlock(c, com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get().defaultBlockState());
        var peds = com.fatemagecraft.eye.EyeRitual.pedestals(c);
        for (int i = 0; i < peds.size(); i++) {
            h.setBlock(peds.get(i), com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get().defaultBlockState());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(peds.get(i))))
                    .setItem(new ItemStack(reagents[i % reagents.length]));
        }
        ServerPlayer p = tracer(h);
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1.1, 0.5));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        ModAttachments.get(p).setCircuitsActive(true);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.fatemagecraft.registry.ModItems.AZOTH_DAGGER.get()));
        return p;
    }

    private static void runRite(ServerPlayer p) {
        for (int i = 0; i < com.fatemagecraft.magus.OriginRitual.SECONDS * 20; i++) com.fatemagecraft.magus.OriginRitual.tick(p);
    }

    /** Four swords on the pedestals: the magus's Origin becomes the Sword, and the reagents are spent. */
    private static void originRitual(GameTestHelper h) {
        ServerPlayer p = ritual(h, Items.IRON_SWORD, Items.SHEARS);
        h.assertTrue(!com.fatemagecraft.magus.OriginRitual.begin(p), "reagents of two Origins do not agree");
        p = ritual(h, Items.IRON_SWORD, Items.DIAMOND_SWORD);
        h.assertTrue(ModAttachments.get(p).origin() == Origin.UNAWAKENED, "no Origin yet");
        h.assertTrue(com.fatemagecraft.magus.OriginRitual.begin(p), "the rite begins");
        runRite(p);
        h.assertTrue(ModAttachments.get(p).origin() == Origin.SWORD, "the Origin is now the Sword");
        h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "the magus is left weak");
        var first = (com.fatemagecraft.eye.RitualPedestalBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new net.minecraft.core.BlockPos(0, 1, -2)));
        h.assertTrue(first.item().isEmpty(), "the reagents are spent");
        h.succeed();
    }

    /** Feathers add Wind to the alignment; sneaking at the start replaces it instead. */
    private static void elementRitual(GameTestHelper h) {
        ServerPlayer p = ritual(h, Items.FEATHER, Items.BREEZE_ROD);
        h.assertTrue(com.fatemagecraft.magus.OriginRitual.begin(p), "the rite begins");
        runRite(p);
        h.assertTrue(ModAttachments.get(p).elements().equals(EnumSet.of(Element.SWORD, Element.WIND)), "Wind joins Sword: " + ModAttachments.get(p).elements());
        p = ritual(h, Items.FEATHER);
        ModAttachments.get(p).setElements(EnumSet.of(Element.SWORD, Element.WIND));
        h.assertTrue(!com.fatemagecraft.magus.OriginRitual.begin(p), "Wind is already held");
        p.setShiftKeyDown(true);
        h.assertTrue(com.fatemagecraft.magus.OriginRitual.begin(p), "sneaking, the rite replaces");
        p.setShiftKeyDown(false);
        runRite(p);
        h.assertTrue(ModAttachments.get(p).elements().equals(EnumSet.of(Element.WIND)), "only Wind remains: " + ModAttachments.get(p).elements());
        h.succeed();
    }

    /** Reads a grimoire to the end (Od topped up between sittings); returns the ticks it took. */
    private static int study(GameTestHelper h, ServerPlayer p, ItemStack tome) {
        var item = (com.fatemagecraft.lineage.GrimoireItem) tome.getItem();
        MagusData d = ModAttachments.get(p);
        for (int i = 1; i <= 20000; i++) {
            if (i % 200 == 0) d.setOd(d.odMax());
            item.onUseTick(h.getLevel(), p, tome, 72000 - i);
            if (!p.isUsingItem() && i > 1 && d.studyProgress(com.fatemagecraft.lineage.GrimoireItem.content(tome).craft()) == 0) return i;
        }
        return -1;
    }

    /** Rho Aias and UBW are taught by grimoires; a blade record puts Kanshou and Bakuya in a Tracer's armory. */
    private static void archerGrimoires(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        MagusData d = ModAttachments.get(p);
        var rho = ProjectionRegistry.RHO_AIAS_CRAFT.get();
        h.assertTrue(!d.knows(rho.id()), "Rho Aias is not known at first");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.fatemagecraft.lineage.GrimoireItem.written(rho.id(), "", true));
        study(h, p, p.getMainHandItem());
        h.assertTrue(d.knows(rho.id()), "the grimoire teaches Rho Aias");

        ItemStack record = com.fatemagecraft.lineage.GrimoireItem.bladeRecord(ProjectionRegistry.KANSHOU.get());
        h.assertTrue(com.fatemagecraft.lineage.GrimoireItem.blade(com.fatemagecraft.lineage.GrimoireItem.content(record)) == ProjectionRegistry.KANSHOU.get(),
                "a blade record names its blade");
        ServerPlayer plain = nonTracer(h);
        plain.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, record.copy());
        h.assertTrue(!plain.getMainHandItem().use(h.getLevel(), plain, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(),
                "a magus who cannot trace cannot read it");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, record);
        h.assertTrue(study(h, p, record) > 0, "the Tracer deciphers it");
        var armory = ProjectionRegistry.armory(p);
        h.assertTrue(armory.has(new ItemStack(ProjectionRegistry.KANSHOU.get())) && armory.has(new ItemStack(ProjectionRegistry.BAKUYA.get())),
                "Kanshou and Bakuya are recorded together");
        h.succeed();
    }

    /** Archer sings his eight lines; Shirou shares the opening and sings his own ending. */
    private static void ubwAriaWording(GameTestHelper h) {
        var lang = net.minecraft.locale.Language.getInstance();
        for (int line = 1; line <= RealityMarbleEntity.VERSES; line++) {
            String archer = RealityMarbleEntity.verseText(RealityMarbleEntity.EMBERS, line).getString();
            String shirou = RealityMarbleEntity.verseText(RealityMarbleEntity.TWILIGHT, line).getString();
            h.assertTrue(archer.equals(lang.getOrDefault("ubw.fatemagecraft.verse_" + line)), "Archer's line " + line + " is his own: " + archer);
            h.assertTrue(!archer.isBlank() && archer.equals(archer.strip()), "Archer's line " + line + " has text and no stray spaces");
            h.assertTrue(shirou.equals(shirou.strip()), "Shirou's line " + line + " has no stray spaces");
            h.assertTrue(line < 4 ? shirou.equals(archer) : !shirou.equals(archer), "Shirou's line " + line + (line < 4 ? " is Archer's" : " is his own") + ": " + shirou);
        }
        h.succeed();
    }

    /** Eight verses, the fire, then the marble opens where the magus stands. */
    private static void ubwAriaOpens(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        fillArmory(p);
        RealityMarbleEntity m = UnlimitedBladeWorks.begin(p);
        h.succeedWhen(() -> h.assertTrue(m.isOpen() && UnlimitedBladeWorks.inside(p), "the marble opens round its owner"));
    }

    /** Inside: tracing is free, Rho Aias opens seven petals, swords launch; stepping out lets the world return. */
    private static void ubwInside(GameTestHelper h) {
        ServerPlayer p = tracer(h);
        fillArmory(p);
        RealityMarbleEntity m = RealityMarbleEntity.start(p, true);
        MagusData d = ModAttachments.get(p);
        h.assertTrue(com.fatemagecraft.registry.ModMagecraft.PROJECTION.get().castCost(new com.fatemagecraft.magecraft.CastContext.Preview(p, d, com.fatemagecraft.magus.AriaTier.SINGLE_ACTION)) == 0f, "tracing costs nothing inside");
        h.assertTrue(RhoAias.petals(p) == 7, "Rho Aias opens all seven petals inside");
        h.assertTrue(UnlimitedBladeWorks.launch(p), "a volley is launched");
        h.assertTrue(!h.getLevel().getEntitiesOfClass(LaunchedBlade.class, p.getBoundingBox().inflate(6)).isEmpty(), "swords rise behind the magus");
        h.startSequence()
                .thenExecuteAfter(20, () -> p.teleportTo(p.getX() + 40, p.getY(), p.getZ()))
                .thenExecuteAfter(3, () -> h.assertTrue(m.phase() == RealityMarbleEntity.CLOSING && !UnlimitedBladeWorks.inside(p),
                        "stepping out closes the marble"))
                .thenSucceed();
    }

    /** The hill: a mound of dry earth, every blade planted, three free to pull, two of them Archer's. */
    private static void hillOfSwords(GameTestHelper h) {
        var level = h.getLevel();
        var o = h.absolutePos(new net.minecraft.core.BlockPos(2, 0, 2));
        var piece = new com.fatemagecraft.projection.HillOfSwordsPiece(level.getRandom(), o.getX(), o.getZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                new net.minecraft.world.level.levelgen.structure.BoundingBox(o.getX() - 8, level.getMinY(), o.getZ() - 8,
                        o.getX() + 40, level.getMaxY(), o.getZ() + 40),
                net.minecraft.world.level.ChunkPos.containing(o), o);
        var bb = piece.getBoundingBox();
        var blades = level.getEntitiesOfClass(EmbeddedBlade.class, net.minecraft.world.phys.AABB.of(bb).inflate(1, 4, 1));
        var named = List.of(ProjectionRegistry.KANSHOU.get(), ProjectionRegistry.BAKUYA.get(), ProjectionRegistry.CALADBOLG.get(), ProjectionRegistry.HRUNTING.get());
        h.assertTrue(blades.size() == com.fatemagecraft.projection.HillOfSwordsPiece.BLADES, "every blade is planted: " + blades.size());
        h.assertTrue(blades.stream().filter(EmbeddedBlade::pullable).count() == com.fatemagecraft.projection.HillOfSwordsPiece.PULLABLE, "only a few come free");
        h.assertTrue(blades.stream().filter(b -> named.contains(b.blade().getItem())).count() == 2, "two of Archer's Noble Phantasms stand among them");
        int earth = 0, plants = 0, great = 0;
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(bb.minX(), bb.minY() - 2, bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var b = level.getBlockState(pos);
            if (b.is(com.fatemagecraft.registry.ModBlocks.HILL_SWORD.get())) great++;
            if (b.is(piece.earth())) earth++;   // the look picked for this spot
            if (b.is(net.minecraft.world.level.block.Blocks.DEAD_BUSH)) plants++;
        }
        h.assertTrue(earth > 150 && plants == 0, "a barren mound of dry earth: " + earth + "/" + plants);
        h.assertTrue(great >= com.fatemagecraft.projection.HillOfSwordsPiece.GREAT_SWORDS - 1, "great swords stand on its slopes: " + great);   // two may share a column
        h.succeed();
    }

    private static double attack(ItemStack s) {
        return s.getAttributeModifiers().compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 1.0, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }
}
